package com.ascend.fitness

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.ascend.fitness.notify.Notifier
import com.ascend.fitness.ui.AscendRoot
import com.ascend.fitness.ui.theme.AscendTheme

class MainActivity : ComponentActivity() {
    /** Text shared into the app (hunter cards, guild invites) waiting to be handled. */
    private val sharedText = mutableStateOf<String?>(null)

    /** Screen a tapped notification asks for (a NoteTarget name). */
    private val openTarget = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readIntent(intent)
        val container = (application as AscendApp).container
        setContent {
            AscendTheme {
                AscendRoot(
                    container = container,
                    sharedText = sharedText.value,
                    onSharedTextHandled = { sharedText.value = null },
                    openTarget = openTarget.value,
                    onOpenTargetHandled = { openTarget.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedText.value = it }
        }
        intent?.getStringExtra(Notifier.EXTRA_OPEN)?.let { openTarget.value = it }
    }
}
