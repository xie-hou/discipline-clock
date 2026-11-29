package com.discipline.clock.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.doOnLayout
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
                appContext.dp(182), WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.LEFT
                x = position?.first ?: appContext.dp(16)
                y = position?.second ?: appContext.dp(24)
            }
            val overlay = OverlayWindow(manager, view, params)
            view.render(state)
            installDragListener(overlay)
            if (tryWindowOperation { manager.addView(view, params) }) {
                window = overlay
                view.doOnLayout { constrainPosition(overlay) }
            }
        }
    }

    fun hide() = onMain { removeWindow() }

    private fun installDragListener(overlay: OverlayWindow) {
        val (_, view, params) = overlay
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
                    overlay.snapAnimator?.cancel()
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
                        moveWindow(
                            overlay,
                            (originX + offsetX.roundToInt()).coerceIn(0, maxX(view, frame)),
                            (originY + offsetY.roundToInt()).coerceIn(0, maxY(view, frame))
                        )
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) snapToEdge(overlay) else target.performClick()
                }
                MotionEvent.ACTION_CANCEL -> if (dragging) snapToEdge(overlay)
            }
            true
        }
    }

    private fun constrainPosition(overlay: OverlayWindow) {
        val frame = Rect().also { overlay.view.getWindowVisibleDisplayFrame(it) }
        moveWindow(
            overlay,
            overlay.params.x.coerceIn(0, maxX(overlay.view, frame)),
            overlay.params.y.coerceIn(0, maxY(overlay.view, frame))
        )
    }

    private fun snapToEdge(overlay: OverlayWindow) {
        val view = overlay.view
        val frame = Rect().also { view.getWindowVisibleDisplayFrame(it) }
        val maxX = maxX(view, frame)
        val inset = view.context.dp(9).coerceAtMost(maxX / 2)
        val origin = overlay.params.x.coerceIn(0, maxX)
        val target = if (origin <= maxX / 2) inset else maxX - inset
        val y = overlay.params.y.coerceIn(0, maxY(view, frame))
        if (origin == target || !ValueAnimator.areAnimatorsEnabled()) {
            moveWindow(overlay, target, y)
            return
        }
        overlay.snapAnimator?.cancel()
        overlay.snapAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420L
            interpolator = OvershootInterpolator(1.35f)
            addUpdateListener {
                val fraction = it.animatedValue as Float
                val distance = target - origin
                val offset = (distance * fraction).roundToInt()
                    .coerceIn(minOf(0, distance - inset), maxOf(0, distance + inset))
                moveWindow(overlay, origin + offset, y)
            }
            start()
        }
    }

    private fun maxX(view: View, frame: Rect) = (frame.width() - view.width).coerceAtLeast(0)

    private fun maxY(view: View, frame: Rect) = (frame.height() - view.height).coerceAtLeast(0)

    private fun moveWindow(overlay: OverlayWindow, x: Int, y: Int) {
        if (window !== overlay || (overlay.params.x == x && overlay.params.y == y)) return
        overlay.params.x = x
        overlay.params.y = y
        if (tryWindowOperation { overlay.manager.updateViewLayout(overlay.view, overlay.params) }) {
            position = x to y
        } else {
            removeWindow()
        }
    }

    private fun removeWindow() {
        val current = window ?: return
        window = null
        current.snapAnimator?.cancel()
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
    ) {
        var snapAnimator: ValueAnimator? = null
    }

    private class ClockView(context: Context) : LinearLayout(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ring = RingView(context)
        private val timer = TextView(context).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 24f
            setTextColor(Color.WHITE)
            includeFontPadding = false
            isSingleLine = true
        }
        private val appName = TextView(context).apply {
            textSize = 11f
            setTextColor(0xFFC5C5CA.toInt())
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        private val bonus = TextView(context).apply {
            text = "加时"
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFFFB340.toInt())
        }
        private var warning = false
        private var pulseAnimator: ValueAnimator? = null
        private var pulse = 0f

        init {
            setWillNotDraw(false)
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(18), context.dp(13), context.dp(16), context.dp(13))
            addView(ring, LayoutParams(context.dp(29), context.dp(29)).apply {
                marginEnd = context.dp(10)
            })
            addView(LinearLayout(context).apply {
                orientation = VERTICAL
                addView(timer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
                addView(LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    addView(appName, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
                    addView(bonus, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                        marginStart = context.dp(4)
                    })
                }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }

        fun render(state: ActiveSessionState) {
            val nextWarning = state.phase == SessionPhase.WARNING
            if (warning != nextWarning) {
                warning = nextWarning
                updatePulse()
            }
            val seconds = state.remainingSeconds
            timer.text = String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
            appName.text = state.appName
            bonus.visibility = if (state.isBegBonusMode) View.VISIBLE else View.GONE
            ring.setRemaining((seconds.toFloat() / state.limitSeconds.coerceAtLeast(1)).coerceIn(0f, 1f))
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            updatePulse()
        }

        override fun onDetachedFromWindow() {
            pulseAnimator?.cancel()
            pulseAnimator = null
            super.onDetachedFromWindow()
        }

        private fun updatePulse() {
            pulseAnimator?.cancel()
            pulseAnimator = null
            renderPulse(0f)
            if (!warning || !isAttachedToWindow || !ValueAnimator.areAnimatorsEnabled()) return
            pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 850L
                interpolator = AccelerateDecelerateInterpolator()
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                addUpdateListener { renderPulse(it.animatedValue as Float) }
                start()
            }
        }

        private fun renderPulse(value: Float) {
            pulse = value
            ring.accent = if (warning) ColorUtils.blendARGB(0xFFFF9500.toInt(), 0xFFFF453A.toInt(), pulse)
            else 0xFF34C759.toInt()
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val inset = context.dp(4).toFloat()
            val radius = (height - 2 * inset) / 2
            paint.style = Paint.Style.FILL
            paint.color = 0xF5101012.toInt()
            canvas.drawRoundRect(inset, inset, width - inset, height - inset, radius, radius, paint)
            if (warning) {
                for (layer in 3 downTo 1) {
                    val spread = inset * layer / 4f
                    val edge = inset - spread
                    paint.color = ColorUtils.setAlphaComponent(ring.accent, ((14 + pulse * 30) / layer).roundToInt())
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = context.dp(1).toFloat()
                    canvas.drawRoundRect(edge, edge, width - edge, height - edge, radius + spread, radius + spread, paint)
                }
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = context.dp(1).toFloat()
            paint.color = if (warning) ColorUtils.setAlphaComponent(ring.accent, (90 + pulse * 100).roundToInt())
            else 0x38FFFFFF
            canvas.drawRoundRect(inset, inset, width - inset, height - inset, radius, radius, paint)
        }
    }

    private class RingView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = context.dp(2).toFloat()
            strokeCap = Paint.Cap.ROUND
        }
        private var fraction = 0f
        private var target: Float? = null
        private var progressAnimator: ValueAnimator? = null
        var accent = 0xFF34C759.toInt()
            set(value) {
                if (field == value) return
                field = value
                invalidate()
            }

        fun setRemaining(value: Float) {
            if (target == value) return
            val animate = target != null && isAttachedToWindow && ValueAnimator.areAnimatorsEnabled()
            target = value
            progressAnimator?.cancel()
            if (!animate) {
                fraction = value
                invalidate()
                return
            }
            progressAnimator = ValueAnimator.ofFloat(fraction, value).apply {
                duration = 280L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    fraction = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        override fun onDetachedFromWindow() {
            progressAnimator?.cancel()
            progressAnimator = null
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val centerX = width / 2f
            val centerY = height / 2f
            val radius = minOf(centerX, centerY) - paint.strokeWidth
            paint.color = 0x38FFFFFF
            canvas.drawCircle(centerX, centerY, radius, paint)
            if (fraction > 0f) {
                paint.color = accent
                canvas.drawArc(
                    centerX - radius, centerY - radius, centerX + radius, centerY + radius,
                    -90f, 360f * fraction, false, paint
                )
            }
            paint.color = accent
            paint.style = Paint.Style.FILL
            canvas.drawCircle(centerX, centerY, context.dp(2).toFloat(), paint)
            paint.style = Paint.Style.STROKE
        }
    }

    private fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}
