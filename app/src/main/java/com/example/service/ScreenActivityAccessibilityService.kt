package com.example.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class ScreenActivityAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        ScreenActivityMonitor.setAccessibilityConnected(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        if (ScreenActivityMonitor.mode.value == OverlayVisibilityMode.HIDDEN_MANUAL) {
            return
        }
        when (ev.eventType) {
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED,
            AccessibilityEvent.TYPE_ANNOUNCEMENT,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED,
            AccessibilityEvent.TYPE_TOUCH_INTERACTION_END -> return
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val pkg = ev.packageName?.toString()
                if (pkg == packageName && ScreenActivityMonitor.isInAutoHiddenStandby()) {
                    return
                }
            }
        }
        if (ev.packageName?.toString() == packageName &&
            ScreenActivityMonitor.mode.value != OverlayVisibilityMode.VISIBLE
        ) {
            return
        }
        ScreenActivityMonitor.notifyScreenActivity(ScreenActivitySource.ACCESSIBILITY)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        ScreenActivityMonitor.setAccessibilityConnected(false)
        super.onDestroy()
    }
}
