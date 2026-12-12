package com.ascend.fitness.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String,
    val hunterId: String,
    val bodyweightKg: Double,
    val useLbs: Boolean,
    val weeklyTarget: Int = 10,
    /** Comma-separated Equipment names the user has access to. */
    val equipment: String,
    val createdAt: Long,
)

@Serializable
@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val notes: String = "",
)

@Serializable
@Entity(
    tableName = "workout_exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workoutId")],
)
data class WorkoutExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: String,
    val position: Int,
)

@Serializable
@Entity(
    tableName = "sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutExerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workoutExerciseId")],
)
data class SetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutExerciseId: Long,
    val position: Int,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
    val distanceM: Double? = null,
    val rpe: Double? = null,
    val warmup: Boolean = false,
    val completed: Boolean = false,
)

@Serializable
@Entity(tableName = "custom_exercises")
data class CustomExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val primary: String,
    val secondary: String,
    val equipment: String,
    val tracking: String,
)

@Serializable
@Entity(tableName = "quests")
data class QuestEntity(
    /** ISO date (yyyy-MM-dd). One quest per day. */
    @PrimaryKey val date: String,
    val muscle: String,
    val exerciseId: String,
    val targetSets: Int,
    val completed: Boolean,
    val xpReward: Int,
)

@Serializable
@Entity(tableName = "friends")
data class FriendEntity(
    /** "cloud:<uid>" or "card:<hunterId>". */
    @PrimaryKey val key: String,
    val source: String,
    val uid: String? = null,
    val hunterId: String,
    val name: String,
    val snapshotJson: String,
    val updatedAt: Long,
)

data class WorkoutExerciseWithSets(
    @Embedded val entry: WorkoutExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "workoutExerciseId")
    val sets: List<SetEntity>,
)

data class WorkoutFull(
    @Embedded val workout: WorkoutEntity,
    @Relation(entity = WorkoutExerciseEntity::class, parentColumn = "id", entityColumn = "workoutId")
    val exercises: List<WorkoutExerciseWithSets>,
)
