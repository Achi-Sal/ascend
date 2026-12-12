package com.ascend.fitness.domain

import java.time.LocalDate
import java.time.ZoneId

/** Helpers for building workouts in tests (and the screenshot previews). */
object TestData {
    const val DAY = 86_400_000L
    val zone: ZoneId = ZoneId.of("UTC")

    /** A fixed "now": Friday 2026-12-11 18:00 UTC. */
    val now: Long = LocalDate.of(2026, 12, 11).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()

    fun sets(n: Int, kg: Double, reps: Int, rpe: Double? = null) = List(n) { LoggedSet(weightKg = kg, reps = reps, rpe = rpe) }

    fun ex(id: String, vararg sets: LoggedSet) = LoggedExercise(id, sets.toList())
    fun ex(id: String, sets: List<LoggedSet>) = LoggedExercise(id, sets)

    private var nextId = 1L
    fun workout(daysAgo: Double, name: String = "Raid", vararg exercises: LoggedExercise): Workout {
        val start = now - (daysAgo * DAY).toLong()
        return Workout(nextId++, name, start, start + 3_600_000L, exercises.toList())
    }

    /**
     * ~6 weeks of an upper/lower split with deliberately no direct hamstring, calf or rear-delt work,
     * so the neglect and imbalance rules have something to find.
     */
    fun history(): List<Workout> {
        nextId = 1
        val out = ArrayList<Workout>()
        for (week in 6 downTo 0) {
            val base = week * 7.0
            val bump = (6 - week) * 2.5
            out += workout(base + 4, "Upper A",
                ex("bench_press", sets(3, 70.0 + bump, 8)),
                ex("barbell_row", sets(3, 60.0 + bump, 8)),
                ex("overhead_press", sets(3, 40.0 + bump / 2, 8)),
                ex("barbell_curl", sets(2, 30.0, 10)),
                ex("triceps_pushdown", sets(2, 25.0, 12)),
            )
            out += workout(base + 2, "Lower A",
                ex("back_squat", sets(4, 90.0 + bump, 6)),
                ex("leg_press", sets(3, 160.0 + bump * 2, 10)),
                ex("hanging_leg_raise", List(3) { LoggedSet(reps = 12) }),
            )
            if (week != 0) out += workout(base + 0.5, "Upper B",
                ex("incline_db_press", sets(3, 26.0, 10)),
                ex("lat_pulldown", sets(3, 55.0 + bump, 10)),
                ex("lateral_raise", sets(3, 10.0, 15)),
                ex("pull_up", List(3) { LoggedSet(reps = 8) }),
            )
        }
        return out.filter { it.startedAt <= now }.sortedBy { it.startedAt }
    }

    fun quest(daysAgo: Long, done: Boolean) = QuestRecord(
        date = LocalDate.of(2026, 12, 11).minusDays(daysAgo),
        muscle = Muscle.HAMSTRINGS, exerciseId = "romanian_deadlift", targetSets = 3, completed = done, xpReward = 60,
    )
}
