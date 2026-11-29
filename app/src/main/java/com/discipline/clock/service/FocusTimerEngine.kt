package com.discipline.clock.service

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.inputmethod.InputMethodManager
import com.discipline.clock.data.ActiveSessionState
import com.discipline.clock.data.AppRule
import com.discipline.clock.data.LockIntentExtras
import com.discipline.clock.data.RuleStorage
import com.discipline.clock.data.SessionPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object FocusTimerEngine {
    private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
    private const val LOCK_ACTIVITY = "com.discipline.clock.lock.LockActivity"
    private const val TAG = "FocusTimerEngine"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var foregroundPackage: String? = null
    private var timerJob: Job? = null

    fun onForegroundPackageChanged(context: Context, packageName: String) {
        val appContext = context.applicationContext
        onMain {
            if (checkAutoUnlock(appContext)) return@onMain
            if (!RuleStorage.masterEnabled.value) {
                clearSession()
                return@onMain
            }
            if (isIgnoredPackage(appContext, packageName)) return@onMain
            val rule = RuleStorage.getRule(packageName)
            if (rule == null) {
                clearSession()
                foregroundPackage = packageName
                return@onMain
            }

            val cooldownEnd = RuleStorage.getCooldownEndMs(packageName)
            if (cooldownEnd > System.currentTimeMillis()) {
                val previous = RuleStorage.activeSession.value.takeIf { it.packageName == packageName }
                cancelTimer()
                foregroundPackage = packageName
                lock(appContext, rule, cooldownEnd, previous ?: ActiveSessionState())
                return@onMain
            }
            if (foregroundPackage == packageName && timerJob?.isActive == true) return@onMain

            cancelTimer()
            foregroundPackage = packageName
            val bonus = RuleStorage.consumePendingBonusSeconds(appContext, packageName)
            val initial = ActiveSessionState(
                packageName = packageName,
                appName = rule.appName,
                limitSeconds = (bonus ?: rule.singleSessionLimitSeconds).coerceAtLeast(0),
                isBegBonusMode = bonus != null
            )
            startTimer(appContext, packageName, initial)
        }
    }

    fun stopAll() = onMain { clearSession() }

    internal fun checkAutoUnlock(context: Context): Boolean {
        if (!RuleStorage.checkAndApplyAutoUnlock(context)) return false
        clearSession()
        return true
    }

    private fun isIgnoredPackage(context: Context, packageName: String): Boolean {
        if (packageName.isBlank() || packageName == context.packageName ||
            packageName == SYSTEM_UI_PACKAGE
        ) return true

        return context.getSystemService(InputMethodManager::class.java)
            ?.enabledInputMethodList?.any { it.packageName == packageName } == true
    }

    private fun startTimer(context: Context, packageName: String, initial: ActiveSessionState) {
        val warningSeconds = minOf(60, maxOf(5, initial.limitSeconds / 5))
        timerJob = scope.launch {
            var state = initial
            while (true) {
                if (checkAutoUnlock(context)) return@launch
                val rule = RuleStorage.getRule(packageName)
                if (!RuleStorage.masterEnabled.value || rule == null) {
                    clearSession()
                    return@launch
                }
                if (state.elapsedSeconds >= state.limitSeconds) {
                    val cooldownEnd = RuleStorage.startCooldown(context, packageName, rule.cooldownSeconds)
                    lock(context, rule, cooldownEnd, state)
                    return@launch
                }

                val phase = if (state.remainingSeconds <= warningSeconds) {
                    SessionPhase.WARNING
                } else {
                    SessionPhase.RUNNING
                }
                state = state.copy(phase = phase)
                RuleStorage.updateActiveSession(state)
                FloatingClockOverlay.showOrUpdate(context, state)
                delay(1_000L)
                state = state.copy(elapsedSeconds = state.elapsedSeconds + 1)
            }
        }
    }

    private fun lock(context: Context, rule: AppRule, cooldownEnd: Long, previous: ActiveSessionState) {
        if (checkAutoUnlock(context)) return
        FloatingClockOverlay.hide()
        val remainingMs = (cooldownEnd - System.currentTimeMillis()).coerceAtLeast(0L)
        RuleStorage.updateActiveSession(previous.copy(
            packageName = rule.packageName,
            appName = rule.appName,
            phase = SessionPhase.LOCKED,
            cooldownRemainingSeconds = ((remainingMs + 999L) / 1_000L).toInt()
        ))

        val intent = Intent().setClassName(context, LOCK_ACTIVITY)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(LockIntentExtras.EXTRA_PACKAGE_NAME, rule.packageName)
            .putExtra(LockIntentExtras.EXTRA_APP_NAME, rule.appName)
            .putExtra(LockIntentExtras.EXTRA_COOLDOWN_END_MS, cooldownEnd)
            .putExtra(LockIntentExtras.EXTRA_BEG_TAP_TARGET, RuleStorage.getRequiredBegTaps(rule))
            .putExtra(LockIntentExtras.EXTRA_BEG_BONUS_SECONDS, rule.begBonusSeconds)
            .putExtra(LockIntentExtras.EXTRA_TODAY_BEG_COUNT, RuleStorage.getTodayBegCount(rule.packageName))
        try {
            context.startActivity(intent)
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "Lock activity is unavailable", error)
        } catch (error: SecurityException) {
            Log.w(TAG, "Unable to start the lock activity", error)
        }
    }

    private fun clearSession() {
        cancelTimer()
        foregroundPackage = null
        FloatingClockOverlay.hide()
        RuleStorage.updateActiveSession(ActiveSessionState())
    }

    private fun cancelTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun onMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action() else mainHandler.post { action() }
    }
}
