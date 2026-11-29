package com.discipline.clock.service

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.discipline.clock.data.ActiveSessionState
import com.discipline.clock.data.SessionPhase
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object FloatingClockOverlay {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var window: OverlayWindow? = null
    private var position: Pair<Int, Int>? = null

    fun showOrUpdate(context: Context, state: ActiveSessionState) {
        val appContext = context.applicationContext
        onMain {
            if (!Settings.canDrawOverlays(appContext) ||
                (state.phase != SessionPhase.RUNNING && state.phase != SessionPhase.WARNING)
            ) {
                removeWindow()
                return@onMain
            }

            val existing = window
            if (existing != null) {
                existing.view.render(state)
                return@onMain
            }

            val manager = appContext.getSystemService(WindowManager::class.java) ?: return@onMain
            val view = ClockView(appContext)
            val params = WindowManager.LayoutParams(
                appContext.dp(172), WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.LEFT
                x = position?.first ?: appContext.dp(16)
                y = position?.second ?: appContext.dp(24)
            }
            val overlay = OverlayWindow(manager, view, params)
            view.render(state)
            installDragListener(overlay)
            if (tryWindowOperation { manager.addView(view, params) }) window = overlay
        }
    }

    fun hide() = onMain { removeWindow() }

    private fun installDragListener(overlay: OverlayWindow) {
        val (manager, view, params) = overlay
        val slop = ViewConfiguration.get(view.context).scaledTouchSlop
        var startX = 0f
        var startY = 0f
        var originX = 0
        var originY = 0
        var dragging = false
        val frame = Rect()
        view.setOnTouchListener { target, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    originX = params.x
                    originY = params.y
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val offsetX = event.rawX - startX
                    val offsetY = event.rawY - startY
                    dragging = dragging || abs(offsetX) > slop || abs(offsetY) > slop
                    if (dragging) {
                        target.getWindowVisibleDisplayFrame(frame)
                        params.x = (originX + offsetX.roundToInt())
                            .coerceIn(0, (frame.width() - target.width).coerceAtLeast(0))
                        params.y = (originY + offsetY.roundToInt())
                            .coerceIn(0, (frame.height() - target.height).coerceAtLeast(0))
                        if (tryWindowOperation { manager.updateViewLayout(target, params) }) {
                            position = params.x to params.y
                        } else {
                            removeWindow()
                        }
                    }
                }
                MotionEvent.ACTION_UP -> if (!dragging) target.performClick()
            }
            true
        }
    }

    private fun removeWindow() {
        val current = window ?: return
        window = null
        tryWindowOperation { current.manager.removeViewImmediate(current.view) }
    }

    private fun tryWindowOperation(action: () -> Unit): Boolean = try {
        action()
        true
    } catch (_: SecurityException) {
        false
    } catch (_: WindowManager.BadTokenException) {
        false
    } catch (_: WindowManager.InvalidDisplayException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    private fun onMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action() else mainHandler.post { action() }
    }

    private data class OverlayWindow(
        val manager: WindowManager,
        val view: ClockView,
        val params: WindowManager.LayoutParams
    )

    private class ClockView(context: Context) : LinearLayout(context) {
        private val timer = TextView(context).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 27f
            setTextColor(Color.WHITE)
            includeFontPadding = false
            gravity = Gravity.CENTER
        }
        private val appName = TextView(context).apply {
            textSize = 11f
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        private val bonus = TextView(context).apply {
            text = "加时"
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(context.dp(6), 0, context.dp(6), 0)
        }
        private val progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = false
            max = 1_000
            minimumHeight = 0
        }
        private var warningStyle: Boolean? = null

        init {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(context.dp(19), context.dp(9), context.dp(19), context.dp(10))
            elevation = context.dp(6).toFloat()
            addView(timer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER
                addView(appName, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
                addView(bonus, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    marginStart = context.dp(5)
                })
            }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            addView(progress, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(3)).apply {
                topMargin = context.dp(5)
            })
        }

        fun render(state: ActiveSessionState) {
            val warning = state.phase == SessionPhase.WARNING
            if (warningStyle != warning) {
                warningStyle = warning
                val accent = if (warning) 0xFFFF9269.toInt() else 0xFF65E3E1.toInt()
                val track = if (warning) 0xFF65392F.toInt() else 0xFF214754.toInt()
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    if (warning) intArrayOf(0xED422522.toInt(), 0xF323161A.toInt())
                    else intArrayOf(0xED17334D.toInt(), 0xF30C192C.toInt())
                ).apply {
                    cornerRadius = context.dp(48).toFloat()
                    setStroke(context.dp(1), track)
                }
                appName.setTextColor(accent)
                bonus.setTextColor(accent)
                bonus.background = GradientDrawable().apply {
                    cornerRadius = context.dp(8).toFloat()
                    setColor(track)
                }
                progress.progressTintList = ColorStateList.valueOf(accent)
                progress.progressBackgroundTintList = ColorStateList.valueOf(track)
            }

            val seconds = state.remainingSeconds
            timer.text = String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
            appName.text = state.appName
            appName.gravity = if (state.isBegBonusMode) Gravity.START else Gravity.CENTER
            bonus.visibility = if (state.isBegBonusMode) View.VISIBLE else View.GONE
            progress.progress = (seconds.toLong() * progress.max / state.limitSeconds.coerceAtLeast(1))
                .coerceIn(0L, progress.max.toLong()).toInt()
        }
    }

    private fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}
