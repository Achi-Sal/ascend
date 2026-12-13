package com.ascend.fitness.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.ascend.fitness.AscendApp
import com.ascend.fitness.domain.NoteTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

/**
 * The rest timer between sets. It lives in the app container rather than a screen so it keeps
 * running when you leave the editor or lock the phone: an exact alarm fires at the end, and a
 * countdown notification with +30s / Skip shows while it runs.
 */
class RestTimer(
    private val context: Context,
    private val prefs: NotifyPrefs,
    private val notifier: Notifier,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    data class Rest(val endsAt: Long, val workoutId: Long, val next: String)

    private val _rest = MutableStateFlow(load())
    val rest: StateFlow<Rest?> = _rest.asStateFlow()

    /** Set while the workout editor is on screen; it then ends the rest itself, with a haptic. */
    @Volatile var editorVisible: Boolean = false

    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun start(workoutId: Long, seconds: Int, next: String) = set(Rest(clock() + seconds * 1000L, workoutId, next))

    fun extend(seconds: Int) {
        val r = _rest.value ?: return
        set(r.copy(endsAt = max(r.endsAt, clock()) + seconds * 1000L))
    }

    /** Refresh the "next set" line without moving the deadline. */
    fun updateNext(workoutId: Long, next: String) {
        val r = _rest.value ?: return
        if (r.workoutId != workoutId || r.next == next) return
        set(r.copy(next = next), reschedule = false)
    }

    fun skip() = clear()

    /** The rest ended while the editor was showing it. */
    fun completeInApp() = clear()

    /** Clear a rest that belongs to a workout that was just finished or deleted. */
    fun clearFor(workoutId: Long) {
        if (_rest.value?.workoutId == workoutId) clear()
    }

    /** Called when the alarm fires. */
    fun onAlarm() {
        val r = _rest.value ?: return
        if (clock() < r.endsAt - 1_000) { schedule(r); return } // extended after this alarm was set
        if (editorVisible) return
        clear()
        val settings = prefs.settings.value
        if (!settings.rest) return
        val b = notifier.builder(Notifier.CH_REST)
            .setContentTitle("[SYSTEM] Rest complete")
            .setContentText(r.next.ifBlank { "Time for your next set." })
            .setStyle(NotificationCompat.BigTextStyle().bigText(r.next.ifBlank { "Time for your next set." }))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(10 * 60_000L)
            .setContentIntent(notifier.openIntent(NoteTarget.WORKOUT, Notifier.ID_REST_DONE, r.workoutId))
        notifier.show(null, Notifier.ID_REST_DONE, b)
    }

    private fun set(r: Rest, reschedule: Boolean = true) {
        _rest.value = r
        prefs.restEndsAt = r.endsAt
        prefs.restWorkoutId = r.workoutId
        prefs.restNext = r.next
        if (reschedule) schedule(r)
        notifier.cancel(null, Notifier.ID_REST_DONE)
        showCountdown(r)
    }

    private fun clear() {
        _rest.value = null
        prefs.restEndsAt = 0L
        alarms?.cancel(alarmIntent())
        notifier.cancel(null, Notifier.ID_REST_LIVE)
    }

    private fun load(): Rest? {
        val end = prefs.restEndsAt
        if (end <= 0) return null
        // Long over (e.g. the phone rebooted and dropped the alarm): forget it. A just-due rest is
        // kept, because the process may have been started by its own alarm.
        if (end < clock() - 10 * 60_000L) {
            prefs.restEndsAt = 0L
            return null
        }
        return Rest(end, prefs.restWorkoutId, prefs.restNext)
    }

    private fun schedule(r: Rest) {
        val am = alarms ?: return
        val pi = alarmIntent()
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        runCatching {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.endsAt, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.endsAt, pi)
        }
    }

    private fun showCountdown(r: Rest) {
        if (!prefs.settings.value.rest) return
        val b = notifier.builder(Notifier.CH_REST_LIVE)
            .setContentTitle("Resting")
            .setContentText(r.next.ifBlank { "Rest between sets" })
            .setWhen(r.endsAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setTimeoutAfter(max(1_000L, r.endsAt - clock() + 2_000L))
            .setContentIntent(notifier.openIntent(NoteTarget.WORKOUT, Notifier.ID_REST_LIVE, r.workoutId))
            .addAction(0, "+30s", actionIntent(RestReceiver.ACTION_ADD))
            .addAction(0, "Skip", actionIntent(RestReceiver.ACTION_SKIP))
        notifier.show(null, Notifier.ID_REST_LIVE, b)
    }

    private fun alarmIntent(): PendingIntent = actionIntent(RestReceiver.ACTION_DONE)

    private fun actionIntent(action: String): PendingIntent = PendingIntent.getBroadcast(
        context, action.hashCode(),
        Intent(context, RestReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** Receives the rest alarm and the notification's +30s / Skip buttons. */
class RestReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_DONE = "com.ascend.fitness.REST_DONE"
        const val ACTION_ADD = "com.ascend.fitness.REST_ADD"
        const val ACTION_SKIP = "com.ascend.fitness.REST_SKIP"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val timer = (context.applicationContext as? AscendApp)?.container?.restTimer ?: return
        when (intent.action) {
            ACTION_DONE -> timer.onAlarm()
            ACTION_ADD -> timer.extend(30)
            ACTION_SKIP -> timer.skip()
        }
    }
}
