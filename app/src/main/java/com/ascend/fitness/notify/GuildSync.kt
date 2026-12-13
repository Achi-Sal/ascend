package com.ascend.fitness.notify

import com.ascend.fitness.data.AscendRepository
import com.ascend.fitness.data.db.FriendEntity
import com.ascend.fitness.data.friends.CloudGuild
import com.ascend.fitness.data.friends.FriendRequest
import com.ascend.fitness.data.friends.HunterSnapshot
import com.ascend.fitness.data.friends.ShareCodes
import com.ascend.fitness.domain.Note
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One guild round-trip, shared by the Guild screen and the background worker: publish my
 * snapshot, pull requests and friends, store friends locally, and work out what changed.
 */
class GuildSync(
    private val guild: CloudGuild,
    private val repo: AscendRepository,
    private val prefs: NotifyPrefs,
) {
    data class Outcome(val incoming: List<FriendRequest>, val outgoing: List<FriendRequest>, val notes: List<Note>)

    private val mutex = Mutex()

    suspend fun sync(me: HunterSnapshot?): Outcome = mutex.withLock {
        guild.connect()
        if (me != null) guild.publish(me)
        val incoming = guild.incoming()
        val outgoing = guild.outgoing()
        val friends = guild.friends()

        val stored = repo.allFriends().filter { it.source == "cloud" }
        val previous = stored.mapNotNull { f ->
            val uid = f.uid ?: return@mapNotNull null
            decode(f.snapshotJson)?.let { uid to it }
        }.toMap()
        val result = GuildNotes.diff(prefs.guildMemory(), me, previous, friends, incoming, outgoing)

        val keep = friends.map { "cloud:${it.uid}" }.toSet()
        stored.filter { it.key !in keep }.forEach { repo.deleteFriend(it.key) }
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
        prefs.saveGuildMemory(result.memory)
        Outcome(incoming, outgoing, result.notes)
    }

    private fun decode(json: String): HunterSnapshot? =
        runCatching { ShareCodes.json.decodeFromString(HunterSnapshot.serializer(), json) }.getOrNull()
}
