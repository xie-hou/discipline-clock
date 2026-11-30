package com.discipline.clock.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.*
import kotlin.math.sin

internal data class LiquidSkin(val name: String, val base: Color, val ink: Color, val accent: Color, val lights: List<Color>)
internal val LiquidSkins = listOf(
    LiquidSkin("光学液态玻璃", Color(0xFFD5E8E8), Color(0xFF204959), Color(0xFF246F7D), listOf(Color(0xFF67C9C3), Color(0xFFB09DDD), Color(0xFFF3EBC1))),
    LiquidSkin("曜刻黑金", Color(0xFF141B28), Color(0xFFF3E6CD), Color(0xFFE9BC75), listOf(Color(0xFF91682F), Color(0xFF3C497C), Color(0xFF73513A))),
    LiquidSkin("宋瓷冰玉", Color(0xFFDCEAE1), Color(0xFF254D43), Color(0xFF397965), listOf(Color(0xFF8EBDA9), Color(0xFFBAD3CF), Color(0xFFEAF0CD))),
    LiquidSkin("暖阳香槟", Color(0xFFF0E4D2), Color(0xFF654B36), Color(0xFF92612C), listOf(Color(0xFFE4B875), Color(0xFFE3B3A5), Color(0xFFF5E7B3)))
)
internal val LocalLiquidSkin = compositionLocalOf { LiquidSkins[0] }
internal val LocalLiquidHaze = compositionLocalOf<HazeState?> { null }
internal val LocalFieldShift = compositionLocalOf { mutableFloatStateOf(0f) }

@Composable
internal fun LiquidField(state: HazeState, page: Float = 0f, modifier: Modifier = Modifier) {
    val skin = LocalLiquidSkin.current
    val gesture = LocalFieldShift.current
    val transition = rememberInfiniteTransition(label = "liquid light")
    val drift by transition.animateFloat(0f, 6.283f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "ambient drift")
    val shift by animateFloatAsState(page * .12f + gesture.floatValue * .055f, spring(stiffness = 45f), label = "field parallax")
    Canvas(modifier.fillMaxSize().haze(state, HazeStyle(tint = skin.base.copy(alpha = .12f), blurRadius = 22.dp, noiseFactor = .035f))) {
        drawRect(skin.base)
        val span = maxOf(size.width, size.height)
        skin.lights.forEachIndexed { i, color ->
            val x = size.width * (.18f + i * .31f + sin(drift + i * 2f) * .19f + shift * (if (i % 2 == 0) 1 else -1))
            val y = size.height * (.17f + i * .30f + sin(drift * .7f + i) * .13f)
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = .86f), color.copy(alpha = .35f), Color.Transparent), Offset(x,y), span * .65f), span * .65f, Offset(x,y))
        }
        // Wide reflected light ribbons remain visible through the hardware blur.
        repeat(4) { i ->
            val x = size.width * (i * .42f - .4f + sin(drift) * .12f)
            drawLine(Color.White.copy(alpha = .13f), Offset(x, 0f), Offset(x + size.width * .8f, size.height), 14.dp.toPx())
        }
    }
}

@Composable
internal fun Modifier.liquidGlass(radius: androidx.compose.ui.unit.Dp = 25.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    val state = LocalLiquidHaze.current
    val skin = LocalLiquidSkin.current
    val haze = if (state == null) Modifier else Modifier.hazeChild(state, shape)
    return this.clip(shape).then(haze)
        .background(Brush.linearGradient(listOf(Color.White.copy(alpha = .19f), skin.base.copy(alpha = .06f), Color.White.copy(alpha = .10f))))
        .border(androidx.compose.ui.unit.Dp.Hairline, Brush.linearGradient(listOf(Color.White.copy(alpha = .93f), Color.White.copy(alpha = .12f), Color.White.copy(alpha = .08f), Color.White.copy(alpha = .72f))), shape)
        .drawWithContent {
            drawContent()
            // Inset lower rim gives the lens a visible thickness without an opaque fill.
            drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent, skin.accent.copy(alpha = .16f))), topLeft = Offset(1f,1f), size = androidx.compose.ui.geometry.Size(size.width - 2f, size.height - 2f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius.toPx()), style = Stroke(2.dp.toPx()))
        }
}
