package com.ascend.fitness.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ascend.fitness.AppContainer
import com.ascend.fitness.data.db.SetEntity
import com.ascend.fitness.data.db.WorkoutEntity
import com.ascend.fitness.data.toDomain
import com.ascend.fitness.domain.Exercise
import com.ascend.fitness.domain.ExerciseCatalog
import com.ascend.fitness.domain.ExerciseLibrary
import com.ascend.fitness.domain.LoggedSet
import com.ascend.fitness.domain.Tracking
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class EditorExercise(
    val entryId: Long,
    val exercise: Exercise,
    val sets: List<SetEntity>,
    /** The same exercise's sets from the most recent previous workout. */
    val previous: List<LoggedSet>,
)

data class EditorState(
    val loaded: Boolean = false,
    val workout: WorkoutEntity? = null,
    val exercises: List<EditorExercise> = emptyList(),
) {
    val completedSets: Int get() = exercises.sumOf { e -> e.sets.count { it.completed } }
    val isActive: Boolean get() = workout != null && workout.endedAt == null
}

/** Edits one workout: the live session, or a finished one from history. */
class WorkoutViewModel(private val c: AppContainer, val workoutId: Long) : ViewModel() {
    private val repo = c.repository

    private val _restEndsAt = MutableStateFlow<Long?>(null)
    val restEndsAt: StateFlow<Long?> = _restEndsAt.asStateFlow()
    var restSeconds = 90

    /** Set edits are read-modify-write; serialise them so fast typing can't reorder writes. */
    private val setLock = Mutex()

    val state: StateFlow<EditorState> = combine(
        repo.observeWorkout(workoutId), repo.finishedWorkouts, repo.customExercises,
    ) { full, history, custom ->
        val catalog = ExerciseCatalog(custom.map { it.toDomain() })
        if (full == null) return@combine EditorState(loaded = true)
        val past = history.filter { it.workout.id != workoutId && it.workout.startedAt < full.workout.startedAt }
            .sortedByDescending { it.workout.startedAt }
        EditorState(
            loaded = true,
            workout = full.workout,
            exercises = full.exercises.sortedBy { it.entry.position }.map { e ->
                val ex = catalog[e.entry.exerciseId] ?: ExerciseLibrary.get(e.entry.exerciseId)
                    ?: Exercise(e.entry.exerciseId, e.entry.exerciseId, emptyList(), equipment = com.ascend.fitness.domain.Equipment.MACHINE)
                val prev = past.firstNotNullOfOrNull { w ->
                    w.exercises.firstOrNull { it.entry.exerciseId == ex.id }?.sets?.sortedBy { it.position }?.map { it.toDomain() }
                } ?: emptyList()
                EditorExercise(e.entry.id, ex, e.sets.sortedBy { it.position }, prev)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, EditorState())

    fun addExercise(exerciseId: String) = viewModelScope.launch { repo.addExerciseFromHistory(workoutId, exerciseId) }

    fun removeExercise(entryId: Long) = viewModelScope.launch { repo.removeExercise(entryId) }

    fun addSet(entryId: Long) = viewModelScope.launch {
        val last = state.value.exercises.firstOrNull { it.entryId == entryId }?.sets?.lastOrNull()
        repo.addSet(entryId, last)
    }

    fun deleteSet(setId: Long) = viewModelScope.launch { repo.deleteSet(setId) }

    fun updateSet(setId: Long, transform: (SetEntity) -> SetEntity) = viewModelScope.launch {
        setLock.withLock { repo.updateSet(setId, transform) }
    }

    /**
     * Ticks or unticks a set. Ticking an empty set adopts [adopt] (last session's values) in the
     * same write, the way most loggers behave.
     */
    fun toggleComplete(set: SetEntity, tracking: Tracking, adopt: LoggedSet? = null) = viewModelScope.launch {
        val nowDone = !set.completed
        setLock.withLock {
            repo.updateSet(set.id) { cur ->
                val empty = cur.reps == null && cur.durationSec == null && cur.distanceM == null
                if (nowDone && empty && adopt != null) {
                    cur.copy(
                        completed = true,
                        weightKg = cur.weightKg ?: adopt.weightKg,
                        reps = adopt.reps, durationSec = adopt.durationSec, distanceM = adopt.distanceM,
                    )
                } else cur.copy(completed = nowDone)
            }
        }
        if (nowDone && !set.warmup && tracking != Tracking.DISTANCE_TIME && state.value.isActive) {
            _restEndsAt.value = System.currentTimeMillis() + restSeconds * 1000L
        }
    }

    fun extendRest(seconds: Int) {
        _restEndsAt.value = (_restEndsAt.value ?: System.currentTimeMillis()) + seconds * 1000L
    }

    fun skipRest() {
        _restEndsAt.value = null
    }

    fun rename(name: String) = viewModelScope.launch { repo.renameWorkout(workoutId, name) }

    fun finish(onResult: (Boolean) -> Unit) = viewModelScope.launch {
        _restEndsAt.value = null
        onResult(repo.finishWorkout(workoutId))
    }

    fun discard(onDone: () -> Unit) = viewModelScope.launch {
        repo.deleteWorkout(workoutId)
        onDone()
    }
}
