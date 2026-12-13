package com.ascend.fitness.ui.screens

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
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.QuestRecord
import com.ascend.fitness.domain.TrainingStatus
import com.ascend.fitness.ui.AppState
import com.ascend.fitness.ui.Fmt
import com.ascend.fitness.ui.components.GlowNumber
import com.ascend.fitness.ui.components.KeyValue
import com.ascend.fitness.ui.components.RankBadge
import com.ascend.fitness.ui.components.StatusTag
import com.ascend.fitness.ui.components.SystemBar
import com.ascend.fitness.ui.components.SystemButton
import com.ascend.fitness.ui.components.SystemHeader
import com.ascend.fitness.ui.components.SystemLabel
import com.ascend.fitness.ui.components.SystemPanel
import com.ascend.fitness.ui.theme.Sys

@Composable
fun StatusScreen(
    state: AppState,
    onStartWorkout: () -> Unit,
    onAcceptQuest: (QuestRecord) -> Unit,
    onOpenMuscle: (Muscle) -> Unit,
    onOpenRanks: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenInsight: () -> Unit,
    banner: (@Composable () -> Unit)? = null,
) {
    val p = state.progress
    val profile = state.profile ?: return
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SystemHeader("Status", subtitle = "Hunter System", padH = 0.dp) {
                IconButton(onClick = onOpenLibrary) { Icon(Icons.AutoMirrored.Filled.MenuBook, "Exercise library", tint = Sys.Cyan) }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, "Settings", tint = Sys.Cyan) }
            }
        }

        if (banner != null) item { banner() }

        // ── Hunter card ──
        item {
            SystemPanel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RankBadge(p.rank.label, Color(p.rank.argb), 68.dp, pulse = true)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(profile.name, style = MaterialTheme.typography.headlineMedium, maxLines = 1)
                        Text("« ${p.title} »", style = MaterialTheme.typography.titleSmall.copy(fontStyle = FontStyle.Italic), color = Sys.Gold)
                        Text("${p.rank.designation}  ·  ID ${profile.hunterId}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Column {
                        SystemLabel("Level")
                        GlowNumber(p.level.toString(), size = 46)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f).padding(bottom = 10.dp)) {
                        Row {
                            SystemLabel("Experience")
                            Spacer(Modifier.weight(1f))
                            Text("${Fmt.xp(p.xpIntoLevel)} / ${Fmt.xp(p.xpLevelSpan)} XP", style = MaterialTheme.typography.labelMedium, color = Sys.TextDim)
                        }
                        Spacer(Modifier.height(6.dp))
                        SystemBar(p.xpIntoLevel.toFloat() / p.xpLevelSpan.coerceAtLeast(1), height = 10.dp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    KeyValue("Raids", p.totalWorkouts.toString())
                    KeyValue("This week", p.workoutsThisWeek.toString())
                    KeyValue("Streak", "${p.weekStreak} wk")
                    KeyValue("Total XP", Fmt.xp(p.totalXp))
                }
            }
        }

        // ── Stats ──
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Stats") {
                val stats = p.stats.asList()
                val max = (stats.maxOf { it.second } + 10).toFloat()
                stats.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        row.forEach { (label, value) ->
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, style = MaterialTheme.typography.titleMedium, color = Sys.CyanSoft)
                                    Spacer(Modifier.weight(1f))
                                    Text(value.toString(), style = MaterialTheme.typography.titleLarge)
                                }
                                SystemBar(value / max, height = 4.dp)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "STR upper-body XP · AGI lower-body XP · VIT core + raids · END cardio + high-rep work · WIL active weeks + quests",
                    style = MaterialTheme.typography.bodySmall, color = Sys.TextMute,
                )
            }
        }

        // ── Daily quest ──
        state.quest?.let { q ->
            item {
                val ex = state.catalog[q.exerciseId]
                SystemPanel(Modifier.fillMaxWidth(), title = "Daily Quest", accent = Sys.Gold) {
                    Text("Strengthen your ${q.muscle.displayName}", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Complete ${q.targetSets} hard sets that train the ${q.muscle.displayName.lowercase()}. Suggested: ${ex?.name ?: q.exerciseId}.",
                        style = MaterialTheme.typography.bodyMedium, color = Sys.TextDim,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${Fmt.sets(state.questProgress.coerceAtMost(q.targetSets.toDouble()))} / ${q.targetSets} sets",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.weight(1f))
                        Text("REWARD +${q.xpReward} XP", style = MaterialTheme.typography.labelLarge, color = Sys.Gold)
                    }
                    Spacer(Modifier.height(6.dp))
                    SystemBar((state.questProgress / q.targetSets).toFloat(), color = Sys.Gold, secondary = Color(0xFFB45309))
                    Spacer(Modifier.height(10.dp))
                    if (q.completed) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, null, tint = Sys.Success)
                            Spacer(Modifier.width(6.dp))
                            Text("QUEST COMPLETE", style = MaterialTheme.typography.labelLarge, color = Sys.Success)
                        }
                    } else {
                        SystemButton("Accept quest", { onAcceptQuest(q) }, Modifier.fillMaxWidth(), accent = Sys.Gold, icon = Icons.Filled.Bolt)
                    }
                }
            }
        }

        // ── Warnings: untrained muscles ──
        item {
            val neglected = p.muscles.values.filter { it.status == TrainingStatus.NEGLECTED }
            val low = p.muscles.values.filter { it.status == TrainingStatus.LOW }
            if (neglected.isEmpty() && low.isEmpty() && p.totalWorkouts > 0) {
                SystemPanel(Modifier.fillMaxWidth(), title = "Coverage", accent = Sys.Success) {
                    Text("All 18 muscle groups were trained in the last 10 days.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                SystemPanel(Modifier.fillMaxWidth(), title = "Warning", accent = Sys.Danger, onClick = onOpenInsight) {
                    Text(
                        if (p.totalWorkouts == 0) "No training data. Every muscle group is untrained."
                        else "Untrained muscle groups detected",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (neglected.isNotEmpty()) {
                        SystemLabel("Neglected · 10+ days", color = Sys.Danger)
                        Spacer(Modifier.height(4.dp))
                        Flow {
                            neglected.forEach { mp ->
                                StatusTag(
                                    mp.muscle.displayName + (mp.daysSinceTrained?.let { " · ${it}d" } ?: ""),
                                    statusColor(mp.status),
                                    Modifier.clickable { onOpenMuscle(mp.muscle) },
                                )
                            }
                        }
                    }
                    if (low.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        SystemLabel("Undertrained · < ${(state.weeklyTarget * 0.4).toInt()} sets this week", color = statusColor(TrainingStatus.LOW))
                        Spacer(Modifier.height(4.dp))
                        Flow {
                            low.forEach { mp ->
                                StatusTag(
                                    "${mp.muscle.displayName} · ${Fmt.sets(mp.weeklySets)}",
                                    statusColor(mp.status),
                                    Modifier.clickable { onOpenMuscle(mp.muscle) },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Tap for System recommendations ›", style = MaterialTheme.typography.labelMedium, color = Sys.CyanSoft)
                }
            }
        }

        // ── Weekly coverage map ──
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Weekly coverage", onClick = onOpenRanks) {
                DualBody(Modifier.padding(horizontal = 24.dp), fill = weeklyFill(p.muscles))
                Spacer(Modifier.height(8.dp))
                Flow {
                    TrainingStatus.entries.forEach { StatusTag(it.label, statusColor(it)) }
                }
            }
        }

        // ── Recent records ──
        if (p.prs.isNotEmpty()) {
            item {
                SystemPanel(Modifier.fillMaxWidth(), title = "Recent records", accent = Sys.Violet) {
                    p.prs.takeLast(4).reversed().forEach { pr ->
                        val name = state.catalog[pr.exerciseId]?.name ?: pr.exerciseId
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(
                                when (pr.kind) {
                                    com.ascend.fitness.domain.PrKind.E1RM -> "e1RM ${Fmt.weight(pr.value, state.useLbs)}"
                                    com.ascend.fitness.domain.PrKind.REPS -> "${pr.value.toInt()} reps"
                                    com.ascend.fitness.domain.PrKind.DURATION -> Fmt.duration(pr.value.toInt())
                                },
                                style = MaterialTheme.typography.titleSmall, color = Sys.Ice,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(Fmt.ago(pr.at, state.now), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        item {
            SystemButton(
                if (state.activeWorkoutId != null) "Resume raid" else "Enter dungeon",
                onStartWorkout, Modifier.fillMaxWidth(), filled = true, icon = Icons.Filled.PlayArrow,
            )
        }
    }
}
