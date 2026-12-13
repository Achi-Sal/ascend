package com.ascend.fitness.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.ascend.fitness.notify.NotifySettings
import com.ascend.fitness.ui.screens.NotificationPrompt
import com.ascend.fitness.ui.screens.NotificationsPanel
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ascend.fitness.data.friends.FriendRequest
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.ui.components.SystemBackground
import com.ascend.fitness.ui.screens.ExerciseDetailScreen
import com.ascend.fitness.ui.screens.FriendDetailScreen
import com.ascend.fitness.ui.screens.GuildScreen
import com.ascend.fitness.ui.screens.InsightScreen
import com.ascend.fitness.ui.screens.MuscleDetailScreen
import com.ascend.fitness.ui.screens.OnboardingScreen
import com.ascend.fitness.ui.screens.RanksScreen
import com.ascend.fitness.ui.screens.ResearchScreen
import com.ascend.fitness.ui.screens.StatusScreen
import com.ascend.fitness.ui.screens.SummaryScreen
import com.ascend.fitness.ui.screens.TrainScreen
import com.ascend.fitness.ui.theme.AscendTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders every main screen with half a year of demo data. Run with
 * `./gradlew :app:recordRoborazziDebug`; images land in app/build/screens/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h1900dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val state = DemoData.state()

    /** The UI has infinite glow animations, so drive the clock by hand instead of waiting for idle. */
    private fun shot(name: String, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { AscendTheme { SystemBackground { Box(Modifier.fillMaxSize()) { content() } } } }
        compose.mainClock.advanceTimeBy(2_000)
        compose.onRoot().captureRoboImage("build/screens/$name.png")
    }

    @Test fun status() = shot("01_status") {
        StatusScreen(state, onStartWorkout = {}, onAcceptQuest = {}, onOpenMuscle = {}, onOpenRanks = {}, onOpenSettings = {}, onOpenLibrary = {}, onOpenInsight = {})
    }

    @Test fun ranks() = shot("02_ranks") { RanksScreen(state, onOpenMuscle = {}) }

    @Test fun train() = shot("03_train") {
        TrainScreen(state, onStartEmpty = {}, onStartPlan = {}, onOpenWorkout = {}, onOpenLibrary = {})
    }

    @Test fun insight() = shot("04_insight") {
        InsightScreen(state, onStartPlan = {}, onOpenMuscle = {}, onOpenExercise = {}, onOpenResearch = {})
    }

    @Test fun guild() = shot("05_guild") {
        GuildScreen(
            state,
            GuildState(
                configured = true, connected = true,
                incoming = listOf(FriendRequest("a_b", "a", "b", "Rook", "Q7PD-4ZZM", "Ash", "7KQ2-M9TX")),
            ),
            onRefresh = {}, onSendRequest = {}, onImportCard = {}, onJoinInvite = {}, onRespond = { _, _ -> },
            onCancel = {}, onOpenFriend = {}, onOpenSettings = {}, onDismissMessage = {},
        )
    }

    @Test fun friend() = shot("06_friend") {
        FriendDetailScreen(state, state.friends.first(), onBack = {}, onRemove = {})
    }

    @Test fun muscle() = shot("07_muscle_hamstrings") {
        MuscleDetailScreen(state, Muscle.HAMSTRINGS, onBack = {}, onOpenExercise = {})
    }

    @Test fun exercise() = shot("08_exercise_bench") {
        ExerciseDetailScreen(state, "bench_press", onBack = {}, onOpenMuscle = {})
    }

    @Test fun summary() = shot("09_summary") {
        val last = state.workouts.last()
        val before = com.ascend.fitness.domain.ProgressEngine.compute(state.workouts.dropLast(1), state.catalog, now = state.now)
        SummaryScreen(state, last.id, before, onDone = {})
    }

    @Test fun onboarding() = shot("10_onboarding") { OnboardingScreen(onAwaken = { _, _, _ -> }) }

    @Test fun research() = shot("11_research") { ResearchScreen(onBack = {}) }

    @Test fun notifications() = shot("13_notifications") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NotificationPrompt(onEnable = {}, onDismiss = {})
            NotificationsPanel(
                settings = NotifySettings(weekly = false), enabled = true,
                onEnable = {}, onChange = {}, onTest = {}, message = "Test notification sent.",
            )
        }
    }
}
