package com.discipline.clock.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class FocusAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        FocusTimerEngine.checkAutoUnlock(applicationContext)
        MonitorForegroundService.start(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            !event.isFullScreen
        ) return

        val packageName = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        FocusTimerEngine.onForegroundPackageChanged(applicationContext, packageName)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        FocusTimerEngine.stopAll()
        super.onDestroy()
    }
}
