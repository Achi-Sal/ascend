package com.ascend.fitness.domain

import com.ascend.fitness.domain.TestData.DAY
import com.ascend.fitness.domain.TestData.ex
import com.ascend.fitness.domain.TestData.now
import com.ascend.fitness.domain.TestData.sets
import com.ascend.fitness.domain.TestData.workout
import com.ascend.fitness.domain.TestData.zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressEngineTest {
    private val catalog = ExerciseCatalog.Default
    private fun compute(ws: List<Workout>, quests: List<QuestRecord> = emptyList()) =
        ProgressEngine.compute(ws, catalog, quests, now = now, zone = zone)

    @Test fun fractionalSetCounting() {
        // Bench press: chest primary, front delts + triceps secondary.
        val w = workout(1.0, "x", ex("bench_press", sets(4, 80.0, 8)))
        val stim = ProgressEngine.muscleStimulus(w, catalog)
        assertEquals(4.0, stim[Muscle.CHEST]!!, 1e-9)
        assertEquals(2.0, stim[Muscle.TRICEPS]!!, 1e-9)
        assertEquals(2.0, stim[Muscle.FRONT_DELTS]!!, 1e-9)
        assertNull(stim[Muscle.LATS])
    }

    @Test fun warmupsAndUncompletedSetsDoNotCount() {
        val sets = listOf(
            LoggedSet(weightKg = 40.0, reps = 10, warmup = true),
            LoggedSet(weightKg = 80.0, reps = 8, completed = false),
            LoggedSet(weightKg = 80.0, reps = 8),
        )
        val w = workout(1.0, "x", ex("bench_press", sets))
        assertEquals(1.0, ProgressEngine.muscleStimulus(w, catalog)[Muscle.CHEST]!!, 1e-9)
    }

    @Test fun lowEffortSetsCountPartially() {
        val b = catalog["bench_press"]!!
        assertEquals(1.0, ProgressEngine.setStimulus(b, LoggedSet(80.0, 8, rpe = 8.0)), 1e-9)
        assertEquals(0.5, ProgressEngine.setStimulus(b, LoggedSet(80.0, 8, rpe = 5.5)), 1e-9)
        assertEquals(0.25, ProgressEngine.setStimulus(b, LoggedSet(80.0, 8, rpe = 3.0)), 1e-9)
        assertEquals(0.5, ProgressEngine.setStimulus(b, LoggedSet(20.0, 40)), 1e-9)
        assertEquals(0.0, ProgressEngine.setStimulus(catalog["run"]!!, LoggedSet(durationSec = 1800, distanceM = 5000.0)), 1e-9)
    }

    @Test fun epleyOnlyForOneToTwelveReps() {
        assertEquals(100.0, ProgressEngine.e1rm(100.0, 1)!!, 1e-9)
        assertEquals(100.0 * (1 + 10 / 30.0), ProgressEngine.e1rm(100.0, 10)!!, 1e-9)
        assertNull(ProgressEngine.e1rm(100.0, 13))
        assertNull(ProgressEngine.e1rm(0.0, 5))
    }

    @Test fun xpTiersAndLevels() {
        assertEquals(Tier.UNRANKED, Tier.forXp(0.0))
        assertEquals(Tier.E, Tier.forXp(5.0))
        assertEquals(Tier.D, Tier.forXp(240.0))
        assertEquals(Tier.SS, Tier.forXp(1e6))
        assertEquals(1, Leveling.levelFor(0))
        for (l in 1..90) {
            assertEquals(l, Leveling.levelFor(Leveling.xpToReach(l)))
            assertEquals(l, Leveling.levelFor(Leveling.xpToReach(l + 1) - 1))
        }
        assertEquals(HunterRank.E, HunterRank.forLevel(1))
        assertEquals(HunterRank.S, HunterRank.forLevel(60))
    }

    @Test fun muscleXpFollowsSets() {
        val p = compute(listOf(workout(1.0, "x", ex("bench_press", sets(3, 80.0, 8)))))
        // 3 sets × 10 XP; first exposure is the PR baseline, so no bonus.
        assertEquals(30.0, p.muscle(Muscle.CHEST).xp, 1e-9)
        assertEquals(15.0, p.muscle(Muscle.TRICEPS).xp, 1e-9)
        // Total = 25 workout bonus + 30 chest + 15 triceps + 15 front delts.
        assertEquals(85L, p.totalXp)
    }

    @Test fun prDetectionAwardsBonus() {
        val ws = listOf(
            workout(8.0, "a", ex("bench_press", sets(1, 80.0, 8))),
            workout(4.0, "b", ex("bench_press", sets(1, 85.0, 8))),
            workout(1.0, "c", ex("bench_press", sets(1, 82.5, 8))),
        )
        val p = compute(ws)
        assertEquals(1, p.prs.size)
        assertEquals(ws[1].id, p.prs.single().workoutId)
        assertEquals(PrKind.E1RM, p.prs.single().kind)
        assertEquals(3 * 10.0 + ProgressEngine.PR_BONUS_XP, p.muscle(Muscle.CHEST).xp, 1e-9)
    }

    @Test fun neglectAndStatus() {
        val p = compute(TestData.history())
        // Never trained directly or indirectly in the sample split.
        assertEquals(TrainingStatus.NEGLECTED, p.muscle(Muscle.CALVES).status)
        assertTrue(Muscle.CALVES in p.neglected.map { it.muscle })
        // Chest is trained every week.
        assertTrue(p.muscle(Muscle.CHEST).status != TrainingStatus.NEGLECTED)
        // Hamstrings: squat/leg press don't count them (Kubo 2019) → never trained.
        assertEquals(0.0, p.muscle(Muscle.HAMSTRINGS).totalSets, 1e-9)
    }

    @Test fun recoveringAfterHeavySession() {
        val p = compute(listOf(workout(0.5, "x", ex("back_squat", sets(4, 100.0, 5)))))
        assertTrue(p.muscle(Muscle.QUADS).recovering)
        val later = compute(listOf(workout(3.0, "x", ex("back_squat", sets(4, 100.0, 5)))))
        assertTrue(!later.muscle(Muscle.QUADS).recovering)
    }

    @Test fun weekStreakNeedsTwoWorkoutsPerWeek() {
        // now = Friday. Two workouts in each of the last three Monday-weeks, one the week before.
        val ws = listOf(1.0, 3.0, 8.0, 10.0, 15.0, 17.0, 23.0).map { workout(it, "x", ex("bench_press", sets(1, 60.0, 10))) }
        assertEquals(3, compute(ws).weekStreak)
    }

    @Test fun questsAddXpAndWillpower() {
        val base = compute(emptyList())
        val p = compute(emptyList(), listOf(TestData.quest(0, true), TestData.quest(1, false)))
        assertEquals(60L, p.totalXp - base.totalXp)
        assertEquals(base.stats.wil + 1, p.stats.wil)
    }

    @Test fun rewardReportsTierUps() {
        val history = TestData.history()
        val before = compute(history.dropLast(1))
        val after = compute(history)
        val r = ProgressEngine.reward(history.last(), before, after, catalog)
        assertEquals(after.totalXp - before.totalXp, r.xp)
        assertTrue(r.muscleSets.isNotEmpty())
        r.tierUps.forEach { (_, a, b) -> assertTrue(b > a) }
    }

    @Test fun unfinishedWorkoutsAreIgnored() {
        val w = workout(0.1, "x", ex("bench_press", sets(3, 80.0, 8))).copy(endedAt = null)
        assertEquals(0L, compute(listOf(w)).totalXp)
        assertEquals(0, (now - DAY).let { compute(listOf(w)).totalWorkouts })
    }
}
