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
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.discipline.clock.data.LockIntentExtras
import com.discipline.clock.data.RuleStorage
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.random.Random

class LockActivity : ComponentActivity() {
    private var request by mutableStateOf(LockRequest())
    private var remainingMs by mutableLongStateOf(0L)
    private var taps by mutableIntStateOf(0)
    private var buttonOffset by mutableStateOf(IntOffset.Zero)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        updateRequest(intent)
        savedInstanceState?.let { state ->
            taps = state.getInt("beg_taps").coerceIn(0, request.tapTarget - 1)
            buttonOffset = IntOffset(state.getInt("beg_offset_x"), state.getInt("beg_offset_y"))
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        setContent {
            BackHandler(enabled = true) {}
            LaunchedEffect(request.cooldownEndMs) {
                while (!isFinishing) {
                    refreshCountdown()
                    if (remainingMs == 0L) {
                        finish()
                        break
                    }
                    delay((remainingMs - 1L) % 1000L + 1L)
                }
            }
            MaterialTheme(colorScheme = LockColors) {
                LockScreen(request, remainingMs, taps, buttonOffset, ::onBegTap, ::returnHome)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        updateRequest(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshCountdown()
        if (remainingMs == 0L) finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("beg_taps", taps)
        outState.putInt("beg_offset_x", buttonOffset.x)
        outState.putInt("beg_offset_y", buttonOffset.y)
        super.onSaveInstanceState(outState)
    }

    private fun updateRequest(intent: Intent) {
        val packageName = intent.getStringExtra(LockIntentExtras.EXTRA_PACKAGE_NAME).orEmpty()
        val next = LockRequest(
            packageName = packageName,
            appName = intent.getStringExtra(LockIntentExtras.EXTRA_APP_NAME)
                ?.takeIf { it.isNotBlank() } ?: packageName.ifBlank { "受控应用" },
            cooldownEndMs = intent.getLongExtra(LockIntentExtras.EXTRA_COOLDOWN_END_MS, 0L),
            tapTarget = intent.getIntExtra(LockIntentExtras.EXTRA_BEG_TAP_TARGET, 50).coerceAtLeast(1),
            bonusSeconds = intent.getIntExtra(LockIntentExtras.EXTRA_BEG_BONUS_SECONDS, 600),
            todayBegCount = intent.getIntExtra(LockIntentExtras.EXTRA_TODAY_BEG_COUNT, 0)
        )
        if (next.packageName != request.packageName || next.cooldownEndMs != request.cooldownEndMs) {
            taps = 0
            buttonOffset = IntOffset.Zero
        } else {
            taps = taps.coerceAtMost(next.tapTarget - 1)
        }
        request = next
        refreshCountdown()
    }

    private fun refreshCountdown() {
        val now = System.currentTimeMillis()
        remainingMs = if (request.cooldownEndMs > now) request.cooldownEndMs - now else 0L
    }

    private fun onBegTap() {
        if (isFinishing) return
        refreshCountdown()
        if (remainingMs == 0L) {
            finish()
            return
        }

        val current = request
        taps += 1
        vibrateTap()
        if (taps >= current.tapTarget) {
            if (current.packageName.isNotBlank()) {
                RuleStorage.grantBegBonus(this, current.packageName, taps, current.bonusSeconds)
            }
            Toast.makeText(this, "好吧，放你多看 ${current.bonusSeconds / 60} 分钟！", Toast.LENGTH_SHORT).show()
            try {
                if (current.packageName.isNotBlank()) {
                    packageManager.getLaunchIntentForPackage(current.packageName)?.let(::launchSafely)
                }
            } finally {
                finish()
            }
        } else if (taps % 20 == 0) {
            val horizontal = Random.nextInt(6, 13)
            buttonOffset = IntOffset(
                if (buttonOffset.x > 0) -horizontal else horizontal,
                Random.nextInt(-8, 9)
            )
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
    val tapTarget: Int = 50,
    val bonusSeconds: Int = 600,
    val todayBegCount: Int = 0
)

private val LockColors = darkColorScheme(
    background = Color(0xFF14131A),
    onBackground = Color(0xFFF8F0E8),
    surfaceVariant = Color(0xFF302832),
    onSurfaceVariant = Color(0xFFC7B9C5),
    primary = Color(0xFFFFC785),
    onPrimary = Color(0xFF342011)
)

@Composable
private fun LockScreen(
    request: LockRequest,
    remainingMs: Long,
    taps: Int,
    buttonOffset: IntOffset,
    onBegTap: () -> Unit,
    onReturnHome: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val remainingSeconds = if (remainingMs == 0L) 0L else (remainingMs - 1L) / 1000L + 1L
    val clockText = String.format(Locale.ROOT, "%02d:%02d", remainingSeconds / 60L, remainingSeconds % 60L)

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(colors.background).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).heightIn(min = viewportHeight)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.size(54.dp).background(colors.surfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.primary)
                }
                Spacer(Modifier.height(14.dp))
                Text("已强制锁定", color = colors.onBackground, style = MaterialTheme.typography.headlineSmall)
                Text(request.appName, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                if (request.todayBegCount > 0) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "今日已求饶 ${request.todayBegCount} 次",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Column(
                modifier = Modifier.padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("冷却倒计时", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                Text(
                    clockText, color = colors.primary, fontFamily = FontFamily.Monospace,
                    fontSize = 58.sp, lineHeight = 68.sp, textAlign = TextAlign.Center
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BegPanel(request, taps, buttonOffset, onBegTap)
                Spacer(Modifier.height(14.dp))
                TextButton(onClick = onReturnHome) {
                    Text("算了，回去自律（返回桌面）", color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun BegPanel(request: LockRequest, taps: Int, buttonOffset: IntOffset, onBegTap: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val progress = taps.toFloat() / request.tapTarget
    val offsetX by animateDpAsState(buttonOffset.x.dp, label = "begOffsetX")
    val offsetY by animateDpAsState(buttonOffset.y.dp, label = "begOffsetY")
    val buttonText = when {
        progress >= 0.92f -> "服了你了，马上放行…"
        progress >= 0.75f -> "快醒醒，放下手机吧！"
        progress >= 0.50f -> "手指酸了也要刷吗？"
        progress >= 0.25f -> "真的就再看最后一条！"
        else -> "求求你让我继续看 🥺"
    }

    Column(
        modifier = Modifier.fillMaxWidth().background(colors.surfaceVariant, RoundedCornerShape(24.dp))
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Button(
                onClick = onBegTap,
                modifier = Modifier.fillMaxWidth()
                    .offset(offsetX.coerceIn((-12).dp, 12.dp), offsetY.coerceIn((-8).dp, 8.dp))
                    .heightIn(min = 54.dp)
            ) {
                Text(buttonText, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            trackColor = colors.background
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "已求饶 $taps / ${request.tapTarget} 次 · 点满解放 ${request.bonusSeconds / 60} 分钟",
            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center
        )
    }
}
