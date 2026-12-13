package com.ascend.fitness.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.merge
import com.ascend.fitness.AppContainer
import com.ascend.fitness.data.friends.ShareCodes
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.NoteTarget
import com.ascend.fitness.ui.components.SystemBackground
import com.ascend.fitness.ui.components.neonGlow
import com.ascend.fitness.ui.screens.CustomExerciseScreen
import com.ascend.fitness.ui.screens.ExerciseDetailScreen
import com.ascend.fitness.ui.screens.ExercisePickerScreen
import com.ascend.fitness.ui.screens.FriendDetailScreen
import com.ascend.fitness.ui.screens.GuildScreen
import com.ascend.fitness.ui.screens.InsightScreen
import com.ascend.fitness.ui.screens.LibraryScreen
import com.ascend.fitness.ui.screens.MuscleDetailScreen
import com.ascend.fitness.ui.screens.NotificationPrompt
import com.ascend.fitness.ui.screens.NotificationSettings
import com.ascend.fitness.ui.screens.OnboardingScreen
import com.ascend.fitness.ui.screens.RanksScreen
import com.ascend.fitness.ui.screens.ResearchScreen
import com.ascend.fitness.ui.screens.SettingsScreen
import com.ascend.fitness.ui.screens.StatusScreen
import com.ascend.fitness.ui.screens.SummaryScreen
import com.ascend.fitness.ui.screens.TrainScreen
import com.ascend.fitness.ui.screens.WorkoutEditorScreen
import com.ascend.fitness.ui.screens.rememberNotificationAccess
import com.ascend.fitness.ui.theme.Sys

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("No AppContainer") }

@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val container = LocalContainer.current
    return viewModel(key = key, factory = viewModelFactory { initializer { create(container) } })
}

object Routes {
    const val STATUS = "status"
    const val RANKS = "ranks"
    const val TRAIN = "train"
    const val INSIGHT = "insight"
    const val GUILD = "guild"
    const val SETTINGS = "settings"
    const val LIBRARY = "library"
    const val RESEARCH = "research"
    const val CUSTOM = "custom_exercise"
    fun editor(id: Long) = "workout/$id"
    fun picker(id: Long) = "workout/$id/pick"
    fun summary(id: Long) = "summary/$id"
    fun muscle(m: Muscle) = "muscle/${m.name}"
    fun exercise(id: String) = "exercise/$id"
    fun friend(key: String) = "friend/${java.net.URLEncoder.encode(key, "UTF-8")}"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.STATUS, "Status", Icons.Filled.Shield),
    Tab(Routes.RANKS, "Ranks", Icons.Filled.Accessibility),
    Tab(Routes.TRAIN, "Train", Icons.Filled.FitnessCenter),
    Tab(Routes.INSIGHT, "Analysis", Icons.Filled.Insights),
    Tab(Routes.GUILD, "Guild", Icons.Filled.Groups),
)

@Composable
fun AscendRoot(
    container: AppContainer,
    sharedText: String? = null,
    onSharedTextHandled: () -> Unit = {},
    openTarget: String? = null,
    onOpenTargetHandled: () -> Unit = {},
) {
    CompositionLocalProvider(LocalContainer provides container) {
        val main = appViewModel { MainViewModel(it) }
        val guild = appViewModel { GuildViewModel(it) }
        val state by main.state.collectAsStateWithLifecycle()
        val nav = rememberNavController()
        val snackbar = remember { SnackbarHostState() }

        LaunchedEffect(Unit) { merge(main.events, container.messages).collect { snackbar.showSnackbar(it) } }
        LaunchedEffect(state.profile != null) { if (state.profile != null) guild.refresh(state.snapshot) }
        LaunchedEffect(sharedText, state.profile) {
            val text = sharedText ?: return@LaunchedEffect
            if (state.profile == null) return@LaunchedEffect
            when {
                ShareCodes.CARD_PREFIX in text -> { guild.importCard(text, state.profile?.hunterId); nav.navigate(Routes.GUILD) }
                ShareCodes.GUILD_PREFIX in text -> { guild.joinWithInvite(text, state.snapshot); nav.navigate(Routes.GUILD) }
            }
            onSharedTextHandled()
        }

        SystemBackground {
            when {
                state.loading -> Unit
                state.profile == null -> OnboardingScreen(onAwaken = { name, bw, lbs -> main.createProfile(name, bw, lbs) })
                else -> MainScaffold(nav, main, guild, state, snackbar, openTarget, onOpenTargetHandled)
            }
        }
    }
}

@Composable
private fun MainScaffold(
    nav: NavHostController,
    main: MainViewModel,
    guild: GuildViewModel,
    state: AppState,
    snackbar: SnackbarHostState,
    openTarget: String?,
    onOpenTargetHandled: () -> Unit,
) {
    val container = LocalContainer.current
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val onTab = tabs.any { it.route == route }
    val activeId = state.activeWorkoutId
    fun openEditor(id: Long) = nav.navigate(Routes.editor(id)) { launchSingleTop = true }
    fun startWorkout(name: String, ids: List<String> = emptyList()) {
        if (activeId != null) openEditor(activeId) else main.startWorkout(name, ids) { openEditor(it) }
    }
    val nextRaid = "Raid #${state.progress.totalWorkouts + 1}"
    fun openTab(tab: String) = nav.navigate(tab) {
        popUpTo(Routes.STATUS) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    // A tapped notification names the screen to show.
    LaunchedEffect(openTarget) {
        val target = openTarget?.let { t -> NoteTarget.entries.firstOrNull { it.name == t } } ?: return@LaunchedEffect
        when (target) {
            NoteTarget.WORKOUT -> if (activeId != null) openEditor(activeId) else nav.popBackStack(Routes.STATUS, inclusive = false)
            NoteTarget.STATUS -> nav.popBackStack(Routes.STATUS, inclusive = false)
            NoteTarget.RANKS -> openTab(Routes.RANKS)
            NoteTarget.TRAIN -> openTab(Routes.TRAIN)
            NoteTarget.INSIGHT -> openTab(Routes.INSIGHT)
            NoteTarget.GUILD -> openTab(Routes.GUILD)
        }
        onOpenTargetHandled()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.weight(1f)) {
            NavHost(nav, startDestination = Routes.STATUS) {
                composable(Routes.STATUS) {
                    val access = rememberNotificationAccess()
                    var promptHidden by remember { mutableStateOf(container.notifyPrefs.promptDismissed) }
                    StatusScreen(
                        banner = if (access.enabled || promptHidden) null else {
                            {
                                NotificationPrompt(
                                    onEnable = access.request,
                                    onDismiss = { container.notifyPrefs.promptDismissed = true; promptHidden = true },
                                )
                            }
                        },
                        state = state,
                        onStartWorkout = { startWorkout(nextRaid) },
                        onAcceptQuest = { q -> startWorkout("Daily Quest", listOf(q.exerciseId)) },
                        onOpenMuscle = { nav.navigate(Routes.muscle(it)) },
                        onOpenRanks = { nav.navigate(Routes.RANKS) },
                        onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                        onOpenLibrary = { nav.navigate(Routes.LIBRARY) },
                        onOpenInsight = { nav.navigate(Routes.INSIGHT) },
                    )
                }
                composable(Routes.RANKS) {
                    RanksScreen(state = state, onOpenMuscle = { nav.navigate(Routes.muscle(it)) })
                }
                composable(Routes.TRAIN) {
                    TrainScreen(
                        state = state,
                        onStartEmpty = { startWorkout(nextRaid) },
                        onStartPlan = { ids -> startWorkout("System Raid", ids) },
                        onOpenWorkout = { openEditor(it) },
                        onOpenLibrary = { nav.navigate(Routes.LIBRARY) },
                    )
                }
                composable(Routes.INSIGHT) {
                    InsightScreen(
                        state = state,
                        onStartPlan = { ids -> startWorkout("System Raid", ids) },
                        onOpenMuscle = { nav.navigate(Routes.muscle(it)) },
                        onOpenExercise = { nav.navigate(Routes.exercise(it)) },
                        onOpenResearch = { nav.navigate(Routes.RESEARCH) },
                    )
                }
                composable(Routes.GUILD) {
                    val gs by guild.state.collectAsStateWithLifecycle()
                    GuildScreen(
                        state = state,
                        guild = gs,
                        onRefresh = { guild.refresh(state.snapshot) },
                        onSendRequest = { guild.sendRequest(it, state.snapshot) },
                        onImportCard = { guild.importCard(it, state.profile?.hunterId) },
                        onJoinInvite = { guild.joinWithInvite(it, state.snapshot) },
                        onRespond = { r, ok -> guild.respond(r, ok, state.snapshot) },
                        onCancel = { guild.cancel(it) },
                        onOpenFriend = { nav.navigate(Routes.friend(it)) },
                        onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                        onDismissMessage = { guild.clearMessages() },
                    )
                }
                composable(
                    "workout/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments!!.getLong("id")
                    val vm = appViewModel(key = "editor-$id") { WorkoutViewModel(it, id) }
                    WorkoutEditorScreen(
                        vm = vm,
                        useLbs = state.useLbs,
                        onBack = { nav.popBackStack() },
                        onAddExercise = { nav.navigate(Routes.picker(id)) },
                        onOpenExercise = { nav.navigate(Routes.exercise(it)) },
                        onFinished = { saved ->
                            nav.popBackStack(Routes.STATUS, inclusive = false)
                            if (saved) {
                                nav.navigate(Routes.summary(id))
                                main.announceRaid(id)
                                guild.publishQuietly(main.state.value.snapshot)
                            } else main.notify("[SYSTEM] Empty raid discarded")
                        },
                        onDeleted = {
                            nav.popBackStack()
                            main.notify("[SYSTEM] Raid record deleted")
                        },
                    )
                }
                composable(
                    "workout/{id}/pick",
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments!!.getLong("id")
                    ExercisePickerScreen(
                        state = state,
                        // Activity-scoped: a ViewModel owned by this screen would be cleared by the pop.
                        onPick = { exId -> main.addExercise(id, exId); nav.popBackStack() },
                        onBack = { nav.popBackStack() },
                        onCreateCustom = { nav.navigate(Routes.CUSTOM) },
                    )
                }
                composable(
                    "summary/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments!!.getLong("id")
                    SummaryScreen(
                        state = state,
                        workoutId = id,
                        before = remember(id, state.workouts.size) { main.progressWithout(id) },
                        onDone = { nav.popBackStack(Routes.STATUS, inclusive = false) },
                    )
                }
                composable("muscle/{name}") { entry ->
                    val m = Muscle.fromName(entry.arguments?.getString("name") ?: "") ?: Muscle.CHEST
                    MuscleDetailScreen(
                        state = state, muscle = m,
                        onBack = { nav.popBackStack() },
                        onOpenExercise = { nav.navigate(Routes.exercise(it)) },
                    )
                }
                composable("exercise/{id}") { entry ->
                    val exId = entry.arguments?.getString("id") ?: ""
                    ExerciseDetailScreen(
                        state = state, exerciseId = exId,
                        onBack = { nav.popBackStack() },
                        onOpenMuscle = { nav.navigate(Routes.muscle(it)) },
                    )
                }
                composable("friend/{key}") { entry ->
                    val key = java.net.URLDecoder.decode(entry.arguments?.getString("key") ?: "", "UTF-8")
                    val friend = state.friends.firstOrNull { it.key == key }
                    FriendDetailScreen(
                        state = state, friend = friend,
                        onBack = { nav.popBackStack() },
                        onRemove = { f -> guild.removeFriend(f); nav.popBackStack() },
                    )
                }
                composable(Routes.SETTINGS) {
                    val gs by guild.state.collectAsStateWithLifecycle()
                    SettingsScreen(
                        state = state,
                        guild = gs,
                        onBack = { nav.popBackStack() },
                        onUpdateProfile = { main.updateProfile(it) },
                        onSaveCloud = { cfg -> guild.saveConfig(cfg); if (cfg != null) guild.refresh(state.snapshot) },
                        onExport = { main.exportBackup() },
                        onImport = { text, done -> main.importBackup(text, done) },
                        onOpenResearch = { nav.navigate(Routes.RESEARCH) },
                        notifications = { NotificationSettings() },
                    )
                }
                composable(Routes.LIBRARY) {
                    LibraryScreen(
                        state = state,
                        onBack = { nav.popBackStack() },
                        onOpenExercise = { nav.navigate(Routes.exercise(it)) },
                        onCreateCustom = { nav.navigate(Routes.CUSTOM) },
                    )
                }
                composable(Routes.CUSTOM) {
                    CustomExerciseScreen(
                        onBack = { nav.popBackStack() },
                        onSave = { name, p, s, eq, tr -> main.saveCustomExercise(name, p, s, eq, tr); nav.popBackStack() },
                    )
                }
                composable(Routes.RESEARCH) { ResearchScreen(onBack = { nav.popBackStack() }) }
            }

            if (activeId != null && route != null && !route.startsWith("workout/")) {
                ActiveRaidBanner(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    onResume = { openEditor(activeId) },
                )
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 64.dp)) { data ->
                Snackbar(
                    containerColor = Sys.PanelHi,
                    contentColor = Sys.Ice,
                    modifier = Modifier.border(1.dp, Sys.Cyan.copy(alpha = 0.6f), RoundedCornerShape(4.dp)),
                ) { Text(data.visuals.message, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        AnimatedVisibility(onTab, enter = fadeIn(), exit = fadeOut()) {
            BottomBar(route) { tab -> openTab(tab) }
        }
    }
}

@Composable
private fun ActiveRaidBanner(modifier: Modifier, onResume: () -> Unit) {
    Row(
        modifier
            .padding(12.dp)
            .fillMaxWidth()
            .neonGlow(Sys.Gold, 6.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xF0151A0C))
            .border(1.dp, Sys.Gold, RoundedCornerShape(4.dp))
            .clickable(onClick = onResume)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.PlayArrow, null, tint = Sys.Gold)
        Spacer(Modifier.width(8.dp))
        Text("RAID IN PROGRESS", style = MaterialTheme.typography.labelLarge, color = Sys.Gold)
        Spacer(Modifier.weight(1f))
        Text("RESUME ›", style = MaterialTheme.typography.labelLarge, color = Sys.Ice)
    }
}

@Composable
private fun BottomBar(current: String?, onSelect: (String) -> Unit) {
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Sys.Cyan.copy(alpha = 0.7f), Color.Transparent))))
        Row(Modifier.fillMaxWidth().background(Color(0xF205090F)).padding(vertical = 6.dp)) {
            for (t in tabs) {
                val sel = current == t.route
                Column(
                    Modifier.weight(1f).clickable { onSelect(t.route) }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (sel) Box(Modifier.size(30.dp).neonGlow(Sys.Cyan, 8.dp, 15.dp))
                        Icon(t.icon, t.label, tint = if (sel) Sys.Cyan else Sys.TextMute, modifier = Modifier.size(24.dp))
                    }
                    Text(
                        t.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sel) Sys.Ice else Sys.TextMute,
                    )
                }
            }
        }
    }
}
