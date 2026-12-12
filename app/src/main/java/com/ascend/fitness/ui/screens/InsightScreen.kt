package com.ascend.fitness.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ascend.fitness.domain.Insight
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.MuscleProgress
import com.ascend.fitness.domain.Region
import com.ascend.fitness.domain.Severity
import com.ascend.fitness.domain.TrainingStatus
import com.ascend.fitness.ui.AppState
import com.ascend.fitness.ui.Fmt
import com.ascend.fitness.ui.components.EmptyNote
import com.ascend.fitness.ui.components.SystemButton
import com.ascend.fitness.ui.components.SystemChip
import com.ascend.fitness.ui.components.SystemHeader
import com.ascend.fitness.ui.components.SystemLabel
import com.ascend.fitness.ui.components.SystemPanel
import com.ascend.fitness.ui.components.StatusTag
import com.ascend.fitness.ui.theme.Sys

fun severityColor(s: Severity): Color = when (s) {
    Severity.CRITICAL -> Color(TrainingStatus.NEGLECTED.argb)
    Severity.WARNING -> Color(TrainingStatus.LOW.argb)
    Severity.INFO -> Sys.Cyan
    Severity.POSITIVE -> Color(TrainingStatus.OPTIMAL.argb)
}

@Composable
fun InsightScreen(
    state: AppState,
    onStartPlan: (List<String>) -> Unit,
    onOpenMuscle: (Muscle) -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenResearch: () -> Unit,
) {
    val sug = state.suggestions
    var window by rememberSaveable { mutableStateOf(7) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SystemHeader("Analysis", subtitle = "The System has assessed your training", padH = 0.dp) {
                IconButton(onClick = onOpenResearch) { Icon(Icons.Filled.Science, "Research basis", tint = Sys.Cyan) }
            }
        }

        // ── Suggested raid
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Recommended raid", accent = Sys.Gold) {
                if (sug.plan.isEmpty()) {
                    Text("All muscle groups are recovering or on target. Rest is part of the climb.", style = MaterialTheme.typography.bodyMedium, color = Sys.TextDim)
                } else {
                    sug.plan.forEach { p ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenExercise(p.exercise.id) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(p.exercise.name, style = MaterialTheme.typography.titleSmall, color = Sys.Ice)
                                Text("${p.muscle.displayName} · ${p.reason}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("${p.sets} × ${p.repRange}", style = MaterialTheme.typography.titleSmall, color = Sys.Gold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SystemButton("Start this raid", { onStartPlan(sug.plan.map { it.exercise.id }) }, Modifier.fillMaxWidth(), accent = Sys.Gold, filled = true, icon = Icons.Filled.AutoAwesome)
                }
            }
        }

        // ── Insights
        item { SystemLabel("System messages · ${sug.insights.size}", color = Sys.CyanSoft) }
        if (sug.insights.isEmpty()) item { EmptyNote("Log a raid and the System will begin its analysis.") }
        items(sug.insights, key = { it.title }) { ins -> InsightCard(ins, state, onOpenMuscle, onOpenExercise) }

        // ── Weekly volume chart
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Hard sets per muscle") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SystemChip("Last 7 days", window == 7, { window = 7 })
                    SystemChip("28-day avg / wk", window == 28, { window = 28 })
                }
                Spacer(Modifier.height(10.dp))
                VolumeChart(state.progress.muscles, state.weeklyTarget, window, onOpenMuscle)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Fractional sets: a set counts 1 for each primary muscle and ½ for each secondary. " +
                        "Dashed line = your target of ${state.weeklyTarget} sets/week (≥10 recommended for growth).",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        // ── Progressive overload
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Progressive overload", accent = Sys.Violet) {
                if (sug.overload.isEmpty()) {
                    Text("Log a few weighted sets and the System will propose your next targets.", style = MaterialTheme.typography.bodyMedium, color = Sys.TextDim)
                } else {
                    sug.overload.forEach { t ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenExercise(t.exercise.id) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.AutoMirrored.Filled.TrendingUp, null, tint = Sys.Violet, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.exercise.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Last: ${Fmt.weight(t.lastWeightKg, state.useLbs)} × ${t.lastReps}" +
                                        if (t.daysAgo == 0) " · today" else " · ${t.daysAgo}d ago",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Text("${Fmt.weight(t.nextWeightKg, state.useLbs)} × ${t.nextReps}", style = MaterialTheme.typography.titleSmall, color = Sys.Ice)
                        }
                    }
                    Text(
                        "Double progression: add reps until the top of the range, then add load and drop back down.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        item {
            SystemButton("How the System decides", onOpenResearch, Modifier.fillMaxWidth(), icon = Icons.Filled.Science)
        }
    }
}

@Composable
private fun InsightCard(ins: Insight, state: AppState, onOpenMuscle: (Muscle) -> Unit, onOpenExercise: (String) -> Unit) {
    val c = severityColor(ins.severity)
    val icon = when (ins.severity) {
        Severity.CRITICAL -> Icons.Filled.ErrorOutline
        Severity.WARNING -> Icons.Filled.Warning
        Severity.INFO -> Icons.Filled.Info
        Severity.POSITIVE -> Icons.Filled.CheckCircle
    }
    SystemPanel(Modifier.fillMaxWidth(), accent = c, contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(icon, ins.severity.name.lowercase(), tint = c, modifier = Modifier.size(20.dp).padding(top = 2.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(ins.title, style = MaterialTheme.typography.titleSmall, color = Sys.Ice)
                Spacer(Modifier.height(2.dp))
                Text(ins.body, style = MaterialTheme.typography.bodyMedium, color = Sys.TextDim)
                if (ins.muscles.isNotEmpty() || ins.exerciseIds.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Flow {
                        ins.muscles.forEach { m ->
                            SystemChip(m.displayName, false, { onOpenMuscle(m) }, color = c)
                        }
                        ins.exerciseIds.mapNotNull { state.catalog[it] }.forEach { ex ->
                            SystemChip("› ${ex.name}", false, { onOpenExercise(ex.id) })
                        }
                    }
                }
                ins.source?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.labelSmall, color = Sys.TextMute)
                }
            }
        }
    }
}

/**
 * Horizontal bar per muscle with a dashed target line. The bar colour encodes training status
 * but the status is always printed as text too, so colour is never the only channel.
 */
@Composable
private fun VolumeChart(muscles: Map<Muscle, MuscleProgress>, target: Int, window: Int, onOpenMuscle: (Muscle) -> Unit) {
    val value: (MuscleProgress) -> Double = { if (window == 7) it.weeklySets else it.sets28 / 4.0 }
    val maxV = maxOf(target * 2.0, muscles.values.maxOfOrNull(value) ?: 0.0, 1.0)
    Region.entries.forEach { region ->
        val rows = muscles.values.filter { it.muscle.region == region }.sortedBy { it.muscle.ordinal }
        if (rows.isEmpty()) return@forEach
        SystemLabel(region.name, Modifier.padding(top = 6.dp, bottom = 2.dp), color = Sys.CyanSoft)
        rows.forEach { mp ->
            val v = value(mp)
            val status = if (window == 7) mp.status else statusFor(v, target, mp)
            Row(
                Modifier.fillMaxWidth().clickable { onOpenMuscle(mp.muscle) }.padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(mp.muscle.displayName, style = MaterialTheme.typography.bodySmall, color = Sys.Text, modifier = Modifier.width(84.dp), maxLines = 1)
                Canvas(Modifier.weight(1f).height(14.dp)) {
                    val w = size.width
                    val h = size.height
                    // track
                    drawRoundRect(Color(0xFF0E1B30), size = Size(w, h), cornerRadius = CornerRadius(4f, 4f))
                    val bw = (v / maxV * w).toFloat().coerceIn(0f, w)
                    if (bw > 0f) {
                        drawRoundRect(
                            statusColor(status),
                            size = Size(bw.coerceAtLeast(4f), h),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                    }
                    val tx = (target / maxV * w).toFloat()
                    drawLine(
                        Sys.Ice, Offset(tx, -2f), Offset(tx, h + 2f), strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)),
                    )
                }
                Text(Fmt.sets(v), style = MaterialTheme.typography.titleSmall, color = Sys.Ice, modifier = Modifier.width(38.dp), textAlign = TextAlign.End)
                Spacer(Modifier.width(6.dp))
                StatusTag(status.label, statusColor(status), Modifier.width(78.dp))
            }
        }
    }
}

private fun statusFor(weekly: Double, target: Int, mp: MuscleProgress): TrainingStatus = when {
    mp.status == TrainingStatus.NEGLECTED && weekly == 0.0 -> TrainingStatus.NEGLECTED
    weekly < 0.4 * target -> TrainingStatus.LOW
    weekly < target -> TrainingStatus.BUILDING
    weekly <= 2.0 * target -> TrainingStatus.OPTIMAL
    else -> TrainingStatus.HIGH
}
