package com.ascend.fitness.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.MuscleProgress
import com.ascend.fitness.domain.Tier
import com.ascend.fitness.domain.TrainingStatus
import com.ascend.fitness.ui.body.BodyMap
import com.ascend.fitness.ui.body.BodySide
import com.ascend.fitness.ui.components.SystemLabel
import com.ascend.fitness.ui.theme.Sys

fun tierColor(t: Tier): Color = Color(t.argb)
fun statusColor(s: TrainingStatus): Color = Color(s.argb)

/** Glow intensity for a tier: the top tiers radiate. */
fun tierGlow(t: Tier): Float = when (t) {
    Tier.A -> 0.5f
    Tier.S -> 0.85f
    Tier.SS -> 1f
    else -> 0f
}

@Composable
fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Sys.Cyan) }
}

/** Front + back maps side by side. */
@Composable
fun DualBody(
    modifier: Modifier = Modifier,
    fill: (Muscle) -> Color,
    glow: (Muscle) -> Float = { 0f },
    highlight: Set<Muscle> = emptySet(),
    labels: Boolean = true,
    onTap: ((Muscle) -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        for (side in BodySide.entries) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                BodyMap(side, fill, Modifier.fillMaxWidth(), glow, highlight, onMuscleTap = onTap)
                if (labels) SystemLabel(side.name, Modifier.padding(top = 2.dp))
            }
        }
    }
}

fun rankFill(muscles: Map<Muscle, MuscleProgress>): (Muscle) -> Color = { m ->
    val t = muscles[m]?.tier ?: Tier.UNRANKED
    if (t == Tier.UNRANKED) Color(0xFF223049) else tierColor(t)
}

fun weeklyFill(muscles: Map<Muscle, MuscleProgress>): (Muscle) -> Color = { m ->
    muscles[m]?.let { statusColor(it.status) } ?: Color(0xFF223049)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Flow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

@Composable
fun Stars(rating: Int, modifier: Modifier = Modifier) {
    Text(
        "★".repeat(rating) + "☆".repeat((5 - rating).coerceAtLeast(0)),
        color = Sys.Gold, style = MaterialTheme.typography.labelMedium, modifier = modifier,
    )
}

@Composable
fun SpacerBox(h: Int) = Box(Modifier.padding(top = h.dp))
