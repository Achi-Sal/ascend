package com.ascend.fitness.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.ceil

/** Which switch in Settings controls a notification, and which Android channel it uses. */
enum class NoteKind { REST, QUEST, TRAINING, WEEKLY, SYSTEM, GUILD_REQUEST, GUILD_ACTIVITY }

/** Where tapping the notification takes you. */
enum class NoteTarget { STATUS, RANKS, TRAIN, INSIGHT, GUILD, WORKOUT }

data class Note(
    val kind: NoteKind,
    /** Stable identity: used as the notification id and for de-duplication. */
    val key: String,
    val title: String,
    val body: String,
    val lines: List<String> = emptyList(),
    val target: NoteTarget = NoteTarget.STATUS,
    /** Ledger keys stamped with the send time once this note is posted. */
    val record: List<String> = listOf(key),
)

data class ReminderToggles(val quest: Boolean = true, val training: Boolean = true, val weekly: Boolean = true)

data class ReminderInput(
    val now: Long,
    val zone: ZoneId,
    val hunterName: String,
    val progress: HunterProgress,
    val workouts: List<Workout>,
    val quest: QuestRecord?,
    val questProgress: Double,
    val catalog: ExerciseCatalog,
    val equipment: Set<Equipment>,
    val weeklyTarget: Int,
    /** Local hour (8–21) after which the day's reminders may go out. */
    val reminderHour: Int,
    val toggles: ReminderToggles,
    /** Key → epoch ms when that reminder was last sent. */
    val ledger: Map<String, Long>,
)

/**
 * Decides which motivational reminders are due. Pure, so it is unit-tested directly.
 *
 * Rules that keep it from nagging:
 *  - nothing during quiet hours (22:00–08:00) or before the chosen reminder hour;
 *  - at most one daily-quest reminder and one training reminder per day;
 *  - no training reminder on a day you already trained;
 *  - the weekly report goes out once, on Monday from 09:00.
 */
object ReminderEngine {
    const val QUIET_FROM = 22
    const val QUIET_UNTIL = 8
    const val WEEKLY_HOUR = 9
    private const val DAY_MS = 86_400_000L
    private val INACTIVITY_STAGES = listOf(3, 5, 7, 14)

    fun due(i: ReminderInput): List<Note> {
        val t = Instant.ofEpochMilli(i.now).atZone(i.zone)
        val hour = t.hour
        if (hour >= QUIET_FROM || hour < QUIET_UNTIL) return emptyList()
        val today = t.toLocalDate()
        val out = ArrayList<Note>()

        if (i.toggles.weekly && t.dayOfWeek == DayOfWeek.MONDAY && hour >= WEEKLY_HOUR) {
            weeklyReport(i, today)?.let { out += it }
        }
        if (hour < i.reminderHour.coerceIn(QUIET_UNTIL, QUIET_FROM - 1)) return out

        if (i.toggles.quest) questReminder(i, today)?.let { out += it }
        if (i.toggles.training) trainingReminder(i, today)?.let { out += it }
        return out
    }

    // ── Daily quest ──────────────────────────────────────────────────────────

    private fun questReminder(i: ReminderInput, today: LocalDate): Note? {
        val q = i.quest ?: return null
        if (q.completed || q.date != today) return null
        val key = "quest:$today"
        if (key in i.ledger) return null
        val ex = i.catalog[q.exerciseId]?.name
        val done = i.questProgress.coerceAtMost(q.targetSets.toDouble())
        val toLevel = i.progress.xpLevelSpan - i.progress.xpIntoLevel
        val body = buildString {
            append("${q.targetSets} hard sets for ${q.muscle.displayName} · reward +${q.xpReward} XP.")
            if (done > 0) append(" ${fmt(done)}/${q.targetSets} done.")
            if (ex != null) append(" Suggested: $ex.")
            if (toLevel in 1..q.xpReward.toLong()) append(" Completing it takes you to Lv. ${i.progress.level + 1}!")
        }
        return Note(NoteKind.QUEST, key, "[DAILY QUEST] Strengthen your ${q.muscle.displayName}", body, target = NoteTarget.STATUS)
    }

    // ── Training (one per day: streak > comeback > neglect > near rank-up) ──

    private fun trainingReminder(i: ReminderInput, today: LocalDate): Note? {
        val dayKey = "train:$today"
        if (dayKey in i.ledger) return null
        if (i.progress.totalWorkouts == 0) return null
        val trainedToday = i.workouts.any { it.endedAt != null && dateOf(it.startedAt, i.zone) == today }
        if (trainedToday) return null
        val note = streakAtRisk(i, today) ?: comeback(i, today) ?: neglect(i) ?: nearRankUp(i) ?: return null
        return note.copy(record = note.record + dayKey)
    }

    private fun streakAtRisk(i: ReminderInput, today: LocalDate): Note? {
        val dow = today.dayOfWeek
        if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) return null
        val streak = i.progress.weekStreak
        if (streak < 1) return null
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val thisWeek = i.workouts.count { it.endedAt != null && !dateOf(it.startedAt, i.zone).isBefore(monday) }
        val needed = 2 - thisWeek
        if (needed <= 0 || (dow == DayOfWeek.SUNDAY && needed > 1)) return null
        val raids = if (needed == 1) "1 more raid" else "2 raids"
        return Note(
            NoteKind.TRAINING, "streak:$today", "[WARNING] Streak in danger",
            "$raids by Sunday keeps your ${streak}-week streak alive.", target = NoteTarget.TRAIN,
        )
    }

    private fun comeback(i: ReminderInput, today: LocalDate): Note? {
        val last = i.progress.lastWorkoutAt ?: return null
        val days = ChronoUnit.DAYS.between(dateOf(last, i.zone), today).toInt()
        if (days < INACTIVITY_STAGES.first()) return null
        val stage = if (days < 14) INACTIVITY_STAGES.last { it <= days } else 14 + 7 * ((days - 14) / 7)
        val key = "inactive:$last:$stage"
        if (key in i.ledger) return null
        val plan = SuggestionEngine.plan(i.progress, i.catalog, i.equipment, familiar(i), i.weeklyTarget, size = 3)
        val focus = plan.joinToString(", ") { it.muscle.displayName }
        val (title, body) = when {
            days < 5 -> "[SYSTEM] Your gate is open" to
                "$days days since your last raid." + (if (focus.isNotEmpty()) " Ready for training: $focus." else "")
            days < 7 -> "[WARNING] Inactivity detected" to
                "$days days without training. One 30-minute raid keeps your progress climbing."
            days < 14 -> "[WARNING] A week without a raid" to
                "Your ranks never drop, but strength fades without training. Start with three exercises today."
            else -> "[SYSTEM] The System is waiting, ${i.hunterName}" to
                "$days days since your last raid. Short sessions count. One raid restarts your climb."
        }
        return Note(NoteKind.TRAINING, key, title, body, target = NoteTarget.TRAIN)
    }

    private fun neglect(i: ReminderInput): Note? {
        val established = i.progress.totalWorkouts >= 6
        val list = i.progress.muscles.values
            .filter { it.status == TrainingStatus.NEGLECTED && (it.lastTrainedAt != null || established) }
            .filter { mp -> i.ledger["neglect:${mp.muscle}"]?.let { i.now - it >= 4 * DAY_MS } ?: true }
            .sortedWith(compareBy<MuscleProgress> { it.lastTrainedAt != null }.thenByDescending { it.daysSinceTrained ?: 0 })
            .take(3)
        if (list.isEmpty()) return null
        val first = list.first()
        val ex = SuggestionEngine.pickExercise(first.muscle, i.catalog, i.equipment, familiar(i))
        val names = list.joinToString(", ") { it.muscle.displayName }
        val since = first.daysSinceTrained?.let { "untrained for $it days" } ?: "never trained"
        val title = if (list.size == 1) "[WARNING] ${first.muscle.displayName} neglected" else "[WARNING] Neglected: $names"
        val body = "${first.muscle.displayName} $since." + (ex?.let { " Suggested: ${it.name}." } ?: "") +
            (if (list.size > 1) " Tap for a raid that covers all ${list.size}." else "")
        return Note(
            NoteKind.TRAINING, "neglect:${first.muscle}", title, body, target = NoteTarget.INSIGHT,
            record = list.map { "neglect:${it.muscle}" },
        )
    }

    private fun nearRankUp(i: ReminderInput): Note? {
        val best = i.progress.muscles.values.mapNotNull { mp ->
            if (mp.tier == Tier.UNRANKED) return@mapNotNull null // one set reaches E: not news
            val next = mp.tier.next ?: return@mapNotNull null
            val sets = ceil((next.minXp - mp.xp) / ProgressEngine.XP_PER_SET).toInt()
            if (sets !in 1..3 || "tier:${mp.muscle}:${next.name}" in i.ledger) null else Triple(mp, next, sets)
        }.minByOrNull { it.third } ?: return null
        val (mp, next, sets) = best
        val ex = SuggestionEngine.pickExercise(mp.muscle, i.catalog, i.equipment, familiar(i))
        val s = if (sets == 1) "1 hard set" else "$sets hard sets"
        return Note(
            NoteKind.TRAINING, "tier:${mp.muscle}:${next.name}",
            "[SYSTEM] ${mp.muscle.displayName} is $s from ${next.label}-Tier",
            "$s for ${mp.muscle.displayName} promotes it to ${next.label}-Tier (${next.title})." + (ex?.let { " Suggested: ${it.name}." } ?: ""),
            target = NoteTarget.RANKS,
        )
    }

    // ── Weekly report ────────────────────────────────────────────────────────

    private fun weeklyReport(i: ReminderInput, today: LocalDate): Note? {
        if (i.progress.totalWorkouts == 0) return null
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val key = "weekly:$monday"
        if (key in i.ledger) return null
        val from = monday.minusWeeks(1)
        val week = i.workouts.filter { w -> w.endedAt != null && dateOf(w.startedAt, i.zone).let { !it.isBefore(from) && it.isBefore(monday) } }
        if (week.isEmpty()) {
            return Note(
                NoteKind.WEEKLY, key, "[SYSTEM] Weekly report",
                "No raids last week. A new week starts now: two raids begin a fresh streak.", target = NoteTarget.TRAIN,
            )
        }
        val sets = week.sumOf { w ->
            w.exercises.sumOf { e ->
                val ex = i.catalog[e.exerciseId]
                if (ex?.tracking == Tracking.DISTANCE_TIME) 0 else e.sets.count { it.completed && !it.warmup }
            }
        }
        val xp = week.sumOf { i.progress.workoutXp[it.id] ?: 0.0 }.toLong()
        val stim = HashMap<Muscle, Double>()
        week.forEach { w -> ProgressEngine.muscleStimulus(w, i.catalog).forEach { (m, s) -> stim[m] = (stim[m] ?: 0.0) + s } }
        val onTarget = Muscle.entries.filter { (stim[it] ?: 0.0) >= i.weeklyTarget }
        // Like the neglect reminder: never-trained muscles count once the user is established.
        val established = i.progress.totalWorkouts >= 6
        val missed = Muscle.entries.filter { (stim[it] ?: 0.0) == 0.0 && (i.progress.muscle(it).lastTrainedAt != null || established) }
            .sortedBy { i.progress.muscle(it).lastTrainedAt ?: 0L } // longest-untrained first
        val summary = "${week.size} raid${if (week.size == 1) "" else "s"} · $sets hard sets · +${String.format(Locale.US, "%,d", xp)} XP"
        val lines = buildList {
            add(summary)
            if (onTarget.isNotEmpty()) add("On target: " + names(onTarget))
            if (missed.isNotEmpty()) add("Missed: " + names(missed))
            if (i.progress.weekStreak > 0) add("Week streak: ${i.progress.weekStreak}")
        }
        return Note(NoteKind.WEEKLY, key, "[SYSTEM] Weekly report", "Last week: $summary", lines, NoteTarget.INSIGHT)
    }

    private fun familiar(i: ReminderInput): Set<String> =
        i.workouts.flatMapTo(HashSet()) { w -> w.exercises.map { it.exerciseId } }

    private fun names(ms: List<Muscle>) =
        ms.take(5).joinToString(", ") { it.displayName } + if (ms.size > 5) " +${ms.size - 5}" else ""

    private fun dateOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    private fun fmt(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)

    /** Drop ledger entries older than [days] so the store stays small. */
    fun prune(ledger: Map<String, Long>, now: Long, days: Int = 60): Map<String, Long> =
        ledger.filterValues { now - it < days * DAY_MS }
}
