package com.discipline.clock.ui

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.BlendMode
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationInstance
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
internal val LocalGlassBackdrop = compositionLocalOf<LiquidBackdrop?> { null }

internal data class LiquidPressIndication(
    private val accent: Color, private val dark: Boolean, private val overContent: Boolean = false
) : Indication {
    @Composable
    override fun rememberUpdatedInstance(interactionSource: InteractionSource): IndicationInstance {
        val sheen = remember(interactionSource) { Animatable(0f) }
        LaunchedEffect(interactionSource) {
            val active = mutableSetOf<Interaction>()
            var motion: Job? = null
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press, is FocusInteraction.Focus, is HoverInteraction.Enter -> active.add(interaction)
                    is PressInteraction.Release -> active.remove(interaction.press)
                    is PressInteraction.Cancel -> active.remove(interaction.press)
                    is FocusInteraction.Unfocus -> active.remove(interaction.focus)
                    is HoverInteraction.Exit -> active.remove(interaction.enter)
                    else -> return@collect
                }
                val target = when {
                    active.any { it is PressInteraction.Press } -> 1f
                    active.isNotEmpty() -> .45f
                    else -> 0f
                }
                motion?.cancel()
                motion = launch {
                    // Even a tap that ends between frames gets a visible highlight.
                    if (interaction is PressInteraction.Release && sheen.value < .40f) {
                        sheen.animateTo(.40f, tween(48))
                    }
                    sheen.animateTo(target, tween(if (target > sheen.value) 76 else 170))
                }
            }
        }
        return remember(sheen, this) {
            val topGlow = if (dark) Color.White else lerp(Color.White, accent, .10f)
            object : IndicationInstance {
                override fun ContentDrawScope.drawIndication() {
                    if (overContent) drawContent()
                    val intensity = sheen.value
                    if (intensity > 0f) {
                        drawRect(Brush.verticalGradient(
                            listOf(topGlow.copy(alpha = .34f * intensity), Color.White.copy(alpha = .20f * intensity)),
                            endY = size.height
                        ))
                    }
                    if (!overContent) drawContent()
                }
            }
        }
    }
}

@Composable
internal fun GlassTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit
) = GlassButton(onClick, modifier, enabled, ButtonDefaults.textButtonColors(), contentPadding, content = content)

@Composable
internal fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    Row(
        modifier.minimumInteractiveComponentSize().clip(CircleShape)
            .background(if (enabled) colors.containerColor else colors.disabledContainerColor)
            .clickable(interaction, LocalIndication.current,
                enabled = enabled, role = Role.Button, onClick = onClick)
            .defaultMinSize(minWidth = ButtonDefaults.MinWidth, minHeight = ButtonDefaults.MinHeight)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides if (enabled) colors.contentColor else colors.disabledContentColor) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

@Composable
internal fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier.minimumInteractiveComponentSize().size(40.dp).clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val color = LocalContentColor.current
        CompositionLocalProvider(LocalContentColor provides if (enabled) color else color.copy(alpha = .38f)) {
            content()
        }
    }
}

internal fun Modifier.legacyGlassSource(state: HazeState): Modifier =
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) haze(state) else this

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class LiquidBackdrop {
    val layer = RenderNode("Liquid backdrop")
    var position by mutableStateOf(Offset.Zero)
    var size by mutableStateOf(IntSize.Zero)
}

@Composable
internal fun rememberLiquidBackdrop(): LiquidBackdrop? = remember {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) LiquidBackdrop() else null
}

internal fun Modifier.liquidBackdrop(backdrop: LiquidBackdrop?): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && backdrop != null) captureLiquidBackdrop(backdrop) else this

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.captureLiquidBackdrop(backdrop: LiquidBackdrop): Modifier =
    onGloballyPositioned {
        if (it.isAttached) {
            backdrop.position = it.positionInRoot()
            backdrop.size = it.size
        }
    }.drawWithContent {
        val canvas = drawContext.canvas
        if (!canvas.nativeCanvas.isHardwareAccelerated || size.minDimension < 1f) {
            drawContent()
            return@drawWithContent
        }
        val width = size.width.roundToInt()
        val height = size.height.roundToInt()
        backdrop.layer.setPosition(0, 0, width, height)
        val recording = backdrop.layer.beginRecording(width, height)
        try {
            drawContext.canvas = Canvas(recording)
            drawContent()
        } finally {
            drawContext.canvas = canvas
            backdrop.layer.endRecording()
        }
        canvas.nativeCanvas.drawRenderNode(backdrop.layer)
    }

private const val RoundedRectRefractionWithDispersionShader = """
uniform shader backdrop;
uniform float2 extent;
uniform float padding;
uniform float2 sampleMin;
uniform float2 sampleMax;
uniform float radius;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float rimWidth;

float sdRoundedRect(float2 point, float2 halfExtent, float corner) {
    float2 q = abs(point) - (halfExtent - corner);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - corner;
}

float2 gradSdRoundedRect(float2 point, float2 halfExtent, float corner) {
    float2 q = abs(point) - (halfExtent - corner);
    float2 outward = max(q, 0.0);
    float magnitude = length(outward);
    float axis = step(q.y, q.x);
    float2 normal = magnitude > 0.0001 ? outward / magnitude : float2(axis, 1.0 - axis);
    return normal * (2.0 * step(float2(0.0), point) - 1.0);
}

float circleMap(float t) {
    return 1.0 - sqrt(max(0.0, 1.0 - t * t));
}

half3 ambientHighlight(half3 rgb, half alpha, float2 normal, float depth) {
    float light = dot(normal, float2(-0.707107, -0.707107));
    float face = max(0.0, light);
    float reverse = max(0.0, -light);
    float edge = 1.0 - smoothstep(0.0, rimWidth, depth);
    float shoulder = 1.0 - smoothstep(rimWidth * 0.35, rimWidth * 3.5, depth);
    half glint = half(edge * (0.90 * face * face + 0.24 * reverse * reverse));
    half shade = half(0.20 * reverse * shoulder);
    return mix(rgb * (1.0 - shade), half3(alpha), glint);
}

float2 safeSample(float2 coord, float2 delta) {
    float2 base = clamp(coord, sampleMin, sampleMax);
    float2 room = mix(base - sampleMin, sampleMax - base, step(float2(0.0), delta));
    float2 fraction = mix(float2(1.0), room / max(abs(delta), float2(0.001)), step(float2(0.001), abs(delta)));
    float scale = min(1.0, min(fraction.x, fraction.y));
    return clamp(base + delta * scale, sampleMin, sampleMax);
}

half4 main(float2 coord) {
    float2 halfExtent = extent * 0.5;
    float2 point = coord - padding - halfExtent;
    float depth = max(0.0, -sdRoundedRect(point, halfExtent, radius));
    if (depth >= refractionHeight) return backdrop.eval(clamp(coord, sampleMin, sampleMax));

    float2 normal = gradSdRoundedRect(point, halfExtent, radius);
    float2 sphere = point / halfExtent;
    float2 depthNormal = mix(normal, sphere, 0.27);
    float profile = circleMap(clamp(1.0 - depth / refractionHeight, 0.0, 1.0));
    float2 delta = -depthNormal * (refractionAmount * profile);
    float fringe = 0.060 * (0.35 + 0.65 * abs(sphere.x * sphere.y));
    half4 center = backdrop.eval(safeSample(coord, delta));
    half red = backdrop.eval(safeSample(coord, delta * (1.0 + fringe))).r;
    half blue = backdrop.eval(safeSample(coord, delta * (1.0 - fringe))).b;
    half3 rgb = min(half3(red, center.g, blue), half3(center.a));
    return half4(ambientHighlight(rgb, center.a, normal, depth), center.a);
}
"""

private enum class GlassOptics(val blur: Dp, val depth: Dp, val bend: Dp, val scatter: Float) {
    Card(3.5.dp, 16.dp, 26.dp, .60f), Dock(3.dp, 17.dp, 28.dp, .57f),
    Pill(3.dp, 13.dp, 22.dp, .57f), Sheet(28.dp, 18.dp, 30.dp, 1f)
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Modifier.opticalGlass(backdrop: LiquidBackdrop, radius: Dp?, optics: GlassOptics): Modifier {
    var targetPosition by remember { mutableStateOf(Offset.Unspecified) }
    val shader = remember {
        runCatching { RuntimeShader(RoundedRectRefractionWithDispersionShader) }
            .onFailure { Log.e("LiquidBackdrop", "RuntimeShader initialization failed", it) }.getOrNull()
    }
    if (shader == null) return this
    return onGloballyPositioned {
        if (it.isAttached) targetPosition = it.positionInRoot()
    }.drawWithCache {
        if (size.minDimension < 1f) return@drawWithCache onDrawBehind {}
        val width = size.width.roundToInt()
        val height = size.height.roundToInt()
        val lensPx = optics.depth.toPx().coerceAtMost(size.minDimension * .46f)
        val amount = optics.bend.toPx().coerceAtMost(size.minDimension * .65f)
        val blurPx = optics.blur.toPx()
        val padding = (blurPx * 3f + 2f).roundToInt()
        val bufferWidth = width + padding * 2
        val bufferHeight = height + padding * 2
        val bufferOrigin = Offset(padding.toFloat(), padding.toFloat())
        val glassBounds = Rect(bufferOrigin, size)
        val bufferSampleBounds = Rect(.5f, .5f, bufferWidth - .5f, bufferHeight - .5f)
        val corner = (radius?.toPx() ?: size.minDimension / 2f).coerceAtMost(size.minDimension / 2f)
        val vibrancy = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.40f) }))
        val blur = RenderEffect.createBlurEffect(blurPx, blurPx, vibrancy, Shader.TileMode.CLAMP)
        val transmission = if (optics.scatter < 1f) {
            val scattered = RenderEffect.createColorFilterEffect(
                ColorMatrixColorFilter(ColorMatrix().apply { setScale(1f, 1f, 1f, optics.scatter) }), blur
            )
            RenderEffect.createBlendModeEffect(vibrancy, scattered, BlendMode.SRC_OVER)
        } else blur
        val layer = RenderNode("Liquid optics").apply { setPosition(0, 0, bufferWidth, bufferHeight) }
        val rimPx = 1.55.dp.toPx()
        var lastOffset = Offset.Unspecified
        var lastBounds: Rect? = null
        onDrawBehind {
            val canvas = drawContext.canvas.nativeCanvas
            val sourceSize = backdrop.size
            val sourcePosition = backdrop.position
            val position = targetPosition
            if (!position.isSpecified || sourceSize == IntSize.Zero ||
                !canvas.isHardwareAccelerated || !backdrop.layer.hasDisplayList()) return@onDrawBehind

            val offset = sourcePosition - position + bufferOrigin
            val sourceBounds = Rect(offset, Size(sourceSize.width.toFloat(), sourceSize.height.toFloat()))
            val visibleBounds = sourceBounds.intersect(glassBounds)
            // The blur padding can overlap the backdrop before the glass itself enters the screen.
            if (visibleBounds.width < 2f || visibleBounds.height < 2f) return@onDrawBehind
            val bounds = sourceBounds.deflate(.5f).intersect(bufferSampleBounds)
            if (bounds.width < 2f || bounds.height < 2f) return@onDrawBehind
            if (bounds != lastBounds) {
                shader.setFloatUniform("extent", size.width, size.height)
                shader.setFloatUniform("padding", padding.toFloat())
                shader.setFloatUniform("sampleMin", bounds.left, bounds.top)
                shader.setFloatUniform("sampleMax", bounds.right, bounds.bottom)
                shader.setFloatUniform("radius", corner)
                shader.setFloatUniform("refractionHeight", lensPx)
                shader.setFloatUniform("refractionAmount", amount)
                shader.setFloatUniform("rimWidth", rimPx)
                val refraction = RenderEffect.createRuntimeShaderEffect(shader, "backdrop")
                layer.setRenderEffect(RenderEffect.createChainEffect(refraction, transmission))
                lastBounds = bounds
            }
            if (!layer.hasDisplayList() || offset != lastOffset) {
                val recording = layer.beginRecording()
                try {
                    recording.translate(offset.x, offset.y)
                    recording.drawRenderNode(backdrop.layer)
                } finally {
                    layer.endRecording()
                }
                lastOffset = offset
            }
            val checkpoint = canvas.save()
            try {
                canvas.translate(-bufferOrigin.x, -bufferOrigin.y)
                canvas.clipRect(visibleBounds.left, visibleBounds.top, visibleBounds.right, visibleBounds.bottom)
                canvas.drawRenderNode(layer)
            } finally {
                canvas.restoreToCount(checkpoint)
            }
        }
    }
}

@Composable
internal fun Modifier.liquidGlass(
    radius: Dp = 25.dp, sheet: Boolean = false
): Modifier {
    val skin = LocalLiquidSkin.current
    val state = if (sheet) LocalOverlayHaze.current else LocalCardHaze.current
    return drawBehind {
        val corner = radius.toPx().coerceAtMost(size.minDimension / 2f)
        val silhouette = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(corner))) }
        val drop = if (sheet) 1.5.dp.toPx() else 1.dp.toPx()
        clipPath(silhouette, ClipOp.Difference) {
            for (step in 3 downTo 1) {
                val outset = .65.dp.toPx() * step
                drawRoundRect(Color(0xFF344579).copy(alpha = if (sheet) .045f else .035f),
                    topLeft = Offset(-outset, drop - outset),
                    size = Size(size.width + outset * 2f, size.height + outset * 2f),
                    cornerRadius = CornerRadius(corner + outset))
            }
        }
    }.glassMaterial(radius, state, if (sheet) GlassOptics.Sheet else GlassOptics.Card, skin.dark)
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

@Composable
private fun Modifier.dockGlass(state: HazeState): Modifier {
    val skin = LocalLiquidSkin.current
    val shadowColor = Color(0xFF52688C).copy(alpha = .14f)
    return shadow(7.dp, CircleShape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
        .glassMaterial(null, state, GlassOptics.Dock, skin.dark)
}

@Composable
private fun Modifier.dockPill(): Modifier {
    val skin = LocalLiquidSkin.current
    val tint = if (skin.dark) Color.White.copy(alpha = .09f) else skin.accent.copy(alpha = .09f)
    return liquidGlassPill().background(tint)
}

@Composable
internal fun Modifier.liquidGlassPill(haze: HazeState? = null): Modifier =
    glassMaterial(null, haze, GlassOptics.Pill, LocalLiquidSkin.current.dark)

@Composable
private fun Modifier.glassMaterial(radius: Dp?, haze: HazeState?, optics: GlassOptics, dark: Boolean): Modifier {
    val backdrop = LocalGlassBackdrop.current
    val shape = radius?.let { RoundedCornerShape(it) } ?: CircleShape
    val sheet = optics == GlassOptics.Sheet
    val surface = when {
        sheet && dark -> Color(0xFF131C33).copy(alpha = .72f)
        sheet -> Color.White.copy(alpha = .64f)
        dark -> Color(0xFF10182E).copy(alpha = .18f)
        else -> Color.White.copy(alpha = .10f)
    }
    // Cover the live UI even where the blurred buffer fades out at the screen edge.
    val base = if (sheet) clip(shape).background(LocalLiquidSkin.current.base) else clip(shape)
    val highlight = if (sheet) Modifier.border(.65.dp, Color.White.copy(alpha = if (dark) .18f else .44f), shape)
        else Modifier
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && backdrop != null) {
        return base.opticalGlass(backdrop, radius, optics).background(surface).then(highlight)
    }
    val mist = if (haze != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        val blurRadius = when (optics) {
            GlassOptics.Card -> 20.dp
            GlassOptics.Sheet -> optics.blur
            else -> 26.dp
        }
        Modifier.hazeChild(haze, shape, HazeStyle(tint = surface, blurRadius = blurRadius, noiseFactor = .015f))
    } else Modifier.background(surface)
    val reflected = base.then(mist).glassReflection(dark)
    return if (sheet) reflected.then(highlight) else reflected.glassRim(radius ?: 1000.dp, if (dark) .60f else .88f, .30f)
}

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
    val currentTab by rememberUpdatedState(active)
    var finger by remember { mutableStateOf(Offset.Unspecified) }
    var touch by remember { mutableStateOf(Offset.Zero) }
    var stretch by remember { mutableFloatStateOf(0f) }
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
    val count = ClockTab.entries.size
    val position by animateFloatAsState(
        if (finger == Offset.Unspecified) active.ordinal.toFloat() else finger.x,
        spring(dampingRatio = .83f, stiffness = 780f), label = "dock position"
    )
    val pressure by animateFloatAsState(
        if (finger == Offset.Unspecified) 0f else 1f, spring(dampingRatio = .68f, stiffness = 530f), label = "dock pressure"
    )
    val pull by animateFloatAsState(stretch, spring(dampingRatio = .75f, stiffness = 680f), label = "dock stretch")
    Surface(
        Modifier.widthIn(max = 332.dp).fillMaxWidth().dockGlass(hazeState),
        shape = CircleShape, color = Color.Transparent
    ) {
        Box(Modifier.padding(5.dp).pointerInput(haptics, rtl) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val tabWidth = size.width.toFloat().coerceAtLeast(1f) / count
                fun tabPosition(point: Offset): Float {
                    val directionX = if (rtl) size.width - point.x else point.x
                    return directionX / tabWidth - .5f
                }
                var lastTab = currentTab.ordinal
                fun track(point: Offset, delta: Float) {
                    val raw = tabPosition(point)
                    touch = point
                    finger = Offset(raw.coerceIn(0f, count - 1f), 0f)
                    stretch = (kotlin.math.abs(delta) / tabWidth * 4f + kotlin.math.abs(raw - finger.x)).coerceIn(0f, 1f)
                    val index = finger.x.roundToInt()
                    if (lastTab != index) {
                        lastTab = index
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                try {
                    track(down.position, 0f)
                    down.consume()
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes
                            .firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) {
                            if (change.position.y in -size.height.toFloat()..size.height * 2f) select(ClockTab.entries[lastTab])
                            break
                        }
                        track(change.position, change.position.x - change.previousPosition.x)
                    }
                } finally {
                    finger = Offset.Unspecified
                    stretch = 0f
                }
            }
        }) {
            BoxWithConstraints(Modifier.matchParentSize()) {
                val pillWidth = maxWidth / count
                val expansion = (4f * pressure + 8f * pull).dp
                val compression = (3f * pressure + 4f * pull).dp
                Box(Modifier.offset(x = pillWidth * position - expansion / 2f, y = compression / 2f)
                    .width(pillWidth + expansion).height(maxHeight - compression).dockPill().drawBehind {
                        if (pressure > .001f) {
                            val left = if (rtl) (maxWidth - pillWidth * (position + 1f)).toPx() else (pillWidth * position).toPx()
                            val point = Offset((touch.x - left + expansion.toPx() / 2f).coerceIn(0f, size.width),
                                (touch.y - compression.toPx() / 2f).coerceIn(0f, size.height))
                            drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = .42f * pressure), Color.Transparent),
                                center = point, radius = size.height * 1.2f))
                        }
                    })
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
                            .selectable(selected, role = Role.Tab) {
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
            GlassIconButton(onClick = dismiss, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Close, "关闭")
            }
        }
        content()
    }
}

@Composable
internal fun LiquidGlassBottomSheet(
    onDismissRequest: () -> Unit,
    title: String = "操作面板",
    header: @Composable ColumnScope.(() -> Unit) -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    LiquidGlassOverlay(onDismissRequest, bottom = true, title = title, sheetHeader = header) { content() }
}

@Composable
private fun LiquidGlassOverlay(
    onDismissRequest: () -> Unit,
    bottom: Boolean,
    title: String,
    sheetHeader: (@Composable ColumnScope.(() -> Unit) -> Unit)? = null,
    content: @Composable ColumnScope.(() -> Unit) -> Unit
) {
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
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().drawBehind {
            val opacity = progress.value.coerceIn(0f, 1f)
            drawRect(Brush.radialGradient(
                listOf(Color(0xFF202C43).copy(alpha = .12f * opacity), Color(0xFF202C43).copy(alpha = .30f * opacity)),
                center = center, radius = size.maxDimension * .7f
            ))
        }.clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "关闭弹层", onClick = dismiss))
        BoxWithConstraints(
            Modifier.fillMaxSize().statusBarsPadding()
                .then(if (bottom) Modifier else Modifier.navigationBarsPadding()).imePadding(),
            contentAlignment = if (bottom) Alignment.BottomCenter else Alignment.Center
        ) {
            val density = LocalDensity.current
            val collapsed = constraints.maxHeight * .66f
            val expanded = constraints.maxHeight * .88f
            val threshold = with(density) { 90.dp.toPx() }
            val fling = with(density) { 700.dp.toPx() }
            val scope = rememberCoroutineScope()
            var visibleHeight by remember(collapsed, expanded) { mutableFloatStateOf(collapsed) }
            var startedLow by remember { mutableStateOf(true) }
            var dragging by remember { mutableStateOf(false) }
            var settling by remember { mutableStateOf<Job?>(null) }
            val midpoint = (collapsed + expanded) / 2f
            val drag = rememberDraggableState { delta ->
                visibleHeight = (visibleHeight - delta).coerceIn(0f, expanded)
            }
            val gripWidth by animateFloatAsState(if (dragging) 46f else 34f, label = "sheet grip width")
            val enter = Modifier.offset {
                val motion = 1f - progress.value
                IntOffset(0, ((if (bottom) visibleHeight else 12.dp.toPx()) * motion).roundToInt())
            }
            val panelSize = if (bottom) {
                val height = visibleHeight.coerceIn(collapsed, expanded)
                Modifier.offset { IntOffset(0, (collapsed - visibleHeight).coerceAtLeast(0f).roundToInt()) }
                    .height(with(density) { height.toDp() })
            } else Modifier.heightIn(max = minOf(580.dp, maxHeight * .74f))
            Column(
                Modifier.padding(horizontal = if (bottom) 0.dp else 20.dp)
                    .widthIn(max = if (bottom) 520.dp else 440.dp).fillMaxWidth()
                    .then(panelSize).then(enter)
                    .liquidGlass(28.dp, sheet = true)
                    .semantics { paneTitle = title }
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                    .then(if (bottom) Modifier.navigationBarsPadding() else Modifier.padding(18.dp)),
                verticalArrangement = Arrangement.spacedBy(if (bottom) 0.dp else 9.dp)
            ) {
                if (bottom && sheetHeader != null) {
                    Column(Modifier.fillMaxWidth().draggable(
                        state = drag, orientation = Orientation.Vertical, enabled = !closing,
                        onDragStarted = {
                            settling?.cancel()
                            startedLow = visibleHeight <= midpoint
                            dragging = true
                        },
                        onDragStopped = { velocity ->
                            dragging = false
                            if (collapsed - visibleHeight >= threshold || (startedLow && visibleHeight <= collapsed && velocity > fling)) {
                                dismiss()
                            } else {
                                val target = when {
                                    velocity < -fling -> expanded
                                    velocity > fling -> collapsed
                                    visibleHeight > midpoint -> expanded
                                    else -> collapsed
                                }
                                settling = scope.launch {
                                    animate(visibleHeight, target, animationSpec = spring(dampingRatio = .88f, stiffness = 510f)) { value, _ ->
                                        visibleHeight = value
                                    }
                                }
                            }
                        }
                    )) {
                        Box(Modifier.fillMaxWidth().height(26.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(gripWidth.dp, 4.dp).background(
                                LocalLiquidSkin.current.ink.copy(alpha = if (dragging) .58f else .32f), CircleShape
                            ))
                        }
                        sheetHeader(dismiss)
                    }
                }
                content(dismiss)
            }
        }
    }
}
