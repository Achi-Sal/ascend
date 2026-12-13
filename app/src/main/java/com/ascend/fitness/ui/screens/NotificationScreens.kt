package com.ascend.fitness.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ascend.fitness.notify.NotifySettings
import com.ascend.fitness.ui.LocalContainer
import com.ascend.fitness.ui.components.SystemButton
import com.ascend.fitness.ui.components.SystemChip
import com.ascend.fitness.ui.components.SystemLabel
import com.ascend.fitness.ui.components.SystemPanel
import com.ascend.fitness.ui.theme.Sys

/** Whether the app may post notifications, and how to ask. Rechecked whenever the app resumes. */
class NotificationAccess(val enabled: Boolean, val request: () -> Unit)

@Composable
fun rememberNotificationAccess(): NotificationAccess {
    val container = LocalContainer.current
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(container.notifier.enabled()) }
    LifecycleResumeEffect(Unit) {
        enabled = container.notifier.enabled()
        onPauseOrDispose { }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        enabled = container.notifier.enabled()
        // Android stops showing the dialog after two refusals; send the user to settings instead.
        val activity = context.findActivity()
        if (!granted && activity != null && Build.VERSION.SDK_INT >= 33 &&
            !activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        ) openNotificationSettings(context)
    }
    return NotificationAccess(enabled) {
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else openNotificationSettings(context)
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

/** Card on the Status screen until notifications are allowed or the user says not now. */
@Composable
fun NotificationPrompt(onEnable: () -> Unit, onDismiss: () -> Unit) {
    SystemPanel(Modifier.fillMaxWidth(), title = "System alert", accent = Sys.Violet) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Filled.NotificationsActive, null, tint = Sys.Violet, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "Allow notifications so the System can tell you when your rest is over, remind you about daily quests " +
                    "and streaks, flag neglected muscles and announce friend requests.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SystemButton("Enable", onEnable, Modifier.weight(1f), accent = Sys.Violet, filled = true)
            SystemButton("Not now", onDismiss, Modifier.weight(1f), accent = Sys.TextDim)
        }
    }
}

/** Settings → Notifications, connected to the app's stored preferences. */
@Composable
fun NotificationSettings() {
    val container = LocalContainer.current
    val settings by container.notifyPrefs.settings.collectAsStateWithLifecycle()
    val access = rememberNotificationAccess()
    var testMsg by remember { mutableStateOf<String?>(null) }
    NotificationsPanel(
        settings = settings,
        enabled = access.enabled,
        onEnable = access.request,
        onChange = { container.notifyPrefs.update(it) },
        onTest = {
            testMsg = if (container.notifier.test()) "Test notification sent." else "Notifications are blocked for Ascend."
        },
        message = testMsg,
    )
}

@Composable
fun NotificationsPanel(
    settings: NotifySettings,
    enabled: Boolean,
    onEnable: () -> Unit,
    onChange: ((NotifySettings) -> NotifySettings) -> Unit,
    onTest: () -> Unit,
    message: String? = null,
) {
    SystemPanel(Modifier.fillMaxWidth(), title = "Notifications", accent = if (enabled) Sys.Cyan else Sys.Violet) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (enabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff, null,
                tint = if (enabled) Sys.Success else Sys.Gold,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (enabled) "Allowed on this device" else "Blocked: Android won't show any",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
            )
            if (!enabled) SystemButton("Enable", onEnable, accent = Sys.Violet, filled = true)
        }
        Spacer(Modifier.height(6.dp))
        Toggle("Rest timer", "Countdown on the lock screen, then an alert with your next set", settings.rest) { v -> onChange { it.copy(rest = v) } }
        Toggle("Daily quest", "A reminder at your reminder time if today's quest isn't done", settings.quest) { v -> onChange { it.copy(quest = v) } }
        Toggle(
            "Training reminders",
            "Streak in danger, comeback after a break, neglected muscles, close to a tier up. At most one a day.",
            settings.training,
        ) { v -> onChange { it.copy(training = v) } }
        Toggle("Weekly report", "Monday morning: raids, sets, XP and missed muscles", settings.weekly) { v -> onChange { it.copy(weekly = v) } }
        Toggle("System messages", "Raid results, level and rank ups, tier ups, records, quest complete", settings.system) { v -> onChange { it.copy(system = v) } }
        Toggle("Guild", "Friend requests, accepted requests, friends' level ups and leaderboard passes", settings.guild) { v -> onChange { it.copy(guild = v) } }

        Spacer(Modifier.height(10.dp))
        SystemLabel("Reminder time")
        Flow(Modifier.padding(top = 4.dp)) {
            listOf(9, 12, 17, 18, 19, 20).forEach { h ->
                SystemChip("%02d:00".format(h), settings.reminderHour == h, { onChange { it.copy(reminderHour = h) } })
            }
        }
        Spacer(Modifier.height(10.dp))
        SystemLabel("Rest between sets")
        Flow(Modifier.padding(top = 4.dp)) {
            listOf(60, 90, 120, 180, 240).forEach { sec ->
                SystemChip("%d:%02d".format(sec / 60, sec % 60), settings.restSeconds == sec, { onChange { it.copy(restSeconds = sec) } })
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Quiet hours 22:00–08:00: reminders wait until morning. Reminders also wait while the app is open.",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(10.dp))
        SystemButton("Send test notification", onTest, Modifier.fillMaxWidth(), icon = Icons.Filled.NotificationsActive, enabled = enabled)
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Sys.CyanSoft, modifier = Modifier.padding(top = 6.dp)) }
    }
}

@Composable
private fun Toggle(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Sys.Ice)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked, onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Sys.Void, checkedTrackColor = Sys.Cyan, checkedBorderColor = Sys.Cyan,
                uncheckedThumbColor = Sys.TextDim, uncheckedTrackColor = Sys.PanelHi, uncheckedBorderColor = Sys.Line,
            ),
        )
    }
}
