package com.ascend.fitness.data.friends

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

data class RemoteHunter(val uid: String, val snapshot: HunterSnapshot)

data class FriendRequest(
    val id: String,
    val fromUid: String,
    val toUid: String,
    val fromName: String,
    val fromHunterId: String,
    val toName: String,
    val toHunterId: String,
)

/**
 * Optional online friends backed by the user's own Firebase project
 * (Anonymous Auth + Cloud Firestore). Configured at runtime from
 * [CloudConfig] so the same APK works for every guild member.
 *
 * Firestore layout (rules in docs/firestore.rules):
 *   hunters/{uid}            { hunterId, name, snapshot (JSON), updatedAt }
 *   friendRequests/{from_to} { from, to, fromName, fromHunterId, toName, toHunterId, status, createdAt }
 * A friendship is a request whose status is "accepted".
 */
class CloudGuild(private val context: Context) {
    private val prefs = context.getSharedPreferences("guild", Context.MODE_PRIVATE)

    var config: CloudConfig?
        get() {
            val k = prefs.getString("apiKey", null) ?: return null
            return CloudConfig(k, prefs.getString("appId", "")!!, prefs.getString("projectId", "")!!)
        }
        set(value) {
            prefs.edit().apply {
                if (value == null) clear() else {
                    putString("apiKey", value.apiKey.trim())
                    putString("appId", value.appId.trim())
                    putString("projectId", value.projectId.trim())
                }
            }.apply()
        }

    val isConfigured: Boolean get() = config?.isValid == true

    private fun app(): FirebaseApp {
        val c = config?.takeIf { it.isValid } ?: error("Guild server not configured")
        val name = "guild-" + (c.projectId + c.appId).hashCode().toUInt().toString(16)
        FirebaseApp.getApps(context).firstOrNull { it.name == name }?.let { return it }
        val options = FirebaseOptions.Builder()
            .setApiKey(c.apiKey)
            .setApplicationId(c.appId)
            .setProjectId(c.projectId)
            .build()
        return FirebaseApp.initializeApp(context, options, name)
    }

    private fun db() = FirebaseFirestore.getInstance(app())

    /** Signs in anonymously if needed and returns this device's uid. */
    suspend fun connect(): String = withTimeout(20_000) {
        val auth = FirebaseAuth.getInstance(app())
        auth.currentUser?.uid ?: auth.signInAnonymously().await().user?.uid ?: error("Sign-in failed")
    }

    suspend fun publish(snapshot: HunterSnapshot) {
        val uid = connect()
        withTimeout(20_000) {
            db().collection("hunters").document(uid).set(
                mapOf(
                    "hunterId" to snapshot.hunterId,
                    "name" to snapshot.name,
                    "snapshot" to ShareCodes.json.encodeToString(HunterSnapshot.serializer(), snapshot),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
    }

    suspend fun findByHunterId(hunterId: String): RemoteHunter? {
        connect()
        val q = withTimeout(20_000) {
            db().collection("hunters").whereEqualTo("hunterId", hunterId).limit(1).get().await()
        }
        val doc = q.documents.firstOrNull() ?: return null
        val snap = doc.getString("snapshot")?.let {
            runCatching { ShareCodes.json.decodeFromString(HunterSnapshot.serializer(), it) }.getOrNull()
        } ?: return null
        return RemoteHunter(doc.id, snap)
    }

    suspend fun sendRequest(me: HunterSnapshot, target: RemoteHunter) {
        val uid = connect()
        require(uid != target.uid) { "That's your own Hunter ID" }
        withTimeout(20_000) {
            db().collection("friendRequests").document("${uid}_${target.uid}").set(
                mapOf(
                    "from" to uid, "to" to target.uid,
                    "fromName" to me.name, "fromHunterId" to me.hunterId,
                    "toName" to target.snapshot.name, "toHunterId" to target.snapshot.hunterId,
                    "status" to "pending", "createdAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
    }

    private fun toRequest(id: String, data: Map<String, Any?>) = FriendRequest(
        id = id,
        fromUid = data["from"] as? String ?: "",
        toUid = data["to"] as? String ?: "",
        fromName = data["fromName"] as? String ?: "?",
        fromHunterId = data["fromHunterId"] as? String ?: "",
        toName = data["toName"] as? String ?: "?",
        toHunterId = data["toHunterId"] as? String ?: "",
    )

    suspend fun incoming(): List<FriendRequest> {
        val uid = connect()
        val q = withTimeout(20_000) {
            db().collection("friendRequests").whereEqualTo("to", uid).whereEqualTo("status", "pending").get().await()
        }
        return q.documents.map { toRequest(it.id, it.data ?: emptyMap()) }
    }

    suspend fun outgoing(): List<FriendRequest> {
        val uid = connect()
        val q = withTimeout(20_000) {
            db().collection("friendRequests").whereEqualTo("from", uid).whereEqualTo("status", "pending").get().await()
        }
        return q.documents.map { toRequest(it.id, it.data ?: emptyMap()) }
    }

    suspend fun respond(requestId: String, accept: Boolean) {
        connect()
        val ref = db().collection("friendRequests").document(requestId)
        withTimeout(20_000) {
            if (accept) ref.update("status", "accepted").await() else ref.delete().await()
        }
    }

    suspend fun cancel(requestId: String) {
        connect()
        withTimeout(20_000) { db().collection("friendRequests").document(requestId).delete().await() }
    }

    /** Friends' latest public snapshots. */
    suspend fun friends(): List<RemoteHunter> {
        val uid = connect()
        val col = db().collection("friendRequests")
        val (a, b) = withTimeout(20_000) {
            col.whereEqualTo("from", uid).whereEqualTo("status", "accepted").get().await() to
                col.whereEqualTo("to", uid).whereEqualTo("status", "accepted").get().await()
        }
        val others = (a.documents.mapNotNull { it.getString("to") } + b.documents.mapNotNull { it.getString("from") }).toSet()
        return others.mapNotNull { other ->
            val doc = withTimeout(20_000) { db().collection("hunters").document(other).get().await() }
            val snap = doc.getString("snapshot")?.let {
                runCatching { ShareCodes.json.decodeFromString(HunterSnapshot.serializer(), it) }.getOrNull()
            }
            snap?.let { RemoteHunter(other, it) }
        }
    }

    suspend fun removeFriend(otherUid: String) {
        val uid = connect()
        val col = db().collection("friendRequests")
        withTimeout(20_000) {
            runCatching { col.document("${uid}_$otherUid").delete().await() }
            runCatching { col.document("${otherUid}_$uid").delete().await() }
        }
    }
}
