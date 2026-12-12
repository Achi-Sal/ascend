package com.ascend.fitness.ui

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.ascend.fitness.MainActivity
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Boots the real activity: onboarding → status → every tab → start and abandon a raid. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-mdpi")
class AppLaunchTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    /** The UI never idles (glow animations), so step the clock and background work manually. */
    private fun waitFor(text: String, substring: Boolean = false) {
        repeat(300) {
            compose.mainClock.advanceTimeBy(50)
            ShadowLooper.idleMainLooper()
            if (compose.onAllNodes(hasText(text, substring = substring, ignoreCase = true)).fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(10)
        }
        compose.onRoot().captureRoboImage("build/screens/failed_waiting.png")
        error("'$text' never appeared")
    }

    /** Invoke the clickable node showing [text] (semantics action: touch injection needs a running clock). */
    private fun click(text: String) {
        compose.onAllNodes(hasText(text, ignoreCase = true) and hasClickAction())[0].performSemanticsAction(SemanticsActions.OnClick)
        // Let the 700 ms navigation cross-fade finish so the old screen leaves the tree.
        repeat(20) { compose.mainClock.advanceTimeBy(50); ShadowLooper.idleMainLooper() }
    }

    @Test fun firstLaunchToTabs() {
        compose.mainClock.autoAdvance = false
        waitFor("Begin your ascent?")
        click("Begin")
        waitFor("Hunter registration")
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("Ash")
        click("Awaken")
        waitFor("Daily Quest")
        compose.onRoot().captureRoboImage("build/screens/13_first_status.png")

        for ((tab, marker) in listOf("Ranks" to "[ RANKS ]", "Train" to "Gate open", "Analysis" to "Recommended raid", "Guild" to "Hunter license")) {
            click(tab)
            waitFor(marker)
        }
        compose.onRoot().captureRoboImage("build/screens/14_first_guild.png")

        click("Train")
        waitFor("Enter dungeon")
        click("Enter dungeon")
        waitFor("Add exercise")
        click("Add exercise")
        waitFor("System recommends")
        click("Bench Press (Barbell)")
        waitFor("+ Add set")
        compose.onRoot().captureRoboImage("build/screens/15_first_raid.png")
        click("Abandon raid")
        waitFor("[SYSTEM] Abandon raid?")
        click("Delete")
        waitFor("Gate open")
    }
}
