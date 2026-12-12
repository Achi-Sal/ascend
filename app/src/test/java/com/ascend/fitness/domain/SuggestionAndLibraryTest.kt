package com.ascend.fitness.domain

import com.ascend.fitness.domain.TestData.ex
import com.ascend.fitness.domain.TestData.now
import com.ascend.fitness.domain.TestData.sets
import com.ascend.fitness.domain.TestData.workout
import com.ascend.fitness.domain.TestData.zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SuggestionAndLibraryTest {
    private val catalog = ExerciseCatalog.Default

    @Test fun libraryIdsUniqueAndRolesConsistent() {
        val ids = ExerciseLibrary.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        for (e in ExerciseLibrary.all) {
            assertTrue("${e.id} lists a muscle as both primary and secondary", e.primary.intersect(e.secondary.toSet()).isEmpty())
            assertTrue("${e.id} rating out of range", e.rating in 1..5)
            if (e.equipment != Equipment.CARDIO) assertTrue("${e.id} has no primary muscle", e.primary.isNotEmpty())
        }
    }

    @Test fun everyMuscleHasSeveralDirectExercises() {
        for (m in Muscle.entries) {
            val n = catalog.bestFor(m).size
            assertTrue("$m has only $n primary exercises", n >= 3)
        }
    }

    @Test fun researchBackedMappings() {
        // Kubo 2019: squats do not train the hamstrings.
        assertFalse(Muscle.HAMSTRINGS in catalog["back_squat"]!!.muscles)
        // Youdas 2010: chin-ups recruit biceps more than pull-ups.
        assertTrue(Muscle.BICEPS in catalog["chin_up"]!!.primary)
        assertTrue(Muscle.BICEPS in catalog["pull_up"]!!.secondary)
        // Maeo 2021 / 2023: long-length variants rated at least as high.
        assertTrue(catalog["seated_leg_curl"]!!.rating >= catalog["lying_leg_curl"]!!.rating)
        assertTrue(catalog["overhead_triceps_ext"]!!.rating >= catalog["triceps_pushdown"]!!.rating)
    }

    private fun suggestFor(ws: List<Workout>, equipment: Set<Equipment> = Equipment.entries.toSet()): Suggestions {
        val p = ProgressEngine.compute(ws, catalog, now = now, zone = zone)
        return SuggestionEngine.suggest(p, ws, catalog, equipment, 10, now)
    }

    @Test fun flagsNeglectedMusclesAndQuadHamImbalance() {
        val s = suggestFor(TestData.history())
        val critical = s.insights.filter { it.severity == Severity.CRITICAL }
        assertTrue(critical.isNotEmpty())
        assertTrue(critical.flatMap { it.muscles }.containsAll(listOf(Muscle.HAMSTRINGS, Muscle.CALVES)))
        assertTrue(s.insights.any { it.title.contains("Hamstring", true) || Muscle.HAMSTRINGS in it.muscles })
    }

    @Test fun planTargetsNeglectedAndSkipsRecovering() {
        val ws = TestData.history() + workout(0.2, "today", ex("back_squat", sets(5, 100.0, 5)))
        val s = suggestFor(ws)
        assertTrue(s.plan.isNotEmpty())
        assertFalse("quads were trained hard today", s.plan.any { it.muscle == Muscle.QUADS })
        assertTrue(s.plan.any { it.muscle in listOf(Muscle.HAMSTRINGS, Muscle.CALVES, Muscle.REAR_DELTS, Muscle.ADDUCTORS, Muscle.OBLIQUES) })
    }

    @Test fun planRespectsEquipment() {
        val home = setOf(Equipment.BODYWEIGHT, Equipment.DUMBBELL)
        val s = suggestFor(TestData.history(), home)
        assertTrue(s.plan.isNotEmpty())
        s.plan.forEach { assertTrue("${it.exercise.id} needs ${it.exercise.equipment}", it.exercise.equipment in home) }
    }

    @Test fun overloadSuggestsProgress() {
        val s = suggestFor(TestData.history())
        val bench = s.overload.firstOrNull { it.exercise.id == "bench_press" }
        assertTrue(bench != null)
        assertTrue(bench!!.nextWeightKg > bench.lastWeightKg || bench.nextReps > bench.lastReps)
    }

    @Test fun dailyQuestIsForAWeakMuscle() {
        val ws = TestData.history()
        val p = ProgressEngine.compute(ws, catalog, now = now, zone = zone)
        val q = SuggestionEngine.dailyQuest(LocalDate.of(2026, 12, 11), p, catalog, Equipment.entries.toSet(), emptySet(), 10)
        assertTrue(p.muscle(q.muscle).status in listOf(TrainingStatus.NEGLECTED, TrainingStatus.LOW, TrainingStatus.BUILDING))
        assertTrue(q.muscle in catalog[q.exerciseId]!!.primary)
    }

    @Test fun emptyHistoryDoesNotCrash() {
        val s = suggestFor(emptyList())
        assertTrue(s.plan.isNotEmpty())
        assertTrue(s.overload.isEmpty())
    }
}
