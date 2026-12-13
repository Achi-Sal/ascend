package com.ascend.fitness.domain

import com.ascend.fitness.domain.TestData.DAY
import com.ascend.fitness.domain.TestData.ex
import com.ascend.fitness.domain.TestData.sets
import com.ascend.fitness.domain.TestData.workout
import com.ascend.fitness.domain.TestData.zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReminderEngineTest {
    private val catalog = ExerciseCatalog.Default
    private val friday = LocalDate.of(2026, 12, 11)

    private fun at(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun input(
        now: Long,
        workouts: List<Workout> = TestData.history(),
        quest: QuestRecord? = null,
        questProgress: Double = 0.0,
        ledger: Map<String, Long> = emptyMap(),
        reminderHour: Int = 18,
        toggles: ReminderToggles = ReminderToggles(),
    ) = ReminderInput(
        now = now, zone = zone, hunterName = "Ash",
        progress = ProgressEngine.compute(workouts, catalog, now = now, zone = zone),
        workouts = workouts, quest = quest, questProgress = questProgress, catalog = catalog,
        equipment = Equipment.entries.toSet(), weeklyTarget = 10, reminderHour = reminderHour,
        toggles = toggles, ledger = ledger,
    )

    private fun todaysQuest(date: LocalDate = friday, done: Boolean = false) =
        QuestRecord(date, Muscle.HAMSTRINGS, "romanian_deadlift", 3, done, 60)

    @Test fun silentDuringQuietHours() {
        assertTrue(ReminderEngine.due(input(at(friday, 23), quest = todaysQuest())).isEmpty())
        assertTrue(ReminderEngine.due(input(at(friday, 7, 30), quest = todaysQuest())).isEmpty())
    }

    @Test fun waitsForTheChosenReminderHour() {
        assertTrue(ReminderEngine.due(input(at(friday, 12), quest = todaysQuest())).isEmpty())
        val early = ReminderEngine.due(input(at(friday, 12), quest = todaysQuest(), reminderHour = 9))
        assertTrue(early.any { it.kind == NoteKind.QUEST })
    }

    @Test fun dailyQuestReminderOncePerDayAndOnlyIfOpen() {
        val notes = ReminderEngine.due(input(at(friday, 18, 30), quest = todaysQuest(), questProgress = 1.0))
        val q = notes.single { it.kind == NoteKind.QUEST }
        assertEquals("quest:2026-12-11", q.key)
        assertTrue(q.title.contains("Hamstrings"))
        assertTrue(q.body, q.body.contains("1/3 done") && q.body.contains("+60 XP") && q.body.contains("Romanian"))

        val again = ReminderEngine.due(input(at(friday, 19), quest = todaysQuest(), ledger = mapOf(q.key to at(friday, 18, 30))))
        assertTrue(again.none { it.kind == NoteKind.QUEST })

        val done = ReminderEngine.due(input(at(friday, 19), quest = todaysQuest(done = true)))
        assertTrue(done.none { it.kind == NoteKind.QUEST })

        val off = ReminderEngine.due(input(at(friday, 19), quest = todaysQuest(), toggles = ReminderToggles(quest = false)))
        assertTrue(off.none { it.kind == NoteKind.QUEST })
    }

    @Test fun neglectedMusclesWithASuggestion() {
        // History has no hamstring, calf or rear-delt work; last raid was Wednesday.
        val notes = ReminderEngine.due(input(at(friday, 18)))
        val n = notes.single { it.kind == NoteKind.TRAINING }
        assertTrue(n.key.startsWith("neglect:"))
        assertEquals(NoteTarget.INSIGHT, n.target)
        assertTrue(n.title, n.title.contains("eglected"))
        assertTrue(n.body, n.body.contains("never trained") && n.body.contains("Suggested:"))
        assertTrue("records the day so only one training reminder goes out", "train:2026-12-11" in n.record)
        assertTrue(n.record.count { it.startsWith("neglect:") } in 1..3)
    }

    @Test fun oneTrainingReminderPerDayAndNeglectRealertsAfterFourDays() {
        val first = ReminderEngine.due(input(at(friday, 18))).single { it.kind == NoteKind.TRAINING }
        val sentDay = mapOf("train:2026-12-11" to at(friday, 18))
        assertTrue(ReminderEngine.due(input(at(friday, 20), ledger = sentDay)).none { it.kind == NoteKind.TRAINING })

        // Next day: the same muscles stay quiet (sent < 4 days ago); after 4 days they come back.
        val saturday = friday.plusDays(1)
        val recent = first.record.associateWith { at(friday, 18) }
        val sat = ReminderEngine.due(input(at(saturday, 18), ledger = recent))
        assertTrue(sat.none { it.key == first.key })
        val later = ReminderEngine.due(input(at(friday, 18) + 5 * DAY, ledger = recent))
        assertTrue(later.any { it.kind == NoteKind.TRAINING })
    }

    @Test fun noTrainingReminderOnADayYouTrained() {
        val ws = TestData.history() + workout(0.1, "today", ex("bench_press", sets(3, 80.0, 8)))
        val notes = ReminderEngine.due(input(at(friday, 18) + 3_600_000, workouts = ws, quest = todaysQuest()))
        assertTrue(notes.none { it.kind == NoteKind.TRAINING })
        assertTrue(notes.any { it.kind == NoteKind.QUEST })
    }

    @Test fun streakInDangerOnTheWeekend() {
        // Only one raid so far this week (Monday's), with a long streak behind it.
        val monday = friday.minusDays(4)
        val ws = TestData.history().filter {
            val d = java.time.Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate()
            d.isBefore(monday.plusDays(1))
        }
        val saturday = friday.plusDays(1)
        val notes = ReminderEngine.due(input(at(saturday, 18), workouts = ws))
        val n = notes.single { it.kind == NoteKind.TRAINING }
        assertTrue(n.key, n.key.startsWith("streak:"))
        assertTrue(n.body, n.body.contains("1 more raid") && n.body.contains("-week streak"))
        assertEquals(NoteTarget.TRAIN, n.target)
    }

    @Test fun comebackStagesAfterInactivity() {
        val ws = TestData.history().filter { it.startedAt <= at(friday, 18) - 7 * DAY }
        val now = at(friday, 18)
        val n = ReminderEngine.due(input(now, workouts = ws)).single { it.kind == NoteKind.TRAINING }
        assertTrue(n.key, n.key.startsWith("inactive:") && n.key.endsWith(":7"))
        assertTrue(n.title.contains("A week without a raid"))

        // Once that stage was sent, the next day's reminder is a different one, not a repeat.
        val next = ReminderEngine.due(input(now + DAY, workouts = ws, ledger = n.record.associateWith { now }))
            .single { it.kind == NoteKind.TRAINING }
        assertTrue(next.key, !next.key.startsWith("inactive:") || !next.key.endsWith(":7"))
    }

    @Test fun nearRankUpWhenOnlyAFewSetsAway() {
        // 22 chest sets = 220 XP: two sets short of D (240). Few raids, so untrained muscles aren't nagged yet.
        val ws = listOf(
            workout(2.0, "Push", ex("bench_press", sets(6, 70.0, 8))),
            workout(1.5, "Push", ex("bench_press", sets(6, 70.0, 8))),
            workout(1.0, "Push", ex("bench_press", sets(5, 70.0, 8))),
            workout(0.8, "Push", ex("bench_press", sets(5, 70.0, 8))),
        ).map { it.copy(startedAt = it.startedAt - DAY, endedAt = it.endedAt!! - DAY) }
        val n = ReminderEngine.due(input(at(friday, 18), workouts = ws)).single { it.kind == NoteKind.TRAINING }
        assertEquals("tier:CHEST:D", n.key)
        assertTrue(n.title, n.title.contains("2 hard sets") && n.title.contains("D-Tier"))
        assertEquals(NoteTarget.RANKS, n.target)
    }

    @Test fun mondayWeeklyReport() {
        val monday = friday.plusDays(3)
        val ws = TestData.history()
        assertNull(ReminderEngine.due(input(at(monday, 8, 30), workouts = ws)).firstOrNull { it.kind == NoteKind.WEEKLY })
        val n = ReminderEngine.due(input(at(monday, 9, 30), workouts = ws)).single { it.kind == NoteKind.WEEKLY }
        assertEquals("weekly:2026-12-14", n.key)
        assertTrue(n.body, n.body.contains("2 raids"))
        val missed = n.lines.single { it.startsWith("Missed:") }
        assertTrue(missed, missed.contains("Hamstrings") && missed.contains("Calves"))
        assertNotNull(n.lines.firstOrNull { it.startsWith("Week streak") })
        val again = ReminderEngine.due(input(at(monday, 10), workouts = ws, ledger = mapOf(n.key to at(monday, 9, 30))))
        assertTrue(again.none { it.kind == NoteKind.WEEKLY })
    }

    @Test fun newUsersGetNoTrainingNags() {
        assertTrue(ReminderEngine.due(input(at(friday, 18), workouts = emptyList())).isEmpty())
    }

    @Test fun ledgerPruning() {
        val now = at(friday, 18)
        val pruned = ReminderEngine.prune(mapOf("old" to now - 90 * DAY, "new" to now - DAY), now)
        assertEquals(setOf("new"), pruned.keys)
    }
}
