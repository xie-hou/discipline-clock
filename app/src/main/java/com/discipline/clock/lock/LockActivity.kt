package com.discipline.clock.lock

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.discipline.clock.data.AutoUnlockSchedule
import com.discipline.clock.data.LockIntentExtras
import com.discipline.clock.data.RuleStorage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale

class LockActivity : ComponentActivity() {
    private var request by mutableStateOf(LockRequest())
    private var nowMs by mutableLongStateOf(System.currentTimeMillis())
    private var schedule by mutableStateOf(AutoUnlockSchedule())
    private var taps by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RuleStorage.init(this)
        updateRequest(intent)
        savedInstanceState?.let { state ->
            taps = state.getInt("beg_taps").coerceIn(0, request.tapTarget)
            val previousTarget = state.getLong("auto_unlock_target_ms")
            if (previousTarget > 0L) schedule = schedule.copy(enabled = true, targetEpochMs = previousTarget)
        }
        if (!refreshLock()) return

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    RuleStorage.autoUnlockSchedule, RuleStorage.cheatDayConfig
                ) { _, _ -> Unit }.collectLatest {
                    while (refreshLock()) {
                        val cooldown = (request.cooldownEndMs - nowMs).takeIf { it > 0L } ?: 1_000L
                        val scheduled = if (schedule.enabled) schedule.targetEpochMs - nowMs else cooldown
                        delay(minOf(nextSecond(cooldown), nextSecond(scheduled)))
                    }
                }
            }
        }

        setContent {
            BackHandler {}
            val current = request
            key(current.packageName, current.cooldownEndMs) {
                val completed = taps >= current.tapTarget
                LaunchedEffect(completed) {
                    if (completed) {
                        delay(230L)
                        completeBeg(current)
                    }
                }
                MaterialTheme(colorScheme = LockColors) {
                    LockScreen(current, nowMs, schedule, taps, ::onBegTap, ::returnHome)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        updateRequest(intent)
        refreshLock()
    }

    override fun onResume() {
        super.onResume()
        refreshLock()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("beg_taps", taps)
        outState.putLong("auto_unlock_target_ms", schedule.targetEpochMs)
        super.onSaveInstanceState(outState)
    }

    private fun updateRequest(intent: Intent) {
        val packageName = intent.getStringExtra(LockIntentExtras.EXTRA_PACKAGE_NAME).orEmpty()
        val endMs = intent.getLongExtra(LockIntentExtras.EXTRA_COOLDOWN_END_MS, 0L)
        val next = LockRequest(
            packageName = packageName,
            appName = intent.getStringExtra(LockIntentExtras.EXTRA_APP_NAME)
                ?.takeIf { it.isNotBlank() } ?: packageName.ifBlank { "受控应用" },
            cooldownEndMs = endMs,
            cooldownDurationMs = (RuleStorage.getRule(packageName)?.cooldownSeconds?.times(1_000L)
                ?: (endMs - System.currentTimeMillis())).coerceAtLeast(1L),
            tapTarget = intent.getIntExtra(LockIntentExtras.EXTRA_BEG_TAP_TARGET, 50).coerceAtLeast(1),
            bonusSeconds = intent.getIntExtra(LockIntentExtras.EXTRA_BEG_BONUS_SECONDS, 600).coerceAtLeast(1),
            todayBegCount = intent.getIntExtra(LockIntentExtras.EXTRA_TODAY_BEG_COUNT, 0)
        )
        if (next.packageName != request.packageName || next.cooldownEndMs != request.cooldownEndMs) {
            taps = 0
        } else {
            taps = taps.coerceAtMost(next.tapTarget)
        }
        request = next
    }

    private fun refreshLock(): Boolean {
        if (isFinishing) return false
        val appliedHere = RuleStorage.checkAndApplyAutoUnlock(this)
        nowMs = System.currentTimeMillis()
        val currentSchedule = RuleStorage.autoUnlockSchedule.value
        val masterEnabled = RuleStorage.masterEnabled.value
        val appliedElsewhere = schedule.enabled && schedule.targetEpochMs in 1L..nowMs &&
            !currentSchedule.enabled && !masterEnabled
        schedule = currentSchedule
        if (appliedHere || appliedElsewhere) {
            Toast.makeText(this, "已自动完全解锁", Toast.LENGTH_SHORT).show()
            finish()
            return false
        }
        val cooldownExpired = nowMs >= request.cooldownEndMs && taps < request.tapTarget
        if (RuleStorage.isCheatDayActiveToday() || !masterEnabled || cooldownExpired || request.packageName.isBlank()) {
            finish()
            return false
        }
        return true
    }

    private fun onBegTap(): Boolean {
        if (taps >= request.tapTarget || !refreshLock()) return false
        taps += 1
        vibrateTap()
        return true
    }

    private fun completeBeg(current: LockRequest) {
        if (current.packageName != request.packageName || current.cooldownEndMs != request.cooldownEndMs ||
            taps < request.tapTarget || !refreshLock()
        ) return
        val active = request
        RuleStorage.grantBegBonus(this, active.packageName, taps, active.bonusSeconds)
        Toast.makeText(this, "好吧，放你多看 ${bonusLabel(active.bonusSeconds)}！", Toast.LENGTH_SHORT).show()
        try {
            packageManager.getLaunchIntentForPackage(active.packageName)?.let(::launchSafely)
        } finally {
            finish()
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateTap() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            getSystemService(Vibrator::class.java)
        }
        if (vibrator?.hasVibrator() == true) {
            vibrator.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun returnHome() {
        launchSafely(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
        finish()
    }

    private fun launchSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
}

private data class LockRequest(
    val packageName: String = "",
    val appName: String = "",
    val cooldownEndMs: Long = 0L,
    val cooldownDurationMs: Long = 1L,
    val tapTarget: Int = 50,
    val bonusSeconds: Int = 600,
    val todayBegCount: Int = 0
)

private val Obsidian = Color(0xFF0B0C10)
private val Frosted = Color(0xEB16181F)
private val GlassEdge = Color(0x24E8E8ED)
private val Ink = Color(0xFFF5F5F7)
private val Muted = Color(0xFFA1A1A9)
private val Blue = Color(0xFF007AFF)
private val IceBlue = Color(0xFFA5D1FF)
private val Orange = Color(0xFFFF9500)
private val Red = Color(0xFFFF3B30)
private val Green = Color(0xFF34C759)
private val LockColors = darkColorScheme(background = Obsidian, onBackground = Ink, primary = Blue)

private fun nextSecond(remainingMs: Long): Long = (remainingMs.coerceAtLeast(1L) - 1L) % 1_000L + 1L

private fun countdownText(remainingMs: Long, showHours: Boolean = false): String {
    val seconds = (remainingMs.coerceAtLeast(0L) + 999L) / 1_000L
    return if (showHours) {
        String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3_600L, seconds / 60L % 60L, seconds % 60L)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", seconds / 60L, seconds % 60L)
    }
}

private fun bonusLabel(seconds: Int): String = when {
    seconds % 60 == 0 -> "${seconds / 60} 分钟"
    seconds < 60 -> "$seconds 秒"
    else -> "${seconds / 60} 分 ${seconds % 60} 秒"
}

@Composable
private fun LockScreen(
    request: LockRequest,
    nowMs: Long,
    schedule: AutoUnlockSchedule,
    taps: Int,
    onBegTap: () -> Boolean,
    onReturnHome: () -> Unit
) {
    val remainingMs = (request.cooldownEndMs - nowMs).coerceAtLeast(0L)
    val titleEntrance = remember { Animatable(0f) }
    val dialEntrance = remember { Animatable(0f) }
    val panelEntrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { titleEntrance.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
        launch { dialEntrance.animateTo(1f, tween(280, 65, FastOutSlowInEasing)) }
        launch { panelEntrance.animateTo(1f, tween(280, 130, FastOutSlowInEasing)) }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Obsidian).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val viewportHeight = maxHeight
        val dialSize = (maxWidth - 48.dp).coerceIn(120.dp, if (viewportHeight < 680.dp) 192.dp else 234.dp)
        Column(
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).heightIn(min = viewportHeight)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.entering(titleEntrance), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(44.dp).background(Red.copy(alpha = 0.10f), CircleShape)
                        .border(1.dp, Red.copy(alpha = 0.24f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Lock, null, Modifier.size(19.dp), tint = Red)
                }
                Spacer(Modifier.height(12.dp))
                Text("已强制锁定", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp)
                Text(request.appName, color = Muted, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }

            Column(
                Modifier.padding(vertical = 20.dp).entering(dialEntrance),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CooldownDial(remainingMs, request.cooldownDurationMs, Modifier.size(dialSize))
                if (schedule.enabled && schedule.targetEpochMs > 0L) {
                    Spacer(Modifier.height(16.dp))
                    SchedulePill(schedule, nowMs)
                }
            }

            Column(Modifier.entering(panelEntrance), horizontalAlignment = Alignment.CenterHorizontally) {
                BegPanel(request, taps, onBegTap)
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onReturnHome) {
                    Text("算了，回去自律", color = Muted, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private fun Modifier.entering(progress: Animatable<Float, *>): Modifier = graphicsLayer {
    alpha = progress.value
    translationY = 8.dp.toPx() * (1f - progress.value)
}

@Composable
private fun CooldownDial(remainingMs: Long, totalMs: Long, modifier: Modifier) {
    val progress by animateFloatAsState(
        targetValue = (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f),
        animationSpec = tween(340, easing = FastOutSlowInEasing),
        label = "cooldownArc"
    )
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(2.dp)) {
            drawArc(GlassEdge, -90f, 360f, false, style = Stroke(1.dp.toPx()))
            drawArc(Blue, -90f, 360f * progress, false, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
        }
        val digitSize = (maxWidth.value * 0.24f).coerceAtMost(54f).sp
        Column(Modifier.fillMaxWidth(0.84f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("冷却倒计时", color = Muted, fontSize = 12.sp, letterSpacing = 1.sp)
            AnimatedContent(
                targetState = countdownText(remainingMs),
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                label = "cooldownDigits"
            ) { digits ->
                Text(
                    digits, color = Ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Light,
                    fontSize = digitSize, lineHeight = digitSize * 1.18f, maxLines = 1, textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SchedulePill(schedule: AutoUnlockSchedule, nowMs: Long) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.background(Frosted, shape).border(1.dp, Orange.copy(alpha = 0.23f), shape)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("将于 ${schedule.formattedTime()} 自动完全解锁", color = Orange, fontSize = 13.sp, textAlign = TextAlign.Center)
        Text(
            "剩余 ${countdownText(schedule.targetEpochMs - nowMs, showHours = true)}",
            color = Muted, fontFamily = FontFamily.Monospace, fontSize = 12.sp, textAlign = TextAlign.Center
        )
    }
}

private val BegCopy = listOf(
    "求求你让我继续看 🥺",
    "真的就再看最后一条！",
    "手指酸了也要刷吗？",
    "快醒醒，放下手机吧！",
    "服了你了，马上放行…"
)

@Composable
private fun BegPanel(request: LockRequest, taps: Int, onBegTap: () -> Boolean) {
    val progress = taps.toFloat() / request.tapTarget
    val stage = when {
        progress >= 0.92f -> 4
        progress >= 0.75f -> 3
        progress >= 0.50f -> 2
        progress >= 0.25f -> 1
        else -> 0
    }
    val panelShape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().background(Frosted, panelShape).border(1.dp, GlassEdge, panelShape)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BegButton(taps, request.tapTarget, BegCopy[stage], onBegTap)
        Spacer(Modifier.height(6.dp))
        BegProgress(taps, request.tapTarget)
        Spacer(Modifier.height(6.dp))
        val todayLabel = if (request.todayBegCount > 0) " · 今日已求饶 ${request.todayBegCount} 次" else ""
        Text(
            "点满解放 ${bonusLabel(request.bonusSeconds)}$todayLabel",
            color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BegButton(taps: Int, target: Int, label: String, onBegTap: () -> Boolean) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val completed = taps >= target
    val milestone = taps.coerceAtMost(target - 1) / 20
    var position by remember { mutableIntStateOf(milestone) }
    val windup = remember { Animatable(1f) }
    LaunchedEffect(milestone, completed) {
        if (completed || position != milestone) {
            windup.animateTo(0.92f, tween(85, easing = FastOutSlowInEasing))
            if (!completed) position = milestone
            windup.animateTo(
                if (completed) 1.05f else 1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh)
            )
        }
    }
    val offsetX by animateDpAsState(
        when {
            position == 0 -> 0.dp
            position % 2 == 0 -> (-18).dp
            else -> 18.dp
        },
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dodgeX"
    )
    val offsetY by animateDpAsState(
        if (position == 0) 0.dp else ((position % 3 - 1) * 6).dp,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dodgeY"
    )
    val pressWidth by animateFloatAsState(
        if (pressed) 1.04f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "pressWidth"
    )
    val pressHeight by animateFloatAsState(
        if (pressed) 0.93f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "pressHeight"
    )
    val scope = rememberCoroutineScope()
    val ripples = remember { mutableStateListOf<Animatable<Float, *>>() }
    val tapSquash = remember { Animatable(0f) }
    var previousTap by remember { mutableIntStateOf(taps) }
    LaunchedEffect(taps) {
        if (taps > previousTap && !completed) {
            previousTap = taps
            tapSquash.animateTo(1f, tween(45, easing = FastOutSlowInEasing))
            tapSquash.animateTo(
                0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh)
            )
        }
    }
    val tint = if (completed) Green else Blue
    Box(Modifier.fillMaxWidth().padding(horizontal = 27.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.offset { IntOffset(offsetX.roundToPx(), offsetY.roundToPx()) }.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .graphicsLayer {
                        scaleX = (pressWidth + (1.04f - pressWidth) * tapSquash.value) * windup.value
                        scaleY = (pressHeight + (0.93f - pressHeight) * tapSquash.value) * windup.value
                    }
                    .clip(CircleShape).background(tint.copy(alpha = 0.16f))
                    .border(1.dp, if (focused) IceBlue else tint.copy(alpha = 0.6f), CircleShape)
                    .clickable(interactions, indication = null, enabled = !completed, role = Role.Button) {
                        if (onBegTap()) {
                            val ripple = Animatable(0f)
                            if (ripples.size >= 8) ripples.removeAt(0)
                            ripples.add(ripple)
                            scope.launch {
                                try {
                                    ripple.animateTo(1f, tween(440, easing = FastOutSlowInEasing))
                                } finally {
                                    ripples.remove(ripple)
                                }
                            }
                        }
                    }.padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = if (completed) Green else IceBlue, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
            Canvas(Modifier.matchParentSize()) {
                ripples.forEach { ripple ->
                    val progress = ripple.value
                    drawCircle(
                        color = IceBlue.copy(alpha = 0.55f * (1f - progress)),
                        radius = (7f + 48f * progress).dp.toPx(),
                        style = Stroke(1.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun BegProgress(taps: Int, target: Int) {
    val progress = taps.toFloat() / target
    val arc by animateFloatAsState(
        progress, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "begArc"
    )
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(taps) {
        if (taps > 0) {
            pulse.snapTo(1f)
            pulse.animateTo(0f, tween(330, easing = FastOutSlowInEasing))
        }
    }
    val tint = if (progress >= 1f) Green else Blue
    Box(
        Modifier.size(74.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(62.dp)) {
            val pulseRadius = size.minDimension / 2 + (2 + 3 * (1 - pulse.value)).dp.toPx()
            drawCircle(tint.copy(alpha = pulse.value * 0.28f), radius = pulseRadius, style = Stroke(1.dp.toPx()))
            drawArc(GlassEdge, -90f, 360f, false, style = Stroke(1.dp.toPx()))
            drawArc(tint, -90f, 360f * arc.coerceIn(0f, 1f), false, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        }
        Text("$taps/$target", color = Ink, fontSize = if (target >= 100) 11.sp else 13.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
    }
}
