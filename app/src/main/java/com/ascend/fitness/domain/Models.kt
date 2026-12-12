package com.ascend.fitness.domain

import java.time.LocalDate

data class LoggedSet(
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
    val distanceM: Double? = null,
    val rpe: Double? = null,
    val warmup: Boolean = false,
    val completed: Boolean = true,
)

data class LoggedExercise(
    val exerciseId: String,
    val sets: List<LoggedSet>,
)

data class Workout(
    val id: Long,
    val name: String,
    val startedAt: Long,
    val endedAt: Long?,
    val exercises: List<LoggedExercise>,
    val notes: String = "",
)

data class QuestRecord(
    val date: LocalDate,
    val muscle: Muscle,
    val exerciseId: String,
    val targetSets: Int,
    val completed: Boolean,
    val xpReward: Int,
)

/** How a muscle's recent training compares with the ~10 sets/week evidence base. */
enum class TrainingStatus(val label: String, val argb: Long) {
    NEGLECTED("Neglected", 0xFFEF4444),
    LOW("Undertrained", 0xFFF97316),
    BUILDING("Building", 0xFFEAB308),
    OPTIMAL("Optimal", 0xFF22C55E),
    HIGH("High volume", 0xFF38BDF8),
}

data class MuscleProgress(
    val muscle: Muscle,
    val xp: Double,
    val tier: Tier,
    val progressToNext: Float,
    val totalSets: Double,
    val weeklySets: Double,
    val sets28: Double,
    val sessionsThisWeek: Int,
    val lastTrainedAt: Long?,
    val daysSinceTrained: Int?,
    val recovering: Boolean,
    val status: TrainingStatus,
)

enum class PrKind { E1RM, REPS, DURATION }

data class PrEvent(
    val workoutId: Long,
    val exerciseId: String,
    val kind: PrKind,
    val value: Double,
    val previous: Double,
    val at: Long,
)

data class HunterStats(val str: Int, val agi: Int, val vit: Int, val end: Int, val wil: Int) {
    fun asList(): List<Pair<String, Int>> =
        listOf("STR" to str, "AGI" to agi, "VIT" to vit, "END" to end, "WIL" to wil)
}

data class HunterProgress(
    val muscles: Map<Muscle, MuscleProgress>,
    val totalXp: Long,
    val level: Int,
    val xpIntoLevel: Long,
    val xpLevelSpan: Long,
    val rank: HunterRank,
    val stats: HunterStats,
    val totalWorkouts: Int,
    val workoutsThisWeek: Int,
    val weekStreak: Int,
    val activeWeeks: Int,
    val cardioMinutes: Double,
    val totalSets: Int,
    val prs: List<PrEvent>,
    val bestE1rm: Map<String, Double>,
    val workoutXp: Map<Long, Double>,
    val lastWorkoutAt: Long?,
    val title: String,
    val earnedTitles: List<String>,
    val questsCompleted: Int,
) {
    fun muscle(m: Muscle): MuscleProgress = muscles.getValue(m)
    val neglected: List<MuscleProgress>
        get() = muscles.values.filter { it.status == TrainingStatus.NEGLECTED }
    val undertrained: List<MuscleProgress>
        get() = muscles.values.filter { it.status == TrainingStatus.LOW }
}
