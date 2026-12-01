package com.discipline.clock.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.PowerManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.discipline.clock.data.AppRule
import com.discipline.clock.data.RuleStorage

/** Touch-consuming fallback for systems denying background activity launches. */
object LockFallbackOverlay {
    private const val TAG = "LockFallbackOverlay"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var view: ScrollView? = null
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
        if (context.getSystemService(PowerManager::class.java)?.isInteractive != true) return
        if (isShowingFor(rule.packageName, endMs)) return
        hide()
        val owner = service ?: context
        val side = (24 * owner.resources.displayMetrics.density).toInt()
        fun leaveForHome() {
            if (service?.kickToHome() == true) hide()
        }
        fun stillLocked(): Boolean = !FocusTimerEngine.checkAutoUnlock(context) &&
            RuleStorage.masterEnabled.value && !RuleStorage.isCheatDayActiveToday() &&
            RuleStorage.getRule(rule.packageName) != null &&
            RuleStorage.getCooldownEndMs(rule.packageName) == endMs && endMs > System.currentTimeMillis()

        val shield = ScrollView(owner).apply {
            isFillViewport = true
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF28394B.toInt(), 0xFF10151F.toInt(), 0xFF334556.toInt()))
            isClickable = true
            isFocusableInTouchMode = true
            setOnKeyListener { _, key, _ -> key == KeyEvent.KEYCODE_BACK }
        }
        val layout = LinearLayout(owner).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(side, side, side, side)
        }
        shield.addView(layout)
        val title = TextView(owner).apply {
            text = "${rule.appName} 已锁定"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val countdown = TextView(owner).apply {
            textSize = 20f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }
        val tapTarget = RuleStorage.getRequiredBegTaps(rule).coerceAtLeast(1)
        val bonusSeconds = rule.begBonusSeconds.coerceAtLeast(1)
        var taps = 0
        val counter = TextView(owner).apply {
            text = "已连点 0 / $tapTarget"
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, side, 0, side / 2)
        }
        layout.addView(title)
        layout.addView(countdown)
        layout.addView(counter)
        layout.addView(Button(owner).apply {
            text = "求求你让我继续看"
            isAllCaps = false
            setOnClickListener {
                if (!isShowingFor(rule.packageName, endMs) || !stillLocked()) return@setOnClickListener
                taps += 1
                counter.text = "已连点 $taps / $tapTarget"
                if (taps >= tapTarget) {
                    isEnabled = false
                    RuleStorage.grantBegBonus(context, rule.packageName, taps, bonusSeconds)
                    hide()
                    mainHandler.post { resumeTarget() }
                }
            }
        })
        layout.addView(Button(owner).apply {
            text = "回桌面"
            setOnClickListener { leaveForHome() }
        })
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
                lock = rule.packageName to endMs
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
                val seconds = ((endMs - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)
                countdown.text = "冷却剩余 ${seconds / 60}分${seconds % 60}秒"
                // Only the visible blocking surface owns a countdown; never an idle monitor.
                mainHandler.postDelayed(this, minOf(1000L, (endMs - System.currentTimeMillis()).coerceAtLeast(1L)))
            }
        }.also { mainHandler.post(it) }
    }

    fun hide() {
        tick?.let(mainHandler::removeCallbacks)
        tick = null
        view?.let { runCatching { manager?.removeViewImmediate(it) } }
        view = null
        manager = null
        lock = null
    }
}
