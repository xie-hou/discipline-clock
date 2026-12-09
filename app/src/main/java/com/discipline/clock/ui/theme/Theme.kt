package com.discipline.clock.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import com.discipline.clock.ui.LiquidSkins
import com.discipline.clock.ui.LiquidPressIndication
import com.discipline.clock.ui.LocalLiquidSkin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal val CanvasGray = Color(0xFFF6F6F9)
internal val CardOutline = Color(0xFFE2E7DF)
internal val ReadyGreen = Color(0xFF4DA65D)
internal val ScheduleOrange = Color(0xFFFF9500)
internal data class ClockAtmosphere(val top: Color, val bottom: Color, val dial: Color, val accent: Color)

private val Everyday = ClockAtmosphere(Color(0xFFF6F6F9), Color(0xFFECEEF3), Color(0xFFE5EEE4), Color(0xFF3E6447))
private val Champagne = ClockAtmosphere(Color(0xFFFDF8F0), Color(0xFFF7EFE2), Color(0xFFF7E8CC), Color(0xFF89511E))
internal val LocalClockAtmosphere = compositionLocalOf { Everyday }

internal class ClockFacePalette(
    val paper: Color, val accent: Color, val label: Color, val secondary: Color,
    val tertiary: Color, val track: Color
) {
    val ink = label
    val muted = secondary
}

private val EverydayFace = ClockFacePalette(Color(0xFFFFFAF3), Color(0xFFCF741F), Color(0xFF8A4516),
    Color(0xFF87522D), Color(0xFF59514A), Color(0xFFEAE1D6))
private val ChampagneFace = ClockFacePalette(Color(0xFFFFF6E5), Color(0xFFC39957), Color(0xFF76501F),
    Color(0xFF9C7541), Color(0xFF755A36), Color(0xFFEEE0C8))
internal val LocalClockFacePalette = compositionLocalOf { EverydayFace }

private val Ink = Color(0xFF222622)
private val DisciplineColors = lightColorScheme(
    primary = Color(0xFF3E6447),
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
    onSurfaceVariant = Color(0xFF62695E),
    outline = Color(0xFF86868B),
    outlineVariant = CardOutline,
    surfaceTint = Color.Transparent
)

private val DisciplineTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 29.sp, lineHeight = 34.sp, letterSpacing = (-1.4).sp
    ),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp)
)

@Composable
fun DisciplineClockTheme(cheatDay: Boolean = false, skinIndex: Int = 0, content: @Composable () -> Unit) {
    val skin = LiquidSkins[skinIndex.coerceIn(0, 3)]
    val scheme = if (skin.dark) darkColorScheme(
        primaryContainer = Color(0xFF263757), onPrimaryContainer = Color(0xFFC5D9FF),
        surfaceVariant = Color(0xFF222B45), outlineVariant = Color(0xFF414963),
        surfaceTint = Color.Transparent
    ) else DisciplineColors
    val target = ClockAtmosphere(skin.base, skin.base, skin.base.copy(alpha = .20f), skin.accent)
    val motion = spring<Color>(dampingRatio = Spring.DampingRatioNoBouncy)
    val top by animateColorAsState(target.top, motion, label = "canvas top")
    val bottom by animateColorAsState(target.bottom, motion, label = "canvas bottom")
    val dial by animateColorAsState(target.dial, motion, label = "dial")
    val accent by animateColorAsState(target.accent, motion, label = "accent")
    CompositionLocalProvider(
        LocalLiquidSkin provides skin,
        LocalContentColor provides skin.ink,
        LocalClockAtmosphere provides ClockAtmosphere(top, bottom, dial, accent),
        LocalClockFacePalette provides ClockFacePalette(skin.base, skin.accent, skin.ink, skin.ink.copy(alpha = .75f), skin.ink, skin.accent.copy(alpha = .12f))
    ) {
        MaterialTheme(
            colorScheme = scheme.copy(primary = accent, background = top, surface = skin.base, onSurface = skin.ink, onBackground = skin.ink, onSurfaceVariant = skin.ink.copy(alpha = .75f), onPrimary = if (skin.dark) skin.base else Color.White),
            typography = DisciplineTypography,
        ) {
            CompositionLocalProvider(LocalIndication provides LiquidPressIndication(skin.accent, skin.dark), content = content)
        }
    }
}
