package com.discipline.clock.service

import android.accessibilityservice.AccessibilityService
import android.content.*
import android.os.Build
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.discipline.clock.data.RuleStorage
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect

/** System-bound lifecycle is independent of MainActivity and its recent-task card. */
class FocusAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var receiverRegistered = false
    private var interactive = false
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

    override fun onServiceConnected() {
        super.onServiceConnected()
        connectedInstance = this
        RuleStorage.init(this)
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
        scope.coroutineContext.cancelChildren()
        // Suspends without timers; configuration changes re-evaluate the current window once.
        scope.launch {
            combine(RuleStorage.rules, RuleStorage.masterEnabled, RuleStorage.cheatDayConfig,
                RuleStorage.autoUnlockSchedule) { _, _, _, _ -> Unit }.collect {
                if (interactive) {
                    FocusTimerEngine.checkAutoUnlock(applicationContext)
                    activeWindowPackage()?.let { FocusTimerEngine.onForegroundPackageChanged(applicationContext, it) }
                }
            }
        }
        if (interactive) FocusTimerEngine.onScreenOn(applicationContext)
        else FocusTimerEngine.onScreenOff()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!interactive || event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                // Never throttle blocked packages or replace their window event with a stale root.
                val pkg = event.packageName?.toString() ?: activeWindowPackage() ?: return
                FocusTimerEngine.onForegroundPackageChanged(applicationContext, pkg)
            }
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> activeWindowPackage()?.let {
                FocusTimerEngine.onForegroundPackageChanged(applicationContext, it)
            }
        }
    }

    fun kickToHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    internal fun activeWindowPackage(): String? =
        windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused }
            ?.root?.packageName?.toString()
            ?: rootInActiveWindow?.packageName?.toString()?.takeIf { it.isNotBlank() }

    override fun onInterrupt() = Unit
    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }
    override fun onDestroy() {
        disconnect()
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
        internal var connectedInstance: FocusAccessibilityService? = null
            private set
    }
}
