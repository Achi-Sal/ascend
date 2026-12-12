package com.ascend.fitness.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ascend.fitness.domain.Equipment
import com.ascend.fitness.domain.Exercise
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.ProgressEngine
import com.ascend.fitness.domain.Research
import com.ascend.fitness.domain.Study
import com.ascend.fitness.domain.Tracking
import com.ascend.fitness.ui.AppState
import com.ascend.fitness.ui.Fmt
import com.ascend.fitness.ui.components.EmptyNote
import com.ascend.fitness.ui.components.KeyValue
import com.ascend.fitness.ui.components.SystemButton
import com.ascend.fitness.ui.components.SystemChip
import com.ascend.fitness.ui.components.SystemHeader
import com.ascend.fitness.ui.components.SystemLabel
import com.ascend.fitness.ui.components.SystemPanel
import com.ascend.fitness.ui.components.SystemTextField
import com.ascend.fitness.ui.theme.Sys
import kotlin.math.max

// ───────────────────────────── Library ─────────────────────────────

@Composable
fun LibraryScreen(
    state: AppState,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onCreateCustom: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val muscle = filter?.let { Muscle.fromName(it) }
    val list = state.catalog.all
        .filter { query.isBlank() || it.name.contains(query, true) }
        .filter { muscle == null || muscle in it.muscles }
        .sortedWith(compareByDescending<Exercise> { muscle != null && muscle in it.primary }.thenByDescending { it.rating }.thenBy { it.name })
    Column(Modifier.fillMaxSize()) {
        SystemHeader("Library", subtitle = "${state.catalog.all.size} techniques · ★ = evidence-weighted effectiveness", leading = { BackButton(onBack) })
        SystemTextField(query, { query = it }, "Search", Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SystemChip("All", filter == null, { filter = null })
            Muscle.entries.forEach { m -> SystemChip(m.displayName, filter == m.name, { filter = if (filter == m.name) null else m.name }) }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(list, key = { it.id }) { ex -> PickRow(ex, highlight = false) { onOpenExercise(ex.id) } }
            item { SystemButton("Create custom exercise", onCreateCustom, Modifier.fillMaxWidth(), icon = Icons.Filled.Add) }
        }
    }
}

// ───────────────────────────── Exercise detail ─────────────────────────────

private data class Session(val at: Long, val best: Double, val label: String, val volumeKg: Double, val sets: Int)

@Composable
fun ExerciseDetailScreen(
    state: AppState,
    exerciseId: String,
    onBack: () -> Unit,
    onOpenMuscle: (Muscle) -> Unit,
) {
    val ex = state.catalog[exerciseId]
    if (ex == null) {
        Column(Modifier.fillMaxSize()) {
            SystemHeader("Unknown", leading = { BackButton(onBack) })
            EmptyNote("This exercise no longer exists.", Modifier.padding(16.dp))
        }
        return
    }
    val bw = state.profile?.bodyweightKg ?: 75.0
    val sessions = remember(state.workouts, exerciseId) {
        state.workouts.sortedBy { it.startedAt }.mapNotNull { w ->
            val sets = w.exercises.filter { it.exerciseId == exerciseId }.flatMap { it.sets }.filter { it.completed && !it.warmup }
            if (sets.isEmpty()) return@mapNotNull null
            val vol = sets.sumOf { (it.weightKg ?: 0.0) * (it.reps ?: 0) }
            when (ex.tracking) {
                Tracking.WEIGHT_REPS -> {
                    val top = sets.mapNotNull { s -> s.weightKg?.let { wkg -> s.reps?.let { r -> ProgressEngine.e1rm(wkg, r)?.let { Triple(it, wkg, r) } } } }.maxByOrNull { it.first }
                        ?: return@mapNotNull null
                    Session(w.startedAt, top.first, "${Fmt.weight(top.second, state.useLbs)} × ${top.third}", vol, sets.size)
                }
                Tracking.BODYWEIGHT_REPS -> {
                    val top = sets.maxByOrNull { (it.reps ?: 0) + (it.weightKg ?: 0.0) / 2 } ?: return@mapNotNull null
                    val e = ProgressEngine.e1rm(bw + (top.weightKg ?: 0.0), top.reps ?: 0)
                    Session(w.startedAt, e ?: (top.reps ?: 0).toDouble(), (top.weightKg?.takeIf { it > 0 }?.let { "+${Fmt.weight(it, state.useLbs)} × " } ?: "") + "${top.reps ?: 0} reps", vol, sets.size)
                }
                Tracking.DURATION -> {
                    val top = sets.maxOf { it.durationSec ?: 0 }
                    Session(w.startedAt, top.toDouble(), Fmt.duration(top), vol, sets.size)
                }
                Tracking.DISTANCE_TIME -> {
                    val km = sets.sumOf { it.distanceM ?: 0.0 } / 1000
                    val min = sets.sumOf { it.durationSec ?: 0 } / 60.0
                    Session(w.startedAt, km, "${Fmt.num(km)} km · ${Fmt.num(min)} min", 0.0, sets.size)
                }
            }
        }
    }
    val metric = when (ex.tracking) {
        Tracking.WEIGHT_REPS -> "Estimated 1RM (${Fmt.unit(state.useLbs)})"
        Tracking.BODYWEIGHT_REPS -> "Estimated 1RM incl. bodyweight (${Fmt.unit(state.useLbs)})"
        Tracking.DURATION -> "Longest hold (s)"
        Tracking.DISTANCE_TIME -> "Distance (km)"
    }
    val toDisplay: (Double) -> Double = { v -> if (ex.tracking == Tracking.WEIGHT_REPS || ex.tracking == Tracking.BODYWEIGHT_REPS) Fmt.fromKg(v, state.useLbs) else v }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SystemHeader(ex.name, subtitle = ex.equipment.label + if (ex.custom) " · custom" else "", leading = { BackButton(onBack) }, padH = 0.dp) }
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Muscles targeted", trailing = { Stars(ex.rating) }) {
                if (ex.muscles.isEmpty()) {
                    Text("Conditioning work: earns endurance (END) and cardio XP, not muscle XP.", style = MaterialTheme.typography.bodyMedium, color = Sys.TextDim)
                } else {
                    DualBody(
                        Modifier.padding(horizontal = 24.dp),
                        fill = { m -> when (m) { in ex.primary -> Sys.Cyan; in ex.secondary -> Sys.Violet; else -> Color(0xFF1A2740) } },
                        glow = { m -> if (m in ex.primary) 0.7f else 0f },
                        onTap = { m -> if (m in ex.muscles) onOpenMuscle(m) },
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        LegendDot(Sys.Cyan, "Primary · 1 set")
                        LegendDot(Sys.Violet, "Secondary · ½ set")
                    }
                    Spacer(Modifier.height(8.dp))
                    Flow {
                        ex.primary.forEach { m -> SystemChip(m.displayName, true, { onOpenMuscle(m) }) }
                        ex.secondary.forEach { m -> SystemChip("${m.displayName} ½", false, { onOpenMuscle(m) }) }
                    }
                }
            }
        }
        if (ex.note != null || ex.source != null) {
            item {
                SystemPanel(Modifier.fillMaxWidth(), title = "Research note", accent = Sys.Violet) {
                    ex.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    ex.source?.let {
                        Spacer(Modifier.height(6.dp))
                        Text("Source: $it", style = MaterialTheme.typography.bodySmall, color = Sys.TextMute)
                    }
                }
            }
        }
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Progress") {
                if (sessions.isEmpty()) {
                    Text("No completed sets logged yet.", style = MaterialTheme.typography.bodyMedium, color = Sys.TextDim)
                } else {
                    val best = sessions.maxBy { it.best }
                    Row {
                        KeyValue("Sessions", sessions.size.toString(), Modifier.weight(1f))
                        KeyValue("Best", Fmt.num(toDisplay(best.best)), Modifier.weight(1f), valueColor = Sys.Gold)
                        KeyValue("Last", Fmt.ago(sessions.last().at, state.now), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    SystemLabel(metric)
                    Spacer(Modifier.height(4.dp))
                    if (sessions.size >= 2) {
                        LineChart(sessions.map { toDisplay(it.best) }, sessions.map { Fmt.date(it.at) })
                    } else {
                        Text("Log this exercise in another session to see a trend line.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (sessions.isNotEmpty()) {
            item { SystemLabel("History", color = Sys.CyanSoft) }
            items(sessions.reversed(), key = { it.at }) { s ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)) {
                    Text(Fmt.date(s.at), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(96.dp))
                    Text("${s.sets} sets · top ${s.label}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(Fmt.num(toDisplay(s.best)), style = MaterialTheme.typography.titleSmall, color = Sys.Ice)
                }
            }
        }
    }
}

/** Single-series line chart: 2px line, 8dp markers, recessive grid, tap a point for its value. */
@Composable
private fun LineChart(values: List<Double>, labels: List<String>) {
    var selected by remember(values) { mutableIntStateOf(values.lastIndex) }
    val minV = values.min()
    val maxV = values.max()
    val pad = max((maxV - minV) * 0.15, 1.0)
    val lo = minV - pad
    val hi = maxV + pad
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(labels[selected], style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Text(Fmt.num(values[selected]), style = MaterialTheme.typography.titleSmall, color = Sys.Ice)
        }
        Box(Modifier.fillMaxWidth().height(150.dp)) {
            Canvas(
                Modifier.fillMaxSize().pointerInput(values) {
                    detectTapGestures { o ->
                        val step = size.width / (values.size - 1).coerceAtLeast(1)
                        selected = (o.x / step).let { kotlin.math.round(it).toInt() }.coerceIn(0, values.lastIndex)
                    }
                },
            ) {
                val w = size.width
                val h = size.height
                val x = { i: Int -> if (values.size == 1) w / 2 else i * w / (values.size - 1) }
                val y = { v: Double -> (h - (v - lo) / (hi - lo) * h).toFloat() }
                for (g in 0..3) {
                    val gy = h * g / 3
                    drawLine(Sys.Line.copy(alpha = 0.35f), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                }
                val path = Path()
                values.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
                drawPath(path, Sys.Cyan, style = Stroke(width = 2.dp.toPx()))
                values.forEachIndexed { i, v ->
                    val r = if (i == selected) 6.dp.toPx() else 4.dp.toPx()
                    drawCircle(Sys.Void, r + 2.dp.toPx(), Offset(x(i), y(v)))
                    drawCircle(if (i == selected) Sys.Ice else Sys.Cyan, r, Offset(x(i), y(v)))
                }
                drawLine(Sys.Ice.copy(alpha = 0.3f), Offset(x(selected), 0f), Offset(x(selected), h), strokeWidth = 1f)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(labels.first(), style = MaterialTheme.typography.labelSmall, color = Sys.TextMute, modifier = Modifier.weight(1f))
            Text(labels.last(), style = MaterialTheme.typography.labelSmall, color = Sys.TextMute, textAlign = TextAlign.End)
        }
    }
}

// ───────────────────────────── Custom exercise ─────────────────────────────

@Composable
fun CustomExerciseScreen(
    onBack: () -> Unit,
    onSave: (String, List<Muscle>, List<Muscle>, Equipment, Tracking) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var primary by remember { mutableStateOf(setOf<Muscle>()) }
    var secondary by remember { mutableStateOf(setOf<Muscle>()) }
    var equipment by rememberSaveable { mutableStateOf(Equipment.DUMBBELL) }
    var tracking by rememberSaveable { mutableStateOf(Tracking.WEIGHT_REPS) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SystemHeader("New technique", leading = { BackButton(onBack) })
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SystemPanel(Modifier.fillMaxWidth(), title = "Name") {
                SystemTextField(name, { name = it.take(40) }, "Exercise name", Modifier.fillMaxWidth())
            }
            SystemPanel(Modifier.fillMaxWidth(), title = "Primary muscles · 1 set each") {
                Flow {
                    Muscle.entries.forEach { m ->
                        SystemChip(m.displayName, m in primary, {
                            primary = if (m in primary) primary - m else primary + m
                            secondary = secondary - m
                        })
                    }
                }
            }
            SystemPanel(Modifier.fillMaxWidth(), title = "Secondary muscles · ½ set each", accent = Sys.Violet) {
                Flow {
                    Muscle.entries.filter { it !in primary }.forEach { m ->
                        SystemChip(m.displayName, m in secondary, { secondary = if (m in secondary) secondary - m else secondary + m }, color = Sys.Violet)
                    }
                }
            }
            SystemPanel(Modifier.fillMaxWidth(), title = "Equipment") {
                Flow { Equipment.entries.forEach { e -> SystemChip(e.label, equipment == e, { equipment = e }) } }
            }
            SystemPanel(Modifier.fillMaxWidth(), title = "Tracking") {
                Flow {
                    listOf(
                        Tracking.WEIGHT_REPS to "Weight × reps",
                        Tracking.BODYWEIGHT_REPS to "Bodyweight reps",
                        Tracking.DURATION to "Timed hold",
                        Tracking.DISTANCE_TIME to "Distance + time",
                    ).forEach { (t, l) -> SystemChip(l, tracking == t, { tracking = t }) }
                }
            }
            SystemButton(
                "Register technique",
                { onSave(name.trim(), Muscle.entries.filter { it in primary }, Muscle.entries.filter { it in secondary }, equipment, tracking) },
                Modifier.fillMaxWidth(), filled = true, icon = Icons.Filled.Check,
                enabled = name.isNotBlank() && (primary.isNotEmpty() || tracking == Tracking.DISTANCE_TIME),
            )
        }
    }
}

// ───────────────────────────── Research ─────────────────────────────

@Composable
fun ResearchScreen(onBack: () -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { SystemHeader("Research", subtitle = "Peer-reviewed basis for the System's rules", leading = { BackButton(onBack) }, padH = 0.dp) }
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "How it works") {
                Text(
                    "• A hard set = a completed, non-warm-up set of up to 30 reps. Sets logged below RPE 7 count partially.\n" +
                        "• Each set counts 1 for every primary muscle and ½ for every secondary muscle.\n" +
                        "• Muscle XP: 10 per counted set, +20 for a personal record. Tiers E→SS follow cumulative XP.\n" +
                        "• Weekly status: Neglected (untrained 10+ days), Low (<40% of target), Building, Optimal (target to 2× target), High.\n" +
                        "• Suggestions target the biggest weekly deficits, skip muscles hit hard in the last 48 h, and respect your equipment.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item { SystemLabel("Training principles", color = Sys.Gold) }
        items(Research.principles, key = { it.url }) { StudyCard(it) }
        item { SystemLabel("Exercise → muscle evidence", color = Sys.Gold) }
        items(Research.exercises, key = { it.url }) { StudyCard(it) }
        item {
            Text(
                "Exercises without a direct study use standard functional anatomy. Full notes: docs/RESEARCH.md in the source repository.",
                style = MaterialTheme.typography.bodySmall, color = Sys.TextMute,
            )
        }
    }
}

@Composable
private fun StudyCard(s: Study) {
    val uri = LocalUriHandler.current
    SystemPanel(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp), accent = Sys.Line, onClick = { runCatching { uri.openUri(s.url) } }) {
        Text(s.topic.uppercase(), style = MaterialTheme.typography.labelLarge, color = Sys.Cyan)
        Spacer(Modifier.height(2.dp))
        Text(s.finding, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(4.dp))
        Text(s.citation + " ↗", style = MaterialTheme.typography.bodySmall, color = Sys.TextMute)
    }
}
