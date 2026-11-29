package com.discipline.clock.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.discipline.clock.data.AppRule
import com.discipline.clock.data.RuleStorage

/** Touch-consuming fallback for systems denying background activity launches. */
object LockFallbackOverlay {
    private val handler = Handler(Looper.getMainLooper())
    private var view: LinearLayout? = null
    private var manager: WindowManager? = null
    private var tick: Runnable? = null

    fun show(context: Context, rule: AppRule, endMs: Long, openFull: () -> Unit, home: () -> Unit) {
        if (!Settings.canDrawOverlays(context)) return
        hide()
        val wm = context.getSystemService(WindowManager::class.java)
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Color.rgb(12, 16, 24))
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
            text = "打开完整锁屏求饶页"
            setOnClickListener { openFull() }
        })
        layout.addView(Button(context).apply {
            text = "返回桌面"
            setOnClickListener { home(); hide() }
        })
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE
        )
        try {
            wm.addView(layout, params)
            manager = wm
            view = layout
        } catch (error: RuntimeException) {
            android.util.Log.w("LockFallbackOverlay", "Overlay permission denied or revoked", error)
            home()
            return
        }
        tick = object : Runnable {
            override fun run() {
                RuleStorage.checkAndApplyAutoUnlock(context)
                if (!RuleStorage.masterEnabled.value || RuleStorage.isCheatDayActiveToday() ||
                    RuleStorage.getRule(rule.packageName) == null ||
                    RuleStorage.getCooldownEndMs(rule.packageName) != endMs ||
                    endMs <= System.currentTimeMillis()) {
                    hide()
                    return
                }
                val seconds = ((endMs - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)
                countdown.text = "冷却剩余 ${seconds / 60}分${seconds % 60}秒"
                handler.postDelayed(this, 1000L)
            }
        }.also { handler.post(it) }
    }

    fun hide() {
        tick?.let(handler::removeCallbacks)
        tick = null
        view?.let { runCatching { manager?.removeViewImmediate(it) } }
        view = null
        manager = null
    }
}
