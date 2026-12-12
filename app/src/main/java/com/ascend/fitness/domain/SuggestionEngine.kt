package com.ascend.fitness.domain

import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

enum class Severity { CRITICAL, WARNING, INFO, POSITIVE }

data class Insight(
    val severity: Severity,
    val title: String,
    val body: String,
    val muscles: List<Muscle> = emptyList(),
    val exerciseIds: List<String> = emptyList(),
    val source: String? = null,
)

data class PlanItem(
    val muscle: Muscle,
    val exercise: Exercise,
    val sets: Int,
    val repRange: String,
    val reason: String,
)

data class OverloadTip(
    val exercise: Exercise,
    val lastWeightKg: Double,
    val lastReps: Int,
    val nextWeightKg: Double,
    val nextReps: Int,
    val daysAgo: Int,
)

data class Suggestions(
    val insights: List<Insight>,
    val plan: List<PlanItem>,
    val overload: List<OverloadTip>,
)

/**
 * Rule-based coach. Every rule maps to a finding in docs/RESEARCH.md:
 *  - ≥10 hard sets/muscle/week for hypertrophy (Schoenfeld et al. 2017)
 *  - train each muscle ≥2×/week (Schoenfeld et al. 2016)
 *  - diminishing returns at very high volume (Pelland et al. 2025)
 *  - squats don't grow hamstrings (Kubo et al. 2019) → hamstring check
 *  - progressive overload via Epley e1RM tracking
 */
object SuggestionEngine {
    private const val DAY_MS = 86_400_000L

    fun needScore(mp: MuscleProgress, weeklyTarget: Int): Double {
        if (mp.recovering) return -1.0
        val deficit = max(0.0, weeklyTarget - mp.weeklySets) / weeklyTarget
        val neglect = when (val d = mp.daysSinceTrained) {
            null -> 0.8
            else -> (d / 14.0).coerceAtMost(0.6)
        }
        return deficit + neglect
    }

    /** Best exercise for a muscle given available equipment, favouring ones the user already does. */
    fun pickExercise(
        muscle: Muscle,
        catalog: ExerciseCatalog,
        equipment: Set<Equipment>,
        familiar: Set<String>,
        exclude: Set<String> = emptySet(),
    ): Exercise? = catalog.bestFor(muscle)
        .filter { it.id !in exclude && (it.equipment in equipment || it.equipment == Equipment.BODYWEIGHT) }
        .maxByOrNull { it.rating * 10 + (if (it.id in familiar) 6 else 0) - it.primary.size }

    fun suggest(
        progress: HunterProgress,
        workouts: List<Workout>,
        catalog: ExerciseCatalog,
        equipment: Set<Equipment>,
        weeklyTarget: Int = 10,
        now: Long = System.currentTimeMillis(),
    ): Suggestions {
        val familiar = workouts.flatMap { w -> w.exercises.map { it.exerciseId } }.toSet()
        val mp = progress.muscles
        val insights = ArrayList<Insight>()

        if (progress.totalWorkouts == 0) {
            insights += Insight(
                Severity.INFO, "Awaiting your first raid",
                "Log a workout and the System will start tracking every muscle group. Aim for about $weeklyTarget hard sets per muscle per week, spread over at least two sessions.",
                source = "Schoenfeld et al. 2016, 2017",
            )
        }

        // Neglected muscles: no meaningful work in 10+ days (or ever).
        val neglected = mp.values.filter { it.status == TrainingStatus.NEGLECTED }
        if (neglected.isNotEmpty() && progress.totalWorkouts > 0) {
            val names = neglected.joinToString { m ->
                m.muscle.displayName + (m.daysSinceTrained?.let { " (${it}d)" } ?: " (never)")
            }
            insights += Insight(
                Severity.CRITICAL, "Untrained muscle groups detected",
                "$names have had no direct work in 10+ days. Training each muscle at least weekly keeps progress going; after several untrained weeks size and strength begin to slip. Bring them back into rotation.",
                muscles = neglected.map { it.muscle },
                exerciseIds = neglected.mapNotNull { pickExercise(it.muscle, catalog, equipment, familiar)?.id },
            )
        }

        val low = mp.values.filter { it.status == TrainingStatus.LOW }
        if (low.isNotEmpty()) {
            insights += Insight(
                Severity.WARNING, "Volume below the growth threshold",
                low.joinToString { "${it.muscle.displayName} ${fmt(it.weeklySets)}" } +
                    " sets this week. Studies find about $weeklyTarget+ hard sets per muscle per week give clearly more growth than under 5.",
                muscles = low.map { it.muscle },
                source = "Schoenfeld, Ogborn & Krieger 2017",
            )
        }

        // Balance checks over 28 days for stability.
        fun s28(vararg ms: Muscle) = ms.sumOf { mp.getValue(it).sets28 }
        val push = s28(Muscle.CHEST, Muscle.FRONT_DELTS, Muscle.TRICEPS)
        val pull = s28(Muscle.LATS, Muscle.UPPER_BACK, Muscle.REAR_DELTS, Muscle.BICEPS)
        if (push + pull >= 12) {
            if (push > pull * 1.5) insights += Insight(
                Severity.WARNING, "Push/pull imbalance",
                "Pushing volume (${fmt(push)} sets) is ${ratio(push, pull)}× your pulling volume (${fmt(pull)}) over 4 weeks. Add rows and pulldowns to balance the shoulder girdle.",
                muscles = listOf(Muscle.LATS, Muscle.UPPER_BACK, Muscle.REAR_DELTS),
            ) else if (pull > push * 1.5) insights += Insight(
                Severity.INFO, "Pull-dominant training",
                "Pulling volume (${fmt(pull)}) is ${ratio(pull, push)}× pushing (${fmt(push)}). Consider adding presses.",
                muscles = listOf(Muscle.CHEST, Muscle.FRONT_DELTS, Muscle.TRICEPS),
            )
        }
        val quads = s28(Muscle.QUADS)
        val hams = s28(Muscle.HAMSTRINGS)
        if (quads >= 8 && quads > hams * 2) insights += Insight(
            Severity.WARNING, "Hamstrings lag behind quads",
            "Squats and presses do not grow the hamstrings (Kubo et al. 2019). Add a knee-flexion movement such as seated leg curls (+14% hamstring growth vs +9% lying) and a hip hinge such as RDLs.",
            muscles = listOf(Muscle.HAMSTRINGS),
            exerciseIds = listOf("seated_leg_curl", "romanian_deadlift"),
            source = "Kubo et al. 2019; Maeo et al. 2021",
        )
        val front = s28(Muscle.FRONT_DELTS)
        val rear = s28(Muscle.REAR_DELTS)
        if (front >= 8 && front > rear * 3) insights += Insight(
            Severity.INFO, "Rear delts under-served",
            "Front delts get ${fmt(front)} sets (mostly indirect, from presses) vs ${fmt(rear)} for rear delts. Add face pulls or reverse flyes.",
            muscles = listOf(Muscle.REAR_DELTS),
            exerciseIds = listOf("face_pull", "reverse_pec_deck"),
        )
        val upper = s28(
            Muscle.CHEST, Muscle.FRONT_DELTS, Muscle.SIDE_DELTS, Muscle.REAR_DELTS, Muscle.LATS,
            Muscle.UPPER_BACK, Muscle.TRAPS, Muscle.BICEPS, Muscle.TRICEPS,
        )
        val lower = s28(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.ADDUCTORS, Muscle.CALVES)
        if (upper >= 20 && upper > lower * 2.5) insights += Insight(
            Severity.WARNING, "Lower body neglected",
            "Upper-body work outweighs lower-body work ${ratio(upper, lower)} to 1 over the last 4 weeks. Schedule a leg day.",
            muscles = listOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES),
        )

        // Frequency: lots of volume crammed into one session.
        val oncePerWeek = mp.values.filter { it.weeklySets >= 6 && it.sessionsThisWeek == 1 }
        if (oncePerWeek.isNotEmpty()) insights += Insight(
            Severity.INFO, "Split the volume across sessions",
            oncePerWeek.joinToString { it.muscle.displayName } +
                " got all of this week's work in one session. On a volume-equated basis, training a muscle twice a week grew more muscle than once a week.",
            muscles = oncePerWeek.map { it.muscle },
            source = "Schoenfeld, Ogborn & Krieger 2016",
        )

        val high = mp.values.filter { it.weeklySets > weeklyTarget * 2.5 }
        if (high.isNotEmpty()) insights += Insight(
            Severity.INFO, "Very high volume",
            high.joinToString { "${it.muscle.displayName} ${fmt(it.weeklySets)}" } +
                " sets this week. Gains keep rising with volume but with diminishing returns. Make sure recovery keeps up.",
            muscles = high.map { it.muscle },
            source = "Pelland et al. 2025",
        )

        val recovering = mp.values.filter { it.recovering }
        if (recovering.isNotEmpty()) insights += Insight(
            Severity.INFO, "Recovering",
            recovering.joinToString { it.muscle.displayName } +
                " took 3+ hard sets in the last 48h. Train other muscle groups today.",
            muscles = recovering.map { it.muscle },
        )

        if (progress.weekStreak >= 2) insights += Insight(
            Severity.POSITIVE, "Streak: ${progress.weekStreak} weeks",
            "You've trained at least twice a week for ${progress.weekStreak} consecutive weeks.",
        )
        val optimal = mp.values.count { it.status == TrainingStatus.OPTIMAL || it.status == TrainingStatus.HIGH }
        if (optimal >= 12) insights += Insight(
            Severity.POSITIVE, "$optimal/18 muscle groups in the optimal zone",
            "Most of your body is getting an evidence-based weekly dose.",
        )

        return Suggestions(
            insights = insights.sortedBy { it.severity.ordinal },
            plan = plan(progress, catalog, equipment, familiar, weeklyTarget),
            overload = overload(workouts, catalog, now),
        )
    }

    fun plan(
        progress: HunterProgress,
        catalog: ExerciseCatalog,
        equipment: Set<Equipment>,
        familiar: Set<String>,
        weeklyTarget: Int,
        size: Int = 4,
    ): List<PlanItem> {
        val ranked = progress.muscles.values
            .map { it to needScore(it, weeklyTarget) }
            .filter { it.second > 0.15 }
            .sortedByDescending { it.second }
        val used = HashSet<String>()
        val covered = HashSet<Muscle>()
        val items = ArrayList<PlanItem>()
        for ((m, score) in ranked) {
            if (items.size >= size) break
            if (m.muscle in covered) continue
            val ex = pickExercise(m.muscle, catalog, equipment, familiar, used) ?: continue
            used += ex.id
            covered += ex.primary
            val deficit = max(0.0, weeklyTarget - m.weeklySets)
            val sets = when {
                deficit >= 7 -> 4
                deficit >= 3 -> 3
                else -> 2
            }
            val reps = when {
                ex.tracking == Tracking.DURATION -> "20–45 s"
                ex.equipment == Equipment.BARBELL && ex.primary.size >= 2 -> "5–10"
                ex.primary.size >= 2 -> "6–12"
                else -> "8–15"
            }
            val reason = when {
                m.status == TrainingStatus.NEGLECTED -> m.daysSinceTrained?.let { "Untrained for $it days" } ?: "Never trained"
                else -> "${fmt(m.weeklySets)}/$weeklyTarget sets this week"
            }
            items += PlanItem(m.muscle, ex, sets, reps, reason)
            if (score < 0) break
        }
        return items
    }

    fun overload(workouts: List<Workout>, catalog: ExerciseCatalog, now: Long, limit: Int = 6): List<OverloadTip> {
        val seen = HashSet<String>()
        val tips = ArrayList<OverloadTip>()
        for (w in workouts.filter { it.endedAt != null }.sortedByDescending { it.startedAt }) {
            val daysAgo = ((now - w.startedAt) / DAY_MS).toInt()
            if (daysAgo > 21) break
            for (le in w.exercises) {
                if (le.exerciseId in seen) continue
                val ex = catalog[le.exerciseId] ?: continue
                if (ex.tracking != Tracking.WEIGHT_REPS) continue
                val top = le.sets
                    .filter { it.completed && !it.warmup && (it.weightKg ?: 0.0) > 0 && (it.reps ?: 0) > 0 }
                    .maxByOrNull { ProgressEngine.e1rm(it.weightKg!!, it.reps!!.coerceAtMost(12)) ?: 0.0 } ?: continue
                seen += le.exerciseId
                val wKg = top.weightKg!!
                val reps = top.reps!!
                val step = if (ex.equipment == Equipment.BARBELL || ex.equipment == Equipment.MACHINE) 2.5 else 1.0
                val (nw, nr) = when {
                    reps >= 12 -> roundTo(wKg * 1.05, step).coerceAtLeast(wKg + step) to 8
                    reps >= 8 -> roundTo(wKg + step, step) to reps - 1
                    else -> wKg to reps + 1
                }
                tips += OverloadTip(ex, wKg, reps, nw, nr, daysAgo)
                if (tips.size >= limit) return tips
            }
        }
        return tips
    }

    /** Deterministic daily quest: the most-needed muscle and its best exercise. */
    fun dailyQuest(
        date: LocalDate,
        progress: HunterProgress,
        catalog: ExerciseCatalog,
        equipment: Set<Equipment>,
        familiar: Set<String>,
        weeklyTarget: Int,
    ): QuestRecord {
        val candidates = progress.muscles.values.sortedWith(
            compareByDescending<MuscleProgress> { needScore(it, weeklyTarget) }
                .thenBy { (it.muscle.ordinal + date.dayOfYear) % Muscle.entries.size },
        )
        for (mp in candidates) {
            val ex = pickExercise(mp.muscle, catalog, equipment, familiar) ?: continue
            return QuestRecord(date, mp.muscle, ex.id, targetSets = 3, completed = false, xpReward = 60)
        }
        return QuestRecord(date, Muscle.CHEST, "push_up", 3, false, 60)
    }

    fun questProgress(quest: QuestRecord, workoutsOnDay: List<Workout>, catalog: ExerciseCatalog): Double =
        workoutsOnDay.sumOf { ProgressEngine.muscleStimulus(it, catalog)[quest.muscle] ?: 0.0 }

    private fun roundTo(v: Double, step: Double) = (v / step).roundToInt() * step
    private fun ratio(a: Double, b: Double) = if (b <= 0.0) "∞" else String.format("%.1f", a / b)
    fun fmt(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else String.format("%.1f", v)
}
