package com.discipline.clock.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.discipline.clock.data.DisciplineQuotes
import com.discipline.clock.data.RuleStorage
import com.discipline.clock.ui.theme.LocalClockFacePalette
import kotlinx.coroutines.flow.drop
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch
import kotlin.math.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ClockFaces(now: LocalDateTime, running: Boolean, cheat: Boolean, consumption: Float?, managed: Float, faceHeight: Dp, sound: Boolean, onToggleSound: () -> Unit) {
    val context = LocalContext.current
    val saved by RuleStorage.clockFaceIndex.collectAsState()
    val pager = rememberPagerState(initialPage = saved.coerceIn(0, 3), pageCount = { 4 })
    val scope = rememberCoroutineScope()
    var quoteIndex by rememberSaveable { mutableIntStateOf(0) }
    val nextQuote = { quoteIndex = (quoteIndex + 1) % DisciplineQuotes.all.size }

    // Frame clock only runs for the visible, resumed screen; no retained animation jobs.
    val time by produceState(now, running) {
        if (running) while (true) withFrameNanos { value = LocalDateTime.now() }
        else value = now
    }
    val second = time.second + time.nano / 1_000_000_000f
    val names = listOf("翻页钟", "博朗表盘", "杂志大字", "能量环")
    val titles = listOf("机械翻页钟", "博朗精密表盘", "杂志大字排版", "自律能量三环")
    val view = androidx.compose.ui.platform.LocalView.current
    val currentSound by rememberUpdatedState(sound)
    val palette = LocalClockFacePalette.current
    LaunchedEffect(pager, view) {
        snapshotFlow { pager.settledPage }.drop(1).collect {
            RuleStorage.setClockFaceIndex(context, it)
            if (currentSound) view.playSoundEffect(android.view.SoundEffectConstants.CLICK)
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(bottom = 5.dp), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(titles[pager.currentPage], fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.muted)
            Text(if (sound) "声音 开" else "声音 关", Modifier.clip(CircleShape)
                .background(if (sound) palette.ink else palette.track)
                .clickable(role = Role.Switch, onClick = onToggleSound)
                .padding(horizontal = 9.dp, vertical = 4.dp),
                color = if (sound) palette.paper else palette.ink, fontSize = 10.sp)
        }
        HorizontalPager(pager, Modifier.fillMaxWidth().height(faceHeight).clip(RoundedCornerShape(15.dp))) { face ->
            Box(Modifier.fillMaxSize().clickable(onClickLabel = "下一条名言", onClick = nextQuote)
                .padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                when (face) {
                    0 -> FlipClock(time, second)
                    1 -> BraunClock(time, second, consumption)
                    2 -> MagazineClock(time)
                    else -> EnergyClock(time, second, consumption?.let { 1f - it }, managed)
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(palette.track, RoundedCornerShape(13.dp))
            .padding(3.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            names.forEachIndexed { index, name ->
                val selected = pager.currentPage == index
                Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                    .background(if (selected) palette.paper else Color.Transparent)
                    .selectable(selected, role = Role.Tab) { scope.launch { pager.animateScrollToPage(index) } }
                    .heightIn(min = 32.dp).padding(horizontal = 1.dp, vertical = 3.dp), contentAlignment = Alignment.Center) {
                    Text(name, textAlign = TextAlign.Center, fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) palette.label else palette.muted)
                }
            }
        }
        Crossfade(quoteIndex to cheat, label = "quote fade", animationSpec = tween(260)) { (index, free) ->
            val quote = DisciplineQuotes.all[index]
            Column(Modifier.fillMaxWidth().heightIn(min = 66.dp).clip(RoundedCornerShape(10.dp))
                .clickable(onClickLabel = "下一条名言", onClick = nextQuote).padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
                Text(if (free) "今天归你自由支配，休息也是生活的一部分。" else quote.text,
                    textAlign = TextAlign.Center, fontSize = 12.sp, lineHeight = 17.sp,
                    fontWeight = FontWeight.SemiBold, color = palette.muted)
                Text(if (free) "— 分寸时钟 · 放纵日" else "— ${quote.author}", fontSize = 10.sp, color = palette.muted)
            }
        }
    }
}

@Composable
private fun FlipClock(now: LocalDateTime, seconds: Float) {
    val shape = RoundedCornerShape(15.dp)
    val palette = LocalClockFacePalette.current
    BoxWithConstraints(Modifier.widthIn(max = 270.dp).fillMaxWidth().clip(shape)
        .background(palette.ink).padding(horizontal = 12.dp, vertical = 10.dp)) {
        val digits = (maxWidth.value * .23f).coerceIn(30f, 66f).sp
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                FlipTile(now.hour, Modifier.weight(1f), digits)
                Text(":", color = palette.paper.copy(alpha = .7f), fontSize = 25.sp)
                FlipTile(now.minute, Modifier.weight(1f), digits)
            }
            Box(Modifier.fillMaxWidth().height(2.dp).background(palette.paper.copy(alpha = .14f), CircleShape)) {
                Box(Modifier.fillMaxWidth(seconds / 60f).height(2.dp).background(palette.accent, CircleShape))
            }
        }
    }
}

@Composable
private fun FlipTile(value: Int, modifier: Modifier, digits: androidx.compose.ui.unit.TextUnit) {
    val turn = remember { Animatable(1f) }
    var previous by remember { mutableIntStateOf(value) }
    LaunchedEffect(value) {
        if (previous != value) { turn.snapTo(0f); turn.animateTo(1f, tween(540, easing = LinearEasing)); previous = value }
    }
    val palette = LocalClockFacePalette.current
    val upperTile = lerp(palette.ink, palette.paper, .06f)
    val lowerTile = lerp(palette.ink, palette.paper, .03f)
    val tileColor = Brush.verticalGradient(0f to upperTile, .499f to upperTile,
        .5f to lowerTile, 1f to lowerTile)
    @Composable fun Number(number: Int) {
        Box(Modifier.fillMaxSize().background(tileColor), contentAlignment = Alignment.Center) {
            Text(number.toString().padStart(2, '0'), color = palette.paper, fontSize = digits, fontWeight = FontWeight(550), letterSpacing = (-2).sp, maxLines = 1, softWrap = false)
        }
    }
    Box(modifier.height(68.dp).clip(RoundedCornerShape(8.dp)).background(tileColor), contentAlignment = Alignment.Center) {
        Number(value)
        if (turn.value < 1f) {
            // Stationary old lower leaf, old upper leaf folding down, then new lower leaf unfolding.
            Box(Modifier.fillMaxSize().graphicsLayer {
                clip = true; shape = object : Shape {
                    override fun createOutline(size: Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
                        Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, size.height / 2, size.width, size.height))
                }
            }) { Number(previous) }
            Box(Modifier.fillMaxSize().graphicsLayer {
                cameraDistance = 20 * density
                rotationX = if (turn.value < .5f) -180f * turn.value else 180f * (1f - turn.value)
                clip = true
                val upper = turn.value < .5f
                shape = object : Shape {
                    override fun createOutline(size: Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
                        Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, if (upper) 0f else size.height / 2, size.width, if (upper) size.height / 2 else size.height))
                }
            }) { Number(if (turn.value < .5f) previous else value) }
        }
        Canvas(Modifier.fillMaxSize()) {
            drawLine(palette.ink, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
            listOf(0f, size.width - 4.dp.toPx()).forEach { x ->
                drawRoundRect(Brush.verticalGradient(listOf(palette.muted, lowerTile)), Offset(x, size.height / 2 - 5.dp.toPx()), Size(4.dp.toPx(), 10.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
            }
        }
    }
}

private val FaceTime = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
private val DialDate = DateTimeFormatter.ofPattern("MM / dd", Locale.CHINA)
private val MagazineDate = DateTimeFormatter.ofPattern("M月d日 · EEEE", Locale.CHINA)

@Composable
private fun BraunClock(now: LocalDateTime, second: Float, consumption: Float?) {
    val palette = LocalClockFacePalette.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(minOf(maxWidth, maxHeight))) {
            val origin = Offset(150f, 150f)
            scale(size.width / 300f, size.height / 300f, pivot = Offset.Zero) {
                drawCircle(palette.paper, 129f, origin)
                drawCircle(palette.track, 129f, origin, style = Stroke(2f))
                if (consumption != null && consumption > 0f) {
                    drawArc(palette.accent, -90f, consumption * 360f, false, Offset(21f, 21f), Size(258f, 258f),
                        style = Stroke(2f, cap = StrokeCap.Round))
                }
                fun point(turn: Float, length: Float): Offset {
                    val angle = turn * 2 * PI - PI / 2
                    return origin + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * length
                }
                repeat(60) { i ->
                    val major = i % 5 == 0
                    drawLine(if (major) palette.ink else lerp(palette.muted, palette.paper, .55f),
                        point(i / 60f, 111f), point(i / 60f, if (major) 102f else 107f), if (major) 1.9f else 1f)
                }
                fun label(text: String, x: Float, y: Float, fontSize: Float, color: Color, bold: Boolean = false) {
                    drawContext.canvas.nativeCanvas.drawText(text, x, y, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = android.graphics.Paint.Align.CENTER
                        textSize = fontSize
                        this.color = color.toArgb()
                        typeface = android.graphics.Typeface.create("monospace", if (bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
                    })
                }
                listOf("12", "3", "6", "9").forEachIndexed { i, value ->
                    val position = point(i / 4f, 89f)
                    label(value, position.x, position.y + 4f, 13f, palette.ink, true)
                }
                label(now.format(DialDate), 150f, 100f, 10f, palette.muted)
                label(now.format(FaceTime), 150f, 205f, 14f, palette.ink, true)
                val minute = now.minute + second / 60
                val hour = (now.hour % 12 + minute / 60) / 12
                drawLine(palette.ink, point(hour, -9f), point(hour, 53f), 7f, StrokeCap.Round)
                drawLine(palette.ink, point(minute / 60, -10f), point(minute / 60, 83f), 4f, StrokeCap.Round)
                drawLine(palette.accent, point(second / 60, -25f), point(second / 60, 103f), 2f, StrokeCap.Round)
                drawCircle(palette.accent, 5f, origin)
            }
        }
    }
}

@Composable
private fun MagazineClock(now: LocalDateTime) {
    val palette = LocalClockFacePalette.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val clockFontSize = (maxWidth.value * .16f).coerceIn(36f, 84f).sp
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(now.format(FaceTime), color = palette.ink, fontWeight = FontWeight(270),
                fontSize = clockFontSize, lineHeight = clockFontSize, letterSpacing = (-3).sp,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"), maxLines = 1)
            Text(now.format(MagazineDate), fontSize = 11.sp, letterSpacing = .9.sp, color = palette.muted)
        }
    }
}

@Composable
private fun EnergyClock(now: LocalDateTime, second: Float, restraint: Float?, managed: Float) {
    val palette = LocalClockFacePalette.current
    val colors = listOf(palette.accent, palette.secondary, palette.tertiary)
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val diameter = minOf(maxHeight, 152.dp, maxWidth * .59f)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    listOf(second / 60, restraint ?: 0f, managed).forEachIndexed { i, progress ->
                        val inset = size.width * (15 + i * 16) / 200f
                        val extent = Size(size.width - inset * 2, size.height - inset * 2)
                        val stroke = Stroke(size.width * .03f, cap = StrokeCap.Round)
                        drawArc(palette.track, -90f, 360f, false, Offset(inset, inset), extent, style = stroke)
                        if (progress > 0f) drawArc(colors[i], -90f, progress.coerceIn(0f, 1f) * 360f, false,
                            Offset(inset, inset), extent, style = stroke)
                    }
                }
                Text(now.format(FaceTime), fontSize = (diameter.value / 8).sp, fontWeight = FontWeight.Bold,
                    color = palette.ink, letterSpacing = (-.7).sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("实时秒进", if (restraint == null) "节制待授权" else "屏幕节制", "已管控 ${(managed * 100).roundToInt()}%")
                    .forEachIndexed { i, label ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).background(colors[i], CircleShape))
                            Text(label, fontSize = 9.sp, color = palette.muted)
                        }
                    }
            }
        }
    }
}
