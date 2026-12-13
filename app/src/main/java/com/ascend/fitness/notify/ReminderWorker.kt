package com.ascend.fitness.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ascend.fitness.AppContainer
import com.ascend.fitness.AscendApp
import com.ascend.fitness.data.equipmentSet
import com.ascend.fitness.data.friends.HunterSnapshot
import com.ascend.fitness.data.toDomain
import com.ascend.fitness.data.toEntity
import com.ascend.fitness.domain.Equipment
import com.ascend.fitness.domain.ExerciseCatalog
import com.ascend.fitness.domain.HunterProgress
import com.ascend.fitness.domain.Note
import com.ascend.fitness.domain.ProgressEngine
import com.ascend.fitness.domain.QuestRecord
import com.ascend.fitness.domain.ReminderEngine
import com.ascend.fitness.domain.ReminderInput
import com.ascend.fitness.domain.SuggestionEngine
import com.ascend.fitness.domain.Workout
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** Issues today's quest if nobody has yet. Shared by the app and the background worker. */
object QuestKeeper {
    fun issue(
        today: LocalDate,
        progress: HunterProgress,
        catalog: ExerciseCatalog,
        equipment: Set<Equipment>,
        workouts: List<Workout>,
        weeklyTarget: Int,
    ): QuestRecord {
        val familiar = workouts.flatMapTo(HashSet()) { w -> w.exercises.map { it.exerciseId } }
        return SuggestionEngine.dailyQuest(today, progress, catalog, equipment, familiar, weeklyTarget)
    }
}

/** Gathers the user's data, asks [ReminderEngine] what is due and posts it. */
class ReminderRunner(private val c: AppContainer) {
    suspend fun run(now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): List<Note> {
        val repo = c.repository
        val profile = repo.getProfile() ?: return emptyList()
        val catalog = ExerciseCatalog(repo.customExercises.first().map { it.toDomain() })
        val workouts = repo.allFinished().map { it.toDomain() }
        val quests = repo.allQuests().mapNotNull { it.toDomain() }
        val target = profile.weeklyTarget
        val equipment = profile.equipmentSet()
        val progress = ProgressEngine.compute(workouts, catalog, quests, now, zone, target, profile.bodyweightKg)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()

        var quest = quests.firstOrNull { it.date == today }
        if (quest == null && repo.quest(today) == null) {
            quest = QuestKeeper.issue(today, progress, catalog, equipment, workouts, target)
            repo.saveQuest(quest.toEntity())
        }
        val todays = workouts.filter { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() == today }
        val qp = quest?.let { SuggestionEngine.questProgress(it, todays, catalog) } ?: 0.0

        val settings = c.notifyPrefs.settings.value
        val posted = ArrayList<Note>()
        // Reminders wait while the app is open; they go out on a later run if still relevant.
        if (!c.visibility.foreground) {
            val due = ReminderEngine.due(
                ReminderInput(
                    now = now, zone = zone, hunterName = profile.name, progress = progress, workouts = workouts,
                    quest = quest, questProgress = qp, catalog = catalog, equipment = equipment,
                    weeklyTarget = target, reminderHour = settings.reminderHour, toggles = settings.toggles,
                    ledger = c.notifyPrefs.ledger(),
                ),
            )
            for (n in due) {
                if (c.notifier.post(n)) {
                    c.notifyPrefs.record(n.record, now)
                    posted += n
                }
            }
        }

        if (c.guild.isConfigured && settings.guild) {
            runCatching {
                val me = HunterSnapshot.from(profile, progress, catalog, now)
                val out = c.guildSync.sync(me)
                for (n in out.notes) {
                    if (c.visibility.foreground) c.showInApp(n) else if (c.notifier.post(n)) posted += n
                }
            }
        }
        return posted
    }
}

/** Runs [ReminderRunner] about every 30 minutes, also while the app is closed. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? AscendApp ?: return Result.success()
        runCatching { app.container.reminders.run() }
        return Result.success()
    }

    companion object {
        private const val NAME = "ascend-reminders"

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<ReminderWorker>(30, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
