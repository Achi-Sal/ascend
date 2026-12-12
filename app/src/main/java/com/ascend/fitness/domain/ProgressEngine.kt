package com.ascend.fitness.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.max
import kotlin.math.roundToInt

/** Level curve: total XP needed to reach a level. */
object Leveling {
    fun xpToReach(level: Int): Long {
        val n = (level - 1).toLong()
        return 40 * n * n + 60 * n
    }

    fun levelFor(xp: Long): Int {
        var level = 1
        while (xpToReach(level + 1) <= xp) level++
        return level
    }
}

/**
 * Turns the workout log into ranks and stats. Pure and deterministic so it
 * can be unit tested and re-run after every change.
 *
 * Core rule (docs/RESEARCH.md): a completed working set of 1–30 reps counts
 * as one "hard set" for each primary muscle and half a set for each
 * secondary muscle (fractional counting, Pelland et al. 2025). Hypertrophy
 * is similar across loads when sets are taken close to failure
 * (Schoenfeld et al. 2017), so load does not change the count; RPE, when
 * logged, discounts easy sets.
 */
object ProgressEngine {
    const val XP_PER_SET = 10.0
    const val PR_BONUS_XP = 20.0
    const val WORKOUT_BONUS_XP = 25.0
    const val CARDIO_XP_PER_MIN = 2.0
    private const val DAY_MS = 86_400_000L

    /** Hard-set equivalents a single logged set contributes (before muscle role weighting). */
    fun setStimulus(exercise: Exercise, set: LoggedSet): Double {
        if (!set.completed || set.warmup) return 0.0
        val base = when (exercise.tracking) {
            Tracking.WEIGHT_REPS, Tracking.BODYWEIGHT_REPS -> {
                val reps = set.reps ?: 0
                when {
                    reps <= 0 -> 0.0
                    reps > 30 -> 0.5
                    else -> 1.0
                }
            }
            Tracking.DURATION -> {
                val d = set.durationSec ?: 0
                when {
                    d <= 0 -> 0.0
                    d < 15 -> 0.5
                    else -> 1.0
                }
            }
            Tracking.DISTANCE_TIME -> 0.0
        }
        val effort = set.rpe?.let {
            when {
                it >= 7.0 -> 1.0
                it >= 5.0 -> 0.5
                else -> 0.25
            }
        } ?: 1.0
        return base * effort
    }

    /** Fractional sets each muscle received in one workout. */
    fun muscleStimulus(workout: Workout, catalog: ExerciseCatalog): Map<Muscle, Double> {
        val out = HashMap<Muscle, Double>()
        for (le in workout.exercises) {
            val ex = catalog[le.exerciseId] ?: continue
            val sets = le.sets.sumOf { setStimulus(ex, it) }
            if (sets <= 0.0) continue
            for (m in ex.primary) out[m] = (out[m] ?: 0.0) + sets
            for (m in ex.secondary) out[m] = (out[m] ?: 0.0) + sets * 0.5
        }
        return out
    }

    /** Epley estimated 1RM; only trusted for 1–12 reps. */
    fun e1rm(weightKg: Double, reps: Int): Double? {
        if (weightKg <= 0.0 || reps !in 1..12) return null
        return if (reps == 1) weightKg else weightKg * (1.0 + reps / 30.0)
    }

    /** Comparable performance score per set used to detect PRs. */
    private fun performance(exercise: Exercise, set: LoggedSet, bodyweightKg: Double): Pair<PrKind, Double>? {
        if (!set.completed || set.warmup) return null
        return when (exercise.tracking) {
            Tracking.WEIGHT_REPS -> e1rm(set.weightKg ?: 0.0, set.reps ?: 0)?.let { PrKind.E1RM to it }
            Tracking.BODYWEIGHT_REPS -> {
                val reps = set.reps ?: return null
                if (reps <= 0) return null
                val added = set.weightKg ?: 0.0
                if (added > 0.0) {
                    e1rm(bodyweightKg + added, reps)?.let { PrKind.E1RM to it }
                } else PrKind.REPS to reps.toDouble()
            }
            Tracking.DURATION -> {
                val d = set.durationSec ?: return null
                if (d <= 0) return null
                val load = 1.0 + (set.weightKg ?: 0.0) / max(bodyweightKg, 1.0)
                PrKind.DURATION to d * load
            }
            Tracking.DISTANCE_TIME -> null
        }
    }

    fun compute(
        workouts: List<Workout>,
        catalog: ExerciseCatalog,
        quests: List<QuestRecord> = emptyList(),
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
        weeklyTarget: Int = 10,
        bodyweightKg: Double = 75.0,
    ): HunterProgress {
        val finished = workouts.filter { it.endedAt != null }.sortedBy { it.startedAt }

        val xp = HashMap<Muscle, Double>()
        val total = HashMap<Muscle, Double>()
        val weekly = HashMap<Muscle, Double>()
        val month = HashMap<Muscle, Double>()
        val sessions = HashMap<Muscle, Int>()
        val last = HashMap<Muscle, Long>()
        val lastHeavy = HashMap<Muscle, Long>() // last session with >= 3 sets
        val best = HashMap<String, Pair<PrKind, Double>>()
        val bestE1rm = HashMap<String, Double>()
        val prs = ArrayList<PrEvent>()
        val workoutXp = HashMap<Long, Double>()
        var cardioMinutes = 0.0
        var highRepSets = 0
        var totalSets = 0
        val weekStart = now - 7 * DAY_MS
        val monthStart = now - 28 * DAY_MS

        for (w in finished) {
            var wXp = WORKOUT_BONUS_XP
            val stim = muscleStimulus(w, catalog)
            for ((m, s) in stim) {
                xp[m] = (xp[m] ?: 0.0) + s * XP_PER_SET
                total[m] = (total[m] ?: 0.0) + s
                wXp += s * XP_PER_SET
                if (w.startedAt >= weekStart) {
                    weekly[m] = (weekly[m] ?: 0.0) + s
                    if (s >= 1.0) sessions[m] = (sessions[m] ?: 0) + 1
                }
                if (w.startedAt >= monthStart) month[m] = (month[m] ?: 0.0) + s
                if (s >= 1.0) last[m] = max(last[m] ?: 0L, w.startedAt)
                if (s >= 3.0) lastHeavy[m] = max(lastHeavy[m] ?: 0L, w.startedAt)
            }

            for (le in w.exercises) {
                val ex = catalog[le.exerciseId] ?: continue
                for (s in le.sets) {
                    if (!s.completed || s.warmup) continue
                    if (ex.tracking != Tracking.DISTANCE_TIME) totalSets++
                    if ((s.reps ?: 0) >= 15) highRepSets++
                    if (ex.equipment == Equipment.CARDIO) {
                        val minutes = (s.durationSec ?: 0) / 60.0
                        cardioMinutes += minutes
                        wXp += minutes * CARDIO_XP_PER_MIN
                    }
                    if (ex.tracking == Tracking.WEIGHT_REPS) {
                        e1rm(s.weightKg ?: 0.0, s.reps ?: 0)?.let { v ->
                            if (v > (bestE1rm[ex.id] ?: 0.0)) bestE1rm[ex.id] = v
                        }
                    }
                }
                // PR detection: best set of this workout vs all previous workouts.
                val top = le.sets.mapNotNull { performance(ex, it, bodyweightKg) }.maxByOrNull { it.second } ?: continue
                val prev = best[ex.id]
                if (prev == null || prev.first != top.first) {
                    best[ex.id] = top
                } else if (top.second > prev.second + 1e-6) {
                    prs += PrEvent(w.id, ex.id, top.first, top.second, prev.second, w.startedAt)
                    best[ex.id] = top
                    for (m in ex.primary) {
                        xp[m] = (xp[m] ?: 0.0) + PR_BONUS_XP
                        wXp += PR_BONUS_XP
                    }
                }
            }
            workoutXp[w.id] = wXp
        }

        val muscles = Muscle.entries.associateWith { m ->
            val mXp = xp[m] ?: 0.0
            val lastAt = last[m]
            val days = lastAt?.let { ((now - it) / DAY_MS).toInt() }
            val wk = weekly[m] ?: 0.0
            val status = when {
                lastAt == null || (days ?: 0) >= 10 -> TrainingStatus.NEGLECTED
                wk < weeklyTarget * 0.4 -> TrainingStatus.LOW
                wk < weeklyTarget -> TrainingStatus.BUILDING
                wk <= weeklyTarget * 2.0 -> TrainingStatus.OPTIMAL
                else -> TrainingStatus.HIGH
            }
            MuscleProgress(
                muscle = m,
                xp = mXp,
                tier = Tier.forXp(mXp),
                progressToNext = Tier.progressToNext(mXp),
                totalSets = total[m] ?: 0.0,
                weeklySets = wk,
                sets28 = month[m] ?: 0.0,
                sessionsThisWeek = sessions[m] ?: 0,
                lastTrainedAt = lastAt,
                daysSinceTrained = days,
                recovering = lastHeavy[m]?.let { now - it < 48 * 3_600_000L } ?: false,
                status = status,
            )
        }

        val questXp = quests.filter { it.completed }.sumOf { it.xpReward }
        val totalXp = (workoutXp.values.sum() + questXp).roundToInt().toLong()
        val level = Leveling.levelFor(totalXp)
        val floor = Leveling.xpToReach(level)
        val span = Leveling.xpToReach(level + 1) - floor

        // Weekly streak: consecutive Monday-based weeks with >= 2 workouts.
        val perWeek = finished.groupingBy { weekOf(it.startedAt, zone) }.eachCount()
        val thisWeek = weekOf(now, zone)
        var cursor = if ((perWeek[thisWeek] ?: 0) >= 2) thisWeek else thisWeek.minusWeeks(1)
        var streak = 0
        while ((perWeek[cursor] ?: 0) >= 2) {
            streak++
            cursor = cursor.minusWeeks(1)
        }
        val activeWeeks = perWeek.count { it.value >= 2 }
        val questsDone = quests.count { it.completed }

        fun sumXp(vararg ms: Muscle) = ms.sumOf { xp[it] ?: 0.0 }
        val upper = sumXp(
            Muscle.CHEST, Muscle.FRONT_DELTS, Muscle.SIDE_DELTS, Muscle.REAR_DELTS, Muscle.TRAPS,
            Muscle.UPPER_BACK, Muscle.LATS, Muscle.BICEPS, Muscle.TRICEPS, Muscle.FOREARMS,
        )
        val lower = sumXp(Muscle.GLUTES, Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.ADDUCTORS, Muscle.CALVES)
        val core = sumXp(Muscle.ABS, Muscle.OBLIQUES, Muscle.LOWER_BACK)
        val stats = HunterStats(
            str = 10 + (upper / 300).toInt(),
            agi = 10 + (lower / 200).toInt(),
            vit = 10 + (core / 120).toInt() + finished.size / 4,
            end = 10 + (cardioMinutes / 20).toInt() + highRepSets / 8,
            wil = 10 + activeWeeks * 2 + questsDone,
        )

        val titles = titlesFor(muscles, finished.size, streak)
        return HunterProgress(
            muscles = muscles,
            totalXp = totalXp,
            level = level,
            xpIntoLevel = totalXp - floor,
            xpLevelSpan = span,
            rank = HunterRank.forLevel(level),
            stats = stats,
            totalWorkouts = finished.size,
            workoutsThisWeek = finished.count { it.startedAt >= weekStart },
            weekStreak = streak,
            activeWeeks = activeWeeks,
            cardioMinutes = cardioMinutes,
            totalSets = totalSets,
            prs = prs,
            bestE1rm = bestE1rm,
            workoutXp = workoutXp,
            lastWorkoutAt = finished.lastOrNull()?.startedAt,
            title = titles.first(),
            earnedTitles = titles,
            questsCompleted = questsDone,
        )
    }

    private fun weekOf(epochMs: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Titles earned, most prestigious first. Always contains at least the default. */
    fun titlesFor(muscles: Map<Muscle, MuscleProgress>, workouts: Int, streak: Int): List<String> {
        val tiers = muscles.values.map { it.tier }
        fun all(min: Tier) = tiers.all { it >= min }
        fun legs(min: Tier) = listOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES).all { muscles.getValue(it).tier >= min }
        return buildList {
            if (all(Tier.A)) add("Sovereign of Iron")
            if (streak >= 12) add("Unbreakable")
            if (all(Tier.C)) add("Balanced Hunter")
            if (workouts >= 100) add("Raid Veteran")
            if (legs(Tier.B)) add("Leg Day Survivor")
            if (streak >= 4) add("Relentless")
            if (workouts >= 25) add("Dungeon Regular")
            if (workouts >= 5) add("Iron Initiate")
            add("The Awakened")
        }
    }

    /** What a single workout earned, by diffing progress with and without it. */
    data class Reward(
        val xp: Long,
        val muscleSets: Map<Muscle, Double>,
        val tierUps: List<Triple<Muscle, Tier, Tier>>,
        val prs: List<PrEvent>,
        val levelBefore: Int,
        val levelAfter: Int,
        val rankBefore: HunterRank,
        val rankAfter: HunterRank,
    )

    fun reward(
        workout: Workout,
        before: HunterProgress,
        after: HunterProgress,
        catalog: ExerciseCatalog,
    ): Reward = Reward(
        xp = after.totalXp - before.totalXp,
        muscleSets = muscleStimulus(workout, catalog),
        tierUps = Muscle.entries.mapNotNull { m ->
            val a = before.muscle(m).tier
            val b = after.muscle(m).tier
            if (b > a) Triple(m, a, b) else null
        },
        prs = after.prs.filter { it.workoutId == workout.id },
        levelBefore = before.level,
        levelAfter = after.level,
        rankBefore = before.rank,
        rankAfter = after.rank,
    )
}
