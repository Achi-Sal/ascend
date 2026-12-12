package com.ascend.fitness.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ascend.fitness.ui.theme.Rajdhani
import com.ascend.fitness.ui.theme.Sys

/** Void background with a faint HUD grid and a blue glow from the top. */
@Composable
fun SystemBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .fillMaxSize()
            .background(Sys.Void)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0xFF0B2447).copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(size.width * 0.5f, -size.height * 0.05f),
                        radius = size.maxDimension * 0.75f,
                    ),
                )
                val step = 28.dp.toPx()
                val c = Sys.Cyan.copy(alpha = 0.035f)
                var x = 0f
                while (x < size.width) { drawLine(c, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
                var y = 0f
                while (y < size.height) { drawLine(c, Offset(0f, y), Offset(size.width, y), 1f); y += step }
            },
        content = content,
    )
}

/** Draws a soft neon glow around a rounded rectangle. */
fun Modifier.neonGlow(color: Color, radius: Dp = 6.dp, corner: Dp = 4.dp, intensity: Float = 1f) = drawBehind {
    val r = corner.toPx()
    val steps = 5
    for (i in steps downTo 1) {
        val spread = radius.toPx() * i / steps
        drawRoundRect(
            color = color.copy(alpha = 0.07f * intensity * (steps - i + 1) / steps),
            topLeft = Offset(-spread, -spread),
            size = Size(size.width + spread * 2, size.height + spread * 2),
            cornerRadius = CornerRadius(r + spread),
            style = Stroke(width = spread),
        )
    }
}

/** HUD corner brackets. */
fun Modifier.cornerBrackets(color: Color, len: Dp = 10.dp, width: Dp = 2.dp) = drawBehind {
    val l = len.toPx(); val w = width.toPx()
    val pts = listOf(
        Offset(0f, 0f) to (1 to 1), Offset(size.width, 0f) to (-1 to 1),
        Offset(0f, size.height) to (1 to -1), Offset(size.width, size.height) to (-1 to -1),
    )
    for ((o, d) in pts) {
        drawLine(color, o, Offset(o.x + l * d.first, o.y), w, StrokeCap.Square)
        drawLine(color, o, Offset(o.x, o.y + l * d.second), w, StrokeCap.Square)
    }
}

/**
 * The signature "System window": translucent navy panel, cyan hairline
 * border with glow, corner brackets and an optional bracketed title.
 */
@Composable
fun SystemPanel(
    modifier: Modifier = Modifier,
    title: String? = null,
    accent: Color = Sys.Cyan,
    trailing: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(4.dp)
    Column(
        modifier
            .neonGlow(accent, 5.dp, 4.dp, 0.8f)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Sys.Panel, Color(0xEE081120))))
            .border(BorderStroke(1.dp, accent.copy(alpha = 0.55f)), shape)
            .cornerBrackets(accent)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
    ) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("◆", color = accent, fontSize = 11.sp)
                Spacer(Modifier.width(6.dp))
                Text(title.uppercase(), style = MaterialTheme.typography.labelLarge, color = accent)
                Spacer(Modifier.weight(1f))
                trailing?.invoke()
            }
            Box(
                Modifier.padding(top = 6.dp, bottom = 10.dp).fillMaxWidth().height(1.dp)
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.7f), Color.Transparent))),
            )
        }
        content()
    }
}

/** Hexagonal rank badge with a glowing letter. */
@Composable
fun RankBadge(label: String, color: Color, size: Dp = 44.dp, modifier: Modifier = Modifier, pulse: Boolean = false) {
    val glow = if (pulse) {
        val t = rememberInfiniteTransition(label = "badge")
        t.animateFloat(0.5f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse), label = "g").value
    } else 0.7f
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width; val h = this.size.height
            val hex = Path().apply {
                moveTo(w * 0.5f, 0f); lineTo(w, h * 0.25f); lineTo(w, h * 0.75f)
                lineTo(w * 0.5f, h); lineTo(0f, h * 0.75f); lineTo(0f, h * 0.25f); close()
            }
            for (i in 4 downTo 1) {
                drawPath(hex, color.copy(alpha = 0.06f * glow * (5 - i)), style = Stroke(width = i * 3.dp.toPx()))
            }
            drawPath(hex, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), Color(0xFF050A14))))
            drawPath(hex, color, style = Stroke(width = 1.5.dp.toPx()))
        }
        Text(
            label,
            fontFamily = Rajdhani,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * if (label.length > 1) 0.36f else 0.48f).sp,
            color = Sys.Ice,
            textAlign = TextAlign.Center,
        )
    }
}

/** Animated progress bar with gradient fill and a glowing tip. */
@Composable
fun SystemBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = Sys.Cyan,
    height: Dp = 8.dp,
    secondary: Color = Sys.Violet,
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900), label = "bar")
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(Color(0xFF0E1B30), cornerRadius = r)
        drawRoundRect(Sys.Line, cornerRadius = r, style = Stroke(1f))
        if (p > 0f) {
            val w = size.width * p
            drawRoundRect(
                Brush.horizontalGradient(listOf(secondary, color), endX = w),
                size = Size(w, size.height), cornerRadius = r,
            )
            drawCircle(color.copy(alpha = 0.35f), radius = size.height * 1.1f, center = Offset(w, size.height / 2))
        }
    }
}

@Composable
fun SystemButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Sys.Cyan,
    icon: ImageVector? = null,
    filled: Boolean = false,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(3.dp)
    val a = if (enabled) accent else Sys.TextMute
    Row(
        modifier
            .then(if (enabled && filled) Modifier.neonGlow(a, 6.dp, 3.dp) else Modifier)
            .clip(shape)
            .background(if (filled) Brush.horizontalGradient(listOf(a.copy(alpha = 0.85f), Sys.Violet.copy(alpha = 0.85f))) else Brush.linearGradient(listOf(a.copy(alpha = 0.08f), a.copy(alpha = 0.08f))))
            .border(1.dp, a.copy(alpha = if (filled) 1f else 0.7f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (filled) Sys.Void else a, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = if (filled) Sys.Void else a,
            maxLines = 1,
        )
    }
}

@Composable
fun SystemChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Sys.Cyan,
) {
    val shape = RoundedCornerShape(2.dp)
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) Sys.Void else Sys.TextDim,
        modifier = modifier
            .clip(shape)
            .background(if (selected) color else Color(0x330E1B30))
            .border(1.dp, if (selected) color else Sys.Line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

/** A small tag carrying a color swatch plus its label, so color is never the only cue. */
@Composable
fun StatusTag(label: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(2.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).clip(RoundedCornerShape(1.dp)).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Sys.Text)
    }
}

@Composable
fun SystemLabel(text: String, modifier: Modifier = Modifier, color: Color = Sys.TextMute) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = color, modifier = modifier)
}

@Composable
fun KeyValue(key: String, value: String, modifier: Modifier = Modifier, valueColor: Color = Sys.Text) {
    Column(modifier) {
        SystemLabel(key)
        Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor)
    }
}

@Composable
fun SystemTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    placeholder: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label.uppercase(), style = MaterialTheme.typography.labelSmall) },
        placeholder = placeholder?.let { { Text(it, color = Sys.TextMute) } },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Sys.Cyan,
            unfocusedBorderColor = Sys.Line,
            focusedLabelColor = Sys.Cyan,
            unfocusedLabelColor = Sys.TextMute,
            cursorColor = Sys.Cyan,
            focusedContainerColor = Color(0x660A1426),
            unfocusedContainerColor = Color(0x660A1426),
        ),
        modifier = modifier,
    )
}

/** Screen header: bracketed title with an optional subtitle and trailing actions. */
@Composable
fun SystemHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    padH: Dp = 16.dp,
    actions: @Composable () -> Unit = {},
) {
    Row(modifier.fillMaxWidth().padding(horizontal = padH, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(
                "[ ${title.uppercase()} ]",
                style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 3.sp),
                color = Sys.Ice,
            )
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Sys.TextDim)
        }
        actions()
    }
}

@Composable
fun EmptyNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Sys.TextMute,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().padding(vertical = 16.dp),
    )
}

/** Big glowing number used for XP/level headlines. */
@Composable
fun GlowNumber(text: String, color: Color = Sys.Ice, size: Int = 44, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = TextStyle(
            fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = size.sp, color = color,
            shadow = androidx.compose.ui.graphics.Shadow(Sys.Cyan.copy(alpha = 0.8f), Offset.Zero, 18f),
        ),
    )
}
