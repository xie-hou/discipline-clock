package com.discipline.clock.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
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
internal val LocalLiquidHaze = compositionLocalOf<HazeState?> { null }

@Composable
internal fun LiquidField(state: HazeState) {
    val skin = LocalLiquidSkin.current
    Canvas(Modifier.fillMaxSize().haze(state, HazeStyle(
        tint = skin.base.copy(alpha = .10f), blurRadius = 20.dp, noiseFactor = .025f
    ))) {
        drawRect(skin.base)
        val (blue, bloom, violet, light) = skin.lights
        when (skin) {
            LiquidSkins[0] -> {
                glow(blue, .12f, .22f, .52f)
                glow(bloom, .93f, .35f, .40f)
                glow(violet, .60f, .74f, .48f)
                glow(light, .04f, .95f, .50f)
            }
            LiquidSkins[1] -> {
                glow(blue, .14f, .16f, .70f)
                glow(bloom, .84f, .29f, .40f)
                glow(violet, .08f, .74f, .55f)
                ribbon(light, .53f, .13f, .66f)
                ribbon(light, .75f, .20f, .59f)
            }
            LiquidSkins[2] -> {
                glow(blue, .15f, .20f, .57f)
                glow(violet, .95f, .64f, .50f)
                ribbon(bloom, .30f, .27f, .76f)
                ribbon(light, .47f, .20f, .84f)
                ribbon(blue, .68f, .21f, .64f)
                ribbon(light, .83f, .16f, .70f)
            }
            else -> {
                glow(violet, .70f, .40f, .70f)
                glow(blue, .02f, .24f, .45f)
                ribbon(violet, .66f, .22f, .88f)
                ribbon(blue, .43f, .24f, .90f)
                ribbon(light, .42f, .065f, .58f)
                ribbon(bloom, .64f, .10f, .80f)
            }
        }
    }
}

private fun DrawScope.glow(color: Color, x: Float, y: Float, spread: Float) {
    val point = Offset(size.width * x, size.height * y)
    val radius = size.maxDimension * spread
    drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = .36f), Color.Transparent), point, radius),
        radius, point)
}

private fun DrawScope.ribbon(color: Color, y: Float, depth: Float, intensity: Float) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(-.10f * w, (y + .09f) * h)
        cubicTo(.28f * w, (y - .29f) * h, .59f * w, (y + .12f) * h, 1.10f * w, (y - .08f) * h)
        cubicTo(.65f * w, (y + .19f + depth) * h, .29f * w, (y - .21f + depth) * h, -.10f * w, (y + .09f + depth) * h)
        close()
    }
    drawPath(path, Brush.linearGradient(listOf(Color.Transparent, color.copy(alpha = intensity),
        color.copy(alpha = .18f), Color.Transparent), Offset(0f, (y - .15f) * h), Offset(w, (y + depth) * h)))
}

@Composable
internal fun Modifier.liquidGlass(
    radius: Dp = 25.dp, category: Color? = null, active: Boolean = false, dock: Boolean = false
): Modifier {
    val shape = RoundedCornerShape(radius)
    val state = LocalLiquidHaze.current
    val skin = LocalLiquidSkin.current
    val haze = if (state == null) Modifier else Modifier.hazeChild(state, shape)
    val sheen = Color.White.copy(alpha = if (skin.dark) .15f else if (dock) .48f else .33f)
    val tint = category?.copy(alpha = if (active) .44f else if (skin.dark) .16f else .32f)
        ?: skin.base.copy(alpha = .12f)
    return clip(shape).then(haze)
        .background(Brush.linearGradient(listOf(sheen, tint, sheen.copy(alpha = sheen.alpha * .5f))))
        .border(Dp.Hairline, Brush.linearGradient(listOf(Color.White.copy(alpha = if (skin.dark) .38f else .85f),
            Color.White.copy(alpha = .13f), Color.White.copy(alpha = if (skin.dark) .26f else .66f))), shape)
}
