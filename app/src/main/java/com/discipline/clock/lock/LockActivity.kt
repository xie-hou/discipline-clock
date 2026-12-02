package com.discipline.clock.lock

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.discipline.clock.data.UnlockChallengeMode
import com.discipline.clock.ui.LiquidField
import com.discipline.clock.ui.LocalCardHaze
import com.discipline.clock.ui.LocalLiquidSkin
import com.discipline.clock.ui.liquidGlass
import com.discipline.clock.ui.theme.DisciplineClockTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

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

        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attributes = window.attributes
            attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = attributes
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    RuleStorage.autoUnlockSchedule, RuleStorage.cheatDayConfig, RuleStorage.masterEnabled,
                    RuleStorage.rules, RuleStorage.excludedPackages
                ) { _, _, _, _, _ -> Unit }.collectLatest {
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
                DisciplineClockTheme(skinIndex = skinIndex) {
                    LockScreen(
                        current, nowMs, schedule, taps, ::onBegTap,
                        configuredQuizTarget = RuleStorage.englishQuizTarget.value,
                        onQuizAnswer = ::refreshLock,
                        onChallengeComplete = ::completeChallenge,
                        onReturnHome = ::returnHome
                    )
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
        if (RuleStorage.isCheatDayActiveToday() || !masterEnabled ||
            RuleStorage.getRule(request.packageName) == null ||
            RuleStorage.getCooldownEndMs(request.packageName) != request.cooldownEndMs ||
            nowMs >= request.cooldownEndMs
        ) {
            finish()
            return false
        }
        return true
    }

    private fun onBegTap(): Int? {
        if (taps >= request.tapTarget || !refreshLock()) return null
        taps += 1
        return taps
    }

    private fun completeChallenge(tapsDone: Int) {
        if (!refreshLock()) return
        val active = request
        if (active.isPreview) {
            finish()
            return
        }
        if (!RuleStorage.completeUnlockChallenge(this, active.packageName, active.cooldownEndMs, tapsDone, active.bonusSeconds)) {
            refreshLock()
            return
        }
        Toast.makeText(this, "好吧，放你多看 ${bonusLabel(active.bonusSeconds)}！", Toast.LENGTH_SHORT).show()
        try {
            packageManager.getLaunchIntentForPackage(active.packageName)?.let(::launchSafely)
        } finally {
            finish()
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

internal data class LockRequest(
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
private val GlassEdge = Color(0x36FFF1FF)
private val Lavender = Color(0xFFB8A7FF)
private val Amber = Color(0xFFFFBE72)
private val Candlelight = Color(0xFFFFEDD1)

internal fun nextSecond(remainingMs: Long): Long = (remainingMs.coerceAtLeast(1L) - 1L) % 1_000L + 1L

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
internal fun LockScreen(
    request: LockRequest,
    nowMs: Long,
    schedule: AutoUnlockSchedule,
    taps: Int,
    onBegTap: () -> Int?,
    configuredQuizTarget: Int,
    onQuizAnswer: () -> Boolean,
    onChallengeComplete: (Int) -> Unit,
    onReturnHome: () -> Unit
) {
    var modeName by rememberSaveable { mutableStateOf(RuleStorage.defaultUnlockMode.value.name) }
    val mode = UnlockChallengeMode.valueOf(modeName)
    val remainingMs = (request.cooldownEndMs - nowMs).coerceAtLeast(0L)
    val warmth = animateFloatAsState(taps.toFloat() / request.tapTarget, tween(420), label = "auroraWarmth")
    val accent = lerp(LocalLiquidSkin.current.accent, Amber, warmth.value)
    val sceneHaze = remember { HazeState() }
    val view = LocalView.current
    val formalQuizTarget = rememberSaveable { configuredQuizTarget }
    val quizTarget = if (request.isPreview) 3 else formalQuizTarget
    val quizTargetLabel = if (request.isPreview) "预览 $quizTarget 题 / 正式 $formalQuizTarget 题" else null
    val firstQuestion = remember { checkNotNull(EnglishQuizBank.nextQuestion(emptySet())) }
    var question by rememberSaveable(stateSaver = QuestionSaver) { mutableStateOf(firstQuestion) }
    var askedWords by rememberSaveable { mutableStateOf(arrayListOf(question.entry.word)) }
    var answeredCorrectly by rememberSaveable { mutableIntStateOf(0) }
    var selectedAnswer by rememberSaveable { mutableStateOf<String?>(null) }
    val complete = taps >= request.tapTarget || answeredCorrectly >= quizTarget
    val challengeState = rememberSaveableStateHolder()

    LaunchedEffect(taps >= request.tapTarget) {
        if (taps >= request.tapTarget) {
            delay(240L)
            onChallengeComplete(taps)
        }
    }

    LaunchedEffect(question, selectedAnswer) {
        val answer = selectedAnswer ?: return@LaunchedEffect
        if (answeredCorrectly >= quizTarget) return@LaunchedEffect
        delay(if (answer == question.entry.meaning) 350L else 1100L)
        val next = EnglishQuizBank.nextQuestion(askedWords.toSet())
            ?: checkNotNull(EnglishQuizBank.nextQuestion(setOf(question.entry.word)))
        askedWords = if (next.entry.word in askedWords) arrayListOf(question.entry.word, next.entry.word)
            else ArrayList(askedWords).apply { add(next.entry.word) }
        question = next
        selectedAnswer = null
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().haze(state = sceneHaze)) {
            LiquidField()
            Aurora(warmth)
        }
        CompositionLocalProvider(LocalCardHaze provides sceneHaze) {
        BoxWithConstraints(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().safeDrawingPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val viewportHeight = maxHeight
            val dialLimit = if (mode == UnlockChallengeMode.ENGLISH_QUIZ || viewportHeight < 620.dp) 144.dp else 208.dp
            val dialSize = (maxWidth - 48.dp).coerceIn(1.dp, dialLimit)
            Column(
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).heightIn(min = viewportHeight)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                LockCapsule(request.appName, accent)
                Spacer(Modifier.height(12.dp))
                CooldownDial(remainingMs, request.cooldownDurationMs, accent, Modifier.size(dialSize))
                Spacer(Modifier.height(14.dp))
                ChallengeSwitch(mode, accent) { modeName = it.name }
                Spacer(Modifier.height(12.dp))
                when (mode) {
                    UnlockChallengeMode.TAP_BEG -> challengeState.SaveableStateProvider(mode.name) {
                        BegPanel(request, taps, accent, complete) {
                            if (onBegTap() != null) {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            }
                        }
                    }
                    UnlockChallengeMode.ENGLISH_QUIZ -> QuizPanel(
                        question, answeredCorrectly, quizTarget, quizTargetLabel, selectedAnswer, complete
                    ) { answer ->
                        if (!complete && selectedAnswer == null && onQuizAnswer()) {
                            selectedAnswer = answer
                            if (answer == question.entry.meaning) {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                answeredCorrectly += 1
                                if (answeredCorrectly >= quizTarget) onChallengeComplete(0)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                val todayLabel = if (request.todayBegCount > 0) " · 今日已解锁 ${request.todayBegCount} 次" else ""
                val action = if (mode == UnlockChallengeMode.TAP_BEG) "点满" else "答满"
                Text("${action}加时 ${bonusLabel(request.bonusSeconds)}$todayLabel",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center)
                if (schedule.enabled && schedule.targetEpochMs > 0L) {
                    Text("自动全解锁 · ${countdownText(schedule.targetEpochMs - nowMs, showHours = true)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
                TextButton(onClick = onReturnHome) {
                    Text(if (request.isPreview) "退出预览" else "返回桌面",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
        }
    }
}

private val QuestionSaver = listSaver<EnglishQuizBank.Question, String>(
    save = { listOf(it.entry.word) + it.options },
    restore = { saved -> EnglishQuizBank.restoreQuestion(saved.first(), saved.drop(1)) }
)

@Composable
private fun ChallengeSwitch(
    mode: UnlockChallengeMode,
    accent: Color,
    onSelect: (UnlockChallengeMode) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().liquidGlass(40.dp).selectableGroup().padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        UnlockChallengeMode.entries.forEach { option ->
            val selected = mode == option
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) .98f else 1f, tween(110), label = "tabPress")
            val surface = if (selected) Modifier.liquidGlass(40.dp, category = accent, active = true) else Modifier
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .clip(CircleShape).then(surface)
                    .border(1.dp, if (focused) accent else Color.Transparent, CircleShape)
                    .selectable(selected, interaction, indication = null, role = Role.Tab, onClick = { onSelect(option) })
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(if (option == UnlockChallengeMode.TAP_BEG) "连点求饶" else "英语答题",
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center)
            }
        }
    }
}

private val Emerald = Color(0xFF43CB9D)
private val Coral = Color(0xFFFF8E96)

@Composable
private fun QuizPanel(
    question: EnglishQuizBank.Question,
    correct: Int,
    target: Int,
    targetLabel: String?,
    selectedAnswer: String?,
    complete: Boolean,
    onSelect: (String) -> Unit
) {
    val entry = question.entry
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.fillMaxWidth().liquidGlass(24.dp, category = Lavender, active = true)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val progressLabel = "已答对 $correct / $target 题"
            Text(if (targetLabel == null) progressLabel else "$progressLabel\n$targetLabel",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center)
            Text(entry.word, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onSurface,
                fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text("${entry.phonetic}  ·  ${entry.pos}", color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp, textAlign = TextAlign.Center)
            Text(entry.example, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp,
                lineHeight = 18.sp, textAlign = TextAlign.Center)
        }
        question.options.forEach { answer ->
            val revealed = selectedAnswer != null
            val correctAnswer = revealed && answer == entry.meaning
            val wrongAnswer = !correctAnswer && answer == selectedAnswer
            val tint = when {
                correctAnswer -> Emerald
                wrongAnswer -> Coral
                else -> LocalLiquidSkin.current.accent
            }
            val active = correctAnswer || wrongAnswer
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) .985f else 1f, tween(110), label = "answerPress")
            val answerLabel = when {
                correctAnswer -> "✓  $answer"
                wrongAnswer -> "×  $answer"
                else -> answer
            }
            Box(
                Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .liquidGlass(16.dp, category = tint.takeIf { active }, active = active)
                    .border(1.dp, tint.copy(alpha = if (focused) 1f else if (active) .55f else 0f), RoundedCornerShape(16.dp))
                    .semantics { if (correctAnswer) liveRegion = LiveRegionMode.Polite }
                    .clickable(interaction, indication = null, enabled = !complete && !revealed, role = Role.Button,
                        onClick = { onSelect(answer) })
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(answerLabel, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.Center)
            }
        }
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
private fun LockCapsule(appName: String, accent: Color) {
    Row(
        modifier = Modifier.widthIn(max = 280.dp).liquidGlass(22.dp, category = accent)
            .padding(horizontal = 15.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Lock, "已锁定", Modifier.size(15.dp), tint = accent)
        Text(appName, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            val diameter = (size.minDimension - 2 * inset).coerceAtLeast(0f)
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
    listOf(
        "最后一条？这话听着耳熟", "先礼貌地敲敲门", "拇指今天要加班吗",
        "你跟推荐算法挺熟啊", "你的决心正在加载", "小手一抖，自律重启",
        "这件事拇指说了算？", "先把最后一条预约上", "屏幕那头还没下班",
        "你一来，门铃就忙了"
    ),
    listOf(
        "你还有机会把手机放下", "肩膀可以先放松一下", "手指已经开始谈待遇了",
        "现在收手还能省点电", "隔壁倒计时都要笑了", "要不给手指放个短假",
        "这份坚持值得用在别处", "再点下去得算工伤了", "进度条已收到你的诚意",
        "喝口水的时间总有吧"
    ),
    listOf(
        "行，门缝先留一点", "你比这把锁有耐心", "进度条正在替你说情",
        "再来几下，我去拿钥匙", "你都快把门铃点热了", "让我确认一下访客名单",
        "锁芯好像有点动摇", "手指这个月的绩效稳了", "你的诚意已经递到门口",
        "门卫申请提前下班"
    ),
    listOf(
        "钥匙已经插进锁孔", "最后几步，稳住", "门把手都替你着急",
        "这一轮算你赢", "门缝已经透光了", "就差把门推开",
        "加时券正在打印", "拇指快可以打卡了", "锁芯已经转了半圈",
        "准备签收你的加时"
    )
)

@Composable
private fun BegPanel(
    request: LockRequest,
    taps: Int,
    accent: Color,
    complete: Boolean,
    onBegTap: () -> Unit
) {
    val progress = (taps.toFloat() / request.tapTarget).coerceIn(0f, 1f)
    val fill by animateFloatAsState(progress, tween(270, easing = FastOutSlowInEasing), label = "begProgress")
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val springScale = remember { Animatable(1f) }
    val shimmer = remember { Animatable(1f) }
    var touch by remember { mutableStateOf<Offset?>(null) }
    var glowOrigin by remember { mutableStateOf<Offset?>(null) }
    var animatedTap by remember { mutableIntStateOf(taps) }
    LaunchedEffect(taps) {
        if (taps <= animatedTap) return@LaunchedEffect
        animatedTap = taps
        glowOrigin = touch
        touch = null
        launch {
            springScale.snapTo(.96f)
            springScale.animateTo(1f, tween(170, easing = FastOutSlowInEasing))
        }
        shimmer.snapTo(0f)
        shimmer.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
    }

    val stage = when {
        progress >= .88f -> 3
        progress >= .60f -> 2
        progress >= .28f -> 1
        else -> 0
    }
    var shownCopy by rememberSaveable { mutableStateOf("求求你让我继续看") }
    var shownTap by rememberSaveable { mutableIntStateOf(0) }
    var unusedCopy by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var copyStage by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(taps) {
        if (taps <= shownTap || complete) return@LaunchedEffect
        val pool = if (copyStage != stage || unusedCopy.isEmpty()) {
            BegCopy[stage].filterNot { it == shownCopy }.shuffled()
        } else unusedCopy
        shownCopy = pool.first()
        unusedCopy = ArrayList(pool.drop(1))
        copyStage = stage
        shownTap = taps
    }

    val tint = if (complete) Candlelight else accent
    Box(
        Modifier.fillMaxWidth().heightIn(min = 76.dp)
            .graphicsLayer {
                scaleX = springScale.value
                scaleY = springScale.value
            }
            .clip(CircleShape)
            .liquidGlass(40.dp)
            .background(tint.copy(alpha = .09f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    touch = waitForUpOrCancellation(PointerEventPass.Initial)?.position
                }
            }
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) }
            .clickable(interaction, indication = null, enabled = !complete, role = Role.Button, onClick = onBegTap),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.matchParentSize()) {
            val phase = shimmer.value
            val decay = 1f - phase
            val edge = size.width * fill
            if (edge > 0f) {
                val wave = minOf((4f + 9f * decay).dp.toPx(), edge, size.width - edge)
                val tilt = wave * cos(phase * 9f)
                val meniscus = Path().apply {
                    moveTo(edge, 0f)
                    cubicTo(edge - 2f * tilt, size.height * .30f,
                        edge + 2f * tilt, size.height * .70f, edge, size.height)
                }
                val liquid = Path().apply {
                    addPath(meniscus)
                    lineTo(0f, size.height)
                    lineTo(0f, 0f)
                    close()
                }
                val pearl = Color(0xFFEDF8FF)
                drawPath(liquid, Brush.horizontalGradient(listOf(tint.copy(alpha = .19f),
                    tint.copy(alpha = .30f), pearl.copy(alpha = .63f)), endX = maxOf(edge, 1f)))
                drawPath(meniscus, pearl.copy(alpha = .72f), style = Stroke(1.1.dp.toPx()))
            }
            if (decay > 0f) {
                val origin = glowOrigin ?: center
                val radius = size.height * (.35f + .63f * phase)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFF4FBFF).copy(alpha = .60f * decay),
                    Color(0xFFE0F2FF).copy(alpha = .17f * decay), Color.Transparent), center = origin, radius = radius),
                    radius = radius, center = origin)
            }
            val stroke = 1.2.dp.toPx()
            val glint = (.13f + .75f * phase).coerceIn(.13f, .88f)
            val base = if (focused) .84f else .60f
            drawRoundRect(Brush.linearGradient(
                0f to Color.White.copy(alpha = base), (glint - .12f) to Color.White.copy(alpha = base),
                glint to Color.White.copy(alpha = base + (1f - base) * decay),
                (glint + .12f) to Color.White.copy(alpha = base), 1f to Color.White.copy(alpha = base),
                end = Offset(size.width, size.height)
            ), topLeft = Offset(stroke / 2f, stroke / 2f), size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius((size.height - stroke) / 2f), style = Stroke(stroke))
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(if (complete) "放行！" else shownCopy, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text("$taps / ${request.tapTarget}", color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        }
    }
}
