package com.ascend.fitness.notify

import com.ascend.fitness.domain.ExerciseCatalog
import com.ascend.fitness.domain.Note
import com.ascend.fitness.domain.NoteKind
import com.ascend.fitness.domain.NoteTarget
import com.ascend.fitness.domain.PrKind
import com.ascend.fitness.domain.ProgressEngine
import com.ascend.fitness.domain.QuestRecord
import com.ascend.fitness.domain.Workout
import com.ascend.fitness.ui.Fmt

/** The System's announcements: one bundled message per cleared raid, and quest completion. */
object SystemNotes {
    fun raidCleared(workout: Workout, reward: ProgressEngine.Reward, catalog: ExerciseCatalog, useLbs: Boolean): Note {
        val lines = ArrayList<String>()
        lines += "+${Fmt.xp(reward.xp)} XP · ${workout.name}"
        if (reward.levelAfter > reward.levelBefore) lines += "Level up: Lv. ${reward.levelBefore} → Lv. ${reward.levelAfter}"
        if (reward.rankAfter != reward.rankBefore) lines += "Hunter rank: ${reward.rankBefore.label} → ${reward.rankAfter.label}"
        reward.tierUps.forEach { (m, _, to) -> lines += "${m.displayName} promoted to ${to.label}-Tier (${to.title})" }
        reward.prs.forEach { pr ->
            val name = catalog[pr.exerciseId]?.name ?: pr.exerciseId
            lines += "New record: $name " + when (pr.kind) {
                PrKind.E1RM -> "(e1RM ${Fmt.weight(pr.value, useLbs)})"
                PrKind.REPS -> "(${pr.value.toInt()} reps)"
                PrKind.DURATION -> "(${Fmt.duration(pr.value.toInt())})"
            }
        }
        val title = when {
            reward.rankAfter != reward.rankBefore -> "[SYSTEM] Rank up! You are now ${reward.rankAfter.designation}"
            reward.levelAfter > reward.levelBefore -> "[SYSTEM] Level up! Lv. ${reward.levelAfter}"
            else -> "[SYSTEM] Raid cleared"
        }
        val extras = buildList {
            if (reward.tierUps.isNotEmpty()) add("${reward.tierUps.size} tier up" + if (reward.tierUps.size > 1) "s" else "")
            if (reward.prs.isNotEmpty()) add("${reward.prs.size} new record" + if (reward.prs.size > 1) "s" else "")
        }
        val body = (listOf("+${Fmt.xp(reward.xp)} XP") + extras).joinToString(" · ")
        return Note(NoteKind.SYSTEM, "raid:${workout.id}", title, body, lines, NoteTarget.STATUS)
    }

    fun questComplete(q: QuestRecord): Note = Note(
        NoteKind.SYSTEM, "questdone:${q.date}", "[SYSTEM] Daily Quest complete",
        "${q.muscle.displayName} strengthened. Reward: +${q.xpReward} XP.", target = NoteTarget.STATUS,
    )
}
