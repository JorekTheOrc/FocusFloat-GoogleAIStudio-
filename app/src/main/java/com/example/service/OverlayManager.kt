package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.R
import com.example.data.repository.SettingsRepository
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.BreakEmeraldSoftDark
import com.example.ui.theme.FocusFloatTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WorkIndigo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val viewModelStore: ViewModelStore = ViewModelStore()

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    fun onAttach() {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onDetach() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
    }
}

class OverlayManager(
    private val context: Context,
    private val timerEngine: TimerEngine,
    private val settingsRepository: SettingsRepository,
    private val onDismissRequested: () -> Unit,
    private val onAutoHideRequested: () -> Unit = onDismissRequested,
    private val onOpenAppRequested: () -> Unit,
    private val onScreenActivityDetected: (ScreenActivitySource) -> Unit = { source ->
        ScreenActivityMonitor.notifyScreenActivity(source)
    },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var containerView: FrameLayout? = null
    private var standbySensorView: View? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val overlayState = MutableStateFlow(timerEngine.state.value)
    private val savedScale = MutableStateFlow(1.0f)
    private val effectiveOverlayScale = MutableStateFlow(1.0f)
    private val overlayExpanded = MutableStateFlow(false)
    private val overlayAccentColor = MutableStateFlow<Color?>(null)
    private val autoHide5SecEnabled = MutableStateFlow(true)
    private var savedAlpha: Float = 0.92f
    private var isPinching = false
    private var isUserInteracting = false
    private var headerHeightPx = 0
    private var inactivityJob: Job? = null

    @SuppressLint("ClickableViewAccessibility")
    fun show(initialState: TimerState, accentColor: Color? = overlayAccentColor.value) {
        removeStandbySensor()
        overlayState.value = initialState
        overlayAccentColor.value = accentColor
        if (containerView != null) {
            applyWindowAppearanceForCurrentState()
            resetInactivityTimer()
            return
        }

        overlayExpanded.value = false
        headerHeightPx = 0
        isUserInteracting = false

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 36
            y = 220
            alpha = savedAlpha
        }
        layoutParams = params

        val owner = OverlayLifecycleOwner().apply { onAttach() }
        lifecycleOwner = owner

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent {
                val state by overlayState.collectAsState()
                val scale by effectiveOverlayScale.collectAsState()
                val isExpanded by overlayExpanded.collectAsState()
                val sessionAccent by overlayAccentColor.collectAsState()
                val autoHide5Sec by autoHide5SecEnabled.collectAsState()
                FocusFloatTheme(darkTheme = true) {
                    FloatingTimerOverlayCard(
                        state = state,
                        scale = scale,
                        isExpanded = isExpanded,
                        autoHide5Sec = autoHide5Sec,
                        sessionAccentColor = sessionAccent,
                        onHeaderHeightChanged = { measuredPx -> headerHeightPx = measuredPx },
                        onAdjustMinutes = { delta ->
                            resetInactivityTimer()
                            timerEngine.adjustTimeMinutes(delta)
                        },
                        onTogglePlayPause = {
                            resetInactivityTimer()
                            timerEngine.togglePlayPause()
                        },
                        onToggleAutoHide5Sec = {
                            val next = !autoHide5SecEnabled.value
                            autoHide5SecEnabled.value = next
                            if (next) resetInactivityTimer() else cancelInactivityTimer()
                            scope.launch {
                                settingsRepository.setOverlayAutoHide5Sec(next)
                            }
                        },
                        onCollapse = {
                            overlayExpanded.value = false
                            applyWindowAppearanceForCurrentState()
                            resetInactivityTimer()
                        },
                        onDismiss = {
                            cancelInactivityTimer()
                            onDismissRequested()
                        },
                    )
                }
            }
        }

        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        var isDragging = false
        var hadMultiTouchInGesture = false
        var downInHeader = true
        var startX = 0
        var startY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        var wrapperRef: FrameLayout? = null

        val gestureDetector = GestureDetector(
            context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    if (!hadMultiTouchInGesture && !isPinching && downInHeader) {
                        resetInactivityTimer()
                        timerEngine.togglePlayPause()
                        return true
                    }
                    return false
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (!hadMultiTouchInGesture && !isPinching && downInHeader) {
                        overlayExpanded.value = !overlayExpanded.value
                        applyWindowAppearanceForCurrentState()
                        resetInactivityTimer()
                        return true
                    }
                    return false
                }

                override fun onLongPress(e: MotionEvent) {
                    if (!hadMultiTouchInGesture && !isPinching && downInHeader) {
                        cancelInactivityTimer()
                        wrapperRef?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        onOpenAppRequested()
                    }
                }
            },
        )

        val scaleGestureDetector = ScaleGestureDetector(
            context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                    isPinching = true
                    isDragging = false
                    hadMultiTouchInGesture = true
                    cancelInactivityTimer()
                    return true
                }

                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val factor = detector.scaleFactor
                    if (!factor.isNaN() && !factor.isInfinite() && abs(factor - 1f) > 0.002f) {
                        savedScale.value = (savedScale.value * factor).coerceIn(0.70f, 1.45f)
                        applyWindowAppearanceForCurrentState()
                    }
                    return true
                }

                override fun onScaleEnd(detector: ScaleGestureDetector) {
                    isPinching = false
                    val finalScale = savedScale.value
                    scope.launch {
                        settingsRepository.setOverlayScale(finalScale)
                    }
                    resetInactivityTimer()
                }
            },
        )

        val wrapper = object : FrameLayout(context) {
            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    onScreenActivityDetected(ScreenActivitySource.OUTSIDE_TOUCH)
                    return false
                }
                return super.dispatchTouchEvent(ev)
            }

            override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                        isUserInteracting = true
                        cancelInactivityTimer()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        isUserInteracting = false
                        resetInactivityTimer()
                    }
                }
                if (ev.pointerCount > 1 || isPinching) return true
                if (!overlayExpanded.value) return true
                val headerLimit = headerHeightPx
                val insideHeader = headerLimit <= 0 || ev.y <= headerLimit
                if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                    downInHeader = insideHeader
                    startX = params.x
                    startY = params.y
                    initialTouchX = ev.rawX
                    initialTouchY = ev.rawY
                    isDragging = false
                    hadMultiTouchInGesture = false
                }
                return insideHeader
            }
        }.apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            addView(composeView)
            setOnTouchListener { _, event ->
                scaleGestureDetector.onTouchEvent(event)
                if (event.pointerCount > 1) {
                    hadMultiTouchInGesture = true
                    isDragging = false
                }
                if (!hadMultiTouchInGesture && !isPinching) {
                    gestureDetector.onTouchEvent(event)
                }

                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        isUserInteracting = true
                        cancelInactivityTimer()
                        downInHeader = !overlayExpanded.value || headerHeightPx <= 0 || event.y <= headerHeightPx
                        startX = params.x
                        startY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        isDragging = false
                        hadMultiTouchInGesture = false
                        true
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        isUserInteracting = true
                        cancelInactivityTimer()
                        hadMultiTouchInGesture = true
                        isDragging = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!hadMultiTouchInGesture && !isPinching && event.pointerCount == 1) {
                            val dx = event.rawX - initialTouchX
                            val dy = event.rawY - initialTouchY
                            if (isDragging || abs(dx) > touchSlop || abs(dy) > touchSlop) {
                                isDragging = true
                                params.x = (startX + dx).roundToInt()
                                params.y = (startY + dy).roundToInt()
                                updateViewLayoutSafely()
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        isUserInteracting = false
                        if (isDragging && !hadMultiTouchInGesture) {
                            val finalX = params.x
                            val finalY = params.y
                            scope.launch {
                                settingsRepository.setOverlayPosition(finalX, finalY)
                            }
                        }
                        isDragging = false
                        isPinching = false
                        hadMultiTouchInGesture = false
                        resetInactivityTimer()
                        true
                    }
                    else -> false
                }
            }
        }
        wrapperRef = wrapper

        containerView = wrapper
        runCatching {
            windowManager.addView(wrapper, params)
        }.onFailure {
            owner.onDetach()
            lifecycleOwner = null
            containerView = null
            layoutParams = null
            return
        }

        scope.launch {
            val saved = settingsRepository.settings.first()
            savedAlpha = saved.overlayAlpha.coerceIn(0.10f, 1.0f)
            savedScale.value = saved.overlayScale.coerceIn(0.70f, 1.45f)
            autoHide5SecEnabled.value = saved.overlayAutoHide5Sec
            params.x = saved.overlayX
            params.y = saved.overlayY
            applyWindowAppearanceForCurrentState()
            updateViewLayoutSafely()
            resetInactivityTimer()
        }
    }

    fun updateState(state: TimerState) {
        overlayState.value = state
    }

    fun updateAccentColor(color: Color?) {
        overlayAccentColor.value = color
    }

    fun updateAppearance(alpha: Float, scale: Float, autoHide5Sec: Boolean = autoHide5SecEnabled.value) {
        savedAlpha = alpha.coerceIn(0.10f, 1.0f)
        if (!isPinching) {
            savedScale.value = scale.coerceIn(0.70f, 1.45f)
        }
        val prevAutoHide = autoHide5SecEnabled.value
        autoHide5SecEnabled.value = autoHide5Sec
        applyWindowAppearanceForCurrentState()
        if (autoHide5Sec && !prevAutoHide) {
            resetInactivityTimer()
        } else if (!autoHide5Sec) {
            cancelInactivityTimer()
        }
    }

    fun resetInactivityCountdown() {
        resetInactivityTimer()
    }

    fun pauseInactivityCountdown() {
        cancelInactivityTimer()
    }

    fun enterAutoHiddenStandby(attachSensor: Boolean = true) {
        detachMainOverlayCard()
        if (attachSensor) {
            attachStandbySensor()
        } else {
            removeStandbySensor()
        }
    }

    fun syncStandbySensor(enabled: Boolean) {
        if (enabled && containerView == null) {
            attachStandbySensor()
        } else {
            removeStandbySensor()
        }
    }

    fun hide() {
        removeStandbySensor()
        detachMainOverlayCard()
    }

    private fun detachMainOverlayCard() {
        cancelInactivityTimer()
        isUserInteracting = false
        overlayExpanded.value = false
        headerHeightPx = 0
        val view = containerView ?: return
        runCatching { windowManager.removeViewImmediate(view) }
        lifecycleOwner?.onDetach()
        lifecycleOwner = null
        containerView = null
        layoutParams = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachStandbySensor() {
        if (standbySensorView != null) return
        if (!android.provider.Settings.canDrawOverlays(context)) return
        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val sensorParams = WindowManager.LayoutParams(
            1,
            1,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }
        val sensor = object : View(context) {
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    onScreenActivityDetected(ScreenActivitySource.OUTSIDE_TOUCH)
                }
                return false
            }
        }
        sensor.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                onScreenActivityDetected(ScreenActivitySource.OUTSIDE_TOUCH)
            }
            false
        }
        standbySensorView = sensor
        runCatching {
            windowManager.addView(sensor, sensorParams)
        }.onFailure {
            standbySensorView = null
        }
    }

    private fun removeStandbySensor() {
        val sensor = standbySensorView ?: return
        runCatching { windowManager.removeViewImmediate(sensor) }
        standbySensorView = null
    }

    private fun applyWindowAppearanceForCurrentState() {
        val expanded = overlayExpanded.value
        val targetAlpha = if (expanded) 1.0f else savedAlpha
        effectiveOverlayScale.value = if (expanded) {
            (savedScale.value * 1.18f).coerceIn(1.12f, 1.55f)
        } else {
            savedScale.value
        }
        layoutParams?.let { params ->
            if (params.alpha != targetAlpha) {
                params.alpha = targetAlpha
                updateViewLayoutSafely()
            }
        }
    }

    private fun resetInactivityTimer() {
        inactivityJob?.cancel()
        if (containerView == null || !autoHide5SecEnabled.value || isUserInteracting) {
            inactivityJob = null
            return
        }
        inactivityJob = scope.launch {
            delay(AUTO_HIDE_TIMEOUT_MS)
            if (containerView != null && autoHide5SecEnabled.value && !isUserInteracting) {
                onAutoHideRequested()
            }
        }
    }

    private fun cancelInactivityTimer() {
        inactivityJob?.cancel()
        inactivityJob = null
    }

    private fun updateViewLayoutSafely() {
        val view = containerView ?: return
        val params = layoutParams ?: return
        if (view.isAttachedToWindow) {
            runCatching { windowManager.updateViewLayout(view, params) }
        }
    }

    companion object {
        const val AUTO_HIDE_TIMEOUT_MS = 5_000L
    }
}

@Composable
fun FloatingTimerOverlayCard(
    state: TimerState,
    scale: Float = 1.0f,
    isExpanded: Boolean = false,
    autoHide5Sec: Boolean = true,
    sessionAccentColor: Color? = null,
    animatePulse: Boolean = true,
    onHeaderHeightChanged: (Int) -> Unit = {},
    onAdjustMinutes: (Int) -> Unit = {},
    onTogglePlayPause: () -> Unit = {},
    onToggleAutoHide5Sec: () -> Unit = {},
    onCollapse: () -> Unit = {},
    onDismiss: () -> Unit = {},
) {
    val s = scale.coerceIn(0.70f, 1.55f)
    val isWork = state.isStopwatch || state.phase == TimerPhase.WORK
    val workAccent = sessionAccentColor ?: WorkIndigo
    val tintedWorkSurface = remember(workAccent) {
        lerp(Color(0xFF10131C), workAccent, 0.24f)
    }
    val targetAccent = when {
        state.isSoundPlaying -> AlertCoral
        isWork -> workAccent
        else -> BreakEmerald
    }
    val accentColor = if (animatePulse) {
        animateColorAsState(
            targetValue = targetAccent,
            animationSpec = tween(220),
            label = "overlayAccent",
        ).value
    } else {
        targetAccent
    }
    val surfaceAlpha = if (isExpanded) 1.0f else 0.96f
    val targetSurface = when {
        state.isSoundPlaying -> Color(0xFF331B12).copy(alpha = surfaceAlpha)
        isWork -> tintedWorkSurface.copy(alpha = surfaceAlpha)
        else -> BreakEmeraldSoftDark.copy(alpha = surfaceAlpha)
    }
    val surfaceColor = if (animatePulse) {
        animateColorAsState(
            targetValue = targetSurface,
            animationSpec = tween(220),
            label = "overlaySurface",
        ).value
    } else {
        targetSurface
    }

    val overlayDesc = stringResource(R.string.cd_overlay_toggle)
    val showPausedBorder = state.status == TimerRunStatus.PAUSED || state.isSoundPlaying

    Surface(
        shape = RoundedCornerShape((14f * s).dp),
        color = surfaceColor,
        border = if (showPausedBorder) {
            BorderStroke(
                width = (1.6f * s).dp,
                color = accentColor.copy(alpha = 0.95f),
            )
        } else {
            null
        },
        modifier = if (isExpanded) {
            Modifier.width((248f * s).dp)
        } else {
            Modifier
                .wrapContentWidth()
                .widthIn(max = (144f * s).dp)
        }
            .testTag("floating_overlay_card")
            .semantics { contentDescription = overlayDesc },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = if (isExpanded) Modifier.fillMaxWidth() else Modifier.wrapContentWidth(),
        ) {
            // Compact Top Card Header — centered in both collapsed & expanded views
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .then(if (isExpanded) Modifier.fillMaxWidth() else Modifier.wrapContentWidth())
                    .onSizeChanged { onHeaderHeightChanged(it.height) }
                    .height(IntrinsicSize.Min)
                    .padding(horizontal = (10f * s).dp, vertical = (7f * s).dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = if (isExpanded) Modifier.fillMaxWidth() else Modifier.wrapContentWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        OverlayStatusBulb(
                            accentColor = accentColor,
                            isRunning = state.status == TimerRunStatus.RUNNING,
                            isSoundPlaying = state.isSoundPlaying,
                            scale = s,
                            animatePulse = animatePulse,
                        )
                        Spacer(modifier = Modifier.width((5f * s).dp))
                        Text(
                            text = state.activeTitle,
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = (10.5f * s).sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height((2f * s).dp))

                    Text(
                        text = TimerForegroundService.formatTime(state.displaySeconds),
                        color = Color.White,
                        fontFamily = MonoFontFamily,
                        fontSize = (19f * s).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("overlay_time_text"),
                    )

                    if (state.isSoundPlaying) {
                        Text(
                            text = stringResource(R.string.overlay_tap_stop_sound),
                            color = AlertCoral,
                            fontSize = (8.5f * s).sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else if (state.isStopwatch && state.stopwatchAlertMinutes > 0) {
                        val goalLabel = if (state.stopwatchAlertMinutes >= 60 && state.stopwatchAlertMinutes % 60 == 0) {
                            "${state.stopwatchAlertMinutes / 60}ч"
                        } else if (state.stopwatchAlertMinutes >= 60) {
                            "${state.stopwatchAlertMinutes / 60}ч ${state.stopwatchAlertMinutes % 60}м"
                        } else {
                            "${state.stopwatchAlertMinutes}м"
                        }
                        Text(
                            text = if (state.stopwatchAlertFired) {
                                stringResource(R.string.stopwatch_target_reached_badge, goalLabel)
                            } else {
                                stringResource(R.string.stopwatch_target_chip, goalLabel)
                            },
                            color = if (state.stopwatchAlertFired) AlertCoral else accentColor.copy(alpha = 0.95f),
                            fontSize = (8.5f * s).sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else if (state.status == TimerRunStatus.AWAITING_NEXT) {
                        Text(
                            text = stringResource(R.string.overlay_tap_next),
                            color = accentColor,
                            fontSize = (8.5f * s).sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Expandable Double-Tap Drawer: -5/-1/+1/+5 + Large Central Play/Pause + AutoHide 5s + Collapse/Hide
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(tween(150)) + fadeIn(tween(140)),
                exit = shrinkVertically(tween(130)) + fadeOut(tween(100)),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy((7f * s).dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = (9f * s).dp, end = (9f * s).dp, bottom = (9f * s).dp),
                ) {
                    HorizontalDivider(color = accentColor.copy(alpha = 0.28f))

                    // Time adjustment row: -5, -1, +1, +5 minutes
                    Row(
                        horizontalArrangement = Arrangement.spacedBy((6f * s).dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val adjustments = listOf(
                            -5 to R.string.cd_adjust_minus_5,
                            -1 to R.string.cd_adjust_minus_1,
                            1 to R.string.cd_adjust_plus_1,
                            5 to R.string.cd_adjust_plus_5,
                        )
                        adjustments.forEach { (delta, cdRes) ->
                            val enabled = when {
                                state.status == TimerRunStatus.AWAITING_NEXT && delta < 0 -> false
                                state.isStopwatch && state.status != TimerRunStatus.IDLE && delta < 0 -> state.elapsedActiveSec > 0
                                state.isStopwatch && state.status == TimerRunStatus.IDLE && delta < 0 -> state.stopwatchAlertMinutes > 0
                                else -> true
                            }
                            val label = if (delta > 0) "+$delta" else "$delta"
                            val cd = stringResource(cdRes)
                            Surface(
                                onClick = { onAdjustMinutes(delta) },
                                enabled = enabled,
                                shape = RoundedCornerShape((10f * s).dp),
                                color = if (enabled) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(
                                    width = (0.9f * s).dp,
                                    color = if (enabled) accentColor.copy(alpha = 0.52f) else Color.White.copy(alpha = 0.12f),
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height((40f * s).dp)
                                    .testTag("overlay_adjust_$delta")
                                    .semantics { contentDescription = cd },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        color = if (enabled) Color.White else Color.White.copy(alpha = 0.35f),
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = (12.5f * s).sp,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }

                    // Large Centered Play / Pause / Silence Button
                    val centerLabel = when {
                        state.isSoundPlaying -> stringResource(R.string.action_stop_sound)
                        state.status == TimerRunStatus.RUNNING -> stringResource(R.string.action_pause)
                        state.status == TimerRunStatus.PAUSED -> stringResource(R.string.action_resume)
                        else -> stringResource(R.string.action_start)
                    }
                    Surface(
                        onClick = onTogglePlayPause,
                        shape = RoundedCornerShape((12f * s).dp),
                        color = accentColor.copy(alpha = 0.32f),
                        border = BorderStroke((1.1f * s).dp, accentColor.copy(alpha = 0.78f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .height((46f * s).dp)
                            .testTag("overlay_center_play_pause_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = (12f * s).dp),
                        ) {
                            Icon(
                                imageVector = when {
                                    state.isSoundPlaying -> Icons.AutoMirrored.Rounded.VolumeUp
                                    state.status == TimerRunStatus.RUNNING -> Icons.Rounded.Pause
                                    else -> Icons.Rounded.PlayArrow
                                },
                                contentDescription = centerLabel,
                                tint = Color.White,
                                modifier = Modifier.size((22f * s).dp),
                            )
                            Spacer(modifier = Modifier.width((6f * s).dp))
                            Text(
                                text = centerLabel,
                                color = Color.White,
                                fontSize = (12f * s).sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Auto-hide 5s Toggle Row (centered)
                    val autoHideLabel = stringResource(
                        if (autoHide5Sec) R.string.overlay_auto_hide_on else R.string.overlay_auto_hide_off
                    )
                    Surface(
                        onClick = onToggleAutoHide5Sec,
                        shape = RoundedCornerShape((10f * s).dp),
                        color = if (autoHide5Sec) {
                            accentColor.copy(alpha = 0.22f)
                        } else {
                            Color.White.copy(alpha = 0.08f)
                        },
                        border = BorderStroke(
                            width = (0.9f * s).dp,
                            color = if (autoHide5Sec) accentColor.copy(alpha = 0.56f) else Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .height((38f * s).dp)
                            .testTag("overlay_autohide_toggle"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = (10f * s).dp),
                        ) {
                            Icon(
                                imageVector = if (autoHide5Sec) Icons.Rounded.VisibilityOff else Icons.Rounded.Timer,
                                contentDescription = autoHideLabel,
                                tint = if (autoHide5Sec) Color.White else Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size((15f * s).dp),
                            )
                            Spacer(modifier = Modifier.width((6f * s).dp))
                            Text(
                                text = autoHideLabel,
                                color = if (autoHide5Sec) Color.White else Color.White.copy(alpha = 0.78f),
                                fontSize = (11f * s).sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Collapse & Hide row (centered inside each button)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy((6f * s).dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            onClick = onCollapse,
                            shape = RoundedCornerShape((10f * s).dp),
                            color = AlertCoral.copy(alpha = 0.22f),
                            border = BorderStroke((0.9f * s).dp, AlertCoral.copy(alpha = 0.58f)),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .height((38f * s).dp)
                                .testTag("overlay_collapse_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = (6f * s).dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ExpandLess,
                                    contentDescription = stringResource(R.string.overlay_collapse),
                                    tint = AlertCoral,
                                    modifier = Modifier.size((16f * s).dp),
                                )
                                Spacer(modifier = Modifier.width((4f * s).dp))
                                Text(
                                    text = stringResource(R.string.overlay_collapse),
                                    color = Color.White,
                                    fontSize = (11f * s).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Surface(
                            onClick = onDismiss,
                            shape = RoundedCornerShape((10f * s).dp),
                            color = Color.White.copy(alpha = 0.10f),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .height((38f * s).dp)
                                .testTag("overlay_hide_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = (6f * s).dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_overlay_close),
                                    tint = Color.White.copy(alpha = 0.88f),
                                    modifier = Modifier.size((15f * s).dp),
                                )
                                Spacer(modifier = Modifier.width((4f * s).dp))
                                Text(
                                    text = stringResource(R.string.overlay_hide),
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = (11f * s).sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayStatusBulb(
    accentColor: Color,
    isRunning: Boolean,
    isSoundPlaying: Boolean,
    scale: Float,
    animatePulse: Boolean = true,
) {
    val bulbAlpha = remember {
        Animatable(if (!animatePulse) 0.90f else if (isRunning || isSoundPlaying) 0.03f else 0.55f)
    }

    LaunchedEffect(isRunning, isSoundPlaying, animatePulse) {
        if (!animatePulse) {
            bulbAlpha.snapTo(if (isRunning || isSoundPlaying) 0.90f else 0.55f)
            return@LaunchedEffect
        }
        if (isSoundPlaying) {
            while (true) {
                bulbAlpha.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 450, easing = EaseInOutSine),
                )
                bulbAlpha.animateTo(
                    targetValue = 0.05f,
                    animationSpec = tween(durationMillis = 450, easing = EaseInOutSine),
                )
            }
        } else if (isRunning) {
            while (true) {
                bulbAlpha.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 1000, easing = EaseInOutSine),
                )
                bulbAlpha.animateTo(
                    targetValue = 0.03f,
                    animationSpec = tween(durationMillis = 1000, easing = EaseInOutSine),
                )
            }
        } else {
            bulbAlpha.animateTo(
                targetValue = 0.55f,
                animationSpec = tween(durationMillis = 320, easing = EaseInOutSine),
            )
        }
    }

    Canvas(
        modifier = Modifier
            .size((7f * scale).dp)
            .testTag("overlay_status_bulb"),
    ) {
        val currentAlpha = bulbAlpha.value.coerceIn(0f, 1f)
        drawCircle(
            color = accentColor,
            radius = size.minDimension / 2f,
            alpha = currentAlpha * 0.30f,
        )
        drawCircle(
            color = accentColor,
            radius = (size.minDimension / 2f) * 0.72f,
            alpha = currentAlpha,
        )
    }
}
