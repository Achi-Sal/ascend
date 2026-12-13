package com.ascend.fitness.notify

import com.ascend.fitness.data.friends.FriendRequest
import com.ascend.fitness.data.friends.HunterSnapshot
import com.ascend.fitness.data.friends.RemoteHunter
import com.ascend.fitness.domain.ExerciseCatalog
import com.ascend.fitness.domain.HunterRank
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.NoteKind
import com.ascend.fitness.domain.PrEvent
import com.ascend.fitness.domain.PrKind
import com.ascend.fitness.domain.ProgressEngine
import com.ascend.fitness.domain.QuestRecord
import com.ascend.fitness.domain.Tier
import com.ascend.fitness.domain.Workout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NoteBuildersTest {
    private fun snap(name: String, level: Int, xp: Long) = HunterSnapshot(
        hunterId = "ID-$name", name = name, title = "Awakened", level = level, totalXp = xp,
        str = 1, agi = 1, vit = 1, end = 1, wil = 1, muscleXp = emptyMap(), totalWorkouts = 1, weekStreak = 0, updatedAt = 0,
    )

    private fun req(from: String, name: String) = FriendRequest("${from}_me", from, "me", name, "ID-$name", "Ash", "ID-Ash")

    private val me = snap("Ash", 20, 10_000)

    @Test fun announcesNewRequestsOnce() {
        val r = GuildNotes.diff(GuildNotes.Memory(), me, emptyMap(), emptyList(), listOf(req("u1", "Mira")), emptyList())
        val n = r.notes.single()
        assertEquals(NoteKind.GUILD_REQUEST, n.kind)
        assertTrue(n.body, n.body.contains("Mira"))
        val again = GuildNotes.diff(r.memory, me, emptyMap(), emptyList(), listOf(req("u1", "Mira")), emptyList())
        assertTrue(again.notes.isEmpty())
        val two = GuildNotes.diff(r.memory, me, emptyMap(), emptyList(), listOf(req("u1", "Mira"), req("u2", "Dax"), req("u3", "Kai")), emptyList())
        assertTrue(two.notes.single().title.contains("2 friend requests"))
    }

    @Test fun acceptedRequestLevelUpsAndPasses() {
        val mira = snap("Mira", 30, 9_000)
        val dax = snap("Dax", 10, 2_000)
        val memory = GuildNotes.Memory(outgoing = mapOf("u3" to "Kai"), ahead = emptySet(), primed = true)
        val previous = mapOf("u1" to mira, "u2" to dax)
        val friends = listOf(
            RemoteHunter("u1", mira.copy(level = 31, totalXp = 10_500)), // passes me
            RemoteHunter("u2", dax.copy(level = 10)),                      // nothing new
            RemoteHunter("u3", snap("Kai", 5, 500)),                       // accepted my request
        )
        val r = GuildNotes.diff(memory, me, previous, friends, emptyList(), emptyList())
        val n = r.notes.single()
        assertEquals(NoteKind.GUILD_ACTIVITY, n.kind)
        assertTrue(n.lines.toString(), n.lines.any { it == "Mira reached Lv. 31" })
        assertTrue(n.lines.any { it.startsWith("Mira passed you on the leaderboard") && it.contains("500 XP ahead") })
        assertTrue(n.lines.any { it == "Kai accepted your friend request" })
        assertEquals(setOf("u1"), r.memory.ahead)
        assertTrue("accepted requests are forgotten", r.memory.outgoing.isEmpty())

        // I train and pass Mira back.
        val r2 = GuildNotes.diff(r.memory, me.copy(totalXp = 11_000), friends.associate { it.uid to it.snapshot },
            listOf(RemoteHunter("u1", mira.copy(level = 31, totalXp = 10_500))), emptyList(), emptyList())
        assertEquals("[GUILD] You passed Mira on the leaderboard", r2.notes.single().title)
    }

    @Test fun rankUpAndFirstSyncIsQuiet() {
        val prev = snap("Mira", 44, 9_000)
        val now = prev.copy(level = 45)
        assertEquals(HunterRank.A, now.rank)
        val r = GuildNotes.diff(GuildNotes.Memory(), me, mapOf("u1" to prev), listOf(RemoteHunter("u1", now.copy(totalXp = 20_000))), emptyList(), emptyList())
        // Not primed: no "passed you" on the very first sync, but the rank-up still counts.
        assertEquals("[GUILD] Mira reached A-Rank (Lv. 45)", r.notes.single().title)
        assertTrue(r.memory.primed)
    }

    @Test fun raidAnnouncementBundlesEverything() {
        val w = Workout(7, "Push Day", 0, 3_600_000, emptyList())
        val reward = ProgressEngine.Reward(
            xp = 1_240, muscleSets = mapOf(Muscle.CHEST to 6.0),
            tierUps = listOf(Triple(Muscle.CHEST, Tier.C, Tier.B)),
            prs = listOf(PrEvent(7, "bench_press", PrKind.E1RM, 102.5, 100.0, 0)),
            levelBefore = 29, levelAfter = 30, rankBefore = HunterRank.C, rankAfter = HunterRank.B,
        )
        val n = SystemNotes.raidCleared(w, reward, ExerciseCatalog.Default, useLbs = false)
        assertEquals(NoteKind.SYSTEM, n.kind)
        assertEquals("[SYSTEM] Rank up! You are now B-Rank Hunter", n.title)
        assertEquals("+1,240 XP · 1 tier up · 1 new record", n.body)
        assertTrue(n.lines.contains("Level up: Lv. 29 → Lv. 30"))
        assertTrue(n.lines.contains("Chest promoted to B-Tier (Elite)"))
        assertTrue(n.lines.toString(), n.lines.contains("New record: Bench Press (Barbell) (e1RM 102.5 kg)"))

        val plain = SystemNotes.raidCleared(w, reward.copy(tierUps = emptyList(), prs = emptyList(), levelAfter = 29, rankAfter = HunterRank.C), ExerciseCatalog.Default, false)
        assertEquals("[SYSTEM] Raid cleared", plain.title)
        assertEquals("+1,240 XP", plain.body)
    }

    @Test fun questComplete() {
        val n = SystemNotes.questComplete(QuestRecord(LocalDate.of(2026, 12, 11), Muscle.CALVES, "standing_calf_raise", 3, true, 60))
        assertEquals("questdone:2026-12-11", n.key)
        assertTrue(n.body.contains("Calves") && n.body.contains("+60 XP"))
    }
}
