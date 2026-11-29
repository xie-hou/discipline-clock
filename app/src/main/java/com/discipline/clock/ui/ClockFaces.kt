package com.discipline.clock.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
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
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch
import kotlin.math.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ClockFaces(now: LocalDateTime, running: Boolean, cheat: Boolean, restraint: Float?, managed: Float) {
    val context = LocalContext.current
    val saved by RuleStorage.clockFaceIndex.collectAsState()
    val pager = rememberPagerState(initialPage = saved.coerceIn(0, 3), pageCount = { 4 })
    val scope = rememberCoroutineScope()
    var quoteIndex by rememberSaveable { mutableIntStateOf(0) }
    val nextQuote = { quoteIndex = (quoteIndex + 1) % DisciplineQuotes.all.size }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { RuleStorage.setClockFaceIndex(context, it) } }
    // Frame clock only runs for the visible, resumed screen; no retained animation jobs.
    val time by produceState(now, running) {
        if (running) while (true) withFrameNanos { value = LocalDateTime.now() }
        else value = now
    }
    val second = time.second + time.nano / 1_000_000_000f
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(pager, Modifier.fillMaxWidth().height(244.dp)) { face ->
            Box(Modifier.fillMaxSize().clickable(onClickLabel = "下一条名言", onClick = nextQuote), contentAlignment = Alignment.Center) {
                when (face) {
                    0 -> FlipClock(time, second)
                    1 -> BraunClock(time, second)
                    2 -> MagazineClock(time, running)
                    else -> EnergyClock(time, second, restraint, managed)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(4) { index ->
                Box(Modifier.size(28.dp).clip(CircleShape).clickable(onClickLabel = "切换到${index + 1}号表盘") { scope.launch { pager.animateScrollToPage(index) } }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(if (pager.currentPage == index) 7.dp else 5.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = if (pager.currentPage == index) 1f else .25f), CircleShape))
                }
            }
        }
        Crossfade(quoteIndex to cheat, label = "quote fade", animationSpec = tween(260)) { (index, free) ->
            val quote = DisciplineQuotes.all[index]
            Column(Modifier.fillMaxWidth().height(94.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "下一条名言", onClick = nextQuote).padding(horizontal = 8.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (free) "今天，把时间还给自己。休息也是生活的一部分。" else quote.text,
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                Text(if (free) "— 放纵日 · 自由呼吸" else "— ${quote.author}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FlipClock(now: LocalDateTime, seconds: Float) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("机械翻页", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FlipTile(now.hour, Modifier.weight(1f))
            FlipTile(now.minute, Modifier.weight(1f))
        }
        LinearProgressIndicator(progress = { seconds / 60f }, modifier = Modifier.fillMaxWidth().height(2.dp), color = Color(0xFFC39B59), trackColor = Color(0xFF34363A))
    }
}

@Composable
private fun FlipTile(value: Int, modifier: Modifier) {
    val turn = remember { Animatable(1f) }
    var previous by remember { mutableIntStateOf(value) }
    LaunchedEffect(value) {
        if (previous != value) { turn.snapTo(0f); turn.animateTo(1f, tween(540, easing = LinearEasing)); previous = value }
    }
    val tileColor = Color(0xFF202226)
    @Composable fun Number(number: Int) {
        Box(Modifier.fillMaxSize().background(tileColor), contentAlignment = Alignment.Center) {
            Text(number.toString().padStart(2, '0'), color = Color(0xFFF3F0E8), fontSize = 64.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Light)
        }
    }
    Box(modifier.height(128.dp).clip(RoundedCornerShape(12.dp)).background(tileColor), contentAlignment = Alignment.Center) {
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
            drawLine(Color.Black.copy(alpha = .8f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx())
            listOf(4.dp.toPx(), size.width - 8.dp.toPx()).forEach { x ->
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF85878A), Color(0xFF323438))), Offset(x, size.height / 2 - 8.dp.toPx()), Size(4.dp.toPx(), 16.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
            }
        }
    }
}

@Composable
private fun BraunClock(now: LocalDateTime, second: Float) {
    Canvas(Modifier.size(230.dp)) {
        val r = size.minDimension / 2
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFAF9F5), Color(0xFFE2E0DA))), r)
        repeat(60) { i ->
            val angle = i * PI / 30 - PI / 2
            val outer = r * .89f
            val inner = r * if (i % 5 == 0) .77f else .84f
            drawLine(Color(0xFF303236), center + Offset(cos(angle).toFloat() * inner, sin(angle).toFloat() * inner), center + Offset(cos(angle).toFloat() * outer, sin(angle).toFloat() * outer), if (i % 5 == 0) 2.dp.toPx() else 1.dp.toPx())
        }
        fun hand(turn: Float, length: Float, width: Float, color: Color) {
            val angle = turn * 2 * PI - PI / 2
            drawLine(color, center, center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (r * length), width.dp.toPx(), StrokeCap.Round)
        }
        hand((now.hour % 12 + now.minute / 60f) / 12, .48f, 5f, Color(0xFF25272A))
        hand((now.minute + second / 60) / 60, .69f, 3f, Color(0xFF25272A))
        hand(second / 60, .76f, 1.5f, Color(0xFFDB782E))
        val a = second / 60 * 2 * PI - PI / 2
        drawCircle(Color(0xFFDB782E), 5.dp.toPx(), center + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * .65f))
        drawCircle(Color(0xFFDB782E), 4.dp.toPx())
    }
}

@Composable
private fun MagazineClock(now: LocalDateTime, running: Boolean) {
    val pulse = if (running) rememberInfiniteTransition(label = "magazine light").animateFloat(.06f, .14f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "light").value else .08f
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(210.dp).background(Brush.radialGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = pulse), Color.Transparent)), CircleShape))
        val clockFontSize = (maxWidth.value / 5.3f).sp
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraLight, fontSize = clockFontSize, letterSpacing = (-4).sp)
            Text(now.format(DateTimeFormatter.ofPattern("M月d日  EEEE", Locale.CHINA)), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun EnergyClock(now: LocalDateTime, second: Float, restraint: Float?, managed: Float) {
    Box(Modifier.size(236.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val colors = listOf(Color(0xFFD5A768), Color(0xFF91B7A0), Color(0xFF8FA8CB))
            listOf(second / 60, restraint ?: 0f, managed).forEachIndexed { i, progress ->
                val inset = (10 + i * 16).dp.toPx()
                val extent = Size(size.width - inset * 2, size.height - inset * 2)
                drawArc(colors[i].copy(alpha = .14f), -90f, 360f, false, Offset(inset, inset), extent, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
                drawArc(colors[i], -90f, progress.coerceIn(0f, 1f) * 359.9f, false, Offset(inset, inset), extent, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), fontSize = 31.sp, fontFamily = FontFamily.Monospace)
            Text(if (restraint == null) "节制环待授权" else "节制 · 管控", style = MaterialTheme.typography.labelSmall)
        }
    }
}
