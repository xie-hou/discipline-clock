package com.discipline.clock.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.discipline.clock.data.RuleStorage

class FocusAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        RuleStorage.init(applicationContext)
        MonitorForegroundService.start(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            !event.isFullScreen
        ) return

        val packageName = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (packageName == FocusTimerEngine.SYSTEM_UI_PACKAGE) return
        FocusTimerEngine.onForegroundPackageChanged(applicationContext, packageName)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        FocusTimerEngine.stopAll()
        super.onDestroy()
    }
}
