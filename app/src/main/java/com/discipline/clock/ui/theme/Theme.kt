package com.discipline.clock.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal val CanvasGray = Color(0xFFF5F5F7)
internal val CardOutline = Color(0xFFE8E8ED)
internal val ReadyGreen = Color(0xFF34C759)
internal val ScheduleOrange = Color(0xFFFF9500)
internal data class ClockAtmosphere(val top: Color, val bottom: Color, val dial: Color, val accent: Color)

private val Everyday = ClockAtmosphere(Color(0xFFF6F6F9), Color(0xFFECEEF3), Color(0xFFEFF1F5), Color(0xFF385671))
private val Champagne = ClockAtmosphere(Color(0xFFFDF8F0), Color(0xFFF7EFE2), Color(0xFFF9EAD0), Color(0xFF85551F))
internal val LocalClockAtmosphere = compositionLocalOf { Everyday }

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
fun DisciplineClockTheme(cheatDay: Boolean = false, content: @Composable () -> Unit) {
    val target = if (cheatDay) Champagne else Everyday
    val motion = spring<Color>(dampingRatio = Spring.DampingRatioMediumBouncy)
    val top by animateColorAsState(target.top, motion, label = "canvas top")
    val bottom by animateColorAsState(target.bottom, motion, label = "canvas bottom")
    val dial by animateColorAsState(target.dial, motion, label = "dial")
    val accent by animateColorAsState(target.accent, motion, label = "accent")
    CompositionLocalProvider(LocalClockAtmosphere provides ClockAtmosphere(top, bottom, dial, accent)) {
        MaterialTheme(
            colorScheme = DisciplineColors.copy(primary = accent, background = top, surfaceVariant = dial),
            typography = DisciplineTypography,
            content = content
        )
    }
}
