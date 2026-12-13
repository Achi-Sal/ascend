package com.ascend.fitness.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.ascend.fitness.AppContainer
import com.ascend.fitness.data.db.SetEntity
import com.ascend.fitness.domain.ExerciseCatalog
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.ProgressEngine
import com.ascend.fitness.domain.Tracking
import com.ascend.fitness.data.toDomain
import com.ascend.fitness.ui.components.SystemBackground
import com.ascend.fitness.ui.screens.WorkoutEditorScreen
import com.ascend.fitness.ui.theme.AscendTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class WorkoutFlowTest {
    @get:Rule val compose = createComposeRule()
    private val container = AppContainer(ApplicationProvider.getApplicationContext<Context>(), inMemory = true)
    private val repo = container.repository

    @After fun close() = container.db.close()

    /** Let Room's background threads and the main looper settle until [done] holds. */
    private fun settle(done: () -> Boolean) {
        repeat(200) {
            ShadowLooper.idleMainLooper()
            if (done()) return
            Thread.sleep(15)
        }
        error("condition not reached")
    }

    private suspend fun logPreviousPush() {
        val id = repo.startWorkout("Push", listOf("bench_press", "lateral_raise"))
        val full = repo.workout(id)!!
        full.exercises.forEach { e ->
            e.sets.forEach { s ->
                repo.updateSet(s.id) {
                    if (e.entry.exerciseId == "bench_press") it.copy(weightKg = 80.0, reps = 8, completed = true)
                    else it.copy(weightKg = 10.0, reps = 15, completed = true)
                }
            }
        }
        assertTrue(repo.finishWorkout(id))
    }

    @Test fun logAWorkoutEndToEnd() {
        runBlocking { logPreviousPush() }
        val id = runBlocking { repo.startWorkout("Push", listOf("bench_press", "lateral_raise", "triceps_pushdown")) }
        val vm = WorkoutViewModel(container, id)
        settle { vm.state.value.loaded && vm.state.value.exercises.size == 3 }

        val bench = vm.state.value.exercises.first { it.exercise.id == "bench_press" }
        assertEquals("previous sets are shown", 3, bench.previous.size)
        assertEquals(80.0, bench.previous.first().weightKg!!, 1e-9)

        // Tick two empty bench sets: they adopt last session's 80 kg × 8 in a single write.
        bench.sets.take(2).forEach { vm.toggleComplete(it, Tracking.WEIGHT_REPS, adopt = bench.previous.first()) }
        // Type a heavier top set into the third, then tick it.
        val third = bench.sets[2]
        vm.updateSet(third.id) { it.copy(weightKg = 82.5) }
        vm.updateSet(third.id) { it.copy(reps = 8, rpe = 9.0) }
        settle { vm.state.value.exercises.first { it.exercise.id == "bench_press" }.sets[2].reps == 8 }
        vm.toggleComplete(vm.state.value.exercises.first { it.exercise.id == "bench_press" }.sets[2], Tracking.WEIGHT_REPS)
        // Warm-up on lateral raises.
        val lat = vm.state.value.exercises.first { it.exercise.id == "lateral_raise" }
        vm.updateSet(lat.sets[0].id) { it.copy(warmup = true, weightKg = 6.0, reps = 15, completed = true) }
        vm.toggleComplete(lat.sets[1], Tracking.WEIGHT_REPS, adopt = lat.previous.first())
        settle { vm.state.value.completedSets == 5 }

        val sets: List<SetEntity> = vm.state.value.exercises.first { it.exercise.id == "bench_press" }.sets
        assertTrue(sets.all { it.completed })
        assertEquals(listOf(80.0, 80.0, 82.5), sets.map { it.weightKg })
        assertTrue(vm.restEndsAt.value != null)
        // The rest notification names what comes next.
        val next = container.restTimer.rest.value!!.next
        assertTrue(next, next.startsWith("Next: ") && next.contains("Lateral Raise"))

        compose.mainClock.autoAdvance = false
        compose.setContent {
            AscendTheme {
                SystemBackground {
                    Box(Modifier.fillMaxSize()) {
                        WorkoutEditorScreen(vm, useLbs = false, onBack = {}, onAddExercise = {}, onOpenExercise = {}, onFinished = {}, onDeleted = {})
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.onRoot().captureRoboImage("build/screens/12_editor.png")

        // Finish: unticked sets are dropped, triceps (no completed sets) disappears.
        var result: Boolean? = null
        vm.finish { result = it }
        settle { result != null }
        assertEquals(true, result)
        val saved = runBlocking { repo.workout(id)!! }.toDomain()
        assertEquals(listOf("bench_press", "lateral_raise"), saved.exercises.map { it.exerciseId })
        assertEquals(5, saved.exercises.sumOf { it.sets.size })

        // The finished raid feeds the progress engine: bench e1RM PR over last session.
        val all = runBlocking { repo.allFinished() }.map { it.toDomain() }
        val p = ProgressEngine.compute(all, ExerciseCatalog.Default)
        assertEquals(1, p.prs.count { it.exerciseId == "bench_press" })
        assertEquals(3 + 3.0, p.muscle(Muscle.CHEST).totalSets, 1e-9)
        assertTrue(runBlocking { repo.workout(id) }!!.workout.endedAt != null)
    }

    @Test fun emptyWorkoutIsDiscardedOnFinish() {
        val id = runBlocking { repo.startWorkout("Empty", listOf("bench_press")) }
        val finished = runBlocking { repo.finishWorkout(id) }
        assertEquals(false, finished)
        assertNull(runBlocking { repo.workout(id) })
    }

    @Test fun backupRoundTrip() {
        runBlocking {
            repo.saveProfile(DemoData.profile)
            logPreviousPush()
            val json = repo.exportJson()
            repo.importJson(json)
            assertEquals(1, repo.allFinished().size)
            assertEquals(DemoData.profile.hunterId, repo.getProfile()!!.hunterId)
        }
    }
}
