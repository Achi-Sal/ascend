package com.ascend.fitness.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ascend.fitness.MainActivity
import com.ascend.fitness.R
import com.ascend.fitness.domain.Note
import com.ascend.fitness.domain.NoteKind
import com.ascend.fitness.domain.NoteTarget

/** Posts the app's notifications. Each kind has its own channel so it can also be tuned in Android settings. */
class Notifier(private val context: Context, private val prefs: NotifyPrefs) {
    companion object {
        const val CH_REST_LIVE = "rest_live"
        const val CH_REST = "rest_done"
        const val CH_QUEST = "quests"
        const val CH_TRAINING = "training"
        const val CH_WEEKLY = "weekly"
        const val CH_SYSTEM = "system"
        const val CH_GUILD = "guild"

        const val EXTRA_OPEN = "ascend.open"
        const val EXTRA_WORKOUT = "ascend.workout"

        const val ID_REST_LIVE = 1001
        const val ID_REST_DONE = 1002
        const val ACCENT = 0xFF38BDF8.toInt()
    }

    private val nm = NotificationManagerCompat.from(context)
    @Volatile private var channelsReady = false

    fun ensureChannels() {
        if (channelsReady) return
        fun ch(id: String, importance: Int, name: String, desc: String, silent: Boolean = false) =
            NotificationChannelCompat.Builder(id, importance).setName(name).setDescription(desc).apply {
                if (silent) setSound(null, null).setVibrationEnabled(false).setShowBadge(false)
                else setVibrationEnabled(true)
                setLightColor(ACCENT).setLightsEnabled(!silent)
            }.build()
        nm.createNotificationChannelsCompat(
            listOf(
                ch(CH_REST_LIVE, NotificationManagerCompat.IMPORTANCE_LOW, "Rest countdown", "Live countdown while you rest between sets", silent = true),
                ch(CH_REST, NotificationManagerCompat.IMPORTANCE_HIGH, "Rest complete", "Alert when your rest is over, with your next set"),
                ch(CH_QUEST, NotificationManagerCompat.IMPORTANCE_DEFAULT, "Daily quests", "Today's quest, if it isn't done yet"),
                ch(CH_TRAINING, NotificationManagerCompat.IMPORTANCE_DEFAULT, "Training reminders", "Streak warnings, comebacks, neglected muscles and near rank-ups"),
                ch(CH_WEEKLY, NotificationManagerCompat.IMPORTANCE_DEFAULT, "Weekly report", "Monday summary of last week's training"),
                ch(CH_SYSTEM, NotificationManagerCompat.IMPORTANCE_DEFAULT, "System messages", "Raid results, level ups, tier ups, records and completed quests"),
                ch(CH_GUILD, NotificationManagerCompat.IMPORTANCE_DEFAULT, "Guild", "Friend requests and friends' progress"),
            ),
        )
        channelsReady = true
    }

    /** True when Android lets the app post (permission granted on 13+, not blocked in settings). */
    fun enabled(): Boolean {
        val granted = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return granted && nm.areNotificationsEnabled()
    }

    fun channelFor(kind: NoteKind): String = when (kind) {
        NoteKind.REST -> CH_REST
        NoteKind.QUEST -> CH_QUEST
        NoteKind.TRAINING -> CH_TRAINING
        NoteKind.WEEKLY -> CH_WEEKLY
        NoteKind.SYSTEM -> CH_SYSTEM
        NoteKind.GUILD_REQUEST, NoteKind.GUILD_ACTIVITY -> CH_GUILD
    }

    fun openIntent(target: NoteTarget, requestCode: Int, workoutId: Long? = null): PendingIntent {
        val i = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN, target.name)
            if (workoutId != null) putExtra(EXTRA_WORKOUT, workoutId)
        }
        return PendingIntent.getActivity(context, requestCode, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun builder(channel: String): NotificationCompat.Builder {
        ensureChannels()
        return NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_ascend)
            .setColor(ACCENT)
    }

    /** Posts [note] if its kind is switched on and Android allows it. Returns whether it was posted. */
    fun post(note: Note, ignoreToggle: Boolean = false): Boolean {
        if (!ignoreToggle && !prefs.settings.value.allows(note.kind)) return false
        if (!enabled()) return false
        val b = builder(channelFor(note.kind))
            .setContentTitle(note.title)
            .setContentText(note.body)
            .setAutoCancel(true)
            .setContentIntent(openIntent(note.target, note.key.hashCode()))
            .setCategory(
                when (note.kind) {
                    NoteKind.GUILD_REQUEST -> NotificationCompat.CATEGORY_SOCIAL
                    NoteKind.GUILD_ACTIVITY -> NotificationCompat.CATEGORY_SOCIAL
                    NoteKind.SYSTEM -> NotificationCompat.CATEGORY_STATUS
                    else -> NotificationCompat.CATEGORY_REMINDER
                },
            )
        if (note.lines.isNotEmpty()) {
            val style = NotificationCompat.InboxStyle().setBigContentTitle(note.title)
            note.lines.take(7).forEach { style.addLine(it) }
            b.setStyle(style)
        } else {
            b.setStyle(NotificationCompat.BigTextStyle().bigText(note.body))
        }
        return show(note.key, note.kind.ordinal + 1, b)
    }

    @SuppressLint("MissingPermission") // checked by enabled()
    fun show(tag: String?, id: Int, b: NotificationCompat.Builder): Boolean {
        if (!enabled()) return false
        return runCatching { nm.notify(tag, id, b.build()) }.isSuccess
    }

    fun cancel(tag: String?, id: Int) = nm.cancel(tag, id)

    /** A sample so the user can check sound, vibration and lock-screen behaviour. */
    fun test(): Boolean = post(
        Note(
            NoteKind.SYSTEM, "test", "[SYSTEM] Notifications online",
            "The System will reach you here: rest timers, daily quests, reminders and guild activity.",
        ),
        ignoreToggle = true,
    )
}
