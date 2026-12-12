package com.ascend.fitness.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.MuscleProgress
import com.ascend.fitness.domain.Region
import com.ascend.fitness.domain.Tier
import com.ascend.fitness.domain.TrainingStatus
import com.ascend.fitness.ui.AppState
import com.ascend.fitness.ui.Fmt
import com.ascend.fitness.ui.components.KeyValue
import com.ascend.fitness.ui.components.RankBadge
import com.ascend.fitness.ui.components.StatusTag
import com.ascend.fitness.ui.components.SystemBar
import com.ascend.fitness.ui.components.SystemChip
import com.ascend.fitness.ui.components.SystemHeader
import com.ascend.fitness.ui.components.SystemLabel
import com.ascend.fitness.ui.components.SystemPanel
import com.ascend.fitness.ui.theme.Sys

@Composable
fun RanksScreen(state: AppState, onOpenMuscle: (Muscle) -> Unit) {
    var weekly by rememberSaveable { mutableStateOf(false) }
    val mp = state.progress.muscles
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SystemHeader(
                "Ranks", padH = 0.dp,
                subtitle = if (weekly) "Coloured by this week's volume vs the ${state.weeklyTarget}-set target"
                else "Each muscle's tier, earned through accumulated hard sets",
            )
        }
        item {
            SystemPanel(Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SystemChip("Rank", !weekly, { weekly = false })
                    SystemChip("This week", weekly, { weekly = true })
                    Spacer(Modifier.weight(1f))
                    SystemLabel("Tap a muscle", Modifier.align(Alignment.CenterVertically))
                }
                Spacer(Modifier.height(10.dp))
                DualBody(
                    fill = if (weekly) weeklyFill(mp) else rankFill(mp),
                    glow = { m -> if (weekly) 0f else tierGlow(mp.getValue(m).tier) },
                    onTap = onOpenMuscle,
                )
                Spacer(Modifier.height(12.dp))
                if (weekly) {
                    Flow { TrainingStatus.entries.forEach { StatusTag(it.label, statusColor(it)) } }
                } else {
                    Row(Modifier.fillMaxWidth()) {
                        Tier.entries.drop(1).forEach { t ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                RankBadge(t.label, tierColor(t), 30.dp)
                                val xp = if (t.minXp >= 1000) "${t.minXp / 1000.0}k".replace(".0k", "k") else t.minXp.toString()
                                Text("$xp XP", style = MaterialTheme.typography.labelSmall, color = Sys.TextMute, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "1 hard set = 10 XP for each primary muscle, 5 XP for each secondary (fractional set counting). PRs add 20 XP.",
                        style = MaterialTheme.typography.bodySmall, color = Sys.TextMute,
                    )
                }
            }
        }
        Region.entries.forEach { region ->
            item {
                SystemLabel(region.label, Modifier.padding(top = 4.dp), color = Sys.CyanSoft)
            }
            items(Muscle.entries.filter { it.region == region }, key = { it.name }) { m ->
                MuscleRow(mp.getValue(m), state.weeklyTarget) { onOpenMuscle(m) }
            }
        }
    }
}

@Composable
fun MuscleRow(p: MuscleProgress, target: Int, onClick: () -> Unit) {
    SystemPanel(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp), accent = if (p.tier == Tier.UNRANKED) Sys.Line else tierColor(p.tier).copy(alpha = 0.8f), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RankBadge(p.tier.label, if (p.tier == Tier.UNRANKED) Sys.TextMute else tierColor(p.tier), 38.dp, pulse = p.tier >= Tier.S)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.muscle.displayName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    StatusTag(p.status.label, statusColor(p.status))
                }
                Spacer(Modifier.height(4.dp))
                SystemBar(p.progressToNext, height = 5.dp, color = if (p.tier == Tier.UNRANKED) Sys.Cyan else tierColor(p.tier))
                Spacer(Modifier.height(3.dp))
                Row {
                    val next = p.tier.next
                    Text(
                        if (next != null) "${p.xp.toInt()} / ${next.minXp} XP → ${next.label}" else "${p.xp.toInt()} XP · max tier",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.weight(1f))
                    Text("${Fmt.sets(p.weeklySets)}/$target sets this wk", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun MuscleDetailScreen(
    state: AppState,
    muscle: Muscle,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
) {
    val p = state.progress.muscle(muscle)
    val color = if (p.tier == Tier.UNRANKED) Sys.TextMute else tierColor(p.tier)
    val usage = state.workouts.flatMap { it.exercises }
        .mapNotNull { le -> state.catalog[le.exerciseId]?.takeIf { muscle in it.muscles }?.let { it to le.sets.count { s -> s.completed && !s.warmup } } }
        .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
        .entries.sortedByDescending { it.value }.take(6)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { SystemHeader(muscle.displayName, subtitle = muscle.anatomy, padH = 0.dp, leading = { BackButton(onBack) }) }
        item {
            SystemPanel(Modifier.fillMaxWidth(), accent = color) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RankBadge(p.tier.label, color, 72.dp, pulse = true)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (p.tier == Tier.UNRANKED) "Unranked" else "${p.tier.label}-Tier · ${p.tier.title}", style = MaterialTheme.typography.headlineSmall)
                        Text("${p.xp.toInt()} XP · ${Fmt.sets(p.totalSets)} lifetime hard sets", style = MaterialTheme.typography.bodyMedium, color = Sys.TextDim)
                        Spacer(Modifier.height(6.dp))
                        SystemBar(p.progressToNext, color = color)
                        p.tier.next?.let {
                            Text("${(it.minXp - p.xp).coerceAtLeast(0.0).toInt()} XP to ${it.label}-Tier (~${((it.minXp - p.xp) / 10).coerceAtLeast(0.0).toInt()} hard sets)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "This week") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    KeyValue("Hard sets", "${Fmt.sets(p.weeklySets)} / ${state.weeklyTarget}")
                    KeyValue("Sessions", p.sessionsThisWeek.toString())
                    KeyValue("Last trained", Fmt.ago(p.lastTrainedAt, state.now))
                }
                Spacer(Modifier.height(8.dp))
                SystemBar((p.weeklySets / state.weeklyTarget).toFloat(), color = statusColor(p.status))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusTag(p.status.label, statusColor(p.status))
                    if (p.recovering) StatusTag("Recovering (<48h)", Sys.CyanSoft)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Evidence base: about ${state.weeklyTarget}+ hard sets per muscle per week, spread over at least two sessions, maximises growth. Gains keep rising at higher volumes, with diminishing returns.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Location") {
                DualBody(
                    Modifier.padding(horizontal = 40.dp),
                    fill = { m -> if (m == muscle) color.takeIf { p.tier != Tier.UNRANKED } ?: Sys.Cyan else Color(0xFF1C2A42) },
                    highlight = setOf(muscle),
                )
            }
        }
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Best exercises · evidence-ranked") {
                state.catalog.bestFor(muscle).take(7).forEachIndexed { i, ex ->
                    Column(Modifier.fillMaxWidth().clickable { onOpenExercise(ex.id) }.padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}.", style = MaterialTheme.typography.titleSmall, color = Sys.CyanSoft, modifier = Modifier.width(24.dp))
                            Text(ex.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Stars(ex.rating)
                        }
                        if (ex.note != null) {
                            Text(ex.note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 24.dp))
                        }
                    }
                }
            }
        }
        if (usage.isNotEmpty()) {
            item {
                SystemPanel(Modifier.fillMaxWidth(), title = "Your exercises") {
                    usage.forEach { (ex, sets) ->
                        Row(Modifier.fillMaxWidth().clickable { onOpenExercise(ex.id) }.padding(vertical = 5.dp)) {
                            Text(ex.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(if (muscle in ex.primary) "primary" else "secondary", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.width(10.dp))
                            Text("$sets sets", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }
}
