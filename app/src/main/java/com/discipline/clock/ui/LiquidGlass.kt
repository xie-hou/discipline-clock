package com.discipline.clock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeChild

internal data class LiquidSkin(
    val name: String, val base: Color, val ink: Color, val accent: Color,
    val lights: List<Color>, val particles: List<Color>, val dark: Boolean = false
)

private fun colors(vararg rgb: Int) = rgb.map { Color(it or (0xFF shl 24)) }

internal val LiquidSkins = listOf(
    LiquidSkin("流光弥散", Color(0xFFEDF3FA), Color(0xFF263957), Color(0xFF315AA9),
        colors(0xA6D8EF, 0xF4C5BC, 0xC8B9F1, 0xFFF8EF), colors(0xF96846, 0x2875F4, 0xEE9500, 0x8248F5, 0x08AC9A)),
    LiquidSkin("晨雾天际", Color(0xFFEAF3F3), Color(0xFF263D33), Color(0xFF326554),
        colors(0xA8D4D6, 0xF5E8CD, 0xCDE7DF, 0xF9FCFF), colors(0x148B75, 0x70A747, 0xEAA745, 0xD26E60, 0x607BDC)),
    LiquidSkin("丝绸光波", Color(0xFFF3F2ED), Color(0xFF492D3B), Color(0xFF963E62),
        colors(0xC9DEDC, 0xE5D4B1, 0xE2CDDC, 0xFFFAF7), colors(0xF86B8E, 0xA45DEC, 0xE88A3D, 0x368BD2, 0x23AA98)),
    LiquidSkin("深夜极光", Color(0xFF0A1021), Color(0xFFF4ECFF), Color(0xFFFFCF92),
        colors(0x226E70, 0x65558F, 0x292957, 0x3CBDB3), colors(0xFFB845, 0x49EBFA, 0xA979FF, 0xFF8EB2, 0x7096FF), dark = true)
)
internal val LocalLiquidSkin = compositionLocalOf { LiquidSkins[0] }
internal val LocalCardHaze = compositionLocalOf<HazeState?> { null }

@Composable
internal fun Modifier.liquidGlass(
    radius: Dp = 25.dp, category: Color? = null, active: Boolean = false, dockHaze: HazeState? = null
): Modifier {
    val shape = RoundedCornerShape(radius)
    val skin = LocalLiquidSkin.current
    val dock = dockHaze != null
    val state = dockHaze ?: LocalCardHaze.current
    val ice = Color.White.copy(alpha = if (dock) {
        if (skin.dark) .16f else .19f
    } else if (skin.dark) .18f else .20f)
    val blur = if (state == null) Modifier else Modifier.hazeChild(
        state = state, shape = shape,
        style = HazeStyle(tint = Color.Transparent, blurRadius = if (dock) 26.dp else 24.dp, noiseFactor = .04f)
    )
    return then(blur).drawBehind {
        val corner = radius.toPx().coerceAtMost(size.minDimension / 2f)
        val silhouette = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(corner))) }
        val drop = if (dock) 1.5.dp.toPx() else 1.dp.toPx()
        clipPath(silhouette, ClipOp.Difference) {
            for (step in 3 downTo 1) {
                val outset = .65.dp.toPx() * step
                drawRoundRect(Color(0xFF344579).copy(alpha = if (dock) .018f else .012f),
                    topLeft = Offset(-outset, drop - outset),
                    size = Size(size.width + outset * 2f, size.height + outset * 2f),
                    cornerRadius = CornerRadius(corner + outset))
            }
        }
    }.clip(shape).background(ice)
        .then(if (category == null) Modifier else Modifier.background(Brush.linearGradient(listOf(
            category.copy(alpha = if (active) .12f else .08f), category.copy(alpha = .025f), Color.Transparent
        ))))
        .glassRim(radius, .88f, .28f)
}

internal fun Modifier.liquidGlassPill(): Modifier = clip(RoundedCornerShape(100.dp))
    .background(Brush.linearGradient(listOf(Color.White.copy(alpha = .36f), Color.White.copy(alpha = .30f))))
    .glassRim(100.dp, .90f, .28f)

private fun Modifier.glassRim(radius: Dp, top: Float, bottom: Float): Modifier {
    val rim = Brush.linearGradient(listOf(Color.White.copy(alpha = top), Color.White.copy(alpha = bottom)))
    val inner = Brush.linearGradient(listOf(Color.White.copy(alpha = .27f), Color.White.copy(alpha = .06f)))
    return border(1.dp, rim, RoundedCornerShape(radius)).drawBehind {
        val inset = 1.55.dp.toPx()
        val corner = radius.toPx().coerceAtMost(size.minDimension / 2f)
        if (size.minDimension > inset * 2f) {
            drawRoundRect(inner, Offset(inset, inset), Size(size.width - inset * 2f, size.height - inset * 2f),
                CornerRadius((corner - inset).coerceAtLeast(0f)), style = Stroke(.65.dp.toPx()))
        }
    }
}
