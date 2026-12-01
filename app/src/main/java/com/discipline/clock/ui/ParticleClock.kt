package com.discipline.clock.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.isActive
import kotlin.math.*
import kotlin.random.Random

private const val FullTurn = (2 * PI).toFloat()
private val DialTime = DateTimeFormatter.ofPattern("HH:mm")
private val DialQuotes = listOf(
    "万物有度，保持分寸" to "分寸时钟",
    "你热爱生命吗？那么别浪费时间，因为时间是组成生命的材料。" to "本杰明·富兰克林",
    "时间就像海绵里的水，只要愿挤，总还是有的。" to "鲁迅",
    "盛年不重来，一日难再晨。及时当勉励，岁月不待人。" to "陶渊明",
    "逝者如斯夫，不舍昼夜。" to "孔子",
    "千里之行，始于足下。" to "老子",
    "锲而不舍，金石可镂。" to "荀子",
    "非淡泊无以明志，非宁静无以致远。" to "诸葛亮",
    "不积跬步，无以至千里。" to "荀子",
    "吾生也有涯，而知也无涯。" to "庄子",
    "纸上得来终觉浅，绝知此事要躬行。" to "陆游",
    "业精于勤，荒于嬉；行成于思，毁于随。" to "韩愈",
    "莫等闲，白了少年头，空悲切。" to "岳飞",
    "少壮不努力，老大徒伤悲。" to "《长歌行》",
    "天行健，君子以自强不息。" to "《周易》",
    "凡事预则立，不预则废。" to "《礼记》",
    "生于忧患，而死于安乐。" to "孟子",
    "学而不思则罔，思而不学则殆。" to "孔子",
    "博学之，审问之，慎思之，明辨之，笃行之。" to "《中庸》",
    "路漫漫其修远兮，吾将上下而求索。" to "屈原",
    "长风破浪会有时，直挂云帆济沧海。" to "李白",
)

private data class Dust(
    val angle: Float, val phase: Float, val speed: Float, val radius: Float,
    val filled: Boolean, val color: Int, val opacity: Float, val extent: Float
)

@Composable
internal fun ParticleClock(
    now: LocalDateTime, running: Boolean, diameter: Dp, quote: Int, onQuote: (Int) -> Unit
) {
    val skin = LocalLiquidSkin.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val motion = remember { mutableFloatStateOf(0f) }
    val pulseAt = remember { mutableFloatStateOf(-2f) }
    val dust = remember {
        val random = Random(604)
        List(912) {
            Dust(random.nextFloat() * FullTurn, random.nextFloat(), .12f + random.nextFloat() * .17f,
                .9f + 1.2f * random.nextFloat().pow(2.2f), random.nextFloat() < .69f,
                random.nextInt(5), .26f + random.nextFloat() * .48f, .84f + random.nextFloat() * .16f)
        }
    }
    val ticks = remember {
        List(60) { i ->
            val angle = i * FullTurn / 60f - PI.toFloat() / 2f
            Offset(cos(angle), sin(angle))
        }
    }
    if (running) {
        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                var last = 0L
                while (isActive) {
                    withFrameNanos { frame ->
                        if (last == 0L) {
                            last = frame
                        } else if (frame - last >= 30_000_000L) {
                            motion.floatValue += ((frame - last) / 1e9f).coerceAtMost(.06f)
                            last = frame
                        }
                    }
                }
            }
        }
    }
    val handColor = if (skin.dark) Color(0xFFFFF1CD) else skin.accent
    val minute = now.minute + now.second / 60f
    val hourVector = ticksDirection((now.hour + minute / 60f) / 12f)
    val minuteVector = ticksDirection(minute / 60f)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.size(diameter).clip(CircleShape).clickable(
            role = Role.Button, onClickLabel = "切换名言"
        ) {
            pulseAt.floatValue = motion.floatValue
            onQuote((quote + 1) % DialQuotes.size)
        }) {
            val r = size.minDimension / 2f
            val time = motion.floatValue
            val ageSinceTap = time - pulseAt.floatValue
            val wave = if (ageSinceTap < 1.05f) ageSinceTap / 1.05f else 1f
            ticks.forEachIndexed { i, direction ->
                val point = center + direction * (r * .94f)
                if (i % 5 == 0) drawCircle(skin.accent, r * .024f, point)
                else drawCircle(skin.accent.copy(alpha = .44f), r * .012f, point, style = Stroke(r * .005f))
            }
            val ringWidth = .65.dp.toPx()
            val ringStroke = Stroke(ringWidth)
            val corridorCos = cos(PI.toFloat() / 18f)
            val corridorSin = sin(PI.toFloat() / 18f)
            dust.forEach { p ->
                val phase = p.phase + time * p.speed * .52f
                val age = phase - floor(phase)
                val distance = .038f + .89f * sqrt(age) * p.extent
                val crest = (1f - abs(distance - wave) * 9f).coerceAtLeast(0f) * (1f - wave)
                val angle = p.angle + .055f * sin(time * .42f + p.phase * FullTurn + age * 3f) + crest * .13f
                val direction = Offset(cos(angle), sin(angle))
                val alignment = maxOf(direction.x * hourVector.x + direction.y * hourVector.y,
                    direction.x * minuteVector.x + direction.y * minuteVector.y)
                val dotRadius = p.radius.dp.toPx()
                val padding = (dotRadius / (distance * r)).coerceAtMost(1f)
                val clearance = corridorCos * sqrt(1f - padding * padding) - corridorSin * padding
                if (alignment < clearance) {
                    val strength = minOf(1f, age * 12f, (1f - age) * 7f, (clearance - alignment) * 115f)
                    val ink = skin.particles[p.color].copy(alpha = (p.opacity * strength + crest * .30f).coerceAtMost(1f))
                    val point = center + direction * (r * (distance + crest * .035f))
                    if (p.filled) drawCircle(ink, dotRadius, point)
                    else drawCircle(ink, dotRadius - ringWidth / 2f, point, style = ringStroke)
                }
            }
            if (wave < 1f) {
                drawCircle(skin.accent.copy(alpha = .27f * (1f - wave)), r * wave * .9f,
                    style = Stroke(1.dp.toPx()))
            }
            drawCircle(handColor.copy(alpha = .12f), 3.5.dp.toPx())
            drawCircle(handColor.copy(alpha = .57f), 1.7.dp.toPx())
            repeat(2) { hand ->
                val vector = if (hand == 0) hourVector else minuteVector
                val length = if (hand == 0) .56f else .81f
                val perpendicular = Offset(-vector.y, vector.x)
                repeat(if (hand == 0) 28 else 38) { i ->
                    val phase = i * .618034f + time * (.25f + .035f * (i % 5))
                    val age = phase - floor(phase)
                    val taper = sin(PI.toFloat() * age)
                    val distance = (.04f + age * length) * r
                    val scatter = sin(i * 2.399963f) * (.5f + 2.4f * taper)
                    val jitter = (scatter + .65f * taper * sin(age * 8f - time * 2f)).dp.toPx()
                    val point = center + vector * distance + perpendicular * jitter
                    val radius = (1.1f + .25f * (i % 5)).dp.toPx()
                    val opacity = (.42f + .075f * (i % 4)) * minOf(1f, age * 7f, (1f - age) * 8f)
                    drawCircle(handColor.copy(alpha = opacity * .13f), radius * 1.8f, point)
                    drawCircle(handColor.copy(alpha = opacity), radius, point)
                }
            }
            repeat(6) { i ->
                val vector = ticksDirection(now.second / 60f - i * .0021f)
                drawCircle(handColor.copy(alpha = (6 - i) / 7f), r * (.013f - i * .0016f),
                    center + vector * (r * .96f))
            }
        }
        Text(now.format(DialTime), color = skin.ink, fontSize = 29.sp,
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
        Crossfade(quote, animationSpec = tween(240), label = "名言") { index ->
            val (text, author) = DialQuotes[index]
            Column(Modifier.fillMaxWidth().heightIn(min = 52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text, fontSize = 13.sp, color = skin.ink, textAlign = TextAlign.Center)
                Text("— $author", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            }
        }
    }
}

private fun ticksDirection(turns: Float): Offset {
    val angle = (turns - .25f) * FullTurn
    return Offset(cos(angle), sin(angle))
}
