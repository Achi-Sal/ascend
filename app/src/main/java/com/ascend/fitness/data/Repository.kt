package com.ascend.fitness.data

import androidx.room.withTransaction
import com.ascend.fitness.data.db.AppDatabase
import com.ascend.fitness.data.db.CustomExerciseEntity
import com.ascend.fitness.data.db.FriendEntity
import com.ascend.fitness.data.db.ProfileEntity
import com.ascend.fitness.data.db.QuestEntity
import com.ascend.fitness.data.db.SetEntity
import com.ascend.fitness.data.db.WorkoutEntity
import com.ascend.fitness.data.db.WorkoutExerciseEntity
import com.ascend.fitness.data.db.WorkoutFull
import com.ascend.fitness.domain.Equipment
import com.ascend.fitness.domain.Exercise
import com.ascend.fitness.domain.LoggedExercise
import com.ascend.fitness.domain.LoggedSet
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.QuestRecord
import com.ascend.fitness.domain.Tracking
import com.ascend.fitness.domain.Workout
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.time.LocalDate

fun WorkoutFull.toDomain(): Workout = Workout(
    id = workout.id,
    name = workout.name,
    startedAt = workout.startedAt,
    endedAt = workout.endedAt,
    notes = workout.notes,
    exercises = exercises.sortedBy { it.entry.position }.map { e ->
        LoggedExercise(e.entry.exerciseId, e.sets.sortedBy { it.position }.map { it.toDomain() })
    },
)

fun SetEntity.toDomain() = LoggedSet(weightKg, reps, durationSec, distanceM, rpe, warmup, completed)

fun QuestEntity.toDomain(): QuestRecord? {
    val m = Muscle.fromName(muscle) ?: return null
    return QuestRecord(LocalDate.parse(date), m, exerciseId, targetSets, completed, xpReward)
}

fun QuestRecord.toEntity() = QuestEntity(date.toString(), muscle.name, exerciseId, targetSets, completed, xpReward)

fun CustomExerciseEntity.toDomain(): Exercise = Exercise(
    id = id,
    name = name,
    primary = primary.split(',').mapNotNull { Muscle.fromName(it.trim()) },
    secondary = secondary.split(',').mapNotNull { Muscle.fromName(it.trim()) },
    equipment = runCatching { Equipment.valueOf(equipment) }.getOrDefault(Equipment.MACHINE),
    tracking = runCatching { Tracking.valueOf(tracking) }.getOrDefault(Tracking.WEIGHT_REPS),
    rating = 3,
    custom = true,
)

fun ProfileEntity.equipmentSet(): Set<Equipment> =
    equipment.split(',').mapNotNull { runCatching { Equipment.valueOf(it.trim()) }.getOrNull() }.toSet()

object HunterIds {
    private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ" // Crockford base32
    private val rnd = SecureRandom()
    fun generate(): String = buildString {
        repeat(8) {
            if (it == 4) append('-')
            append(ALPHABET[rnd.nextInt(ALPHABET.length)])
        }
    }

    fun normalize(input: String): String {
        val raw = input.uppercase().filter { it.isLetterOrDigit() }
            .replace('O', '0').replace('I', '1').replace('L', '1')
        return if (raw.length == 8) raw.substring(0, 4) + "-" + raw.substring(4) else raw
    }
}

class AscendRepository(private val db: AppDatabase) {
    private val workouts = db.workoutDao()
    private val profiles = db.profileDao()
    private val quests = db.questDao()
    private val customs = db.customExerciseDao()
    private val friends = db.friendDao()

    val profile: Flow<ProfileEntity?> = profiles.observe()
    val finishedWorkouts: Flow<List<WorkoutFull>> = workouts.observeFinished()
    val activeWorkout: Flow<WorkoutFull?> = workouts.observeActive()
    val questFlow: Flow<List<QuestEntity>> = quests.observeAll()
    val customExercises: Flow<List<CustomExerciseEntity>> = customs.observeAll()
    val friendFlow: Flow<List<FriendEntity>> = friends.observeAll()

    fun observeWorkout(id: Long): Flow<WorkoutFull?> = workouts.observe(id)
    suspend fun workout(id: Long): WorkoutFull? = workouts.get(id)
    suspend fun allFinished(): List<WorkoutFull> = workouts.finished()
    suspend fun getProfile(): ProfileEntity? = profiles.get()
    suspend fun saveProfile(p: ProfileEntity) = profiles.upsert(p)

    suspend fun quest(date: LocalDate): QuestEntity? = quests.get(date.toString())
    suspend fun saveQuest(q: QuestEntity) = quests.upsert(q)
    suspend fun allQuests(): List<QuestEntity> = quests.all()

    suspend fun saveCustomExercise(e: CustomExerciseEntity) = customs.upsert(e)
    suspend fun deleteCustomExercise(id: String) = customs.delete(id)

    suspend fun saveFriend(f: FriendEntity) = friends.upsert(f)
    suspend fun deleteFriend(key: String) = friends.delete(key)
    suspend fun allFriends(): List<FriendEntity> = friends.all()
    suspend fun deleteFriendsFromSource(source: String) = friends.deleteSource(source)

    /** Start a workout (or return the one already in progress). */
    suspend fun startWorkout(name: String, exerciseIds: List<String> = emptyList(), setsEach: Int = 3): Long =
        db.withTransaction {
            workouts.active()?.let { return@withTransaction it.workout.id }
            val id = workouts.insertWorkout(WorkoutEntity(name = name, startedAt = System.currentTimeMillis()))
            exerciseIds.forEachIndexed { i, exId ->
                val weId = workouts.insertExercise(WorkoutExerciseEntity(workoutId = id, exerciseId = exId, position = i))
                repeat(setsEach) { s -> workouts.insertSet(SetEntity(workoutExerciseId = weId, position = s)) }
            }
            id
        }

    suspend fun addExercise(workoutId: Long, exerciseId: String, prefill: List<LoggedSet> = emptyList()): Long =
        db.withTransaction {
            val pos = workouts.maxExercisePosition(workoutId) + 1
            val weId = workouts.insertExercise(WorkoutExerciseEntity(workoutId = workoutId, exerciseId = exerciseId, position = pos))
            val seeds = prefill.filter { !it.warmup }.ifEmpty { listOf(LoggedSet(completed = false)) }
            seeds.forEachIndexed { i, s ->
                workouts.insertSet(
                    SetEntity(
                        workoutExerciseId = weId, position = i, weightKg = s.weightKg, reps = s.reps,
                        durationSec = s.durationSec, distanceM = s.distanceM, completed = false,
                    ),
                )
            }
            weId
        }

    /** Adds an exercise pre-filled (unticked) with the sets from the last time it was done. */
    suspend fun addExerciseFromHistory(workoutId: Long, exerciseId: String): Long {
        val prev = allFinished().sortedByDescending { it.workout.startedAt }
            .firstNotNullOfOrNull { w -> w.exercises.firstOrNull { it.entry.exerciseId == exerciseId } }
            ?.sets?.sortedBy { it.position }?.filter { !it.warmup }?.map { it.toDomain().copy(completed = false) }
            ?.takeIf { it.isNotEmpty() }
            ?: List(3) { LoggedSet(completed = false) }
        return addExercise(workoutId, exerciseId, prev)
    }

    suspend fun removeExercise(workoutExerciseId: Long) = workouts.deleteExercise(workoutExerciseId)

    suspend fun addSet(workoutExerciseId: Long, copyFrom: SetEntity?) {
        val pos = workouts.maxSetPosition(workoutExerciseId) + 1
        workouts.insertSet(
            SetEntity(
                workoutExerciseId = workoutExerciseId, position = pos,
                weightKg = copyFrom?.weightKg, reps = copyFrom?.reps,
                durationSec = copyFrom?.durationSec, distanceM = copyFrom?.distanceM,
            ),
        )
    }

    suspend fun updateSet(id: Long, transform: (SetEntity) -> SetEntity) {
        val s = workouts.getSet(id) ?: return
        workouts.updateSet(transform(s))
    }

    suspend fun deleteSet(id: Long) = workouts.deleteSet(id)

    suspend fun renameWorkout(id: Long, name: String) {
        val w = workouts.get(id)?.workout ?: return
        workouts.updateWorkout(w.copy(name = name))
    }

    /**
     * Finish a workout: drop sets that were never ticked and exercises left
     * empty. Returns false (and deletes the workout) if nothing was logged.
     */
    suspend fun finishWorkout(id: Long): Boolean = db.withTransaction {
        val full = workouts.get(id) ?: return@withTransaction false
        for (e in full.exercises) {
            val incomplete = e.sets.filter { !it.completed }
            incomplete.forEach { workouts.deleteSet(it.id) }
            if (incomplete.size == e.sets.size) workouts.deleteExercise(e.entry.id)
        }
        val remaining = workouts.get(id)!!
        if (remaining.exercises.isEmpty()) {
            workouts.deleteWorkout(id)
            false
        } else {
            workouts.updateWorkout(remaining.workout.copy(endedAt = System.currentTimeMillis()))
            true
        }
    }

    suspend fun deleteWorkout(id: Long) = workouts.deleteWorkout(id)

    // ── Backup ──────────────────────────────────────────────────────────

    suspend fun exportJson(): String {
        val backup = Backup(
            version = 1,
            exportedAt = System.currentTimeMillis(),
            profile = profiles.get(),
            workouts = workouts.finished().map { full ->
                BackupWorkout(full.workout, full.exercises.map { BackupExercise(it.entry, it.sets) })
            },
            customExercises = customs.all(),
            quests = quests.all(),
            friends = friends.all(),
        )
        return backupJson.encodeToString(Backup.serializer(), backup)
    }

    suspend fun importJson(text: String) {
        val backup = backupJson.decodeFromString(Backup.serializer(), text)
        db.withTransaction {
            workouts.clear(); quests.clear(); customs.clear(); friends.clear()
            backup.profile?.let { profiles.upsert(it) }
            for (bw in backup.workouts) {
                val wid = workouts.insertWorkout(bw.workout.copy(id = 0))
                for (be in bw.exercises) {
                    val eid = workouts.insertExercise(be.entry.copy(id = 0, workoutId = wid))
                    for (s in be.sets) workouts.insertSet(s.copy(id = 0, workoutExerciseId = eid))
                }
            }
            backup.customExercises.forEach { customs.upsert(it) }
            backup.quests.forEach { quests.upsert(it) }
            backup.friends.forEach { friends.upsert(it) }
        }
    }

    companion object {
        val backupJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }
    }
}

@Serializable
data class Backup(
    val version: Int,
    val exportedAt: Long,
    val profile: ProfileEntity?,
    val workouts: List<BackupWorkout>,
    val customExercises: List<CustomExerciseEntity>,
    val quests: List<QuestEntity>,
    val friends: List<FriendEntity> = emptyList(),
)

@Serializable
data class BackupWorkout(val workout: WorkoutEntity, val exercises: List<BackupExercise>)

@Serializable
data class BackupExercise(val entry: WorkoutExerciseEntity, val sets: List<SetEntity>)
