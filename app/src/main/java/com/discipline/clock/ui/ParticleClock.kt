package com.discipline.clock.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.*
import kotlin.random.Random

private const val FullTurn = (2 * PI).toFloat()

private fun secondAngle(second: Int, millis: Int = 0): Float =
    ((second + millis / 1000f) / 60f) * 360f - 90f

private fun orbitDirection(degrees: Float): Offset {
    val angle = degrees * (FullTurn / 360f)
    return Offset(cos(angle), sin(angle))
}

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
    val pulse = remember { Animatable(1f) }
    var origin by remember { mutableStateOf<Offset?>(null) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val nextQuote by rememberUpdatedState { onQuote((quote + 1) % DialQuotes.size) }
    var pulseJob by remember { mutableStateOf<Job?>(null) }
    val ripple: (Offset?) -> Unit = { tap ->
        origin = tap
        nextQuote()
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        pulseJob?.cancel()
        pulseJob = scope.launch {
            pulse.snapTo(0f)
            pulse.animateTo(1f, tween(840, easing = LinearEasing))
        }
    }
    val onRipple by rememberUpdatedState(ripple)
    val dust = remember {
        val random = Random(604)
        List(912) {
            Dust(random.nextFloat() * FullTurn, random.nextFloat(), .12f + random.nextFloat() * .17f,
                .9f + 1.2f * random.nextFloat().pow(2.2f), random.nextFloat() < .69f,
                random.nextInt(5), .26f + random.nextFloat() * .48f, .84f + random.nextFloat() * .16f)
        }
    }
    val ticks = remember {
        List(60) { second -> orbitDirection(secondAngle(second)) }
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
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Canvas(Modifier.size(diameter)
            .semantics {
                role = Role.Button
                onClick(label = "切换名言") { onRipple(null); true }
            }
            .pointerInput(Unit) { detectTapGestures { tapOffset -> onRipple(tapOffset) } }
            .graphicsLayer {
                val progress = pulse.value
                val scale = if (progress < .21f) {
                    .988f + .024f * FastOutSlowInEasing.transform(progress / .21f)
                } else {
                    1f + .012f * (1f - FastOutSlowInEasing.transform(((progress - .21f) / .43f).coerceAtMost(1f)))
                }
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)) {
            val r = size.minDimension / 2f
            val time = motion.floatValue
            val progress = pulse.value
            val tap = origin ?: center
            val waveRadius = r * (.02f + 1.80f * (1f - (1f - progress).pow(1.45f)))
            val fade = (1f - progress).pow(1.6f)
            val orbitRadius = r * .94f
            val secondsNow = if (running) LocalDateTime.now() else now
            val secondsAngle = secondAngle(secondsNow.second, secondsNow.nano / 1_000_000)
            val pearlLight = lerp(handColor, Color.White, .88f)
            ticks.forEachIndexed { i, direction ->
                val point = center + direction * orbitRadius
                val gap = abs(secondsAngle - secondAngle(i))
                val proximity = (1f - minOf(gap, 360f - gap) / 9f).coerceAtLeast(0f)
                val glow = proximity * proximity * (3f - 2f * proximity)
                val isMajor = i % 5 == 0
                val tickRadius = r * (if (isMajor) .024f else .012f) * (1f + .22f * glow)
                val baseInk = skin.accent.copy(alpha = if (isMajor) 1f else .44f)
                val tickInk = lerp(baseInk, pearlLight, .64f * glow)
                if (isMajor) {
                    drawCircle(tickInk, tickRadius, point)
                } else {
                    drawCircle(tickInk, tickRadius, point, style = Stroke(r * .005f))
                    if (glow > 0f) drawCircle(pearlLight.copy(alpha = .55f * glow), tickRadius, point)
                }
            }
            val ringWidth = .65.dp.toPx()
            val ringStroke = Stroke(ringWidth)
            val corridorCos = cos(PI.toFloat() / 18f)
            val corridorSin = sin(PI.toFloat() / 18f)
            dust.forEach { p ->
                val phase = p.phase + time * p.speed * .52f
                val age = phase - floor(phase)
                val distance = .038f + .89f * sqrt(age) * p.extent
                val angle = p.angle + .055f * sin(time * .42f + p.phase * FullTurn + age * 3f)
                val direction = Offset(cos(angle), sin(angle))
                val alignment = maxOf(direction.x * hourVector.x + direction.y * hourVector.y,
                    direction.x * minuteVector.x + direction.y * minuteVector.y)
                val dotRadius = p.radius.dp.toPx()
                val padding = (dotRadius / (distance * r)).coerceAtMost(1f)
                val clearance = corridorCos * sqrt(1f - padding * padding) - corridorSin * padding
                if (alignment < clearance) {
                    val strength = minOf(1f, age * 12f, (1f - age) * 7f, (clearance - alignment) * 115f)
                    var point = center + direction * (r * distance)
                    var glow = 0f
                    if (progress < 1f) {
                        val fromTap = point - tap
                        val tapDistance = fromTap.getDistance()
                        val phaseFromCrest = (waveRadius - tapDistance) / (r * .25f)
                        val envelope = (1f - abs(phaseFromCrest)).coerceAtLeast(0f)
                        val displacement = cos(phaseFromCrest * PI.toFloat()) * envelope * fade
                        point += fromTap * (r * .077f * displacement / tapDistance.coerceAtLeast(1f))
                        glow = envelope * fade * .36f
                    }
                    val ink = skin.particles[p.color].copy(alpha = (p.opacity * strength + glow).coerceAtMost(1f))
                    if (p.filled) drawCircle(ink, dotRadius, point)
                    else drawCircle(ink, dotRadius - ringWidth / 2f, point, style = ringStroke)
                }
            }
            if (progress < 1f) {
                val highlight = Brush.sweepGradient(
                    (skin.particles + skin.particles.first()).map { it.copy(alpha = .58f * fade) },
                    center = tap
                )
                drawCircle(highlight, waveRadius, tap, alpha = .25f, style = Stroke(5.dp.toPx()))
                drawCircle(highlight, waveRadius, tap, style = Stroke(1.25.dp.toPx()))
                drawCircle(Color.White.copy(alpha = .70f * fade), waveRadius, tap, style = Stroke(.45.dp.toPx()))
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
            val trailColor = lerp(handColor, Color.White, .42f)
            for (bead in 9 downTo 1) {
                val distance = bead / 9f
                val strength = (1f - .92f * distance).pow(1.35f)
                val point = center + orbitDirection(secondsAngle - 17f * distance) * orbitRadius
                val beadRadius = r * (.004f + .009f * (1f - distance))
                drawCircle(trailColor.copy(alpha = .22f * strength), beadRadius * 1.9f, point)
                drawCircle(trailColor.copy(alpha = .90f * strength), beadRadius, point)
            }
            val pearl = center + orbitDirection(secondsAngle) * orbitRadius
            val haloRadius = r * .052f
            drawCircle(
                Brush.radialGradient(
                    0f to trailColor.copy(alpha = .58f),
                    .45f to trailColor.copy(alpha = .32f),
                    1f to Color.Transparent,
                    center = pearl, radius = haloRadius
                ),
                haloRadius, pearl
            )
            drawCircle(trailColor, r * .023f, pearl)
            drawCircle(pearlLight, r * .017f, pearl)
        }
        Text(now.format(DialTime), color = skin.ink, fontSize = 25.sp, lineHeight = 27.sp,
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
        AnimatedContent(quote, transitionSpec = {
            fadeIn(tween(230, delayMillis = 100)) togetherWith fadeOut(tween(145))
        }, label = "名言") { index ->
            val (text, author) = DialQuotes[index]
            Column(Modifier.fillMaxWidth().heightIn(min = 43.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text, fontSize = 12.sp, lineHeight = 15.sp, color = skin.ink, textAlign = TextAlign.Center,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("— $author", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, lineHeight = 12.sp)
            }
        }
    }
}

private fun ticksDirection(turns: Float): Offset {
    val angle = (turns - .25f) * FullTurn
    return Offset(cos(angle), sin(angle))
}
