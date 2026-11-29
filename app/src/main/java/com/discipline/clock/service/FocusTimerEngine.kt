package com.discipline.clock.service

import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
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
    private const val LOCK_RETRY_DELAY_MS = 300L
    private const val TAG = "FocusTimerEngine"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var foregroundPackage: String? = null
    private var lastForegroundPackage: String? = null
    private var pausedForCheatDay = false
    private var timerJob: Job? = null
    private var lockRetry: Runnable? = null
    private var homeRetry: Runnable? = null
    private var screenOff = false

    fun onScreenOff() = onMain {
        screenOff = true
        cancelTimer()
        FloatingClockOverlay.hide()
        LockFallbackOverlay.hide()
    }

    fun onScreenOn(context: Context) = onMain {
        screenOff = false
        foregroundPackage = null
        val service = FocusAccessibilityService.connectedInstance
        service?.activeWindowPackage()?.let { pkg ->
            val state = RuleStorage.activeSession.value
            if (state.packageName == pkg && state.phase != SessionPhase.LOCKED &&
                RuleStorage.masterEnabled.value && RuleStorage.getRule(pkg) != null &&
                !checkAutoUnlock(context) && !checkCheatDay()) {
                foregroundPackage = pkg
                startTimer(context.applicationContext, pkg, state)
            } else onForegroundPackageChanged(context, pkg)
        }
    }

    fun onForegroundPackageChanged(context: Context, packageName: String) {
        val appContext = context.applicationContext
        onMain {
            if (screenOff || context.getSystemService(PowerManager::class.java)?.isInteractive == false) return@onMain
            val ignored = isIgnoredPackage(appContext, packageName)
            if (packageName == appContext.packageName) lastForegroundPackage = null
            if (!ignored) lastForegroundPackage = packageName
            if (checkAutoUnlock(appContext) || checkCheatDay()) return@onMain
            if (!RuleStorage.masterEnabled.value) {
                clearSession()
                return@onMain
            }
            if (ignored) return@onMain
            val rule = RuleStorage.getRule(packageName)
            if (rule == null) {
                // HOME events from the escape action must not cancel the pending fallback.
                if (lockRetry != null) return@onMain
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
            val current = RuleStorage.activeSession.value
            if (foregroundPackage == packageName && timerJob?.isActive == true &&
                (rule.singleSessionLimitSeconds > 0 || current.isBegBonusMode)
            ) return@onMain

            cancelTimer()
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
                startTimer(appContext, packageName, initial)
            }
        }
    }

    fun stopAll() = onMain {
        lastForegroundPackage = null
        pausedForCheatDay = false
        clearSession()
    }

    internal fun refreshMonitoring(context: Context): Boolean {
        val autoUnlocked = checkAutoUnlock(context)
        if (checkCheatDay()) return true
        if (pausedForCheatDay) {
            pausedForCheatDay = false
            if (!autoUnlocked && RuleStorage.masterEnabled.value && foregroundPackage == null &&
                context.getSystemService(PowerManager::class.java)?.isInteractive == true &&
                context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == false
            ) {
                lastForegroundPackage?.let { onForegroundPackageChanged(context, it) }
            }
        }
        return false
    }

    internal fun checkAutoUnlock(context: Context): Boolean {
        if (!RuleStorage.checkAndApplyAutoUnlock(context)) return false
        clearSession()
        return true
    }

    private fun checkCheatDay(): Boolean {
        if (!RuleStorage.isCheatDayActiveToday()) return false
        if (!pausedForCheatDay || foregroundPackage != null) clearSession()
        pausedForCheatDay = true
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
                if (checkAutoUnlock(context) || checkCheatDay()) return@launch
                val rule = RuleStorage.getRule(packageName)
                if (!RuleStorage.masterEnabled.value || rule == null) {
                    clearSession()
                    return@launch
                }
                if (state.elapsedSeconds >= state.limitSeconds ||
                    (rule.singleSessionLimitSeconds <= 0 && !state.isBegBonusMode)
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
                state = state.copy(elapsedSeconds = state.elapsedSeconds + 1)
            }
        }
    }

    private fun startCooldownAndLock(context: Context, rule: AppRule, state: ActiveSessionState) {
        val cooldownEnd = RuleStorage.startCooldown(context, rule.packageName, rule.cooldownSeconds)
        lock(context, rule, cooldownEnd, state)
    }

    private fun lock(context: Context, rule: AppRule, cooldownEnd: Long, previous: ActiveSessionState) {
        if (checkAutoUnlock(context) || checkCheatDay()) return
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
        val service = FocusAccessibilityService.connectedInstance
        if (!launchLockActivity(service ?: context, intent) && service != null) {
            launchLockActivity(context, intent)
        }
        lockRetry?.let(mainHandler::removeCallbacks)
        homeRetry?.let(mainHandler::removeCallbacks)
        fun stillLocked(): Boolean = !screenOff && RuleStorage.masterEnabled.value &&
            RuleStorage.getRule(rule.packageName) != null &&
            RuleStorage.getCooldownEndMs(rule.packageName) == cooldownEnd &&
            cooldownEnd > System.currentTimeMillis() &&
            !checkAutoUnlock(context) && !checkCheatDay()
        if (service != null) {
            homeRetry = Runnable {
                homeRetry = null
                if (stillLocked() && !com.discipline.clock.lock.LockActivity.isVisible) {
                    service.kickToHome()
                    launchLockActivity(service, intent)
                }
            }.also { mainHandler.postDelayed(it, 80L) }
        }
        lockRetry = Runnable {
            lockRetry = null
            if (stillLocked() && !com.discipline.clock.lock.LockActivity.isVisible) {
                LockFallbackOverlay.show(context, rule, cooldownEnd,
                    openFull = { launchLockActivity(service ?: context, intent) },
                    home = {
                        if (service?.kickToHome() != true) {
                            context.startActivity(Intent(Intent.ACTION_MAIN)
                                .addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    })
            }
        }.also { mainHandler.postDelayed(it, LOCK_RETRY_DELAY_MS) }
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

    private fun cancelTimer() {
        timerJob?.cancel()
        timerJob = null
        lockRetry?.let(mainHandler::removeCallbacks)
        lockRetry = null
        homeRetry?.let(mainHandler::removeCallbacks)
        homeRetry = null
    }

    private fun onMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action() else mainHandler.post { action() }
    }
}
