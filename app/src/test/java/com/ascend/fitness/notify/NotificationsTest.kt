package com.ascend.fitness.notify

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.ascend.fitness.AppContainer
import com.ascend.fitness.AscendApp
import com.ascend.fitness.data.db.ProfileEntity
import com.ascend.fitness.domain.Equipment
import com.ascend.fitness.domain.Note
import com.ascend.fitness.domain.NoteKind
import com.ascend.fitness.domain.NoteTarget
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(app, inMemory = true)
    private val nm get() = shadowOf(app.getSystemService(NotificationManager::class.java))
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java))

    @Before fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        app.getSharedPreferences("notify", Context.MODE_PRIVATE).edit().clear().commit()
        container.notifyPrefs.update { NotifySettings() }
    }

    @After fun tearDown() = container.db.close()

    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
    private fun Notification.text() = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()

    @Test fun postsOnItsOwnChannelAndHonoursToggles() {
        val note = Note(NoteKind.QUEST, "quest:x", "[DAILY QUEST] Strengthen your Calves", "3 hard sets", target = NoteTarget.STATUS)
        assertTrue(container.notifier.post(note))
        val n = nm.allNotifications.single()
        assertEquals(Notifier.CH_QUEST, n.channelId)
        assertEquals(note.title, n.title())

        // Tapping opens the app on the right screen.
        val tap = shadowOf(n.contentIntent).savedIntent
        assertEquals("STATUS", tap.getStringExtra(Notifier.EXTRA_OPEN))

        val manager = app.getSystemService(NotificationManager::class.java)
        listOf(Notifier.CH_REST_LIVE, Notifier.CH_REST, Notifier.CH_QUEST, Notifier.CH_TRAINING, Notifier.CH_WEEKLY, Notifier.CH_SYSTEM, Notifier.CH_GUILD)
            .forEach { assertNotNull("channel $it", manager.getNotificationChannel(it)) }
        assertEquals(NotificationManager.IMPORTANCE_HIGH, manager.getNotificationChannel(Notifier.CH_REST).importance)
        assertEquals(NotificationManager.IMPORTANCE_LOW, manager.getNotificationChannel(Notifier.CH_REST_LIVE).importance)

        container.notifyPrefs.update { it.copy(quest = false) }
        assertFalse(container.notifier.post(note.copy(key = "quest:y")))
        assertEquals(1, nm.size())
    }

    @Test fun nothingWithoutThePermission() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(container.notifier.enabled())
        assertFalse(container.notifier.post(Note(NoteKind.SYSTEM, "s", "t", "b")))
        assertEquals(0, nm.size())
    }

    @Test fun restTimerCountsDownThenAlertsWithTheNextSet() {
        var t = 1_000_000L
        val timer = RestTimer(app, container.notifyPrefs, container.notifier) { t }
        timer.start(5, 90, "Next: Bench Press · set 2 · 80 kg × 8")
        assertEquals(t + 90_000, alarms.peekNextScheduledAlarm()!!.triggerAtTime)

        val live = nm.getNotification(null, Notifier.ID_REST_LIVE)
        assertNotNull(live)
        assertTrue(live.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertEquals(listOf("+30s", "Skip"), live.actions.map { it.title.toString() })
        assertEquals(t + 90_000, live.`when`)

        timer.extend(30)
        assertEquals(t + 120_000, timer.rest.value!!.endsAt)

        // The original alarm time arrives after +30s: nothing yet, it re-arms.
        t += 90_000
        timer.onAlarm()
        assertNotNull(timer.rest.value)
        assertNull(nm.getNotification(null, Notifier.ID_REST_DONE))

        t += 30_000
        timer.onAlarm()
        assertNull(timer.rest.value)
        assertNull("countdown removed", nm.getNotification(null, Notifier.ID_REST_LIVE))
        val done = nm.getNotification(null, Notifier.ID_REST_DONE)
        assertEquals(Notifier.CH_REST, done.channelId)
        assertEquals("[SYSTEM] Rest complete", done.title())
        assertEquals("Next: Bench Press · set 2 · 80 kg × 8", done.text())
        assertEquals("WORKOUT", shadowOf(done.contentIntent).savedIntent.getStringExtra(Notifier.EXTRA_OPEN))
    }

    @Test fun editorOnScreenEndsTheRestItself() {
        var t = 5_000_000L
        val timer = RestTimer(app, container.notifyPrefs, container.notifier) { t }
        timer.start(5, 60, "Next: Squat")
        timer.editorVisible = true
        t += 60_000
        timer.onAlarm()
        assertNotNull("left for the editor's haptic", timer.rest.value)
        assertNull(nm.getNotification(null, Notifier.ID_REST_DONE))
        timer.completeInApp()
        assertNull(timer.rest.value)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test fun restSwitchOffMeansNoRestNotifications() {
        container.notifyPrefs.update { it.copy(rest = false) }
        var t = 0L
        val timer = RestTimer(app, container.notifyPrefs, container.notifier) { t }
        timer.start(1, 90, "Next")
        assertNull(nm.getNotification(null, Notifier.ID_REST_LIVE))
        t += 90_000
        timer.onAlarm()
        assertNull(timer.rest.value)
        assertEquals(0, nm.size())
    }

    @Test fun notificationButtonsReachTheAppTimer() {
        val timer = (app as AscendApp).container.restTimer
        timer.start(9, 90, "Next")
        val end = timer.rest.value!!.endsAt
        RestReceiver().onReceive(app, Intent(RestReceiver.ACTION_ADD))
        assertEquals(end + 30_000, timer.rest.value!!.endsAt)
        RestReceiver().onReceive(app, Intent(RestReceiver.ACTION_SKIP))
        assertNull(timer.rest.value)
    }

    private suspend fun seed() {
        container.repository.saveProfile(
            ProfileEntity(
                name = "Ash", hunterId = "ASH-0001", bodyweightKg = 75.0, useLbs = false,
                equipment = Equipment.entries.joinToString(",") { it.name }, createdAt = 0,
            ),
        )
        // Six chest-only raids: legs, back and the rest are never trained.
        repeat(6) {
            val id = container.repository.startWorkout("Push", listOf("bench_press"))
            container.repository.workout(id)!!.exercises.single().sets.forEach { s ->
                container.repository.updateSet(s.id) { it.copy(weightKg = 60.0, reps = 10, completed = true) }
            }
            assertTrue(container.repository.finishWorkout(id))
        }
    }

    @Test fun backgroundRunIssuesQuestAndPostsReminders() = runBlocking {
        seed()
        val zone = ZoneId.of("UTC")
        // Two days after the raids, in the evening.
        val day = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(zone).toLocalDate().plusDays(2)
        val now = day.atTime(19, 0).atZone(zone).toInstant().toEpochMilli()

        val posted = container.reminders.run(now, zone)
        assertNotNull("today's quest was issued", container.repository.quest(day))
        assertTrue(posted.map { it.kind }.toString(), posted.any { it.kind == NoteKind.QUEST })
        assertEquals(1, posted.count { it.kind == NoteKind.TRAINING })
        assertEquals(posted.size, nm.size())
        val ledger = container.notifyPrefs.ledger()
        assertTrue(ledger.keys.toString(), "quest:$day" in ledger && "train:$day" in ledger)

        // Half an hour later nothing repeats.
        assertTrue(container.reminders.run(now + 30 * 60_000, zone).isEmpty())
    }

    @Test fun remindersWaitWhileTheAppIsOpen() = runBlocking {
        seed()
        val zone = ZoneId.of("UTC")
        val day = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(zone).toLocalDate().plusDays(2)
        val now = day.atTime(19, 0).atZone(zone).toInstant().toEpochMilli()
        val activity = Robolectric.buildActivity(Activity::class.java).get()
        container.visibility.onActivityStarted(activity)
        assertTrue(container.reminders.run(now, zone).isEmpty())
        container.visibility.onActivityStopped(activity)
        assertTrue(container.reminders.run(now, zone).isNotEmpty())
    }

    @Test fun workerRunsCleanly() = runBlocking {
        val worker = TestListenableWorkerBuilder.from(app, ReminderWorker::class.java).build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
    }
}
