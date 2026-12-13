package com.ascend.fitness.notify

import android.content.Context
import com.ascend.fitness.domain.NoteKind
import com.ascend.fitness.domain.ReminderEngine
import com.ascend.fitness.domain.ReminderToggles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/** What the user chose in Settings → Notifications. */
data class NotifySettings(
    val rest: Boolean = true,
    val quest: Boolean = true,
    val training: Boolean = true,
    val weekly: Boolean = true,
    val system: Boolean = true,
    val guild: Boolean = true,
    /** Local hour after which the day's reminders may go out. */
    val reminderHour: Int = 18,
    val restSeconds: Int = 90,
) {
    fun allows(kind: NoteKind): Boolean = when (kind) {
        NoteKind.REST -> rest
        NoteKind.QUEST -> quest
        NoteKind.TRAINING -> training
        NoteKind.WEEKLY -> weekly
        NoteKind.SYSTEM -> system
        NoteKind.GUILD_REQUEST, NoteKind.GUILD_ACTIVITY -> guild
    }

    val toggles: ReminderToggles get() = ReminderToggles(quest = quest, training = training, weekly = weekly)
}

/** Notification settings plus the small amount of memory reminders need (what was sent and when). */
class NotifyPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("notify", Context.MODE_PRIVATE)
    private val lock = Any()

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<NotifySettings> = _settings.asStateFlow()

    private fun read() = NotifySettings(
        rest = prefs.getBoolean("rest", true),
        quest = prefs.getBoolean("quest", true),
        training = prefs.getBoolean("training", true),
        weekly = prefs.getBoolean("weekly", true),
        system = prefs.getBoolean("system", true),
        guild = prefs.getBoolean("guild", true),
        reminderHour = prefs.getInt("reminderHour", 18),
        restSeconds = prefs.getInt("restSeconds", 90),
    )

    fun update(transform: (NotifySettings) -> NotifySettings) = synchronized(lock) {
        val s = transform(_settings.value)
        prefs.edit()
            .putBoolean("rest", s.rest).putBoolean("quest", s.quest).putBoolean("training", s.training)
            .putBoolean("weekly", s.weekly).putBoolean("system", s.system).putBoolean("guild", s.guild)
            .putInt("reminderHour", s.reminderHour).putInt("restSeconds", s.restSeconds)
            .apply()
        _settings.value = s
    }

    /** The user closed the "turn on notifications" card. */
    var promptDismissed: Boolean
        get() = prefs.getBoolean("promptDismissed", false)
        set(v) = prefs.edit().putBoolean("promptDismissed", v).apply()

    // ── Ledger: reminder key → when it was sent ──────────────────────────────

    fun ledger(): Map<String, Long> = synchronized(lock) { readMap("ledger") }

    fun record(keys: Collection<String>, at: Long) = synchronized(lock) {
        val map = readMap("ledger").toMutableMap()
        keys.forEach { map[it] = at }
        writeMap("ledger", ReminderEngine.prune(map, at))
    }

    // ── Guild memory ─────────────────────────────────────────────────────────

    fun guildMemory(): GuildNotes.Memory = synchronized(lock) {
        GuildNotes.Memory(
            seen = prefs.getStringSet("g_seen", emptySet())!!.toSet(),
            outgoing = readNames("g_outgoing"),
            ahead = prefs.getStringSet("g_ahead", emptySet())!!.toSet(),
            primed = prefs.getBoolean("g_primed", false),
        )
    }

    fun saveGuildMemory(m: GuildNotes.Memory) = synchronized(lock) {
        prefs.edit()
            .putString("g_outgoing", JSONObject(m.outgoing).toString())
            .putStringSet("g_seen", m.seen).putStringSet("g_ahead", m.ahead).putBoolean("g_primed", m.primed)
            .apply()
    }

    /** Remember a request we sent, so its acceptance can be announced. */
    fun rememberOutgoing(uid: String, name: String) = synchronized(lock) {
        val m = guildMemory()
        saveGuildMemory(m.copy(outgoing = m.outgoing + (uid to name)))
    }

    // ── Rest timer state (survives process death so the alarm can still announce it) ──

    var restEndsAt: Long
        get() = prefs.getLong("restEndsAt", 0L)
        set(v) = prefs.edit().putLong("restEndsAt", v).apply()

    var restWorkoutId: Long
        get() = prefs.getLong("restWorkoutId", 0L)
        set(v) = prefs.edit().putLong("restWorkoutId", v).apply()

    var restNext: String
        get() = prefs.getString("restNext", "") ?: ""
        set(v) = prefs.edit().putString("restNext", v).apply()

    private fun readMap(key: String): Map<String, Long> {
        val raw = prefs.getString(key, null) ?: return emptyMap()
        return runCatching {
            val o = JSONObject(raw)
            o.keys().asSequence().associateWith { o.getLong(it) }
        }.getOrDefault(emptyMap())
    }

    private fun readNames(key: String): Map<String, String> {
        val raw = prefs.getString(key, null) ?: return emptyMap()
        return runCatching {
            val o = JSONObject(raw)
            o.keys().asSequence().associateWith { o.getString(it) }
        }.getOrDefault(emptyMap())
    }

    private fun writeMap(key: String, map: Map<String, Long>) {
        prefs.edit().putString(key, JSONObject(map).toString()).apply()
    }
}
