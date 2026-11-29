package com.discipline.clock.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DisciplineColors = darkColorScheme(
    primary = Color(0xFFC5CAFF),
    onPrimary = Color(0xFF242A65),
    primaryContainer = Color(0xFF303A72),
    onPrimaryContainer = Color(0xFFE2E4FF),
    tertiary = Color(0xFFFFCF83),
    onTertiary = Color(0xFF432C00),
    tertiaryContainer = Color(0xFF4A3518),
    onTertiaryContainer = Color(0xFFFFDFAB),
    background = Color(0xFF111425),
    onBackground = Color(0xFFF0F0FA),
    surface = Color(0xFF191D31),
    onSurface = Color(0xFFF0F0FA),
    surfaceVariant = Color(0xFF252B43),
    onSurfaceVariant = Color(0xFFC5C8DC),
    outline = Color(0xFF8D93AF)
)

@Composable
fun DisciplineClockTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DisciplineColors, content = content)
}
