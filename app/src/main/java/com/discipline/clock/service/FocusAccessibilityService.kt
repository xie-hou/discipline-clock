package com.discipline.clock.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

class FocusAccessibilityService : AccessibilityService() {
    private var lastPackage: String? = null
    private var lastDispatchMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        connectedInstance = this
        lastPackage = null
        FocusTimerEngine.checkAutoUnlock(applicationContext)
        MonitorForegroundService.start(applicationContext)
        activeWindowPackage()?.let(::dispatchForegroundPackage)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val eventPackage = event.packageName?.toString()?.takeIf { it.isNotBlank() }
        val packageName = when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> activeWindowPackage() ?: eventPackage
            else -> null
        } ?: return
        dispatchForegroundPackage(packageName)
    }

    private fun dispatchForegroundPackage(packageName: String) {
        val now = SystemClock.elapsedRealtime()
        if (packageName == lastPackage && now - lastDispatchMs < FOREGROUND_THROTTLE_MS) return
        lastPackage = packageName
        lastDispatchMs = now
        FocusTimerEngine.onForegroundPackageChanged(applicationContext, packageName)
    }

    fun kickToHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    internal fun activeWindowPackage(): String? =
        rootInActiveWindow?.packageName?.toString()?.takeIf { it.isNotBlank() }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        if (connectedInstance === this) connectedInstance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (connectedInstance === this) connectedInstance = null
        if (connectedInstance == null) FocusTimerEngine.stopAll()
        super.onDestroy()
    }

    companion object {
        private const val FOREGROUND_THROTTLE_MS = 300L
        internal var connectedInstance: FocusAccessibilityService? = null
            private set
    }
}
