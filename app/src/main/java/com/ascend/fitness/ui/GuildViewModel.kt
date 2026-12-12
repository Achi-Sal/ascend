package com.ascend.fitness.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ascend.fitness.AppContainer
import com.ascend.fitness.data.HunterIds
import com.ascend.fitness.data.db.FriendEntity
import com.ascend.fitness.data.friends.CloudConfig
import com.ascend.fitness.data.friends.FriendRequest
import com.ascend.fitness.data.friends.HunterSnapshot
import com.ascend.fitness.data.friends.ShareCodes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GuildState(
    val configured: Boolean = false,
    val connected: Boolean = false,
    val busy: Boolean = false,
    val incoming: List<FriendRequest> = emptyList(),
    val outgoing: List<FriendRequest> = emptyList(),
    val message: String? = null,
    val error: String? = null,
    val config: CloudConfig? = null,
)

class GuildViewModel(private val c: AppContainer) : ViewModel() {
    private val guild = c.guild
    private val repo = c.repository
    private val _state = MutableStateFlow(GuildState(configured = guild.isConfigured, config = guild.config))
    val state: StateFlow<GuildState> = _state.asStateFlow()

    private fun busy(clearMessages: Boolean = true, block: suspend () -> Unit) = viewModelScope.launch {
        _state.update { if (clearMessages) it.copy(busy = true, error = null, message = null) else it.copy(busy = true) }
        try {
            block()
        } catch (t: Throwable) {
            _state.update { it.copy(error = friendly(t)) }
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    private fun friendly(t: Throwable): String {
        val msg = t.message ?: t::class.simpleName ?: "Unknown error"
        return when {
            "PERMISSION_DENIED" in msg -> "Permission denied: check the Firestore security rules (docs/firestore.rules)."
            "ADMIN_ONLY_OPERATION" in msg || "OPERATION_NOT_ALLOWED" in msg -> "Enable Anonymous sign-in in Firebase Authentication."
            "API key not valid" in msg || "API_KEY" in msg -> "The Firebase API key is not valid."
            t is kotlinx.coroutines.TimeoutCancellationException -> "Timed out reaching the guild server. Check your connection."
            else -> msg
        }
    }

    /** Publish my snapshot, then pull requests and friends' latest stats. */
    fun refresh(me: HunterSnapshot?) {
        if (!guild.isConfigured) return
        busy(clearMessages = false) {
            guild.connect()
            if (me != null) guild.publish(me)
            val incoming = guild.incoming()
            val outgoing = guild.outgoing()
            val friends = guild.friends()
            val keep = friends.map { "cloud:${it.uid}" }.toSet()
            repo.allFriends().filter { it.source == "cloud" && it.key !in keep }.forEach { repo.deleteFriend(it.key) }
            for (f in friends) {
                repo.saveFriend(
                    FriendEntity(
                        key = "cloud:${f.uid}", source = "cloud", uid = f.uid, hunterId = f.snapshot.hunterId,
                        name = f.snapshot.name,
                        snapshotJson = ShareCodes.json.encodeToString(HunterSnapshot.serializer(), f.snapshot),
                        updatedAt = f.snapshot.updatedAt,
                    ),
                )
            }
            _state.update { it.copy(connected = true, incoming = incoming, outgoing = outgoing) }
        }
    }

    /** Publish only (after a workout). Silent on failure. */
    fun publishQuietly(me: HunterSnapshot?) {
        if (!guild.isConfigured || me == null) return
        viewModelScope.launch { runCatching { guild.publish(me) } }
    }

    fun sendRequest(rawId: String, me: HunterSnapshot?) = busy {
        val id = HunterIds.normalize(rawId)
        require(me != null) { "Create your profile first" }
        require(id != me.hunterId) { "That's your own Hunter ID" }
        guild.publish(me)
        val target = guild.findByHunterId(id) ?: error("No hunter with ID $id on this guild server")
        // They already asked us: accept theirs instead of creating a mirror request.
        guild.incoming().firstOrNull { it.fromUid == target.uid }?.let { theirs ->
            guild.respond(theirs.id, true)
            _state.update { it.copy(message = "${target.snapshot.name} joined your guild") }
            refresh(me)
            return@busy
        }
        guild.sendRequest(me, target)
        _state.update { it.copy(message = "Friend request sent to ${target.snapshot.name}", outgoing = guild.outgoing()) }
    }

    fun respond(req: FriendRequest, accept: Boolean, me: HunterSnapshot?) = busy {
        guild.respond(req.id, accept)
        _state.update { it.copy(incoming = it.incoming - req, message = if (accept) "${req.fromName} joined your guild" else "Request declined") }
        if (accept) refresh(me)
    }

    fun cancel(req: FriendRequest) = busy {
        guild.cancel(req.id)
        _state.update { it.copy(outgoing = it.outgoing - req) }
    }

    /** Import a friend's Hunter Card code (works without any server). */
    fun importCard(text: String, myHunterId: String?) = viewModelScope.launch {
        val snap = ShareCodes.decodeCard(text)
        when {
            snap == null -> _state.update { it.copy(error = "That doesn't look like a Hunter Card code.") }
            snap.hunterId == myHunterId -> _state.update { it.copy(error = "That's your own Hunter Card.") }
            else -> {
                val cloudCopy = repo.allFriends().any { it.source == "cloud" && it.hunterId == snap.hunterId }
                if (!cloudCopy) {
                    repo.saveFriend(
                        FriendEntity(
                            key = "card:${snap.hunterId}", source = "card", uid = null, hunterId = snap.hunterId,
                            name = snap.name, snapshotJson = ShareCodes.json.encodeToString(HunterSnapshot.serializer(), snap),
                            updatedAt = snap.updatedAt,
                        ),
                    )
                }
                _state.update { it.copy(message = "${snap.name}'s Hunter Card imported", error = null) }
            }
        }
    }

    fun removeFriend(friend: FriendUi) = busy {
        if (friend.source == "cloud" && friend.uid != null) guild.removeFriend(friend.uid)
        repo.deleteFriend(friend.key)
        _state.update { it.copy(message = "${friend.snapshot.name} removed") }
    }

    fun saveConfig(config: CloudConfig?) {
        guild.config = config
        _state.update { it.copy(configured = guild.isConfigured, config = guild.config, connected = false, incoming = emptyList(), outgoing = emptyList()) }
        if (config == null) viewModelScope.launch { repo.deleteFriendsFromSource("cloud") }
    }

    fun joinWithInvite(text: String, me: HunterSnapshot?) {
        val cfg = ShareCodes.decodeGuild(text)
        if (cfg == null || !cfg.isValid) {
            _state.update { it.copy(error = "That doesn't look like a guild invite code.") }
            return
        }
        saveConfig(cfg)
        _state.update { it.copy(message = "Guild server configured (${cfg.projectId})") }
        refresh(me)
    }

    fun clearMessages() = _state.update { it.copy(message = null, error = null) }
}
