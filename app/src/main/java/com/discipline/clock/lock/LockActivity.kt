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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.collectAsState
import com.discipline.clock.ui.*
import com.discipline.clock.ui.theme.DisciplineClockTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class LockActivity : ComponentActivity() {
    companion object {
        var isVisible = false
            private set
        const val EXTRA_IS_PREVIEW = "extra_is_preview"
        private const val PREVIEW_COOLDOWN_MS = 120_000L
        private const val STATE_PREVIEW_END_MS = "preview_end_ms"
    }

    private var request by mutableStateOf(LockRequest())
    private var nowMs by mutableLongStateOf(System.currentTimeMillis())
    private var schedule by mutableStateOf(AutoUnlockSchedule())
    private var taps by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RuleStorage.init(this)
        updateRequest(intent, savedInstanceState?.getLong(STATE_PREVIEW_END_MS) ?: 0L)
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
            val skinIndex by RuleStorage.skinIndex.collectAsState()
            val current = request
            BackHandler { if (current.isPreview) finish() }
            key(current.isPreview, current.packageName, current.cooldownEndMs) {
                val completed = taps >= current.tapTarget
                LaunchedEffect(completed) {
                    if (completed) {
                        delay(650L)
                        completeBeg(current)
                    }
                }
                DisciplineClockTheme(skinIndex = skinIndex) {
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
        isVisible = true
        refreshLock()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        val overlay = com.discipline.clock.service.LockFallbackOverlay
        if (hasFocus && overlay.isShowingFor(request.packageName, request.cooldownEndMs)) overlay.hide()
    }

    override fun onPause() {
        isVisible = false
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (request.isPreview) outState.putLong(STATE_PREVIEW_END_MS, request.cooldownEndMs)
        outState.putInt("beg_taps", taps)
        outState.putLong("auto_unlock_target_ms", schedule.targetEpochMs)
        super.onSaveInstanceState(outState)
    }

    private fun updateRequest(intent: Intent, previewEndMs: Long = 0L) {
        if (intent.getBooleanExtra(EXTRA_IS_PREVIEW, false)) {
            taps = 0
            schedule = AutoUnlockSchedule()
            request = LockRequest(
                isPreview = true,
                appName = "锁屏预览",
                cooldownEndMs = previewEndMs.takeIf { it > 0L }
                    ?: (System.currentTimeMillis() + PREVIEW_COOLDOWN_MS),
                cooldownDurationMs = PREVIEW_COOLDOWN_MS
            )
            return
        }
        RuleStorage.init(this)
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
        if (request.isPreview) {
            nowMs = System.currentTimeMillis()
            return true
        }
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

    private fun onBegTap(): Int? {
        if (taps >= request.tapTarget || !refreshLock()) return null
        taps += 1
        vibrateTap()
        return taps
    }

    private fun completeBeg(current: LockRequest) {
        if (current.packageName != request.packageName || current.cooldownEndMs != request.cooldownEndMs ||
            taps < request.tapTarget || !refreshLock()
        ) return
        val active = request
        if (active.isPreview) {
            finish()
            return
        }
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
        if (!request.isPreview) {
            launchSafely(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
        }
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
    val isPreview: Boolean = false,
    val packageName: String = "",
    val appName: String = "",
    val cooldownEndMs: Long = 0L,
    val cooldownDurationMs: Long = 1L,
    val tapTarget: Int = 50,
    val bonusSeconds: Int = 600,
    val todayBegCount: Int = 0
)

private val Midnight = Color(0xFF0D1029)
private val Ink = Color(0xFFFFF7F1)
private val Muted = Color(0xFFD4C8DD)
private val GlassEdge = Color(0x36FFF1FF)
private val Lavender = Color(0xFFB8A7FF)
private val Amber = Color(0xFFFFBE72)
private val Candlelight = Color(0xFFFFEDD1)
private val LockColors = darkColorScheme(background = Midnight, onBackground = Ink, primary = Lavender)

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
    onBegTap: () -> Int?,
    onReturnHome: () -> Unit
) {
    val remainingMs = (request.cooldownEndMs - nowMs).coerceAtLeast(0L)
    val warmth = animateFloatAsState(taps.toFloat() / request.tapTarget, tween(420), label = "auroraWarmth")
    val accent = lerp(LocalLiquidSkin.current.accent, Amber, warmth.value)
    val coordinates = remember { BurstCoordinates() }
    val bursts = remember { mutableStateListOf<TapBurst>() }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        LiquidField()
        Aurora(warmth)
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            val viewportHeight = maxHeight
            val dialSize = (maxWidth - 48.dp).coerceIn(120.dp, if (viewportHeight < 620.dp) 188.dp else 250.dp)
            Column(
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).heightIn(min = viewportHeight)
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                LockCapsule(request.appName, schedule, nowMs, accent)
                CooldownDial(remainingMs, request.cooldownDurationMs, accent, Modifier.padding(vertical = 24.dp).size(dialSize))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BegPanel(request, taps, accent, { coordinates.button = it }) {
                        val origin = coordinates.origin()
                        val acceptedTap = onBegTap()
                        if (acceptedTap != null && origin != null) {
                            val burst = TapBurst(origin, burstLabel(acceptedTap, request.tapTarget))
                            bursts.add(burst)
                            scope.launch {
                                try {
                                    burst.age.animateTo(1f, tween(1500, easing = LinearEasing))
                                } finally {
                                    bursts.remove(burst)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = onReturnHome) {
                        Text(if (request.isPreview) "退出预览" else "算了，回去自律（返回桌面）", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        TapEffects(bursts, Modifier.fillMaxSize().onGloballyPositioned { coordinates.canvas = it })
    }
}

@Composable
private fun Aurora(warmth: State<Float>) {
    val transition = rememberInfiniteTransition(label = "aurora")
    val breath = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(4400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = .22f }) {
        val heat = warmth.value
        val drift = breath.value
        drawRect(Brush.linearGradient(
            listOf(Midnight, lerp(Color(0xFF191435), Color(0xFF35162F), heat), lerp(Color(0xFF12132F), Color(0xFF321B23), heat)),
            end = Offset(size.width, size.height)
        ))
        val span = maxOf(size.width, size.height)
        drawRect(Brush.radialGradient(
            listOf(lerp(Color(0xFF4867D7), Color(0xFFEB7744), heat).copy(alpha = 0.39f + 0.09f * drift), Color.Transparent),
            center = Offset(size.width * (0.10f + 0.14f * drift), size.height * 0.32f),
            radius = span * (0.53f + 0.06f * drift)
        ))
        drawRect(Brush.radialGradient(
            listOf(lerp(Color(0xFF8147BB), Color(0xFFFFAD54), heat).copy(alpha = 0.32f + 0.12f * drift), Color.Transparent),
            center = Offset(size.width * (0.94f - 0.12f * drift), size.height * 0.71f),
            radius = span * (0.49f + 0.05f * drift)
        ))
    }
}

@Composable
private fun LockCapsule(appName: String, schedule: AutoUnlockSchedule, nowMs: Long, accent: Color) {
    val shape = CircleShape
    val scheduled = schedule.enabled && schedule.targetEpochMs > 0L
    Column(
        modifier = Modifier.fillMaxWidth().liquidGlass(40.dp).padding(horizontal = 20.dp, vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Rounded.Lock, null, Modifier.size(15.dp), tint = accent)
        Spacer(Modifier.height(4.dp))
        Text(appName, color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            if (scheduled) "自动完全解锁 · ${countdownText(schedule.targetEpochMs - nowMs, showHours = true)}" else "已强制锁定",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CooldownDial(remainingMs: Long, totalMs: Long, accent: Color, modifier: Modifier) {
    val progress by animateFloatAsState(
        targetValue = (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f),
        animationSpec = tween(340, easing = FastOutSlowInEasing),
        label = "cooldownArc"
    )
    BoxWithConstraints(modifier.liquidGlass(200.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val inset = 9.dp.toPx()
            val diameter = size.minDimension - 2 * inset
            val topLeft = center - Offset(diameter / 2, diameter / 2)
            val bounds = Size(diameter, diameter)
            drawCircle(GlassEdge, diameter / 2, style = Stroke(1.dp.toPx()))
            val sweep = 360f * progress
            if (sweep > 0f) {
                drawArc(accent.copy(alpha = 0.10f), -90f, sweep, false, topLeft, bounds, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
                drawArc(accent.copy(alpha = 0.20f), -90f, sweep, false, topLeft, bounds, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                val gradient = Brush.linearGradient(listOf(accent, Candlelight, accent), start = Offset.Zero, end = Offset(size.width, size.height))
                drawArc(gradient, -90f, sweep, false, topLeft, bounds, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                val angle = Math.toRadians((sweep - 90f).toDouble())
                val tip = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (diameter / 2)
                drawCircle(Candlelight.copy(alpha = 0.17f), 6.dp.toPx(), tip)
                drawCircle(Candlelight, 2.3.dp.toPx(), tip)
            }
        }
        val digits = countdownText(remainingMs)
        val digitSize = (maxWidth.value * 1.16f / digits.length).coerceAtMost(58f).sp
        Column(Modifier.fillMaxWidth(0.86f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("冷却倒计时", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, letterSpacing = 1.4.sp)
            Text(digits, color = MaterialTheme.colorScheme.onSurface, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Light,
                fontSize = digitSize, lineHeight = digitSize * 1.15f, maxLines = 1, textAlign = TextAlign.Center)
        }
    }
}

private val BegCopy = listOf(
    "求求你让我继续看",
    "就再看最后一条，真的！",
    "手指都酸了，还想看呀？",
    "再坚持一下，门已经松了",
    "服了你啦，马上放行！"
)

@Composable
private fun BegPanel(
    request: LockRequest,
    taps: Int,
    accent: Color,
    onPosition: (LayoutCoordinates) -> Unit,
    onBegTap: () -> Unit
) {
    val progress = taps.toFloat() / request.tapTarget
    val stage = when {
        progress >= 0.92f -> 4
        progress >= 0.75f -> 3
        progress >= 0.50f -> 2
        progress >= 0.25f -> 1
        else -> 0
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BegButton(taps, request.tapTarget, BegCopy[stage], accent, onPosition, onBegTap)
        Spacer(Modifier.height(10.dp))
        BegProgress(taps, request.tapTarget, accent)
        Spacer(Modifier.height(6.dp))
        val todayLabel = if (request.todayBegCount > 0) " · 今日已求饶 ${request.todayBegCount} 次" else ""
        Text("点满解放 ${bonusLabel(request.bonusSeconds)}$todayLabel", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun BegButton(
    taps: Int,
    target: Int,
    label: String,
    accent: Color,
    onPosition: (LayoutCoordinates) -> Unit,
    onBegTap: () -> Unit
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val completed = taps >= target
    val milestone = taps / 20
    var position by remember { mutableIntStateOf(milestone) }
    val windup = remember { Animatable(1f) }
    LaunchedEffect(milestone, completed) {
        if (completed || position != milestone) {
            windup.animateTo(0.92f, tween(85, easing = FastOutSlowInEasing))
            position = milestone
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
    val tint = if (completed) Candlelight else accent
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
                    .onGloballyPositioned(onPosition)
                    .liquidGlass(40.dp)
                    .background(tint.copy(alpha = .18f))
                    .border(1.dp, if (focused) Ink else tint.copy(alpha = 0.68f), CircleShape)
                    .clickable(interactions, indication = null, enabled = !completed, role = Role.Button, onClick = onBegTap)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun BegProgress(taps: Int, target: Int, accent: Color) {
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
    val tint = if (progress >= 1f) Candlelight else accent
    Box(
        Modifier.size(66.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(54.dp)) {
            val pulseRadius = size.minDimension / 2 + (2 + 3 * (1 - pulse.value)).dp.toPx()
            drawCircle(tint.copy(alpha = pulse.value * 0.28f), radius = pulseRadius, style = Stroke(1.dp.toPx()))
            drawArc(GlassEdge, -90f, 360f, false, style = Stroke(1.dp.toPx()))
            drawArc(tint, -90f, 360f * arc.coerceIn(0f, 1f), false, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        }
        Text("$taps/$target", color = MaterialTheme.colorScheme.onSurface, fontSize = if (target >= 100) 11.sp else 13.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
    }
}

private class BurstCoordinates {
    var canvas: LayoutCoordinates? = null
    var button: LayoutCoordinates? = null

    fun origin(): Offset? {
        val overlay = canvas?.takeIf { it.isAttached } ?: return null
        val source = button?.takeIf { it.isAttached } ?: return null
        // Resolve at click time so spring offsets and ancestor scrolling are included.
        return overlay.localPositionOf(source, Offset(source.size.width / 2f, source.size.height / 2f))
    }
}

private fun burstLabel(taps: Int, target: Int): String = when {
    taps >= target -> "放行！"
    taps % 5 != 0 -> listOf("再看亿眼？", "意志力正在重连…", "手指比你还努力", "诱惑：遇到对手了")[(taps - 1) % 4]
    taps.toFloat() / target >= 0.75f -> "快放行了！"
    taps.toFloat() / target >= 0.50f -> "手酸啦"
    else -> "最后一条？"
}

private data class Spark(val direction: Offset, val speed: Float, val radius: Float, val color: Color)

private val SparkColors = listOf(Amber, Color(0xFFFF994D), Candlelight)

private class TapBurst(val origin: Offset, val label: String) {
    val age = Animatable(0f)
    val sparks = List(48) { index ->
        val angle = (index + Random.nextFloat()) * 2 * PI / 48
        Spark(
            direction = Offset(cos(angle).toFloat(), sin(angle).toFloat()),
            speed = 180f + Random.nextFloat() * 420f,
            radius = 0.9f + Random.nextFloat() * 1.6f,
            color = SparkColors[index % SparkColors.size]
        )
    }
}

@Composable
private fun TapEffects(bursts: List<TapBurst>, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        bursts.forEach { burst ->
            val age = burst.age.value
            val origin = burst.origin
            val reach = hypot(maxOf(origin.x, size.width - origin.x), maxOf(origin.y, size.height - origin.y))
            repeat(3) { ring ->
                val phase = ((age - ring * 0.075f) / (1f - ring * 0.075f)).coerceIn(0f, 1f)
                if (phase > 0f) {
                    val fade = 1f - phase
                    val radius = 9.dp.toPx() + reach * (1f - fade * fade)
                    val opacity = fade * fade * (0.63f - ring * 0.12f)
                    drawCircle(Amber.copy(alpha = opacity * 0.24f), radius, origin, style = Stroke(9.dp.toPx()))
                    drawCircle(Candlelight.copy(alpha = opacity), radius, origin, style = Stroke(1.3.dp.toPx()))
                }
            }

            val seconds = age * 1.5f
            val travel = (1f - exp(-3f * seconds)) / 3f
            val fade = (1f - age) * (1f - age)
            burst.sparks.forEach { spark ->
                val position = origin + spark.direction * (spark.speed.dp.toPx() * travel) +
                    Offset(0f, 54.dp.toPx() * seconds * seconds)
                val radius = spark.radius.dp.toPx()
                drawCircle(spark.color.copy(alpha = fade * 0.22f), radius * 2.6f, position)
                drawCircle(spark.color.copy(alpha = fade), radius, position)
            }

            val text = measurer.measure(
                burst.label,
                style = TextStyle(fontSize = if (burst.label == "+1") 18.sp else 15.sp, fontWeight = FontWeight.Bold)
            )
            val rise = 34.dp.toPx() + 72.dp.toPx() * (1f - (1f - age) * (1f - age))
            drawText(
                text, color = Candlelight,
                topLeft = Offset(origin.x - text.size.width / 2f, origin.y - rise - text.size.height),
                alpha = ((1f - age) / 0.65f).coerceIn(0f, 1f)
            )
        }
    }
}
