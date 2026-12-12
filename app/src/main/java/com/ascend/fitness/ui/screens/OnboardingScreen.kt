package com.ascend.fitness.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.ui.Fmt
import com.ascend.fitness.ui.components.RankBadge
import com.ascend.fitness.ui.components.SystemButton
import com.ascend.fitness.ui.components.SystemChip
import com.ascend.fitness.ui.components.SystemPanel
import com.ascend.fitness.ui.components.SystemTextField
import com.ascend.fitness.ui.theme.Sys
import kotlinx.coroutines.delay

@Composable
fun OnboardingScreen(onAwaken: (name: String, bodyweightKg: Double, lbs: Boolean) -> Unit) {
    var step by rememberSaveable { mutableStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var bw by rememberSaveable { mutableStateOf("") }
    var lbs by rememberSaveable { mutableStateOf(false) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(250); revealed = true }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(32.dp))
        AnimatedVisibility(revealed, enter = fadeIn(tween(900)) + slideInVertically(tween(900)) { it / 4 }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RankBadge("?", Sys.Cyan, 72.dp, pulse = true)
                Spacer(Modifier.height(20.dp))
                if (step == 0) {
                    SystemPanel(Modifier.fillMaxWidth(), title = "Notification") {
                        Text(
                            "Latent potential detected.",
                            style = MaterialTheme.typography.titleLarge, color = Sys.Ice, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "The System will track every raid you clear, rank each of your ${Muscle.entries.size} muscle groups from E to SS, " +
                                "warn you when a group is being neglected, and recommend what to train next.",
                            style = MaterialTheme.typography.bodyMedium, color = Sys.TextDim, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(16.dp))
                        Text("Begin your ascent?", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                        SystemButton("Begin", { step = 1 }, Modifier.fillMaxWidth(), filled = true)
                    }
                } else {
                    SystemPanel(Modifier.fillMaxWidth(), title = "Hunter registration") {
                        SystemTextField(name, { name = it.take(24) }, "Hunter name", Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SystemChip("kg", !lbs, { lbs = false })
                            SystemChip("lb", lbs, { lbs = true })
                        }
                        Spacer(Modifier.height(10.dp))
                        SystemTextField(bw, { bw = it }, "Bodyweight (${Fmt.unit(lbs)}) · used for bodyweight lifts", Modifier.fillMaxWidth(), keyboardType = KeyboardType.Decimal)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Your data stays on this device. Friends see only what you share.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(16.dp))
                        SystemButton(
                            "Awaken",
                            {
                                val kg = Fmt.parseDouble(bw)?.let { Fmt.toKg(it, lbs) }?.takeIf { it in 25.0..350.0 } ?: 75.0
                                onAwaken(name.trim(), kg, lbs)
                            },
                            Modifier.fillMaxWidth(), filled = true, enabled = name.isNotBlank(),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}
