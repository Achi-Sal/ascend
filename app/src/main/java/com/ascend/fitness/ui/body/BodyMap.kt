package com.ascend.fitness.ui.body

import android.graphics.Matrix
import android.graphics.Region
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.ui.theme.Sys

enum class BodySide { FRONT, BACK }

private class BodyGeometry(side: BodySide) {
    val silhouette: Path = buildPath(BodyPaths.SILHOUETTE, both = true)
    val details: List<Path> = if (side == BodySide.FRONT) BodyPaths.FRONT_DETAILS.map { buildPath(it, both = true) } else emptyList()
    val muscles: Map<Muscle, Path> = (if (side == BodySide.FRONT) BodyPaths.FRONT else BodyPaths.BACK)
        .mapValues { (_, list) -> Path().apply { list.forEach { addPath(buildPath(it, both = true)) } } }

    private val regions: Map<Muscle, Region> by lazy {
        val clip = Region(0, 0, (BodyPaths.WIDTH * HIT_SCALE).toInt(), (BodyPaths.HEIGHT * HIT_SCALE).toInt())
        val m = Matrix().apply { setScale(HIT_SCALE, HIT_SCALE) }
        muscles.mapValues { (_, p) ->
            val ap = android.graphics.Path(p.asAndroidPath()).apply { transform(m) }
            Region().apply { setPath(ap, clip) }
        }
    }

    fun hit(x: Float, y: Float): Muscle? {
        val hx = (x * HIT_SCALE).toInt(); val hy = (y * HIT_SCALE).toInt()
        regions.entries.firstOrNull { it.value.contains(hx, hy) }?.let { return it.key }
        // Forgiving taps: nearest muscle within a few units.
        for (r in 1..3) for ((dx, dy) in listOf(r to 0, -r to 0, 0 to r, 0 to -r)) {
            regions.entries.firstOrNull { it.value.contains(hx + dx * 8, hy + dy * 8) }?.let { return it.key }
        }
        return null
    }

    companion object {
        const val HIT_SCALE = 4f

        fun buildPath(d: String, both: Boolean): Path {
            val p = Path()
            append(p, SvgPath.parse(d, mirror = false))
            if (both) append(p, SvgPath.parse(d, mirror = true))
            return p
        }

        private fun append(p: Path, cmds: List<SvgPath.Cmd>) {
            for (c in cmds) when (c) {
                is SvgPath.Move -> p.moveTo(c.x, c.y)
                is SvgPath.Line -> p.lineTo(c.x, c.y)
                is SvgPath.Quad -> p.quadraticTo(c.x1, c.y1, c.x, c.y)
                is SvgPath.Cubic -> p.cubicTo(c.x1, c.y1, c.x2, c.y2, c.x, c.y)
                SvgPath.Close -> p.close()
            }
        }
    }
}

/**
 * Renders one side of the body with each muscle filled by [fill].
 * [glow] (0–1) adds an animated neon aura, used for top tiers.
 */
@Composable
fun BodyMap(
    side: BodySide,
    fill: (Muscle) -> Color,
    modifier: Modifier = Modifier,
    glow: (Muscle) -> Float = { 0f },
    highlight: Set<Muscle> = emptySet(),
    dimUnlisted: Boolean = false,
    onMuscleTap: ((Muscle) -> Unit)? = null,
) {
    val geo = remember(side) { BodyGeometry(side) }
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0.55f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse), label = "p",
    )
    val tapModifier = if (onMuscleTap != null) {
        Modifier.pointerInput(side) {
            detectTapGestures { pos ->
                val s = minOf(size.width / BodyPaths.WIDTH, size.height / BodyPaths.HEIGHT)
                val dx = (size.width - BodyPaths.WIDTH * s) / 2f
                val dy = (size.height - BodyPaths.HEIGHT * s) / 2f
                geo.hit((pos.x - dx) / s, (pos.y - dy) / s)?.let(onMuscleTap)
            }
        }
    } else Modifier

    Canvas(
        modifier
            .aspectRatio(BodyPaths.WIDTH / BodyPaths.HEIGHT)
            .semantics { contentDescription = "Body muscle map, ${side.name.lowercase()} view" }
            .then(tapModifier),
    ) {
        val s = minOf(size.width / BodyPaths.WIDTH, size.height / BodyPaths.HEIGHT)
        val dx = (size.width - BodyPaths.WIDTH * s) / 2f
        val dy = (size.height - BodyPaths.HEIGHT * s) / 2f
        withTransform({
            translate(dx, dy)
            scale(s, s, pivot = Offset.Zero)
        }) {
            val unit = 1f / s
            // Aura behind the body.
            drawCircle(
                Brush.radialGradient(listOf(Sys.Cyan.copy(alpha = 0.10f), Color.Transparent), center = Offset(100f, 170f), radius = 170f),
                radius = 170f, center = Offset(100f, 170f),
            )
            // Base silhouette.
            val baseBrush = Brush.verticalGradient(listOf(Color(0xFF16233A), Color(0xFF0D1728)), startY = 0f, endY = 400f)
            drawOval(baseBrush, topLeft = Offset(86f, 9f), size = Size(28f, 36f))
            drawPath(geo.silhouette, baseBrush)
            drawPath(geo.silhouette, Sys.Cyan.copy(alpha = 0.22f), style = Stroke(width = 1.2f * unit * 2))
            drawOval(Sys.Cyan.copy(alpha = 0.22f), topLeft = Offset(86f, 9f), size = Size(28f, 36f), style = Stroke(width = 1.2f * unit * 2))
            geo.details.forEach { drawPath(it, Color(0xFF1B2A44)) }

            // Glow pass for high tiers.
            for ((m, p) in geo.muscles) {
                val g = glow(m)
                if (g > 0f) {
                    val c = fill(m)
                    for (i in 3 downTo 1) {
                        drawPath(p, c.copy(alpha = 0.10f * g * pulse * (4 - i)), style = Stroke(width = i * 2.4f))
                    }
                }
            }
            for ((m, p) in geo.muscles) {
                val c = fill(m)
                val dim = dimUnlisted && highlight.isNotEmpty() && m !in highlight
                drawPath(p, Brush.verticalGradient(listOf(c, c.copy(alpha = 0.78f)), startY = 40f, endY = 400f), alpha = if (dim) 0.35f else 1f)
                drawPath(p, Sys.Void.copy(alpha = 0.85f), style = Stroke(width = 0.7f))
            }
            for (m in highlight) {
                geo.muscles[m]?.let {
                    drawPath(it, Sys.Ice.copy(alpha = 0.35f * pulse), style = Stroke(width = 3.2f))
                    drawPath(it, Sys.Ice, style = Stroke(width = 1.1f))
                }
            }
        }
    }
}
