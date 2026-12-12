package com.ascend.fitness.domain

enum class Equipment(val label: String) {
    BARBELL("Barbell"),
    DUMBBELL("Dumbbell"),
    MACHINE("Machine"),
    CABLE("Cable"),
    BODYWEIGHT("Bodyweight"),
    KETTLEBELL("Kettlebell"),
    BAND("Band"),
    CARDIO("Cardio"),
}

/** What a set of this exercise records. */
enum class Tracking {
    /** External load × reps (barbell, dumbbell, machine, cable). */
    WEIGHT_REPS,

    /** Reps with optional added load (push-ups, pull-ups, dips). */
    BODYWEIGHT_REPS,

    /** Hold time with optional load (planks, carries). */
    DURATION,

    /** Cardio: distance + time. Builds endurance, not muscle tiers. */
    DISTANCE_TIME,
}

/**
 * An exercise and the muscles it trains.
 *
 * [primary] muscles are the prime movers (counted as 1 set per hard set);
 * [secondary] muscles are meaningfully loaded synergists (counted as 0.5
 * set, the "fractional" method that best predicted hypertrophy in Pelland
 * et al. 2025). [rating] (1–5) ranks how well the exercise trains its
 * primary muscles according to EMG/MRI evidence and is used to order
 * recommendations.
 */
data class Exercise(
    val id: String,
    val name: String,
    val primary: List<Muscle>,
    val secondary: List<Muscle> = emptyList(),
    val equipment: Equipment,
    val tracking: Tracking = Tracking.WEIGHT_REPS,
    val rating: Int = 3,
    val note: String? = null,
    val source: String? = null,
    val custom: Boolean = false,
) {
    fun roleOf(muscle: Muscle): Double = when (muscle) {
        in primary -> 1.0
        in secondary -> 0.5
        else -> 0.0
    }

    val muscles: List<Muscle> get() = primary + secondary
}
