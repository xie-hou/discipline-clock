package com.discipline.clock.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal val CanvasGray = Color(0xFFF5F5F7)
internal val CardOutline = Color(0xFFE8E8ED)
internal val ReadyGreen = Color(0xFF34C759)
internal val ScheduleOrange = Color(0xFFFF9500)

private val Ink = Color(0xFF1D1D1F)
private val DisciplineColors = lightColorScheme(
    primary = Color(0xFF007AFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAF3FF),
    onPrimaryContainer = Color(0xFF0054AA),
    secondary = Color(0xFF176731),
    secondaryContainer = Color(0xFFEAF8ED),
    onSecondaryContainer = Color(0xFF176731),
    tertiary = ScheduleOrange,
    onTertiary = Ink,
    tertiaryContainer = Color(0xFFFFF3DF),
    onTertiaryContainer = Color(0xFF794500),
    error = Color(0xFFFF3B30),
    errorContainer = Color(0xFFFFEDEA),
    onErrorContainer = Color(0xFF981D16),
    background = CanvasGray,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = CanvasGray,
    onSurfaceVariant = Color(0xFF68686E),
    outline = Color(0xFF86868B),
    outlineVariant = CardOutline,
    surfaceTint = Color.Transparent
)

private val DisciplineTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp
    ),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp)
)

@Composable
fun DisciplineClockTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DisciplineColors, typography = DisciplineTypography, content = content)
}
