package com.ascend.fitness.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ascend.fitness.data.db.SetEntity
import com.ascend.fitness.domain.Exercise
import com.ascend.fitness.domain.LoggedSet
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.ProgressEngine
import com.ascend.fitness.domain.Tier
import com.ascend.fitness.domain.TrainingStatus
import com.ascend.fitness.domain.Tracking
import com.ascend.fitness.domain.Workout
import com.ascend.fitness.ui.AppState
import com.ascend.fitness.ui.EditorExercise
import com.ascend.fitness.ui.Fmt
import com.ascend.fitness.ui.WorkoutViewModel
import com.ascend.fitness.ui.components.EmptyNote
import com.ascend.fitness.ui.components.GlowNumber
import com.ascend.fitness.ui.components.RankBadge
import com.ascend.fitness.ui.components.SystemButton
import com.ascend.fitness.ui.components.SystemChip
import com.ascend.fitness.ui.components.SystemHeader
import com.ascend.fitness.ui.components.SystemLabel
import com.ascend.fitness.ui.components.SystemPanel
import com.ascend.fitness.ui.components.SystemTextField
import com.ascend.fitness.ui.components.neonGlow
import com.ascend.fitness.ui.theme.Sys
import kotlinx.coroutines.delay

// ───────────────────────────── Train tab ─────────────────────────────

@Composable
fun TrainScreen(
    state: AppState,
    onStartEmpty: () -> Unit,
    onStartPlan: (List<String>) -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val history = state.workouts.sortedByDescending { it.startedAt }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SystemHeader("Train", subtitle = "Raid log", padH = 0.dp) {
                IconButton(onClick = onOpenLibrary) { Icon(Icons.AutoMirrored.Filled.MenuBook, "Exercise library", tint = Sys.Cyan) }
            }
        }
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = if (state.activeWorkoutId != null) "Raid in progress" else "Gate open") {
                if (state.activeWorkoutId != null) {
                    SystemButton("Resume raid", onStartEmpty, Modifier.fillMaxWidth(), filled = true, icon = Icons.Filled.PlayArrow)
                } else {
                    Text("Start an empty raid and add exercises as you go, or let the System build one from your weakest muscles.", style = MaterialTheme.typography.bodyMedium, color = Sys.TextDim)
                    Spacer(Modifier.height(12.dp))
                    SystemButton("Enter dungeon", onStartEmpty, Modifier.fillMaxWidth(), filled = true, icon = Icons.Filled.PlayArrow)
                    val plan = state.suggestions.plan
                    if (plan.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        SystemButton(
                            "System raid · ${plan.size} weak points",
                            { onStartPlan(plan.map { it.exercise.id }) },
                            Modifier.fillMaxWidth(), icon = Icons.Filled.AutoAwesome,
                        )
                        Text(
                            "Targets " + plan.joinToString(", ") { it.muscle.displayName },
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
        item { SystemLabel("History · ${history.size} raids", color = Sys.CyanSoft) }
        if (history.isEmpty()) item { EmptyNote("No raids cleared yet. Your first one awaits.") }
        items(history, key = { it.id }) { w -> HistoryCard(w, state) { onOpenWorkout(w.id) } }
    }
}

@Composable
private fun HistoryCard(w: Workout, state: AppState, onClick: () -> Unit) {
    val stim = remember(w) { ProgressEngine.muscleStimulus(w, state.catalog) }
    val sets = w.exercises.sumOf { e -> e.sets.count { it.completed && !it.warmup } }
    SystemPanel(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(w.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${Fmt.date(w.startedAt)} · ${Fmt.time(w.startedAt)}" + (w.endedAt?.let { " · ${Fmt.length(w.startedAt, it)}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("+${state.progress.workoutXp[w.id]?.toInt() ?: 0} XP", style = MaterialTheme.typography.titleSmall, color = Sys.Gold)
                Text("$sets sets", style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            w.exercises.joinToString(" · ") { state.catalog[it.exerciseId]?.name ?: it.exerciseId },
            style = MaterialTheme.typography.bodySmall, color = Sys.TextDim, maxLines = 2,
        )
        if (stim.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Flow {
                stim.entries.sortedByDescending { it.value }.take(5).forEach { (m, s) ->
                    Text("${m.displayName} ${Fmt.sets(s)}", style = MaterialTheme.typography.labelSmall, color = Sys.CyanSoft)
                }
            }
        }
    }
}

// ───────────────────────────── Editor ─────────────────────────────

@Composable
fun WorkoutEditorScreen(
    vm: WorkoutViewModel,
    useLbs: Boolean,
    onBack: () -> Unit,
    onAddExercise: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onFinished: (Boolean) -> Unit,
    onDeleted: () -> Unit,
) {
    val st by vm.state.collectAsStateWithLifecycle()
    val restEnds by vm.restEndsAt.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    // While the editor is on screen it ends the rest itself; otherwise the alarm notification does.
    LifecycleStartEffect(vm) {
        vm.setEditorVisible(true)
        vm.restEndsAt.value?.let { if (System.currentTimeMillis() >= it) vm.completeRest() }
        onStopOrDispose { vm.setEditorVisible(false) }
    }
    LaunchedEffect(restEnds, now) {
        if (restEnds != null && now >= restEnds!! && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            vm.completeRest()
        }
    }
    val w = st.workout
    if (!st.loaded) return
    if (w == null) { LaunchedEffect(Unit) { onBack() }; return }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            BackButton(onBack)
            Column(Modifier.weight(1f).clickable { renaming = true }) {
                Text(w.name.uppercase(), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                Text(
                    if (st.isActive) "⏱ ${Fmt.elapsed(w.startedAt, now)} · ${st.completedSets} sets done" else "${Fmt.date(w.startedAt)} · editing record",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (st.isActive) {
                SystemButton("Finish", { confirmFinish = true }, accent = Sys.Success, filled = st.completedSets > 0)
            } else {
                IconButton(onClick = { confirmDiscard = true }) { Icon(Icons.Filled.Delete, "Delete raid", tint = Sys.Danger) }
            }
        }
        if (restEnds != null && st.isActive) {
            RestBanner(((restEnds!! - now) / 1000).toInt().coerceAtLeast(0), onAdd = { vm.extendRest(30) }, onSkip = { vm.skipRest() })
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (st.exercises.isEmpty()) {
                item { EmptyNote("No exercises yet. Add one to begin the raid.") }
            }
            items(st.exercises, key = { it.entryId }) { e ->
                ExerciseCard(e, useLbs, vm, onOpenExercise)
            }
            item {
                SystemButton("Add exercise", onAddExercise, Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
            }
            if (st.isActive) {
                item {
                    TextButton(onClick = { confirmDiscard = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("ABANDON RAID", style = MaterialTheme.typography.labelLarge, color = Sys.Danger)
                    }
                }
            }
        }
    }

    if (confirmFinish) {
        SystemDialog(
            title = "Clear the dungeon?",
            text = if (st.completedSets == 0) "No sets are ticked. An empty raid will be discarded."
            else "${st.completedSets} completed sets will be recorded. Unticked sets are dropped.",
            confirm = "Finish",
            onConfirm = { confirmFinish = false; vm.finish(onFinished) },
            onDismiss = { confirmFinish = false },
        )
    }
    if (confirmDiscard) {
        SystemDialog(
            title = if (st.isActive) "Abandon raid?" else "Delete this record?",
            text = "This permanently deletes the workout and its sets.",
            confirm = "Delete", danger = true,
            onConfirm = { confirmDiscard = false; vm.discard(onDeleted) },
            onDismiss = { confirmDiscard = false },
        )
    }
    if (renaming) {
        var name by remember { mutableStateOf(w.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            containerColor = Sys.PanelSolid,
            title = { Text("RENAME RAID", style = MaterialTheme.typography.titleMedium) },
            text = { SystemTextField(name, { name = it }, "Name") },
            confirmButton = { TextButton(onClick = { vm.rename(name.ifBlank { w.name }); renaming = false }) { Text("SAVE", color = Sys.Cyan) } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("CANCEL", color = Sys.TextDim) } },
        )
    }
}

@Composable
fun SystemDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelSolid,
        modifier = Modifier.border(1.dp, (if (danger) Sys.Danger else Sys.Cyan).copy(alpha = 0.6f), RoundedCornerShape(28.dp)),
        title = { Text("[SYSTEM] $title", style = MaterialTheme.typography.titleMedium, color = Sys.Ice) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium, color = Sys.TextDim) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm.uppercase(), color = if (danger) Sys.Danger else Sys.Cyan, style = MaterialTheme.typography.labelLarge) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = Sys.TextDim, style = MaterialTheme.typography.labelLarge) } },
    )
}

@Composable
private fun RestBanner(secondsLeft: Int, onAdd: () -> Unit, onSkip: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).neonGlow(Sys.Violet, 4.dp)
            .clip(RoundedCornerShape(4.dp)).background(Color(0xFF140F2A))
            .border(1.dp, Sys.Violet, RoundedCornerShape(4.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Timer, null, tint = Sys.Violet)
        Spacer(Modifier.width(8.dp))
        Text("REST ${Fmt.duration(secondsLeft).let { if (secondsLeft < 60) "0:%02d".format(secondsLeft) else it }}", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onAdd) { Text("+30S", color = Sys.CyanSoft, style = MaterialTheme.typography.labelLarge) }
        TextButton(onClick = onSkip) { Text("SKIP", color = Sys.TextDim, style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun ExerciseCard(e: EditorExercise, useLbs: Boolean, vm: WorkoutViewModel, onOpenExercise: (String) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val ex = e.exercise
    SystemPanel(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable { onOpenExercise(ex.id) }) {
                Text(ex.name, style = MaterialTheme.typography.titleMedium, color = Sys.Ice)
                Text(
                    (ex.primary.map { it.displayName } + ex.secondary.map { "${it.displayName}½" }).joinToString(" · ").ifEmpty { "Endurance" },
                    style = MaterialTheme.typography.bodySmall, color = Sys.CyanSoft, maxLines = 1,
                )
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Exercise options", tint = Sys.TextDim) }
                DropdownMenu(menu, { menu = false }, containerColor = Sys.PanelHi) {
                    DropdownMenuItem(text = { Text("Exercise info") }, onClick = { menu = false; onOpenExercise(ex.id) })
                    DropdownMenuItem(text = { Text("Remove from raid", color = Sys.Danger) }, onClick = { menu = false; vm.removeExercise(e.entryId) })
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        SetHeader(ex.tracking, useLbs)
        var working = 0
        e.sets.forEachIndexed { i, s ->
            val label = if (s.warmup) "W" else (++working).toString()
            SetRow(s, label, e.previous.getOrNull(i), ex, useLbs, vm)
        }
        Row(Modifier.fillMaxWidth().padding(end = 6.dp, top = 4.dp)) {
            Text(
                "+ ADD SET",
                style = MaterialTheme.typography.labelLarge, color = Sys.Cyan,
                modifier = Modifier.clip(RoundedCornerShape(3.dp)).clickable { vm.addSet(e.entryId) }.padding(horizontal = 8.dp, vertical = 6.dp),
            )
            Spacer(Modifier.weight(1f))
            if (ex.note != null) {
                Text("ⓘ research", style = MaterialTheme.typography.labelMedium, color = Sys.TextMute,
                    modifier = Modifier.clickable { onOpenExercise(ex.id) }.padding(6.dp))
            }
        }
    }
}

private val colSet = 34.dp
private val colPrev = 64.dp
private val colRpe = 40.dp
private val colCheck = 44.dp

@Composable
private fun SetHeader(tracking: Tracking, useLbs: Boolean) {
    val u = Fmt.unit(useLbs).uppercase()
    val (a, b) = when (tracking) {
        Tracking.WEIGHT_REPS -> u to "REPS"
        Tracking.BODYWEIGHT_REPS -> "+$u" to "REPS"
        Tracking.DURATION -> "+$u" to "SEC"
        Tracking.DISTANCE_TIME -> "KM" to "MIN"
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        SystemLabel("Set", Modifier.width(colSet))
        SystemLabel("Previous", Modifier.width(colPrev))
        SystemLabel(a, Modifier.weight(1f), color = Sys.TextMute)
        SystemLabel(b, Modifier.weight(1f), color = Sys.TextMute)
        SystemLabel("RPE", Modifier.width(colRpe))
        Spacer(Modifier.width(colCheck))
    }
}

private fun prevText(p: LoggedSet?, tracking: Tracking, useLbs: Boolean): String {
    if (p == null) return "—"
    return when (tracking) {
        Tracking.WEIGHT_REPS -> "${Fmt.weight(p.weightKg, useLbs, false)}×${p.reps ?: "-"}"
        Tracking.BODYWEIGHT_REPS -> (p.weightKg?.takeIf { it > 0 }?.let { "+${Fmt.weight(it, useLbs, false)}×" } ?: "") + "${p.reps ?: "-"}"
        Tracking.DURATION -> Fmt.duration(p.durationSec)
        Tracking.DISTANCE_TIME -> "${Fmt.num((p.distanceM ?: 0.0) / 1000)}km"
    }
}

@Composable
private fun SetRow(s: SetEntity, label: String, prev: LoggedSet?, ex: Exercise, useLbs: Boolean, vm: WorkoutViewModel) {
    var menu by remember { mutableStateOf(false) }
    var rpeMenu by remember { mutableStateOf(false) }
    val done = s.completed
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (done) Sys.Success.copy(alpha = 0.10f) else Color.Transparent),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(colSet)) {
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                color = if (s.warmup) Sys.Gold else Sys.TextDim,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable { menu = true }.padding(vertical = 8.dp),
            )
            DropdownMenu(menu, { menu = false }, containerColor = Sys.PanelHi) {
                DropdownMenuItem(
                    text = { Text(if (s.warmup) "Mark as working set" else "Mark as warm-up") },
                    onClick = { menu = false; vm.updateSet(s.id) { it.copy(warmup = !it.warmup) } },
                )
                DropdownMenuItem(text = { Text("Delete set", color = Sys.Danger) }, onClick = { menu = false; vm.deleteSet(s.id) })
            }
        }
        Text(prevText(prev, ex.tracking, useLbs), style = MaterialTheme.typography.bodySmall, color = Sys.TextMute, modifier = Modifier.width(colPrev), maxLines = 1)

        when (ex.tracking) {
            Tracking.WEIGHT_REPS, Tracking.BODYWEIGHT_REPS -> {
                NumField(s.id, s.weightKg?.let { Fmt.num(Fmt.fromKg(it, useLbs)) } ?: "", prev?.weightKg?.let { Fmt.num(Fmt.fromKg(it, useLbs)) },
                    Modifier.weight(1f), decimal = true) { t -> vm.updateSet(s.id) { it.copy(weightKg = Fmt.parseDouble(t)?.let { v -> Fmt.toKg(v, useLbs) }) } }
                NumField(s.id, s.reps?.toString() ?: "", prev?.reps?.toString(), Modifier.weight(1f)) { t ->
                    vm.updateSet(s.id) { it.copy(reps = t.trim().toIntOrNull()) }
                }
            }
            Tracking.DURATION -> {
                NumField(s.id, s.weightKg?.let { Fmt.num(Fmt.fromKg(it, useLbs)) } ?: "", null, Modifier.weight(1f), decimal = true) { t ->
                    vm.updateSet(s.id) { it.copy(weightKg = Fmt.parseDouble(t)?.let { v -> Fmt.toKg(v, useLbs) }) }
                }
                NumField(s.id, s.durationSec?.toString() ?: "", prev?.durationSec?.toString(), Modifier.weight(1f)) { t ->
                    vm.updateSet(s.id) { it.copy(durationSec = t.trim().toIntOrNull()) }
                }
            }
            Tracking.DISTANCE_TIME -> {
                NumField(s.id, s.distanceM?.let { Fmt.num(it / 1000) } ?: "", prev?.distanceM?.let { Fmt.num(it / 1000) }, Modifier.weight(1f), decimal = true) { t ->
                    vm.updateSet(s.id) { it.copy(distanceM = Fmt.parseDouble(t)?.let { v -> v * 1000 }) }
                }
                NumField(s.id, s.durationSec?.let { Fmt.num(it / 60.0) } ?: "", prev?.durationSec?.let { Fmt.num(it / 60.0) }, Modifier.weight(1f), decimal = true) { t ->
                    vm.updateSet(s.id) { it.copy(durationSec = Fmt.parseDouble(t)?.let { v -> (v * 60).toInt() }) }
                }
            }
        }

        Box(Modifier.width(colRpe)) {
            Text(
                s.rpe?.let { Fmt.num(it) } ?: "–",
                style = MaterialTheme.typography.titleSmall,
                color = if (s.rpe != null) Sys.Violet else Sys.TextMute,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable { rpeMenu = true }.padding(vertical = 8.dp),
            )
            DropdownMenu(rpeMenu, { rpeMenu = false }, containerColor = Sys.PanelHi) {
                DropdownMenuItem(text = { Text("No RPE") }, onClick = { rpeMenu = false; vm.updateSet(s.id) { it.copy(rpe = null) } })
                listOf(6.0, 7.0, 7.5, 8.0, 8.5, 9.0, 9.5, 10.0).forEach { r ->
                    DropdownMenuItem(
                        text = { Text("RPE ${Fmt.num(r)}  ·  ${if (r >= 10) "failure" else "${Fmt.num(10 - r)} in reserve"}") },
                        onClick = { rpeMenu = false; vm.updateSet(s.id) { it.copy(rpe = r) } },
                    )
                }
            }
        }
        Box(Modifier.width(colCheck), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(30.dp)
                    .then(if (done) Modifier.neonGlow(Sys.Success, 4.dp, 3.dp) else Modifier)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (done) Sys.Success else Color(0xFF0E1B30))
                    .border(1.dp, if (done) Sys.Success else Sys.Line, RoundedCornerShape(3.dp))
                    .clickable { vm.toggleComplete(s, ex.tracking, adopt = prev) },
                contentAlignment = Alignment.Center,
            ) {
                if (done) Icon(Icons.Filled.Check, "Completed", tint = Sys.Void, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Compact numeric input that keeps its own text so typing never fights the database round-trip. */
@Composable
private fun NumField(
    key: Long,
    value: String,
    hint: String?,
    modifier: Modifier,
    decimal: Boolean = false,
    onChange: (String) -> Unit,
) {
    var text by remember(key) { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (Fmt.parseDouble(text) != Fmt.parseDouble(value)) text = value
    }
    Box(
        modifier.padding(horizontal = 3.dp).height(36.dp).clip(RoundedCornerShape(3.dp))
            .background(Color(0xFF0B1730)).border(1.dp, Sys.Line, RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (text.isEmpty() && hint != null) {
            Text(hint, style = MaterialTheme.typography.titleSmall, color = Sys.TextMute.copy(alpha = 0.6f))
        }
        BasicTextField(
            value = text,
            onValueChange = { t ->
                val clean = t.filter { it.isDigit() || (decimal && (it == '.' || it == ',')) }.take(6)
                text = clean
                onChange(clean)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleSmall.copy(color = Sys.Ice, textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
            cursorBrush = SolidColor(Sys.Cyan),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ───────────────────────────── Exercise picker ─────────────────────────────

@Composable
fun ExercisePickerScreen(
    state: AppState,
    onPick: (String) -> Unit,
    onBack: () -> Unit,
    onCreateCustom: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val muscle = filter?.let { Muscle.fromName(it) }
    val list = state.catalog.all
        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
        .filter { muscle == null || muscle in it.muscles }
        .sortedWith(compareByDescending<Exercise> { muscle != null && muscle in it.primary }.thenByDescending { it.rating }.thenBy { it.name })
    val recommended = state.suggestions.plan.map { it.exercise }
    val needy = state.progress.muscles.values.filter { it.status == TrainingStatus.NEGLECTED || it.status == TrainingStatus.LOW }.map { it.muscle }.toSet()

    Column(Modifier.fillMaxSize()) {
        SystemHeader("Add exercise", leading = { BackButton(onBack) })
        SystemTextField(query, { query = it }, "Search", Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SystemChip("All", filter == null, { filter = null })
            Muscle.entries.forEach { m ->
                SystemChip(m.displayName + if (m in needy) " !" else "", filter == m.name, { filter = if (filter == m.name) null else m.name },
                    color = if (m in needy) Sys.Danger else Sys.Cyan)
            }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (query.isBlank() && muscle == null && recommended.isNotEmpty()) {
                item { SystemLabel("System recommends", color = Sys.Gold) }
                items(recommended, key = { "rec-" + it.id }) { ex -> PickRow(ex, highlight = true) { onPick(ex.id) } }
                item { SystemLabel("All exercises", color = Sys.CyanSoft, modifier = Modifier.padding(top = 6.dp)) }
            }
            items(list, key = { it.id }) { ex -> PickRow(ex, highlight = false) { onPick(ex.id) } }
            item { SystemButton("Create custom exercise", onCreateCustom, Modifier.fillMaxWidth(), icon = Icons.Filled.Add) }
        }
    }
}

@Composable
fun PickRow(ex: Exercise, highlight: Boolean, onClick: () -> Unit) {
    SystemPanel(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp), accent = if (highlight) Sys.Gold else Sys.Line, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(ex.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    (ex.primary.map { it.displayName } + ex.secondary.map { "${it.displayName}½" }).joinToString(" · ").ifEmpty { "Endurance (no muscle XP)" },
                    style = MaterialTheme.typography.bodySmall, color = Sys.CyanSoft, maxLines = 1,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Stars(ex.rating)
                Text(ex.equipment.label + if (ex.custom) " · custom" else "", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ───────────────────────────── Summary ─────────────────────────────

@Composable
fun SummaryScreen(
    state: AppState,
    workoutId: Long,
    before: com.ascend.fitness.domain.HunterProgress,
    onDone: () -> Unit,
) {
    val w = state.workouts.firstOrNull { it.id == workoutId }
    if (w == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("[SYSTEM] Tallying rewards…", color = Sys.TextDim) }
        return
    }
    val reward = remember(w, before, state.progress) { ProgressEngine.reward(w, before, state.progress, state.catalog) }
    val xpAnim = remember { Animatable(0f) }
    LaunchedEffect(reward.xp) { xpAnim.animateTo(reward.xp.toFloat(), tween(1400)) }
    val quest = state.quest?.takeIf { it.completed && !(before.questsCompleted >= state.progress.questsCompleted) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 24.dp)) {
                Text("[ SYSTEM ]", style = MaterialTheme.typography.labelLarge, color = Sys.Cyan)
                Text("DUNGEON CLEARED", style = MaterialTheme.typography.displaySmall, color = Sys.Ice)
                Text(w.name, style = MaterialTheme.typography.bodyMedium, color = Sys.TextDim)
                Spacer(Modifier.height(12.dp))
                GlowNumber("+${xpAnim.value.toInt()} XP", color = Sys.Gold, size = 52)
            }
        }
        if (reward.levelAfter > reward.levelBefore) {
            item {
                SystemPanel(Modifier.fillMaxWidth(), accent = Sys.Gold) {
                    Text("LEVEL UP!", style = MaterialTheme.typography.headlineLarge, color = Sys.Gold, modifier = Modifier.align(Alignment.CenterHorizontally))
                    Text("Lv. ${reward.levelBefore} → Lv. ${reward.levelAfter}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.align(Alignment.CenterHorizontally))
                    if (reward.rankAfter != reward.rankBefore) {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.align(Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                            RankBadge(reward.rankBefore.label, Color(reward.rankBefore.argb), 40.dp)
                            Text("  ›››  ", color = Sys.Gold, style = MaterialTheme.typography.titleLarge)
                            RankBadge(reward.rankAfter.label, Color(reward.rankAfter.argb), 56.dp, pulse = true)
                        }
                        Text("You are now a ${reward.rankAfter.designation}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                }
            }
        }
        if (reward.tierUps.isNotEmpty()) {
            item {
                SystemPanel(Modifier.fillMaxWidth(), title = "Rank up", accent = Sys.Violet) {
                    reward.tierUps.forEach { (m, from, to) ->
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(m.displayName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            RankBadge(from.label, if (from == Tier.UNRANKED) Sys.TextMute else tierColor(from), 30.dp)
                            Text("  ›  ", color = Sys.TextDim)
                            RankBadge(to.label, tierColor(to), 38.dp, pulse = true)
                        }
                    }
                }
            }
        }
        if (reward.prs.isNotEmpty()) {
            item {
                SystemPanel(Modifier.fillMaxWidth(), title = "New records", accent = Sys.Gold) {
                    reward.prs.forEach { pr ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text(state.catalog[pr.exerciseId]?.name ?: pr.exerciseId, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(
                                when (pr.kind) {
                                    com.ascend.fitness.domain.PrKind.E1RM -> "e1RM ${Fmt.weight(pr.previous, state.useLbs)} → ${Fmt.weight(pr.value, state.useLbs)}"
                                    com.ascend.fitness.domain.PrKind.REPS -> "${pr.previous.toInt()} → ${pr.value.toInt()} reps"
                                    com.ascend.fitness.domain.PrKind.DURATION -> "${Fmt.duration(pr.previous.toInt())} → ${Fmt.duration(pr.value.toInt())}"
                                },
                                style = MaterialTheme.typography.titleSmall, color = Sys.Ice,
                            )
                        }
                    }
                    Text("+${ProgressEngine.PR_BONUS_XP.toInt()} XP per primary muscle for each record", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (quest != null) {
            item {
                SystemPanel(Modifier.fillMaxWidth(), title = "Daily quest", accent = Sys.Success) {
                    Text("Quest complete: ${quest.muscle.displayName}. +${quest.xpReward} XP", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        item {
            SystemPanel(Modifier.fillMaxWidth(), title = "Muscles trained") {
                val max = reward.muscleSets.values.maxOrNull() ?: 1.0
                DualBody(
                    Modifier.padding(horizontal = 30.dp),
                    fill = { m ->
                        val v = reward.muscleSets[m] ?: 0.0
                        if (v <= 0) Color(0xFF1C2A42) else Sys.Cyan.copy(alpha = (0.35f + 0.65f * (v / max).toFloat()))
                    },
                )
                Spacer(Modifier.height(8.dp))
                reward.muscleSets.entries.sortedByDescending { it.value }.forEach { (m, v) ->
                    Row(Modifier.padding(vertical = 2.dp)) {
                        Text(m.displayName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("${Fmt.sets(v)} sets", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.width(12.dp))
                        Text("+${(v * ProgressEngine.XP_PER_SET).toInt()} XP", style = MaterialTheme.typography.titleSmall, color = Sys.Gold, modifier = Modifier.width(64.dp), textAlign = TextAlign.End)
                    }
                }
            }
        }
        item { SystemButton("Return", onDone, Modifier.fillMaxWidth(), filled = true) }
    }
}
