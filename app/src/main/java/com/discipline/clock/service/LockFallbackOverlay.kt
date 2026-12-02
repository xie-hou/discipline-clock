package com.discipline.clock.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.PowerManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.discipline.clock.data.AppRule
import com.discipline.clock.data.RuleStorage
import com.discipline.clock.lock.LockRequest
import com.discipline.clock.lock.LockScreen
import com.discipline.clock.lock.nextSecond
import com.discipline.clock.ui.theme.DisciplineClockTheme

/** Touch-consuming fallback for systems denying background activity launches. */
object LockFallbackOverlay {
    private const val TAG = "LockFallbackOverlay"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var view: FrameLayout? = null
    private var composition: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var manager: WindowManager? = null
    private var tick: Runnable? = null
    private var lock: Pair<String, Long>? = null

    internal val isShowing: Boolean get() = lock != null

    internal fun isShowingFor(packageName: String, endMs: Long): Boolean =
        lock == (packageName to endMs)

    internal fun show(
        context: Context,
        service: FocusAccessibilityService?,
        rule: AppRule,
        endMs: Long,
        resumeTarget: () -> Unit
    ) {
        if (RuleStorage.isPackageExcluded(rule.packageName) ||
            context.getSystemService(PowerManager::class.java)?.isInteractive != true
        ) return
        if (isShowingFor(rule.packageName, endMs)) return
        hide()
        val owner = service ?: context
        fun leaveForHome() {
            if (service?.kickToHome() == true) hide()
        }
        fun stillLocked(): Boolean = !FocusTimerEngine.checkAutoUnlock(context) &&
            RuleStorage.masterEnabled.value && !RuleStorage.isCheatDayActiveToday() &&
            RuleStorage.getRule(rule.packageName) != null &&
            RuleStorage.getCooldownEndMs(rule.packageName) == endMs && endMs > System.currentTimeMillis()

        val request = LockRequest(
            packageName = rule.packageName,
            appName = rule.appName,
            cooldownEndMs = endMs,
            cooldownDurationMs = rule.cooldownSeconds.coerceAtLeast(1) * 1_000L,
            tapTarget = RuleStorage.getRequiredBegTaps(rule),
            bonusSeconds = rule.begBonusSeconds.coerceAtLeast(1),
            todayBegCount = RuleStorage.getTodayBegCount(rule.packageName)
        )
        var taps by mutableIntStateOf(0)
        var nowMs by mutableLongStateOf(System.currentTimeMillis())
        fun acceptInteraction(): Boolean = isShowingFor(rule.packageName, endMs) && stillLocked()
        fun complete(tapsDone: Int) {
            if (!acceptInteraction() ||
                !RuleStorage.completeUnlockChallenge(context, rule.packageName, endMs, tapsDone, request.bonusSeconds)
            ) return
            hide()
            mainHandler.post { resumeTarget() }
        }

        val treeOwner = OverlayLifecycleOwner()
        val shield = object : FrameLayout(owner) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean =
                event.keyCode == KeyEvent.KEYCODE_BACK || super.dispatchKeyEvent(event)
        }.apply {
            isClickable = true
            isFocusableInTouchMode = true
            setViewTreeLifecycleOwner(treeOwner)
            setViewTreeSavedStateRegistryOwner(treeOwner)
        }
        val compose = ComposeView(owner).apply {
            setContent {
                DisciplineClockTheme(skinIndex = 3) {
                    LockScreen(
                        request, nowMs, RuleStorage.autoUnlockSchedule.value, taps,
                        configuredQuizTarget = RuleStorage.englishQuizTarget.value,
                        onBegTap = {
                            if (taps >= request.tapTarget || !acceptInteraction()) null
                            else ++taps
                        },
                        onQuizAnswer = ::acceptInteraction,
                        onChallengeComplete = ::complete,
                        onReturnHome = ::leaveForHome
                    )
                }
            }
        }
        shield.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE
        )
        fun attach(windowContext: Context, type: Int): Boolean {
            val wm = windowContext.getSystemService(WindowManager::class.java) ?: return false
            params.type = type
            return try {
                wm.addView(shield, params)
                manager = wm
                view = shield
                composition = compose
                lifecycleOwner = treeOwner
                lock = rule.packageName to endMs
                treeOwner.start()
                shield.requestFocus()
                true
            } catch (error: RuntimeException) {
                Log.w(TAG, "Unable to attach lock overlay type=$type for ${rule.packageName}", error)
                false
            }
        }
        val attached = (service != null && attach(service, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)) ||
            (Settings.canDrawOverlays(context) && attach(context, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY))
        if (!attached) {
            compose.disposeComposition()
            treeOwner.destroy()
            Log.e(TAG, "No lock overlay could be attached for ${rule.packageName}")
            leaveForHome()
            return
        }
        tick = object : Runnable {
            override fun run() {
                if (context.getSystemService(PowerManager::class.java)?.isInteractive != true) {
                    hide()
                    return
                }
                if (!stillLocked()) {
                    hide()
                    mainHandler.post {
                        service?.activeWindowPackage()?.let { FocusTimerEngine.onForegroundPackageChanged(context, it) }
                    }
                    return
                }
                nowMs = System.currentTimeMillis()
                mainHandler.postDelayed(this, nextSecond(endMs - nowMs))
            }
        }.also { mainHandler.post(it) }
    }

    fun hide() {
        tick?.let(mainHandler::removeCallbacks)
        tick = null
        view?.let { runCatching { manager?.removeViewImmediate(it) } }
        composition?.disposeComposition()
        lifecycleOwner?.destroy()
        composition = null
        lifecycleOwner = null
        view = null
        manager = null
        lock = null
    }

    private class OverlayLifecycleOwner : SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
        private val controller = SavedStateRegistryController.create(this)
        override val savedStateRegistry get() = controller.savedStateRegistry

        init {
            controller.performAttach()
            controller.performRestore(null)
            registry.currentState = Lifecycle.State.CREATED
        }

        fun start() {
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() {
            registry.currentState = Lifecycle.State.DESTROYED
        }
    }
}
