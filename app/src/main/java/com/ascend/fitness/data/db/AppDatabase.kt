package com.ascend.fitness.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun get(): ProfileEntity?

    @Upsert
    suspend fun upsert(profile: ProfileEntity)

    @Query("DELETE FROM profile")
    suspend fun clear()
}

@Dao
interface WorkoutDao {
    @Transaction
    @Query("SELECT * FROM workouts WHERE endedAt IS NOT NULL ORDER BY startedAt ASC")
    fun observeFinished(): Flow<List<WorkoutFull>>

    @Transaction
    @Query("SELECT * FROM workouts WHERE endedAt IS NOT NULL ORDER BY startedAt ASC")
    suspend fun finished(): List<WorkoutFull>

    @Transaction
    @Query("SELECT * FROM workouts WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<WorkoutFull?>

    @Transaction
    @Query("SELECT * FROM workouts WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun active(): WorkoutFull?

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    fun observe(id: Long): Flow<WorkoutFull?>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun get(id: Long): WorkoutFull?

    @Insert
    suspend fun insertWorkout(w: WorkoutEntity): Long

    @Update
    suspend fun updateWorkout(w: WorkoutEntity)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteWorkout(id: Long)

    @Insert
    suspend fun insertExercise(e: WorkoutExerciseEntity): Long

    @Query("DELETE FROM workout_exercises WHERE id = :id")
    suspend fun deleteExercise(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) FROM workout_exercises WHERE workoutId = :workoutId")
    suspend fun maxExercisePosition(workoutId: Long): Int

    @Insert
    suspend fun insertSet(s: SetEntity): Long

    @Update
    suspend fun updateSet(s: SetEntity)

    @Query("SELECT * FROM sets WHERE id = :id")
    suspend fun getSet(id: Long): SetEntity?

    @Query("DELETE FROM sets WHERE id = :id")
    suspend fun deleteSet(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) FROM sets WHERE workoutExerciseId = :weId")
    suspend fun maxSetPosition(weId: Long): Int

    @Query("DELETE FROM workouts")
    suspend fun clear()
}

@Dao
interface QuestDao {
    @Query("SELECT * FROM quests ORDER BY date ASC")
    fun observeAll(): Flow<List<QuestEntity>>

    @Query("SELECT * FROM quests ORDER BY date ASC")
    suspend fun all(): List<QuestEntity>

    @Query("SELECT * FROM quests WHERE date = :date")
    suspend fun get(date: String): QuestEntity?

    @Upsert
    suspend fun upsert(q: QuestEntity)

    @Query("DELETE FROM quests")
    suspend fun clear()
}

@Dao
interface CustomExerciseDao {
    @Query("SELECT * FROM custom_exercises ORDER BY name")
    fun observeAll(): Flow<List<CustomExerciseEntity>>

    @Query("SELECT * FROM custom_exercises ORDER BY name")
    suspend fun all(): List<CustomExerciseEntity>

    @Upsert
    suspend fun upsert(e: CustomExerciseEntity)

    @Query("DELETE FROM custom_exercises WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM custom_exercises")
    suspend fun clear()
}

@Dao
interface FriendDao {
    @Query("SELECT * FROM friends ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<FriendEntity>>

    @Query("SELECT * FROM friends")
    suspend fun all(): List<FriendEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(f: FriendEntity)

    @Query("DELETE FROM friends WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM friends WHERE source = :source")
    suspend fun deleteSource(source: String)

    @Query("DELETE FROM friends")
    suspend fun clear()
}

@Database(
    entities = [
        ProfileEntity::class, WorkoutEntity::class, WorkoutExerciseEntity::class, SetEntity::class,
        CustomExerciseEntity::class, QuestEntity::class, FriendEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun questDao(): QuestDao
    abstract fun customExerciseDao(): CustomExerciseDao
    abstract fun friendDao(): FriendDao

    companion object {
        fun create(context: Context, inMemory: Boolean = false): AppDatabase {
            val builder = if (inMemory) {
                Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries()
            } else {
                Room.databaseBuilder(context, AppDatabase::class.java, "ascend.db")
            }
            return builder.build()
        }
    }
}
