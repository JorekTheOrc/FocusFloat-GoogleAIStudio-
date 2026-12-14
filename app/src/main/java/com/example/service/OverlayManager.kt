package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.theme.WorkIndigoSoftDark
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
    private val onOpenAppRequested: () -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var containerView: FrameLayout? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val overlayState = MutableStateFlow(timerEngine.state.value)
    private val overlayScale = MutableStateFlow(1.0f)
    private var currentAlpha: Float = 0.92f
    private var isPinching = false

    @SuppressLint("ClickableViewAccessibility")
    fun show(initialState: TimerState) {
        overlayState.value = initialState
        if (containerView != null) {
            updateViewLayoutSafely()
            return
        }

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
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 36
            y = 220
            alpha = currentAlpha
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
                val scale by overlayScale.collectAsState()
                FocusFloatTheme(darkTheme = true) {
                    FloatingTimerOverlayCard(state = state, scale = scale)
                }
            }
        }

        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        var isDragging = false
        var hadMultiTouchInGesture = false

        val gestureDetector = GestureDetector(
            context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    if (!hadMultiTouchInGesture && !isPinching) {
                        timerEngine.togglePlayPause()
                        return true
                    }
                    return false
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (!hadMultiTouchInGesture && !isPinching) {
                        onOpenAppRequested()
                        return true
                    }
                    return false
                }

                override fun onLongPress(e: MotionEvent) {
                    if (!hadMultiTouchInGesture && !isPinching) {
                        onDismissRequested()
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
                    return true
                }

                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val factor = detector.scaleFactor
                    if (!factor.isNaN() && !factor.isInfinite() && abs(factor - 1f) > 0.002f) {
                        overlayScale.value = (overlayScale.value * factor).coerceIn(0.70f, 1.45f)
                    }
                    return true
                }

                override fun onScaleEnd(detector: ScaleGestureDetector) {
                    isPinching = false
                    val finalScale = overlayScale.value
                    scope.launch {
                        settingsRepository.setOverlayScale(finalScale)
                    }
                }
            },
        )

        var startX = 0
        var startY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        val wrapper = object : FrameLayout(context) {
            override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true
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
                        startX = params.x
                        startY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        isDragging = false
                        hadMultiTouchInGesture = false
                        true
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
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
                        true
                    }
                    else -> false
                }
            }
        }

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
            currentAlpha = saved.overlayAlpha
            overlayScale.value = saved.overlayScale
            params.x = saved.overlayX
            params.y = saved.overlayY
            params.alpha = saved.overlayAlpha
            updateViewLayoutSafely()
        }
    }

    fun updateState(state: TimerState) {
        overlayState.value = state
    }

    fun updateAppearance(alpha: Float, scale: Float) {
        currentAlpha = alpha.coerceIn(0.10f, 1.0f)
        if (!isPinching) {
            overlayScale.value = scale.coerceIn(0.70f, 1.45f)
        }
        layoutParams?.let { params ->
            if (params.alpha != currentAlpha) {
                params.alpha = currentAlpha
                updateViewLayoutSafely()
            }
        }
    }

    fun hide() {
        val view = containerView ?: return
        runCatching { windowManager.removeViewImmediate(view) }
        lifecycleOwner?.onDetach()
        lifecycleOwner = null
        containerView = null
        layoutParams = null
    }

    private fun updateViewLayoutSafely() {
        val view = containerView ?: return
        val params = layoutParams ?: return
        if (view.isAttachedToWindow) {
            runCatching { windowManager.updateViewLayout(view, params) }
        }
    }
}

@Composable
fun FloatingTimerOverlayCard(
    state: TimerState,
    scale: Float = 1.0f,
) {
    val s = scale.coerceIn(0.70f, 1.45f)
    val isWork = state.phase == TimerPhase.WORK
    val accentColor by animateColorAsState(
        targetValue = when {
            state.isSoundPlaying -> AlertCoral
            isWork -> WorkIndigo
            else -> BreakEmerald
        },
        animationSpec = tween(220),
        label = "overlayAccent",
    )
    val surfaceColor by animateColorAsState(
        targetValue = when {
            state.isSoundPlaying -> Color(0xFF331B12)
            isWork -> WorkIndigoSoftDark.copy(alpha = 0.96f)
            else -> BreakEmeraldSoftDark.copy(alpha = 0.96f)
        },
        animationSpec = tween(220),
        label = "overlaySurface",
    )

    // Light 1Hz pulse driven by existing timer ticks rather than continuous 60fps InfiniteTransition
    val dotAlpha = when {
        state.isSoundPlaying -> if (state.remainingSec % 2 == 0) 1.0f else 0.4f
        state.status == TimerRunStatus.RUNNING -> if (state.remainingSec % 6 == 0) 0.3f else 1.0f
        else -> 0.72f
    }

    val overlayDesc = stringResource(R.string.cd_overlay_toggle)

    Surface(
        shape = RoundedCornerShape((14f * s).dp),
        color = surfaceColor,
        border = BorderStroke(
            width = (1.35f * s).dp,
            color = accentColor.copy(alpha = if (state.isSoundPlaying) 0.95f else 0.85f),
        ),
        modifier = Modifier
            .widthIn(min = (132f * s).dp, max = (188f * s).dp)
            .semantics { contentDescription = overlayDesc },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .height(IntrinsicSize.Min)
                .padding(horizontal = (8f * s).dp, vertical = (6f * s).dp),
        ) {
            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f, fill = false),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size((6f * s).dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = dotAlpha)),
                    )
                    Spacer(modifier = Modifier.width((5f * s).dp))
                    Text(
                        text = state.activeTitle,
                        color = Color.White.copy(alpha = 0.94f),
                        fontSize = (10.5f * s).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height((2f * s).dp))

                Text(
                    text = TimerForegroundService.formatTime(state.remainingSec),
                    color = Color.White,
                    fontFamily = MonoFontFamily,
                    fontSize = (18f * s).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                )

                if (state.isSoundPlaying) {
                    Text(
                        text = stringResource(R.string.overlay_tap_stop_sound),
                        color = AlertCoral,
                        fontSize = (8f * s).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                } else if (state.status == TimerRunStatus.AWAITING_NEXT) {
                    Text(
                        text = stringResource(R.string.overlay_tap_next),
                        color = accentColor,
                        fontSize = (8f * s).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            Spacer(modifier = Modifier.width((8f * s).dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxHeight()
                    .width((36f * s).dp)
                    .clip(RoundedCornerShape((10f * s).dp))
                    .background(accentColor.copy(alpha = 0.22f)),
            ) {
                Icon(
                    imageVector = when {
                        state.isSoundPlaying -> Icons.AutoMirrored.Rounded.VolumeUp
                        state.status == TimerRunStatus.RUNNING -> Icons.Rounded.Pause
                        else -> Icons.Rounded.PlayArrow
                    },
                    contentDescription = overlayDesc,
                    tint = Color.White,
                    modifier = Modifier.size((21f * s).dp),
                )
            }
        }
    }
}
