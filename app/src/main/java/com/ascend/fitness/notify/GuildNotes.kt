package com.ascend.fitness.notify

import com.ascend.fitness.data.friends.FriendRequest
import com.ascend.fitness.data.friends.HunterSnapshot
import com.ascend.fitness.data.friends.RemoteHunter
import com.ascend.fitness.domain.Note
import com.ascend.fitness.domain.NoteKind
import com.ascend.fitness.domain.NoteTarget
import java.util.Locale

/**
 * Turns two guild syncs into notifications: new friend requests, accepted requests,
 * friends levelling up or ranking up, and leaderboard passes. Pure, so it is unit-tested.
 */
object GuildNotes {
    data class Memory(
        /** Ids of incoming requests already announced. */
        val seen: Set<String> = emptySet(),
        /** Requests we sent and are waiting on: uid → name. */
        val outgoing: Map<String, String> = emptyMap(),
        /** Friends with more total XP than us at the last sync. */
        val ahead: Set<String> = emptySet(),
        /** False until the first sync, so the first one doesn't announce every existing pass. */
        val primed: Boolean = false,
    )

    data class Result(val notes: List<Note>, val memory: Memory)

    fun diff(
        memory: Memory,
        me: HunterSnapshot?,
        previous: Map<String, HunterSnapshot>,
        friends: List<RemoteHunter>,
        incoming: List<FriendRequest>,
        outgoing: List<FriendRequest>,
    ): Result {
        val notes = ArrayList<Note>()

        val fresh = incoming.filter { it.id !in memory.seen }
        if (fresh.size == 1) {
            val r = fresh.single()
            notes += Note(
                NoteKind.GUILD_REQUEST, "guild:req:${r.id}", "[GUILD] Friend request",
                "${r.fromName} (${r.fromHunterId}) wants to join your guild.", target = NoteTarget.GUILD,
            )
        } else if (fresh.size > 1) {
            notes += Note(
                NoteKind.GUILD_REQUEST, "guild:req:batch", "[GUILD] ${fresh.size} friend requests",
                fresh.joinToString(", ") { it.fromName } + " want to join your guild.",
                lines = fresh.map { "${it.fromName} (${it.fromHunterId})" }, target = NoteTarget.GUILD,
            )
        }

        val lines = ArrayList<String>()
        for (f in friends) {
            val prev = previous[f.uid]
            val s = f.snapshot
            if (prev == null) {
                if (f.uid in memory.outgoing) lines += "${s.name} accepted your friend request"
                continue
            }
            when {
                s.rank != prev.rank -> lines += "${s.name} reached ${s.rank.label}-Rank (Lv. ${s.level})"
                s.level > prev.level -> lines += "${s.name} reached Lv. ${s.level}"
            }
        }

        val ahead = if (me == null) memory.ahead else friends.filter { it.snapshot.totalXp > me.totalXp }.map { it.uid }.toSet()
        if (memory.primed && me != null) {
            val known = friends.filter { it.uid in previous }
            for (f in known) {
                val wasAhead = f.uid in memory.ahead
                val isAhead = f.uid in ahead
                if (!wasAhead && isAhead) {
                    lines += "${f.snapshot.name} passed you on the leaderboard (${xp(f.snapshot.totalXp - me.totalXp)} XP ahead)"
                } else if (wasAhead && !isAhead) {
                    lines += "You passed ${f.snapshot.name} on the leaderboard"
                }
            }
        }

        if (lines.size == 1) {
            notes += Note(NoteKind.GUILD_ACTIVITY, "guild:activity", "[GUILD] ${lines.single()}", lines.single().let(::nudge), target = NoteTarget.GUILD)
        } else if (lines.size > 1) {
            notes += Note(
                NoteKind.GUILD_ACTIVITY, "guild:activity", "[GUILD] Guild activity",
                lines.first() + " · +${lines.size - 1} more", lines = lines, target = NoteTarget.GUILD,
            )
        }

        val next = Memory(
            seen = incoming.map { it.id }.toSet(),
            // Still-pending requests only: accepted ones were just announced, declined ones are gone.
            outgoing = outgoing.associate { it.toUid to it.toName },
            ahead = ahead,
            primed = me != null || memory.primed,
        )
        return Result(notes, next)
    }

    private fun nudge(line: String): String = when {
        "passed you" in line -> "Clear a raid to take your place back."
        "You passed" in line -> "Keep the lead: your next raid widens the gap."
        "accepted" in line -> "Compare your ranks in the Guild."
        else -> "Your guild is getting stronger. Don't fall behind."
    }

    private fun xp(v: Long) = String.format(Locale.US, "%,d", v)
}
