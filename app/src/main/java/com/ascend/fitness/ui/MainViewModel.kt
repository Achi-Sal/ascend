package com.ascend.fitness.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ascend.fitness.AppContainer
import com.ascend.fitness.data.HunterIds
import com.ascend.fitness.data.db.CustomExerciseEntity
import com.ascend.fitness.data.db.FriendEntity
import com.ascend.fitness.data.db.ProfileEntity
import com.ascend.fitness.data.db.WorkoutFull
import com.ascend.fitness.data.equipmentSet
import com.ascend.fitness.data.friends.HunterSnapshot
import com.ascend.fitness.data.friends.ShareCodes
import com.ascend.fitness.data.toDomain
import com.ascend.fitness.data.toEntity
import com.ascend.fitness.domain.Equipment
import com.ascend.fitness.domain.ExerciseCatalog
import com.ascend.fitness.domain.HunterProgress
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.ProgressEngine
import com.ascend.fitness.domain.QuestRecord
import com.ascend.fitness.domain.SuggestionEngine
import com.ascend.fitness.domain.Suggestions
import com.ascend.fitness.domain.Tracking
import com.ascend.fitness.domain.Workout
import com.ascend.fitness.notify.QuestKeeper
import com.ascend.fitness.notify.SystemNotes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class FriendUi(
    val key: String,
    val source: String,
    val uid: String?,
    val snapshot: HunterSnapshot,
    val updatedAt: Long,
)

data class AppState(
    val loading: Boolean = true,
    val profile: ProfileEntity? = null,
    val catalog: ExerciseCatalog = ExerciseCatalog.Default,
    val workouts: List<Workout> = emptyList(),
    val progress: HunterProgress = ProgressEngine.compute(emptyList(), ExerciseCatalog.Default),
    val suggestions: Suggestions = Suggestions(emptyList(), emptyList(), emptyList()),
    val quest: QuestRecord? = null,
    val questProgress: Double = 0.0,
    val quests: List<QuestRecord> = emptyList(),
    val activeWorkoutId: Long? = null,
    val friends: List<FriendUi> = emptyList(),
    val now: Long = System.currentTimeMillis(),
) {
    val equipment: Set<Equipment> get() = profile?.equipmentSet() ?: Equipment.entries.toSet()
    val weeklyTarget: Int get() = profile?.weeklyTarget ?: 10
    val useLbs: Boolean get() = profile?.useLbs ?: false
    val snapshot: HunterSnapshot?
        get() = profile?.let { HunterSnapshot.from(it, progress, catalog, now) }
}

private data class Inputs(
    val profile: ProfileEntity?,
    val workouts: List<WorkoutFull>,
    val quests: List<QuestRecord>,
    val custom: List<CustomExerciseEntity>,
    val activeId: Long?,
)

class MainViewModel(private val c: AppContainer) : ViewModel() {
    private val repo = c.repository
    private val zone: ZoneId get() = ZoneId.systemDefault()

    private val ticker: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000)
        }
    }

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events

    private val inputs: Flow<Inputs> = combine(
        repo.profile, repo.finishedWorkouts, repo.questFlow, repo.customExercises, repo.activeWorkout,
    ) { p, w, q, cu, a -> Inputs(p, w, q.mapNotNull { it.toDomain() }, cu, a?.workout?.id) }

    val state: StateFlow<AppState> = combine(inputs, repo.friendFlow, ticker) { i, friends, now ->
        derive(i, friends, now)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, AppState())

    init {
        // Keep today's Daily Quest issued and its completion up to date.
        viewModelScope.launch {
            state.collect { s ->
                if (s.loading || s.profile == null) return@collect
                val today = LocalDate.now(zone)
                val q = s.quest
                if (q == null || q.date != today) {
                    if (repo.quest(today) == null) {
                        val quest = QuestKeeper.issue(today, s.progress, s.catalog, s.equipment, s.workouts, s.weeklyTarget)
                        repo.saveQuest(quest.toEntity())
                    }
                } else if (!q.completed && s.questProgress >= q.targetSets) {
                    repo.saveQuest(q.copy(completed = true).toEntity())
                    _events.tryEmit("[SYSTEM] Daily Quest complete: +${q.xpReward} XP")
                    c.notifier.post(SystemNotes.questComplete(q))
                }
            }
        }
    }

    private fun derive(i: Inputs, friendEntities: List<FriendEntity>, now: Long): AppState {
        val catalog = ExerciseCatalog(i.custom.map { it.toDomain() })
        val workouts = i.workouts.map { it.toDomain() }
        val profile = i.profile
        val target = profile?.weeklyTarget ?: 10
        val bw = profile?.bodyweightKg ?: 75.0
        val progress = ProgressEngine.compute(workouts, catalog, i.quests, now, zone, target, bw)
        val equipment = profile?.equipmentSet() ?: Equipment.entries.toSet()
        val suggestions = SuggestionEngine.suggest(progress, workouts, catalog, equipment, target, now)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val quest = i.quests.firstOrNull { it.date == today }
        val todays = workouts.filter { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() == today }
        val qp = quest?.let { SuggestionEngine.questProgress(it, todays, catalog) } ?: 0.0
        val friends = friendEntities.mapNotNull { f ->
            runCatching { ShareCodes.json.decodeFromString(HunterSnapshot.serializer(), f.snapshotJson) }.getOrNull()
                ?.let { FriendUi(f.key, f.source, f.uid, it, f.updatedAt) }
        }
        return AppState(
            loading = false, profile = profile, catalog = catalog, workouts = workouts, progress = progress,
            suggestions = suggestions, quest = quest, questProgress = qp, quests = i.quests,
            activeWorkoutId = i.activeId, friends = friends, now = now,
        )
    }

    /** Progress as it was before [workoutId] was logged (for the raid summary). */
    fun progressWithout(workoutId: Long): HunterProgress {
        val s = state.value
        val rest = s.workouts.filter { it.id != workoutId }
        val w = s.workouts.firstOrNull { it.id == workoutId }
        val quests = s.quests.map { q ->
            if (w == null || !q.completed) return@map q
            val day = Instant.ofEpochMilli(w.startedAt).atZone(zone).toLocalDate()
            if (q.date != day) return@map q
            val others = rest.filter { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() == day }
            if (SuggestionEngine.questProgress(q, others, s.catalog) >= q.targetSets) q else q.copy(completed = false)
        }
        return ProgressEngine.compute(rest, s.catalog, quests, s.now, zone, s.weeklyTarget, s.profile?.bodyweightKg ?: 75.0)
    }

    /**
     * Posts the System's message for a cleared raid: XP, level and rank ups, tier ups and records,
     * bundled into one notification. Waits for the finished workout to reach the state first.
     */
    fun announceRaid(workoutId: Long) = viewModelScope.launch {
        val s = withTimeoutOrNull(5_000) { state.first { st -> st.workouts.any { it.id == workoutId } } } ?: return@launch
        val w = s.workouts.first { it.id == workoutId }
        val reward = withContext(Dispatchers.Default) {
            ProgressEngine.reward(w, progressWithout(workoutId), s.progress, s.catalog)
        }
        c.notifier.post(SystemNotes.raidCleared(w, reward, s.catalog, s.useLbs))
    }

    fun createProfile(name: String, bodyweightKg: Double, useLbs: Boolean) = viewModelScope.launch {
        repo.saveProfile(
            ProfileEntity(
                name = name.trim().ifEmpty { "Hunter" },
                hunterId = HunterIds.generate(),
                bodyweightKg = bodyweightKg,
                useLbs = useLbs,
                weeklyTarget = 10,
                equipment = Equipment.entries.joinToString(",") { it.name },
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    fun updateProfile(transform: (ProfileEntity) -> ProfileEntity) = viewModelScope.launch {
        repo.getProfile()?.let { repo.saveProfile(transform(it)) }
    }

    /** Starts a workout, optionally pre-filled with exercises; returns its id via [onStarted]. */
    fun startWorkout(name: String, exerciseIds: List<String> = emptyList(), onStarted: (Long) -> Unit) = viewModelScope.launch {
        val id = repo.startWorkout(name, exerciseIds)
        onStarted(id)
    }

    fun addExercise(workoutId: Long, exerciseId: String) = viewModelScope.launch {
        repo.addExerciseFromHistory(workoutId, exerciseId)
    }

    fun saveCustomExercise(
        name: String, primary: List<Muscle>, secondary: List<Muscle>, equipment: Equipment, tracking: Tracking,
    ) = viewModelScope.launch {
        val id = "custom_" + name.lowercase().filter { it.isLetterOrDigit() }.take(24) + "_" + (System.currentTimeMillis() % 100000)
        repo.saveCustomExercise(
            CustomExerciseEntity(
                id, name.trim(), primary.joinToString(",") { it.name }, secondary.joinToString(",") { it.name },
                equipment.name, tracking.name,
            ),
        )
    }

    fun deleteWorkout(id: Long) = viewModelScope.launch { repo.deleteWorkout(id) }

    suspend fun exportBackup(): String = repo.exportJson()

    fun importBackup(text: String, onDone: (Result<Unit>) -> Unit) = viewModelScope.launch {
        onDone(runCatching { repo.importJson(text) })
    }

    fun notify(message: String) {
        _events.tryEmit(message)
    }
}
