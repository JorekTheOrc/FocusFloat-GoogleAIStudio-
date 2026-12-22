package com.example.service

import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OverlayVisibilityMode {
    HIDDEN_MANUAL,
    VISIBLE,
    AUTO_HIDDEN_STANDBY,
}

enum class ScreenActivitySource {
    ACCESSIBILITY,
    OUTSIDE_TOUCH,
    OVERLAY_INTERACTION,
}

enum class ScreenActivityAction {
    IGNORED,
    RESET_INACTIVITY_TIMER,
    WAKE_OVERLAY,
}

class ScreenActivityTracker(
    private val uptimeMsProvider: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private val _mode = MutableStateFlow(OverlayVisibilityMode.HIDDEN_MANUAL)
    val mode: StateFlow<OverlayVisibilityMode> = _mode.asStateFlow()

    @Volatile
    var isScreenInteractive: Boolean = true
        private set

    private var lastSignalMs: Long = Long.MIN_VALUE
    private var enteredStandbyAtMs: Long = Long.MIN_VALUE

    @Synchronized
    fun onShown() {
        _mode.value = OverlayVisibilityMode.VISIBLE
        enteredStandbyAtMs = Long.MIN_VALUE
        lastSignalMs = uptimeMsProvider()
    }

    @Synchronized
    fun onAutoHidden() {
        _mode.value = OverlayVisibilityMode.AUTO_HIDDEN_STANDBY
        enteredStandbyAtMs = uptimeMsProvider()
    }

    @Synchronized
    fun onManuallyHidden() {
        _mode.value = OverlayVisibilityMode.HIDDEN_MANUAL
        enteredStandbyAtMs = Long.MIN_VALUE
    }

    @Synchronized
    fun onScreenInteractiveChanged(interactive: Boolean) {
        isScreenInteractive = interactive
    }

    @Synchronized
    fun recordScreenActivity(source: ScreenActivitySource): ScreenActivityAction {
        if (!isScreenInteractive) return ScreenActivityAction.IGNORED
        val now = uptimeMsProvider()
        return when (_mode.value) {
            OverlayVisibilityMode.HIDDEN_MANUAL -> ScreenActivityAction.IGNORED
            OverlayVisibilityMode.AUTO_HIDDEN_STANDBY -> {
                if (enteredStandbyAtMs != Long.MIN_VALUE &&
                    now - enteredStandbyAtMs < STANDBY_ENTER_COOLDOWN_MS
                ) {
                    return ScreenActivityAction.IGNORED
                }
                if (lastSignalMs != Long.MIN_VALUE && now - lastSignalMs < SIGNAL_DEBOUNCE_MS) {
                    return ScreenActivityAction.IGNORED
                }
                lastSignalMs = now
                ScreenActivityAction.WAKE_OVERLAY
            }
            OverlayVisibilityMode.VISIBLE -> {
                if (source != ScreenActivitySource.OVERLAY_INTERACTION &&
                    lastSignalMs != Long.MIN_VALUE &&
                    now - lastSignalMs < SIGNAL_DEBOUNCE_MS
                ) {
                    return ScreenActivityAction.IGNORED
                }
                lastSignalMs = now
                ScreenActivityAction.RESET_INACTIVITY_TIMER
            }
        }
    }

    companion object {
        const val SIGNAL_DEBOUNCE_MS = 200L
        const val STANDBY_ENTER_COOLDOWN_MS = 400L
    }
}

object ScreenActivityMonitor {
    private val tracker = ScreenActivityTracker()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _accessibilityConnected = MutableStateFlow(false)
    val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

    val mode: StateFlow<OverlayVisibilityMode> = tracker.mode

    @Volatile
    private var onActivityWhileVisible: (() -> Unit)? = null

    @Volatile
    private var onWakeFromAutoHide: (() -> Unit)? = null

    fun registerCallbacks(
        onActivityWhileVisible: () -> Unit,
        onWakeFromAutoHide: () -> Unit,
    ) {
        this.onActivityWhileVisible = onActivityWhileVisible
        this.onWakeFromAutoHide = onWakeFromAutoHide
    }

    fun clearCallbacks() {
        onActivityWhileVisible = null
        onWakeFromAutoHide = null
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _accessibilityConnected.value = connected
    }

    fun markOverlayShown() {
        tracker.onShown()
    }

    fun markOverlayAutoHidden() {
        tracker.onAutoHidden()
    }

    fun markOverlayManuallyHidden() {
        tracker.onManuallyHidden()
    }

    fun setScreenInteractive(interactive: Boolean) {
        tracker.onScreenInteractiveChanged(interactive)
    }

    fun isInAutoHiddenStandby(): Boolean {
        return tracker.mode.value == OverlayVisibilityMode.AUTO_HIDDEN_STANDBY
    }

    fun notifyScreenActivity(source: ScreenActivitySource) {
        val action = tracker.recordScreenActivity(source)
        when (action) {
            ScreenActivityAction.IGNORED -> Unit
            ScreenActivityAction.RESET_INACTIVITY_TIMER -> {
                val cb = onActivityWhileVisible ?: return
                runOnMain(cb)
            }
            ScreenActivityAction.WAKE_OVERLAY -> {
                val cb = onWakeFromAutoHide ?: return
                runOnMain(cb)
            }
        }
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        if (_accessibilityConnected.value) return true
        val expected = ComponentName(context, ScreenActivityAccessibilityService::class.java)
        val enabledServices = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        }.getOrNull().orEmpty()
        if (enabledServices.isBlank()) return false
        val flattened = expected.flattenToString()
        val shortFlattened = expected.flattenToShortString()
        return enabledServices
            .split(':')
            .any { entry ->
                entry.equals(flattened, ignoreCase = true) ||
                    entry.equals(shortFlattened, ignoreCase = true)
            }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
