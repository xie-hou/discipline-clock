package com.discipline.clock.service

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.PowerManager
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
    private const val LOCK_FOREGROUND_DEADLINE_MS = 200L
    private const val TAG = "FocusTimerEngine"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var foregroundPackage: String? = null
    private var timerJob: Job? = null
    private var lockRetry: Runnable? = null
    private var appContext: Context? = null
    private var screenOff = false

    init {
        scope.launch {
            RuleStorage.excludedPackages.collect { packages ->
                if (foregroundPackage?.let { it in packages } == true) clearSession()
            }
        }
    }

    fun onScreenOff() = onMain {
        screenOff = true
        cancelTimer()
        FloatingClockOverlay.hide()
        LockFallbackOverlay.hide()
    }

    fun onScreenOn(context: Context) = onMain {
        RuleStorage.init(context)
        appContext = context.applicationContext
        screenOff = false
        checkAutoUnlock(context)
        val state = RuleStorage.activeSession.value
        foregroundPackage = state.packageName.takeIf {
            state.phase == SessionPhase.RUNNING || state.phase == SessionPhase.WARNING
        }
        FocusAccessibilityService.connectedInstance?.activeWindowPackage()?.let {
            onForegroundPackageChanged(context, it)
        }
    }

    fun onForegroundPackageChanged(context: Context, packageName: String) {
        onMain {
            val appContext = context.applicationContext
            this.appContext = appContext
            RuleStorage.init(appContext)
            if (screenOff || appContext.getSystemService(PowerManager::class.java)?.isInteractive == false) return@onMain
            if (checkAutoUnlock(appContext) || checkCheatDay()) return@onMain
            if (!RuleStorage.masterEnabled.value) {
                clearSession()
                return@onMain
            }
            if (RuleStorage.isPackageExcluded(packageName)) {
                clearSession()
                return@onMain
            }
            if (isIgnoredPackage(appContext, packageName)) {
                if (packageName == appContext.packageName) {
                    cancelTimerOnly()
                    FloatingClockOverlay.hide()
                }
                return@onMain
            }
            val rule = RuleStorage.getRule(packageName)
            if (rule == null) {
                if (LockFallbackOverlay.isShowing) return@onMain
                clearSession()
                foregroundPackage = packageName
                return@onMain
            }

            val cooldownEnd = RuleStorage.getCooldownEndMs(packageName)
            if (cooldownEnd > System.currentTimeMillis()) {
                // Repeated target events must not move the deadline or recreate an attached shield.
                if ((lockRetry != null && RuleStorage.activeSession.value.packageName == packageName) ||
                    LockFallbackOverlay.isShowingFor(packageName, cooldownEnd) ||
                    FocusAccessibilityService.connectedInstance?.isLockInForeground(packageName, cooldownEnd) == true
                ) return@onMain
                val previous = RuleStorage.activeSession.value.takeIf { it.packageName == packageName }
                foregroundPackage = packageName
                lock(appContext, rule, cooldownEnd, previous ?: ActiveSessionState())
                return@onMain
            }
            val current = RuleStorage.activeSession.value
            if (foregroundPackage == packageName && current.packageName == packageName && timerJob?.isActive == true &&
                (rule.singleSessionLimitSeconds > 0 || current.isBegBonusMode)
            ) return@onMain

            if (foregroundPackage == packageName && current.packageName == packageName &&
                (current.phase == SessionPhase.RUNNING || current.phase == SessionPhase.WARNING) &&
                (rule.singleSessionLimitSeconds > 0 || current.isBegBonusMode)) {
                startTimer(appContext, packageName, current)
                return@onMain
            }
            foregroundPackage = packageName
            val bonus = RuleStorage.consumePendingBonusSeconds(appContext, packageName)
            val initial = ActiveSessionState(
                packageName = packageName,
                appName = rule.appName,
                limitSeconds = (bonus ?: rule.singleSessionLimitSeconds).coerceAtLeast(0),
                isBegBonusMode = bonus != null
            )
            if (rule.singleSessionLimitSeconds <= 0 && !initial.isBegBonusMode) {
                startCooldownAndLock(appContext, rule, initial)
            } else {
                cancelTimer()
                LockFallbackOverlay.hide()
                startTimer(appContext, packageName, initial)
            }
        }
    }

    fun stopAll() = onMain {
        clearSession()
    }

    internal fun onPolicyChanged(context: Context, foreground: String?) = onMain {
        if (checkAutoUnlock(context) || checkCheatDay()) return@onMain
        val lockedPackage = RuleStorage.activeSession.value.packageName
        if (!RuleStorage.masterEnabled.value ||
            (lockedPackage != null && RuleStorage.getRule(lockedPackage) == null)
        ) clearSession()
        foreground?.let { onForegroundPackageChanged(context, it) }
    }

    internal fun checkAutoUnlock(context: Context): Boolean {
        if (!RuleStorage.checkAndApplyAutoUnlock(context)) return false
        clearSession()
        return true
    }

    private fun checkCheatDay(): Boolean {
        if (!RuleStorage.isCheatDayActiveToday()) return false
        clearSession()
        return true
    }

    internal fun isIgnoredPackage(context: Context, packageName: String): Boolean {
        if (packageName.isBlank() || packageName == context.packageName ||
            packageName == SYSTEM_UI_PACKAGE
        ) return true

        return context.getSystemService(InputMethodManager::class.java)
            ?.enabledInputMethodList?.any { it.packageName == packageName } == true
    }

    private fun startTimer(context: Context, packageName: String, initial: ActiveSessionState) {
        if (RuleStorage.isPackageExcluded(packageName)) return
        val warningSeconds = minOf(60, maxOf(5, initial.limitSeconds / 5))
        val initialPhase = if (initial.remainingSeconds <= warningSeconds) SessionPhase.WARNING else SessionPhase.RUNNING
        val started = initial.copy(phase = initialPhase)
        RuleStorage.updateActiveSession(started)
        MonitorForegroundService.setTiming(context, true)
        timerJob = scope.launch {
            val startedAt = SystemClock.elapsedRealtime()
            var state = started
            while (true) {
                if (checkAutoUnlock(context) || checkCheatDay()) return@launch
                val rule = RuleStorage.getRule(packageName)
                if (!RuleStorage.masterEnabled.value || rule == null) {
                    clearSession()
                    return@launch
                }
                if (!state.isBegBonusMode) state = state.copy(limitSeconds = rule.singleSessionLimitSeconds.coerceAtLeast(0))
                if (state.elapsedSeconds >= state.limitSeconds ||
                    (rule.singleSessionLimitSeconds <= 0 &&
                        (!state.isBegBonusMode || (state.elapsedSeconds > 0 && !RuleStorage.activeSession.value.isBegBonusMode)))
                ) {
                    startCooldownAndLock(context, rule, state)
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
                state = state.copy(elapsedSeconds = initial.elapsedSeconds +
                    ((SystemClock.elapsedRealtime() - startedAt) / 1_000L).toInt())
            }
        }
    }

    private fun startCooldownAndLock(context: Context, rule: AppRule, state: ActiveSessionState) {
        val cooldownEnd = RuleStorage.startCooldown(context, rule.packageName, rule.cooldownSeconds.coerceAtLeast(1))
        if (cooldownEnd > 0L) lock(context, rule, cooldownEnd, state)
    }

    private fun lock(context: Context, rule: AppRule, cooldownEnd: Long, previous: ActiveSessionState) {
        if (RuleStorage.isPackageExcluded(rule.packageName) || checkAutoUnlock(context) || checkCheatDay()) return
        val deadline = SystemClock.uptimeMillis() + LOCK_FOREGROUND_DEADLINE_MS
        cancelTimer()
        val service = FocusAccessibilityService.connectedInstance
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
        fun stillLocked(): Boolean = !screenOff && RuleStorage.masterEnabled.value &&
            RuleStorage.getRule(rule.packageName) != null &&
            RuleStorage.getCooldownEndMs(rule.packageName) == cooldownEnd &&
            cooldownEnd > System.currentTimeMillis() &&
            !checkAutoUnlock(context) && !checkCheatDay()
        lockRetry = Runnable {
            lockRetry = null
            if (stillLocked() && service?.isLockInForeground(rule.packageName, cooldownEnd) != true) {
                Log.i(TAG, "LockActivity did not take focus for ${rule.packageName}; showing fallback")
                LockFallbackOverlay.show(context, service, rule, cooldownEnd) {
                    if (service?.activeWindowPackage() == rule.packageName) {
                        onForegroundPackageChanged(context, rule.packageName)
                    } else {
                        context.packageManager.getLaunchIntentForPackage(rule.packageName)?.let { target ->
                            launchLockActivity(service ?: context, target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                }
            }
        }.also { mainHandler.postAtTime(it, deadline) }
        if (!launchLockActivity(service ?: context, intent) && service != null) {
            launchLockActivity(context, intent)
        }
    }

    private fun launchLockActivity(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "Lock activity is unavailable", error)
            false
        } catch (error: SecurityException) {
            Log.w(TAG, "Unable to start the lock activity", error)
            false
        }
    }

    private fun clearSession() {
        cancelTimer()
        foregroundPackage = null
        FloatingClockOverlay.hide()
        LockFallbackOverlay.hide()
        RuleStorage.updateActiveSession(ActiveSessionState())
    }

    private fun cancelTimerOnly() {
        timerJob?.cancel()
        timerJob = null
        appContext?.let { MonitorForegroundService.setTiming(it, false) }
    }

    private fun cancelTimer() {
        cancelTimerOnly()
        lockRetry?.let(mainHandler::removeCallbacks)
        lockRetry = null
    }

    private fun onMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action() else mainHandler.post { action() }
    }
}
