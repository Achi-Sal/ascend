package com.ascend.fitness.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ascend.fitness.data.db.ProfileEntity
import com.ascend.fitness.data.equipmentSet
import com.ascend.fitness.data.friends.CloudConfig
import com.ascend.fitness.data.friends.ShareCodes
import com.ascend.fitness.domain.Equipment
import com.ascend.fitness.ui.AppState
import com.ascend.fitness.ui.Fmt
import com.ascend.fitness.ui.GuildState
import com.ascend.fitness.ui.components.SystemButton
import com.ascend.fitness.ui.components.SystemChip
import com.ascend.fitness.ui.components.SystemHeader
import com.ascend.fitness.ui.components.SystemLabel
import com.ascend.fitness.ui.components.SystemPanel
import com.ascend.fitness.ui.components.SystemTextField
import com.ascend.fitness.ui.theme.Sys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun SettingsScreen(
    state: AppState,
    guild: GuildState,
    onBack: () -> Unit,
    onUpdateProfile: ((ProfileEntity) -> ProfileEntity) -> Unit,
    onSaveCloud: (CloudConfig?) -> Unit,
    onExport: suspend () -> String,
    onImport: (String, (Result<Unit>) -> Unit) -> Unit,
    onOpenResearch: () -> Unit,
    notifications: @Composable () -> Unit = {},
) {
    val profile = state.profile ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var backupMsg by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            backupMsg = runCatching {
                val json = onExport()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } ?: error("Cannot open file")
                }
                "Backup saved (${state.workouts.size} raids)."
            }.getOrElse { "Export failed: ${it.message}" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = runCatching {
                withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }
            }.getOrNull()
            if (text == null) { backupMsg = "Could not read that file."; return@launch }
            onImport(text) { r -> backupMsg = r.fold({ "Backup restored." }, { "Import failed: ${it.message}" }) }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SystemHeader("Settings", leading = { BackButton(onBack) })
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

            // ── Profile
            SystemPanel(Modifier.fillMaxWidth(), title = "Hunter profile") {
                var name by rememberSaveable(profile.name) { mutableStateOf(profile.name) }
                var bw by rememberSaveable(profile.bodyweightKg, profile.useLbs) { mutableStateOf(Fmt.num(Fmt.fromKg(profile.bodyweightKg, profile.useLbs))) }
                SystemTextField(name, { name = it.take(24) }, "Name", Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SystemTextField(bw, { bw = it }, "Bodyweight (${Fmt.unit(profile.useLbs)})", Modifier.fillMaxWidth(), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(8.dp))
                SystemButton("Save profile", {
                    val kg = Fmt.parseDouble(bw)?.let { Fmt.toKg(it, profile.useLbs) } ?: profile.bodyweightKg
                    onUpdateProfile { it.copy(name = name.trim().ifEmpty { it.name }, bodyweightKg = kg) }
                }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
                Spacer(Modifier.height(10.dp))
                SystemLabel("Units")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    SystemChip("Kilograms", !profile.useLbs, { onUpdateProfile { it.copy(useLbs = false) } })
                    SystemChip("Pounds", profile.useLbs, { onUpdateProfile { it.copy(useLbs = true) } })
                }
                Spacer(Modifier.height(10.dp))
                Text("Hunter ID: ${profile.hunterId}", style = MaterialTheme.typography.bodySmall)
            }

            // ── Training
            SystemPanel(Modifier.fillMaxWidth(), title = "Training targets") {
                SystemLabel("Weekly hard sets per muscle")
                Flow(Modifier.padding(top = 4.dp)) {
                    listOf(6 to "Maintain", 10 to "Grow", 14 to "Push", 20 to "Specialise").forEach { (n, l) ->
                        SystemChip("$n · $l", profile.weeklyTarget == n, { onUpdateProfile { it.copy(weeklyTarget = n) } })
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "≥10 weekly sets per muscle produced more growth than <5 in a meta-analysis (Schoenfeld 2017); returns diminish at high volumes (Pelland 2025).",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(10.dp))
                SystemLabel("Equipment available · suggestions only use these")
                val eq = profile.equipmentSet()
                Flow(Modifier.padding(top = 4.dp)) {
                    Equipment.entries.forEach { e ->
                        SystemChip(e.label, e in eq, {
                            val next = if (e in eq) eq - e else eq + e
                            onUpdateProfile { it.copy(equipment = next.joinToString(",") { x -> x.name }) }
                        })
                    }
                }
            }

            notifications()

            // ── Guild server
            SystemPanel(Modifier.fillMaxWidth(), title = "Guild server", accent = if (guild.connected) Sys.Success else Sys.Cyan) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (guild.connected) Icons.Filled.CloudDone else Icons.Filled.CloudOff, null, tint = if (guild.connected) Sys.Success else Sys.TextDim)
                    Spacer(Modifier.padding(start = 8.dp))
                    Text(
                        when {
                            guild.connected -> "Online · project ${guild.config?.projectId}"
                            guild.configured -> "Configured · not connected"
                            else -> "Not configured (offline cards only)"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Live friend requests use your own free Firebase project (Anonymous Auth + Firestore). " +
                        "One person creates it, then shares the invite code so everyone joins the same guild. Setup steps are in the README of the Ascend repository.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                var apiKey by rememberSaveable { mutableStateOf(guild.config?.apiKey ?: "") }
                var appId by rememberSaveable { mutableStateOf(guild.config?.appId ?: "") }
                var projectId by rememberSaveable { mutableStateOf(guild.config?.projectId ?: "") }
                LaunchedEffect(guild.config) {
                    guild.config?.let { apiKey = it.apiKey; appId = it.appId; projectId = it.projectId }
                }
                SystemTextField(apiKey, { apiKey = it.trim() }, "Web API key", Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                SystemTextField(appId, { appId = it.trim() }, "App ID (1:…:android:…)", Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                SystemTextField(projectId, { projectId = it.trim() }, "Project ID", Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                val cfg = CloudConfig(apiKey, appId, projectId)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SystemButton("Connect", { onSaveCloud(cfg) }, Modifier.weight(1f), filled = true, enabled = cfg.isValid && !guild.busy)
                    if (guild.configured) SystemButton("Disconnect", { onSaveCloud(null) }, Modifier.weight(1f), accent = Sys.Danger)
                }
                if (guild.config?.isValid == true) {
                    Spacer(Modifier.height(8.dp))
                    SystemButton("Share guild invite", {
                        shareText(context, "Join my Ascend guild — paste this into Guild › Add hunter:\n\n${ShareCodes.encodeGuild(guild.config)}", "Share guild invite")
                    }, Modifier.fillMaxWidth(), icon = Icons.Filled.Share)
                }
                guild.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Sys.Danger, modifier = Modifier.padding(top = 6.dp)) }
            }

            // ── Backup
            SystemPanel(Modifier.fillMaxWidth(), title = "Backup") {
                Text(
                    "Everything lives on this device. Export a JSON backup before reinstalling or switching phones.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SystemButton("Export", { exportLauncher.launch("ascend-backup-${LocalDate.now()}.json") }, Modifier.weight(1f), icon = Icons.Filled.Download)
                    SystemButton("Import", { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, Modifier.weight(1f), icon = Icons.Filled.Upload)
                }
                backupMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Sys.CyanSoft, modifier = Modifier.padding(top = 6.dp)) }
            }

            SystemButton("Research basis", onOpenResearch, Modifier.fillMaxWidth(), icon = Icons.Filled.Science)
            Text(
                "Ascend · personal training log. Rajdhani font © Indian Type Foundry (SIL OFL 1.1).",
                style = MaterialTheme.typography.bodySmall, color = Sys.TextMute,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}
