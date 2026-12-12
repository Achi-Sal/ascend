package com.ascend.fitness.ui

import com.ascend.fitness.data.db.ProfileEntity
import com.ascend.fitness.data.friends.HunterSnapshot
import com.ascend.fitness.data.friends.TopLift
import com.ascend.fitness.domain.Equipment
import com.ascend.fitness.domain.ExerciseCatalog
import com.ascend.fitness.domain.LoggedExercise
import com.ascend.fitness.domain.LoggedSet
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.ProgressEngine
import com.ascend.fitness.domain.SuggestionEngine
import com.ascend.fitness.domain.Workout
import java.time.LocalDate

/** Half a year of push/pull/legs with hamstrings dropped recently and calves never trained. */
object DemoData {
    private const val DAY = 86_400_000L
    val now: Long = System.currentTimeMillis()
    val catalog = ExerciseCatalog.Default

    val profile = ProfileEntity(
        name = "Ash", hunterId = "7KQ2-M9TX", bodyweightKg = 78.0, useLbs = false,
        weeklyTarget = 10, equipment = Equipment.entries.joinToString(",") { it.name }, createdAt = now - 200 * DAY,
    )

    private fun s(n: Int, kg: Double?, reps: Int, rpe: Double? = null) = List(n) { LoggedSet(weightKg = kg, reps = reps, rpe = rpe) }
    private fun e(id: String, sets: List<LoggedSet>) = LoggedExercise(id, sets)

    val workouts: List<Workout> by lazy {
        val out = ArrayList<Workout>()
        var id = 1L
        fun add(daysAgo: Double, name: String, vararg ex: LoggedExercise) {
            val start = now - (daysAgo * DAY).toLong()
            out += Workout(id++, name, start, start + 70 * 60_000L, ex.toList())
        }
        for (w in 26 downTo 0) {
            val g = (26 - w).toDouble()
            val base = w * 7.0
            add(base + 4.2, "Push",
                e("bench_press", s(4, 60.0 + g * 1.25, 8, 8.0)),
                e("incline_db_press", s(3, 20.0 + g * 0.5, 10)),
                e("overhead_press", s(3, 35.0 + g * 0.6, 8)),
                e("lateral_raise", s(4, 8.0 + (g / 6).toInt() * 2, 15)),
                e("triceps_pushdown", s(3, 20.0 + g * 0.5, 12)),
            )
            add(base + 2.2, "Pull",
                e("pull_up", s(4, null, 6 + (g / 5).toInt())),
                e("barbell_row", s(4, 50.0 + g * 1.25, 8)),
                e("lat_pulldown", s(3, 45.0 + g, 10)),
                e("barbell_curl", s(3, 25.0 + g * 0.4, 10)),
                e("hammer_curl", s(2, 12.0 + g * 0.2, 12)),
            )
            if (w == 0) continue
            val legs = mutableListOf(
                e("back_squat", s(4, 70.0 + g * 2.5, 6, 8.5)),
                e("leg_press", s(3, 140.0 + g * 4, 10)),
                e("leg_extension", s(2, 40.0 + g, 12)),
                e("hanging_leg_raise", s(3, null, 12)),
            )
            if (w > 12) legs += e("romanian_deadlift", s(3, 60.0 + g * 2, 8))
            add(base + 0.3, "Legs", *legs.toTypedArray())
        }
        out.sortedBy { it.startedAt }
    }

    val progress by lazy { ProgressEngine.compute(workouts, catalog, now = now, bodyweightKg = profile.bodyweightKg) }
    val suggestions by lazy { SuggestionEngine.suggest(progress, workouts, catalog, profile.equipmentSetAll(), 10, now) }
    val quest by lazy {
        SuggestionEngine.dailyQuest(LocalDate.now(), progress, catalog, profile.equipmentSetAll(), workouts.flatMap { w -> w.exercises.map { it.exerciseId } }.toSet(), 10)
    }

    private fun ProfileEntity.equipmentSetAll() = Equipment.entries.toSet()

    private fun xpMap(vararg pairs: Pair<Muscle, Int>) = pairs.associate { it.first.name to it.second }

    val friends: List<FriendUi> by lazy {
        val mira = HunterSnapshot(
            hunterId = "R4ND-0M1A", name = "Mira", title = "Balanced Hunter", level = 63, totalXp = 165_000,
            str = 52, agi = 61, vit = 33, end = 40, wil = 74,
            muscleXp = xpMap(
                Muscle.CHEST to 6100, Muscle.FRONT_DELTS to 4200, Muscle.SIDE_DELTS to 3900, Muscle.REAR_DELTS to 2500,
                Muscle.TRAPS to 2100, Muscle.UPPER_BACK to 5200, Muscle.LATS to 6600, Muscle.LOWER_BACK to 1800,
                Muscle.BICEPS to 3300, Muscle.TRICEPS to 3600, Muscle.FOREARMS to 1700, Muscle.ABS to 2400,
                Muscle.OBLIQUES to 900, Muscle.GLUTES to 9400, Muscle.QUADS to 7200, Muscle.HAMSTRINGS to 5900,
                Muscle.ADDUCTORS to 2600, Muscle.CALVES to 1650,
            ),
            weeklySets = mapOf("GLUTES" to 14.0, "QUADS" to 11.5, "LATS" to 10.0, "CHEST" to 8.0),
            totalWorkouts = 241, weekStreak = 19, lastWorkoutAt = now - DAY, updatedAt = now - 3 * 3_600_000L,
            topLifts = listOf(TopLift("Hip Thrust (Barbell)", 182.0), TopLift("Back Squat", 121.5), TopLift("Deadlift", 143.0)),
        )
        val dax = HunterSnapshot(
            hunterId = "D4X0-2B7C", name = "Dax", title = "Iron Initiate", level = 14, totalXp = 9_800,
            str = 24, agi = 13, vit = 15, end = 22, wil = 18,
            muscleXp = xpMap(
                Muscle.CHEST to 1100, Muscle.FRONT_DELTS to 800, Muscle.TRICEPS to 760, Muscle.BICEPS to 900,
                Muscle.LATS to 420, Muscle.UPPER_BACK to 300, Muscle.ABS to 260, Muscle.QUADS to 120, Muscle.SIDE_DELTS to 250,
            ),
            totalWorkouts = 31, weekStreak = 2, lastWorkoutAt = now - 4 * DAY, updatedAt = now - 2 * DAY,
            topLifts = listOf(TopLift("Bench Press (Barbell)", 92.0)),
        )
        listOf(
            FriendUi("cloud:mira", "cloud", "mira", mira, mira.updatedAt),
            FriendUi("card:D4X0-2B7C", "card", null, dax, dax.updatedAt),
        )
    }

    fun state(friends: Boolean = true) = AppState(
        loading = false,
        profile = profile,
        catalog = catalog,
        workouts = workouts,
        progress = progress,
        suggestions = suggestions,
        quest = quest,
        questProgress = 1.0,
        quests = listOf(quest),
        activeWorkoutId = null,
        friends = if (friends) this.friends else emptyList(),
        now = now,
    )
}
