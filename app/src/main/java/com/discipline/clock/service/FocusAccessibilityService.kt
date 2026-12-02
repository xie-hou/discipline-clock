package com.discipline.clock.service

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.Application
import android.content.*
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.discipline.clock.data.LockIntentExtras
import com.discipline.clock.data.RuleStorage
import com.discipline.clock.lock.LockActivity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect

/** System-bound lifecycle is independent of MainActivity and its recent-task card. */
class FocusAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var receiverRegistered = false
    private var interactive = false
    private var resumedLock: LockActivity? = null
    private val activityCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityResumed(activity: Activity) {
            if (activity is LockActivity) resumedLock = activity
        }
        override fun onActivityPaused(activity: Activity) {
            if (resumedLock === activity) resumedLock = null
        }
        override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    interactive = false
                    FocusTimerEngine.onScreenOff()
                    MonitorForegroundService.stop(applicationContext)
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    interactive = true
                    FocusTimerEngine.onScreenOn(applicationContext)
                    MonitorForegroundService.sync(applicationContext)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        application.registerActivityLifecycleCallbacks(activityCallbacks)
    }

    override fun onServiceConnected() {
        RuleStorage.init(applicationContext)
        super.onServiceConnected()
        connectedInstance = this
        interactive = getSystemService(PowerManager::class.java)?.isInteractive == true
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
            else registerReceiver(screenReceiver, filter)
            receiverRegistered = true
        }
        if (interactive) FocusTimerEngine.onScreenOn(applicationContext)
        else FocusTimerEngine.onScreenOff()
        scope.coroutineContext.cancelChildren()
        // Suspends without timers; configuration changes re-evaluate the current window once.
        scope.launch {
            combine(RuleStorage.rules, RuleStorage.masterEnabled, RuleStorage.cheatDayConfig,
                RuleStorage.autoUnlockSchedule, RuleStorage.excludedPackages) { _, _, _, _, _ -> Unit }.collect {
                if (interactive) {
                    FocusTimerEngine.onPolicyChanged(applicationContext, activeWindowPackage())
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!interactive || event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) return
        activeWindowPackage(event)?.let {
            FocusTimerEngine.onForegroundPackageChanged(applicationContext, it)
        }
    }

    fun kickToHome(): Boolean = try {
        performGlobalAction(GLOBAL_ACTION_HOME).also {
            if (!it) Log.w(TAG, "System rejected GLOBAL_ACTION_HOME")
        }
    } catch (error: RuntimeException) {
        Log.w(TAG, "GLOBAL_ACTION_HOME failed", error)
        false
    }

    internal fun isLockInForeground(packageName: String, cooldownEnd: Long): Boolean {
        val activity = resumedLock ?: return false
        return !activity.isFinishing && activity.hasWindowFocus() &&
            activity.intent.getStringExtra(LockIntentExtras.EXTRA_PACKAGE_NAME) == packageName &&
            activity.intent.getLongExtra(LockIntentExtras.EXTRA_COOLDOWN_END_MS, 0L) == cooldownEnd
    }

    internal fun activeWindowPackage(event: AccessibilityEvent? = null): String? {
        val eventPackage = event?.packageName?.toString()?.takeIf(String::isNotBlank)
        val interactiveWindows = windows
        val apps = interactiveWindows.filter {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.parent == null
        }
        val eventWindow = interactiveWindows.firstOrNull { it.id == event?.windowId }
        val topApp = apps.maxByOrNull { it.layer }
        val foregroundApps = apps.filter { it.isFocused || it.isActive }
            .sortedByDescending { it.isFocused }
        fun AccessibilityWindowInfo.readPackage(): String? =
            root?.packageName?.toString()?.takeIf(String::isNotBlank)

        val activeRoot = rootInActiveWindow
        val rootPackage = activeRoot?.packageName?.toString()?.takeIf(String::isNotBlank)
        val stateEvent = event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        if (stateEvent && eventWindow in foregroundApps) {
            (eventWindow?.readPackage() ?: eventPackage)?.let { return it }
        }
        // A window-state event can arrive before the new window appears in the snapshot.
        if (stateEvent && (eventWindow == null || eventWindow == topApp) && eventPackage != null &&
            !FocusTimerEngine.isIgnoredPackage(this, eventPackage) &&
            RuleStorage.getRule(eventPackage) != null
        ) return eventWindow?.readPackage() ?: eventPackage

        foregroundApps.firstNotNullOfOrNull { window ->
            window.readPackage()
                ?: eventPackage?.takeIf {
                    eventWindow == window && !FocusTimerEngine.isIgnoredPackage(this, it)
                }
        }?.let { return it }
        if (rootPackage != null && !FocusTimerEngine.isIgnoredPackage(this, rootPackage)) return rootPackage

        // Only consider the top application window when OEMs omit the active/focused flags.
        // Never pick an arbitrary ruled app behind a different foreground app.
        if (foregroundApps.isEmpty()) {
            topApp?.let { top ->
                top.readPackage()?.let { return it }
                if (eventWindow == top) return eventPackage ?: rootPackage
            }
        }
        return rootPackage ?: eventPackage?.takeIf { eventWindow == null }
    }

    override fun onInterrupt() = Unit
    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }
    override fun onDestroy() {
        disconnect()
        application.unregisterActivityLifecycleCallbacks(activityCallbacks)
        scope.cancel()
        super.onDestroy()
    }
    private fun disconnect() {
        if (receiverRegistered) unregisterReceiver(screenReceiver)
        receiverRegistered = false
        scope.coroutineContext.cancelChildren()
        if (connectedInstance === this) {
            connectedInstance = null
            FocusTimerEngine.stopAll()
            MonitorForegroundService.stop(applicationContext)
        }
    }
    companion object {
        private const val TAG = "FocusAccessibility"
        internal var connectedInstance: FocusAccessibilityService? = null
            private set
    }
}
