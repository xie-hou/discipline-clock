package com.discipline.clock.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.PowerManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.discipline.clock.data.AppRule
import com.discipline.clock.data.RuleStorage

/** Touch-consuming fallback for systems denying background activity launches. */
object LockFallbackOverlay {
    private const val TAG = "LockFallbackOverlay"
    private val handler = Handler(Looper.getMainLooper())
    private var view: LinearLayout? = null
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
        openFull: () -> Unit,
        home: () -> Boolean
    ) {
        if (context.getSystemService(PowerManager::class.java)?.isInteractive != true) return
        if (isShowingFor(rule.packageName, endMs)) return
        hide()
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF28394B.toInt(), 0xFF10151F.toInt(), 0xFF334556.toInt()))
            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_YES
            isClickable = true
            isFocusableInTouchMode = true
            setOnKeyListener { _, key, _ -> key == android.view.KeyEvent.KEYCODE_BACK }
        }
        val title = TextView(context).apply {
            text = "${rule.appName} 已锁定"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val countdown = TextView(context).apply {
            textSize = 20f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }
        layout.addView(title)
        layout.addView(countdown)
        layout.addView(Button(context).apply {
            text = "进入求饶页"
            setOnClickListener { openFull() }
        })
        layout.addView(Button(context).apply {
            text = "返回桌面"
            setOnClickListener { if (home()) hide() }
        })
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE
        )
        if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (Build.VERSION.SDK_INT >= 30) params.setFitInsetsTypes(0)
        fun attach(owner: Context, type: Int): Boolean {
            val wm = owner.getSystemService(WindowManager::class.java) ?: return false
            params.type = type
            return try {
                wm.addView(layout, params)
                manager = wm
                view = layout
                lock = rule.packageName to endMs
                true
            } catch (error: RuntimeException) {
                Log.w(TAG, "Unable to attach lock overlay type=$type for ${rule.packageName}", error)
                false
            }
        }
        val attached = (Settings.canDrawOverlays(context) &&
            attach(context, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)) ||
            (service != null && attach(service, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY))
        if (!attached) {
            Log.e(TAG, "No lock overlay could be attached for ${rule.packageName}")
            home()
            return
        }
        tick = object : Runnable {
            override fun run() {
                if (context.getSystemService(PowerManager::class.java)?.isInteractive != true) {
                    hide()
                    return
                }
                if (FocusTimerEngine.checkAutoUnlock(context)) return
                if (!RuleStorage.masterEnabled.value || RuleStorage.isCheatDayActiveToday() ||
                    RuleStorage.getRule(rule.packageName) == null ||
                    RuleStorage.getCooldownEndMs(rule.packageName) != endMs ||
                    endMs <= System.currentTimeMillis()) {
                    hide()
                    return
                }
                val seconds = ((endMs - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)
                countdown.text = "冷却剩余 ${seconds / 60}分${seconds % 60}秒"
                // Only the visible blocking surface owns a countdown; never an idle monitor.
                handler.postDelayed(this, minOf(1000L, (endMs - System.currentTimeMillis()).coerceAtLeast(1L)))
            }
        }.also { handler.post(it) }
    }

    fun hide() {
        tick?.let(handler::removeCallbacks)
        tick = null
        view?.let { runCatching { manager?.removeViewImmediate(it) } }
        view = null
        manager = null
        lock = null
    }
}
