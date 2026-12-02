package com.discipline.clock.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.discipline.clock.ui.theme.LocalClockAtmosphere
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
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
internal val LocalOverlayHaze = compositionLocalOf<HazeState?> { null }

@Composable
internal fun Modifier.liquidGlass(
    radius: Dp = 25.dp, category: Color? = null, active: Boolean = false, dockHaze: HazeState? = null
): Modifier {
    val shape = RoundedCornerShape(radius)
    val skin = LocalLiquidSkin.current
    val dock = dockHaze != null
    val state = dockHaze ?: LocalCardHaze.current
    val ice = if (skin.dark) Color(0xFF15203B).copy(alpha = .34f) else Color.White.copy(alpha = .12f)
    val blur = if (state == null) Modifier else Modifier.hazeChild(
        state = state, shape = shape,
        style = HazeStyle(tint = Color.Transparent, blurRadius = if (dock) 28.dp else 20.dp, noiseFactor = .015f)
    )
    return drawBehind {
        val corner = radius.toPx().coerceAtMost(size.minDimension / 2f)
        val silhouette = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(corner))) }
        val drop = if (dock) 1.5.dp.toPx() else 1.dp.toPx()
        clipPath(silhouette, ClipOp.Difference) {
            for (step in 3 downTo 1) {
                val outset = .65.dp.toPx() * step
                drawRoundRect(Color(0xFF344579).copy(alpha = if (dock) .045f else .035f),
                    topLeft = Offset(-outset, drop - outset),
                    size = Size(size.width + outset * 2f, size.height + outset * 2f),
                    cornerRadius = CornerRadius(corner + outset))
            }
        }
    }.clip(shape).then(blur).background(ice).glassReflection(skin.dark)
        .then(if (category == null) Modifier else Modifier.background(Brush.linearGradient(listOf(
            category.copy(alpha = if (active) .12f else .08f), category.copy(alpha = .025f), Color.Transparent
        ))))
        .glassRim(radius, if (skin.dark) .62f else .95f, if (skin.dark) .35f else .55f)
}

private fun Modifier.glassReflection(dark: Boolean): Modifier = drawBehind {
    val strength = if (dark) .52f else 1f
    val span = (size.width + size.height) / 2f
    drawRect(Brush.linearGradient(
        0f to Color.White.copy(alpha = .34f * strength), .27f to Color.Transparent,
        .77f to Color.Transparent, 1f to Color.White.copy(alpha = .12f * strength),
        start = Offset.Zero, end = Offset(span, span)
    ))
}

private fun Modifier.dockGlass(state: HazeState): Modifier {
    val shape = CircleShape
    val shadowColor = Color(0xFF52688C).copy(alpha = .10f)
    return shadow(6.dp, shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
        .clip(shape)
        .hazeChild(
            state = state, shape = shape,
            style = HazeStyle(tint = Color.Transparent, blurRadius = 30.dp, noiseFactor = 0f)
        )
        .background(Color.White.copy(alpha = .06f))
        .drawWithCache {
            val corner = size.height / 2f
            val skylight = Brush.verticalGradient(
                0f to Color.White.copy(alpha = .38f), .46f to Color.Transparent
            )
            val outerRim = Brush.linearGradient(
                0f to Color.White.copy(alpha = .98f),
                .50f to Color.White.copy(alpha = .34f),
                1f to Color.White.copy(alpha = .72f),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
            val outerStroke = Stroke(1.4.dp.toPx())
            val outerInset = outerStroke.width / 2f
            val innerInset = 2.dp.toPx()
            val innerRim = Brush.verticalGradient(
                0f to Color.White.copy(alpha = .55f), .52f to Color.Transparent,
                startY = innerInset, endY = size.height - innerInset
            )
            val innerStroke = Stroke(1.dp.toPx())
            onDrawBehind {
                drawRoundRect(skylight, cornerRadius = CornerRadius(corner))
                drawRoundRect(
                    outerRim, Offset(outerInset, outerInset),
                    Size(size.width - 2f * outerInset, size.height - 2f * outerInset),
                    CornerRadius(corner - outerInset), style = outerStroke
                )
                drawRoundRect(
                    innerRim, Offset(innerInset, innerInset),
                    Size(size.width - 2f * innerInset, size.height - 2f * innerInset),
                    CornerRadius(corner - innerInset), style = innerStroke
                )
            }
        }
}

private fun Modifier.dockPill(): Modifier = clip(CircleShape)
    .background(Brush.verticalGradient(
        0f to Color.White.copy(alpha = .56f),
        1f to Color.White.copy(alpha = .22f)
    ))
    .border(1.35.dp, Color.White.copy(alpha = .98f), CircleShape)

private fun Modifier.glassRim(radius: Dp, top: Float, bottom: Float): Modifier {
    val rim = Brush.linearGradient(0f to Color.White.copy(alpha = top),
        .48f to Color.White.copy(alpha = .24f), .65f to Color.White.copy(alpha = .24f),
        1f to Color.White.copy(alpha = bottom))
    val inner = Brush.verticalGradient(listOf(Color.White.copy(alpha = .45f), Color.Black.copy(alpha = .06f)))
    return border(1.2.dp, rim, RoundedCornerShape(radius)).drawBehind {
        val inset = 1.6.dp.toPx()
        val corner = radius.toPx().coerceAtMost(size.minDimension / 2f)
        if (size.minDimension > inset * 2f) {
            drawRoundRect(inner, Offset(inset, inset), Size(size.width - inset * 2f, size.height - inset * 2f),
                CornerRadius((corner - inset).coerceAtLeast(0f)), style = Stroke(.8.dp.toPx()))
        }
    }
}


@Composable
internal fun FloatingTabs(active: ClockTab, hazeState: HazeState, onSelect: (ClockTab) -> Unit) {
    val atmosphere = LocalClockAtmosphere.current
    val haptics = LocalHapticFeedback.current
    val select by rememberUpdatedState(onSelect)
    var pressed by remember { mutableIntStateOf(-1) }
    val position by animateFloatAsState(
        active.ordinal.toFloat(), spring(dampingRatio = .82f, stiffness = 620f), label = "dock position"
    )
    val pressScale by animateFloatAsState(
        if (pressed >= 0) .95f else 1f, spring(dampingRatio = .82f, stiffness = 620f), label = "dock press"
    )
    val count = ClockTab.entries.size
    Surface(
        Modifier.widthIn(max = 332.dp).fillMaxWidth().dockGlass(hazeState),
        shape = CircleShape, color = Color.Transparent
    ) {
        Box(Modifier.padding(5.dp).pointerInput(haptics) {
            fun track(x: Float) {
                val index = (x / size.width.coerceAtLeast(1) * count).toInt().coerceIn(0, count - 1)
                if (pressed != index) {
                    pressed = index
                    select(ClockTab.entries[index])
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                try {
                    track(down.position.x)
                    down.consume()
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes
                            .firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        track(change.position.x)
                    }
                } finally {
                    pressed = -1
                }
            }
        }) {
            BoxWithConstraints(Modifier.matchParentSize()) {
                val pillWidth = maxWidth / count
                Box(Modifier.offset(x = pillWidth * position).width(pillWidth).height(maxHeight)
                    .graphicsLayer { scaleX = pressScale
                        scaleY = pressScale }.dockPill())
            }
            Row(Modifier.selectableGroup()) {
                ClockTab.entries.forEach { tab ->
                    val selected = tab == active
                    val tint by animateColorAsState(
                        if (selected) atmosphere.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "tab tint"
                    )
                    Column(
                        Modifier.weight(1f).clip(CircleShape)
                            .selectable(selected, remember { MutableInteractionSource() }, indication = null, role = Role.Tab) {
                                select(tab)
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            .heightIn(min = 48.dp),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(tab.icon, null, Modifier.size(17.dp), tint = tint)
                        Text(tab.title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = tint)
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiquidGlassCenterDialog(
    onDismissRequest: () -> Unit,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    LiquidGlassOverlay(onDismissRequest, bottom = false, title = title) { dismiss ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = dismiss, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Close, "关闭")
            }
        }
        content()
    }
}

@Composable
internal fun LiquidGlassBottomSheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    LiquidGlassOverlay(onDismissRequest, bottom = true, title = "操作面板") {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp, bottom = 8.dp)
                .size(width = 34.dp, height = 4.dp).clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(
                    Color.White.copy(alpha = .66f), LocalLiquidSkin.current.ink.copy(alpha = .34f),
                    Color.White.copy(alpha = .66f)
                ))))
            content()
        }
    }
}

@Composable
private fun LiquidGlassOverlay(
    onDismissRequest: () -> Unit,
    bottom: Boolean,
    title: String,
    content: @Composable ColumnScope.(() -> Unit) -> Unit
) {
    val haze = LocalOverlayHaze.current
    val onDismiss by rememberUpdatedState(onDismissRequest)
    var closing by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val dismiss = { closing = true }
    BackHandler(onBack = dismiss)
    LaunchedEffect(closing) {
        progress.animateTo(if (closing) 0f else 1f, spring(dampingRatio = .86f, stiffness = 660f))
        if (closing) {
            onDismiss()
            closing = false
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = if (bottom) Alignment.BottomCenter else Alignment.Center) {
        Box(Modifier.matchParentSize().drawBehind {
            val opacity = progress.value.coerceIn(0f, 1f)
            drawRect(Brush.radialGradient(
                listOf(Color(0xFF202C43).copy(alpha = .12f * opacity), Color(0xFF202C43).copy(alpha = .30f * opacity)),
                center = center, radius = size.maxDimension * .7f
            ))
        }.clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "关闭弹层", onClick = dismiss))
        Column(
            Modifier.imePadding().padding(horizontal = if (bottom) 0.dp else 20.dp)
                .widthIn(max = if (bottom) 520.dp else 440.dp).fillMaxWidth()
                .graphicsLayer {
                    if (bottom) translationY = size.height * (1f - progress.value)
                    else {
                        scaleX = .88f + .12f * progress.value
                        scaleY = scaleX
                    }
                }
                .liquidGlass(28.dp, dockHaze = haze)
                .semantics { paneTitle = title }
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                .padding(if (bottom) 0.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(if (bottom) 0.dp else 9.dp)
        ) { content(dismiss) }
    }
}
