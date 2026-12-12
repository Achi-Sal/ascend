package com.ascend.fitness.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ascend.fitness.R

/** "System" palette: a dark void with glowing cyan interface windows. */
object Sys {
    val Void = Color(0xFF04060C)
    val Deep = Color(0xFF070C18)
    val Panel = Color(0xE60A1426)
    val PanelSolid = Color(0xFF0A1426)
    val PanelHi = Color(0xFF10203A)
    val Line = Color(0xFF1C3354)
    val Cyan = Color(0xFF38BDF8)
    val CyanSoft = Color(0xFF7DD3FC)
    val Ice = Color(0xFFE0F2FE)
    val Blue = Color(0xFF3B82F6)
    val Violet = Color(0xFF8B5CF6)
    val Gold = Color(0xFFFBBF24)
    val Danger = Color(0xFFF87171)
    val DangerDeep = Color(0xFFB91C1C)
    val Success = Color(0xFF34D399)
    val Text = Color(0xFFE6F4FF)
    val TextDim = Color(0xFF9DB7D5)
    val TextMute = Color(0xFF5F7896)
}

val Rajdhani = FontFamily(
    Font(R.font.rajdhani_medium, FontWeight.Medium),
    Font(R.font.rajdhani_semibold, FontWeight.SemiBold),
    Font(R.font.rajdhani_bold, FontWeight.Bold),
)

private val base = TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Medium, color = Sys.Text)

val AscendTypography = Typography(
    displayLarge = base.copy(fontSize = 56.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp),
    displayMedium = base.copy(fontSize = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp),
    displaySmall = base.copy(fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
    headlineLarge = base.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
    headlineMedium = base.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
    headlineSmall = base.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
    titleLarge = base.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp),
    titleMedium = base.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp),
    titleSmall = base.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp),
    bodyLarge = base.copy(fontSize = 17.sp, lineHeight = 22.sp),
    bodyMedium = base.copy(fontSize = 15.5.sp, lineHeight = 20.sp),
    bodySmall = base.copy(fontSize = 13.5.sp, lineHeight = 17.sp, color = Sys.TextDim),
    labelLarge = base.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp),
    labelMedium = base.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp),
    labelSmall = base.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp),
)

private val scheme = darkColorScheme(
    primary = Sys.Cyan,
    onPrimary = Sys.Void,
    primaryContainer = Sys.PanelHi,
    onPrimaryContainer = Sys.Ice,
    secondary = Sys.Violet,
    onSecondary = Sys.Ice,
    tertiary = Sys.Gold,
    background = Sys.Void,
    onBackground = Sys.Text,
    surface = Sys.PanelSolid,
    onSurface = Sys.Text,
    surfaceVariant = Sys.PanelHi,
    onSurfaceVariant = Sys.TextDim,
    surfaceContainer = Sys.PanelSolid,
    surfaceContainerHigh = Sys.PanelHi,
    surfaceContainerHighest = Sys.PanelHi,
    surfaceContainerLow = Sys.Deep,
    outline = Sys.Line,
    outlineVariant = Sys.Line,
    error = Sys.Danger,
    onError = Sys.Void,
)

@Composable
fun AscendTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = AscendTypography, content = content)
}

fun Long.toColor(): Color = Color(this)
