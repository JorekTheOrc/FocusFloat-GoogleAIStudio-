package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.ui.graphics.Color
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.FocusFloatApplication
import com.example.MainActivity
import com.example.R
import com.example.data.model.TitleColorHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale

class TimerForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var timerEngine: TimerEngine
    private lateinit var overlayManager: OverlayManager
    private lateinit var notificationManager: NotificationManager

    private var stateJob: Job? = null
    private var autoShowOverlayEnabled: Boolean = true
    private var currentSessionAccentColor: Color? = null
    private var mediaSession: MediaSession? = null
    private var hardwareVolumeProvider: VolumeProvider? = null
    private var hardwareReceiverRegistered = false

    private val hardwareButtonReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                Intent.ACTION_SCREEN_OFF -> {
                    ScreenActivityMonitor.setScreenInteractive(false)
                    overlayManager.pauseInactivityCountdown()
                    overlayManager.syncStandbySensor(enabled = false)
                }
                Intent.ACTION_SCREEN_ON -> {
                    ScreenActivityMonitor.setScreenInteractive(true)
                    val current = timerEngine.state.value
                    when {
                        current.isOverlayVisible -> overlayManager.resetInactivityCountdown()
                        current.isOverlayAutoHiddenStandby -> overlayManager.syncStandbySensor(enabled = true)
                    }
                }
            }
            if (action == Intent.ACTION_SCREEN_OFF ||
                action == Intent.ACTION_SCREEN_ON ||
                action == ACTION_VOLUME_CHANGED
            ) {
                if (timerEngine.state.value.isSoundPlaying) {
                    timerEngine.stopSoundOnly()
                    maybeStopServiceIfIdle()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val app = application as FocusFloatApplication
        timerEngine = app.container.timerEngine
        val powerManager = getSystemService(PowerManager::class.java)
        ScreenActivityMonitor.setScreenInteractive(powerManager?.isInteractive != false)
        ScreenActivityMonitor.registerCallbacks(
            onActivityWhileVisible = {
                if (timerEngine.state.value.isOverlayVisible) {
                    overlayManager.resetInactivityCountdown()
                }
            },
            onWakeFromAutoHide = {
                wakeOverlayFromAutoHideIfEligible()
            },
        )
        overlayManager = OverlayManager(
            context = this,
            timerEngine = timerEngine,
            settingsRepository = app.container.settingsRepository,
            onDismissRequested = { hideOverlayManual() },
            onAutoHideRequested = { handleOverlayAutoHide() },
            onOpenAppRequested = { openMainApp() },
        )
        notificationManager = getSystemService(NotificationManager::class.java)
        createNotificationChannel()
        initHardwareAlertDismiss()
        observeState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification(timerEngine.state.value))

        when (intent?.action) {
            ACTION_START_TIMER -> {
                timerEngine.startOrResume()
                val current = timerEngine.state.value
                val autoOverlay = intent.getBooleanExtra(EXTRA_SHOW_OVERLAY, false)
                if (current.phase == TimerPhase.BREAK) {
                    hideOverlayManual()
                } else if (autoOverlay && current.phase == TimerPhase.WORK && current.status == TimerRunStatus.RUNNING) {
                    showOverlayIfPermitted()
                }
            }
            ACTION_TOGGLE_PLAY_PAUSE -> {
                timerEngine.togglePlayPause()
                syncOverlayAfterStateTransition()
            }
            ACTION_START_NEXT -> {
                timerEngine.startOrResume()
                syncOverlayAfterStateTransition()
            }
            ACTION_STOP_TIMER -> {
                timerEngine.stopAndReset()
                hideOverlayManual()
                maybeStopServiceIfIdle()
            }
            ACTION_STOP_SOUND -> {
                timerEngine.stopSoundOnly()
                maybeStopServiceIfIdle()
            }
            ACTION_SHOW_OVERLAY -> showOverlayIfPermitted()
            ACTION_HIDE_OVERLAY -> {
                hideOverlayManual()
                maybeStopServiceIfIdle()
            }
            ACTION_TOGGLE_OVERLAY -> {
                val current = timerEngine.state.value
                if ((!current.isStopwatch && current.phase == TimerPhase.BREAK) || current.isOverlayVisible) {
                    hideOverlayManual()
                    maybeStopServiceIfIdle()
                } else {
                    showOverlayIfPermitted()
                }
            }
            ACTION_REFRESH_NOTIFICATION -> {
                notificationManager.notify(NOTIFICATION_ID, buildNotification(timerEngine.state.value))
                maybeStopServiceIfIdle()
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stateJob?.cancel()
        if (hardwareReceiverRegistered) {
            runCatching { unregisterReceiver(hardwareButtonReceiver) }
            hardwareReceiverRegistered = false
        }
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
        ScreenActivityMonitor.clearCallbacks()
        ScreenActivityMonitor.markOverlayManuallyHidden()
        overlayManager.hide()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun initHardwareAlertDismiss() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(ACTION_VOLUME_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                hardwareButtonReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            hardwareReceiverRegistered = true
        }

        val provider = object : VolumeProvider(VOLUME_CONTROL_RELATIVE, 100, 50) {
            override fun onAdjustVolume(direction: Int) {
                if (direction != 0 && timerEngine.state.value.isSoundPlaying) {
                    serviceScope.launch {
                        timerEngine.stopSoundOnly()
                        maybeStopServiceIfIdle()
                    }
                }
            }
        }
        hardwareVolumeProvider = provider
        mediaSession = runCatching {
            MediaSession(this, "FocusFloatAlertSession").apply {
                setCallback(object : MediaSession.Callback() {
                    override fun onStop() {
                        if (timerEngine.state.value.isSoundPlaying) {
                            serviceScope.launch {
                                timerEngine.stopSoundOnly()
                                maybeStopServiceIfIdle()
                            }
                        }
                    }

                    override fun onPause() {
                        if (timerEngine.state.value.isSoundPlaying) {
                            serviceScope.launch {
                                timerEngine.stopSoundOnly()
                                maybeStopServiceIfIdle()
                            }
                        }
                    }
                })
                isActive = false
            }
        }.getOrNull()
    }

    private fun syncMediaSessionForSound(isSoundPlaying: Boolean) {
        val session = mediaSession ?: return
        val provider = hardwareVolumeProvider ?: return
        if (isSoundPlaying) {
            runCatching {
                session.setPlaybackToRemote(provider)
                session.setPlaybackState(
                    PlaybackState.Builder()
                        .setState(PlaybackState.STATE_PLAYING, 0L, 1f)
                        .build()
                )
                session.isActive = true
            }
        } else if (session.isActive) {
            runCatching {
                session.isActive = false
                session.setPlaybackState(
                    PlaybackState.Builder()
                        .setState(PlaybackState.STATE_STOPPED, 0L, 0f)
                        .build()
                )
                session.setPlaybackToLocal(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
        }
    }

    private fun observeState() {
        val app = application as FocusFloatApplication
        stateJob = serviceScope.launch {
            var lastNotifiedState: TimerState? = null
            var lastSoundPlaying = false
            var lastStopwatchAlertFired = false
            var lastStatus: TimerRunStatus = timerEngine.state.value.status
            var lastAutoHide5Sec: Boolean? = null
            combine(
                timerEngine.state,
                app.container.settingsRepository.settings,
                app.container.focusRepository.titleColors,
            ) { timerState, settings, titleColors ->
                Triple(timerState, settings, titleColors)
            }.collect { (timerState, settings, titleColors) ->
                autoShowOverlayEnabled = settings.autoShowOverlay
                if (timerState.isSoundPlaying != lastSoundPlaying) {
                    lastSoundPlaying = timerState.isSoundPlaying
                    syncMediaSessionForSound(timerState.isSoundPlaying)
                }
                if (timerState.isStopwatch && timerState.stopwatchAlertFired && !lastStopwatchAlertFired) {
                    postStopwatchGoalNotification(timerState)
                }
                lastStopwatchAlertFired = timerState.stopwatchAlertFired
                val workKey = TitleColorHelper.normalizeTitleKey(timerState.workTitle)
                val resolvedColorArgb = titleColors.firstOrNull { it.normalizedTitle == workKey }?.colorArgb
                val sessionColor = resolvedColorArgb?.let { Color(it) }
                currentSessionAccentColor = sessionColor
                val isWorkOrStopwatch = timerState.isStopwatch || timerState.phase == TimerPhase.WORK
                if (!isWorkOrStopwatch && (timerState.isOverlayVisible || timerState.isOverlayAutoHiddenStandby)) {
                    hideOverlayManual()
                }
                if (lastStatus != TimerRunStatus.IDLE &&
                    timerState.status == TimerRunStatus.IDLE &&
                    (timerState.isOverlayVisible || timerState.isOverlayAutoHiddenStandby)
                ) {
                    hideOverlayManual()
                }
                lastStatus = timerState.status

                if (lastAutoHide5Sec == true &&
                    !settings.overlayAutoHide5Sec &&
                    timerState.isOverlayAutoHiddenStandby &&
                    isWorkOrStopwatch
                ) {
                    showOverlayIfPermitted()
                }
                lastAutoHide5Sec = settings.overlayAutoHide5Sec

                overlayManager.updateAppearance(
                    alpha = settings.overlayAlpha,
                    scale = settings.overlayScale,
                    autoHide5Sec = settings.overlayAutoHide5Sec,
                )
                overlayManager.updateAccentColor(sessionColor)
                if (timerState.isOverlayVisible && isWorkOrStopwatch) {
                    overlayManager.updateState(timerState)
                }
                if (timerState != lastNotifiedState) {
                    lastNotifiedState = timerState
                    notificationManager.notify(NOTIFICATION_ID, buildNotification(timerState))
                }
            }
        }
    }

    private fun syncOverlayAfterStateTransition() {
        val current = timerEngine.state.value
        if (!current.isStopwatch && current.phase == TimerPhase.BREAK) {
            hideOverlayManual()
        } else if (autoShowOverlayEnabled &&
            (current.isStopwatch || current.phase == TimerPhase.WORK) &&
            current.status == TimerRunStatus.RUNNING
        ) {
            showOverlayIfPermitted()
        }
    }

    private fun showOverlayIfPermitted() {
        val current = timerEngine.state.value
        if (!current.isStopwatch && current.phase == TimerPhase.BREAK) {
            hideOverlayManual()
            return
        }
        if (Settings.canDrawOverlays(this)) {
            ScreenActivityMonitor.markOverlayShown()
            overlayManager.show(current, currentSessionAccentColor)
            timerEngine.setOverlayVisible(visible = true, autoHiddenStandby = false)
        } else {
            ScreenActivityMonitor.markOverlayManuallyHidden()
            timerEngine.setOverlayVisible(visible = false, autoHiddenStandby = false)
        }
    }

    private fun handleOverlayAutoHide() {
        val current = timerEngine.state.value
        val isWorkOrStopwatch = current.isStopwatch || current.phase == TimerPhase.WORK
        if (!current.isOverlayVisible || !isWorkOrStopwatch) {
            hideOverlayManual()
            return
        }
        ScreenActivityMonitor.markOverlayAutoHidden()
        val powerManager = getSystemService(PowerManager::class.java)
        val screenInteractive = powerManager?.isInteractive != false
        ScreenActivityMonitor.setScreenInteractive(screenInteractive)
        overlayManager.enterAutoHiddenStandby(attachSensor = screenInteractive)
        timerEngine.setOverlayVisible(visible = false, autoHiddenStandby = true)
    }

    private fun wakeOverlayFromAutoHideIfEligible() {
        val current = timerEngine.state.value
        val isWorkOrStopwatch = current.isStopwatch || current.phase == TimerPhase.WORK
        if (current.isOverlayAutoHiddenStandby &&
            isWorkOrStopwatch &&
            Settings.canDrawOverlays(this)
        ) {
            showOverlayIfPermitted()
        }
    }

    private fun hideOverlayManual() {
        ScreenActivityMonitor.markOverlayManuallyHidden()
        overlayManager.hide()
        timerEngine.setOverlayVisible(visible = false, autoHiddenStandby = false)
    }

    private fun maybeStopServiceIfIdle() {
        val state = timerEngine.state.value
        if (state.status == TimerRunStatus.IDLE &&
            !state.isOverlayVisible &&
            !state.isOverlayAutoHiddenStandby &&
            !state.isSoundPlaying
        ) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun openMainApp() {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(launchIntent)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // IMPORTANCE_DEFAULT with null sound keeps the status-bar icon and prominent shade timer visible even when overlay is off.
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_timer_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = getString(R.string.notif_channel_timer_desc)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)

            val alertChannel = NotificationChannel(
                ALERT_CHANNEL_ID,
                getString(R.string.notif_channel_activity_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = getString(R.string.notif_channel_activity_desc)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(alertChannel)
        }
    }

    private fun postStopwatchGoalNotification(state: TimerState) {
        val openAppPending = PendingIntent.getActivity(
            this,
            201,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val goalBrief = formatMinutesBrief(state.stopwatchAlertMinutes)
        val notif = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(getString(R.string.stopwatch_notif_reached_title, state.workTitle))
            .setContentText(getString(R.string.stopwatch_notif_reached_body, goalBrief))
            .setContentIntent(openAppPending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        runCatching { notificationManager.notify(STOPWATCH_GOAL_NOTIF_ID, notif) }
    }

    private fun buildNotification(state: TimerState): Notification {
        val phaseLabel = if (state.phase == TimerPhase.WORK) {
            getString(R.string.phase_work)
        } else {
            getString(R.string.phase_break)
        }
        val formattedTime = formatTime(state.displaySeconds)
        val statusText = when {
            state.isSoundPlaying -> getString(R.string.sound_alert_active)
            state.isStopwatch && state.status == TimerRunStatus.RUNNING && state.stopwatchAlertFired && state.stopwatchAlertMinutes > 0 ->
                getString(R.string.stopwatch_target_reached_badge, formatMinutesBrief(state.stopwatchAlertMinutes))
            state.isStopwatch && state.status == TimerRunStatus.RUNNING ->
                getString(R.string.stopwatch_status_short, formattedTime)
            state.status == TimerRunStatus.AWAITING_NEXT -> {
                if (state.phase == TimerPhase.WORK) getString(R.string.status_awaiting_break)
                else getString(R.string.status_awaiting_work)
            }
            state.status == TimerRunStatus.PAUSED -> "${getString(R.string.status_paused)} • $formattedTime"
            state.status == TimerRunStatus.RUNNING -> "$phaseLabel • $formattedTime"
            else -> getString(R.string.status_idle)
        }

        val openAppPending = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("${state.activeTitle} • $formattedTime")
            .setContentText(statusText)
            .setContentIntent(openAppPending)
            .setOngoing(state.status != TimerRunStatus.IDLE || state.isOverlayVisible || state.isSoundPlaying)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)

        if (state.isStopwatch) {
            if (state.stopwatchAlertMinutes > 0 && state.status != TimerRunStatus.IDLE) {
                val targetSec = state.stopwatchAlertMinutes * 60
                builder.setProgress(targetSec, state.elapsedActiveSec.coerceAtMost(targetSec), false)
            }
        } else if (state.totalPhaseSec > 0 && state.status != TimerRunStatus.IDLE) {
            builder.setProgress(state.totalPhaseSec, state.totalPhaseSec - state.remainingSec, false)
        }

        if (state.isSoundPlaying) {
            builder.addAction(
                android.R.drawable.ic_lock_silent_mode,
                getString(R.string.action_stop_sound),
                serviceActionPendingIntent(ACTION_STOP_SOUND, 101),
            )
        }

        when (state.status) {
            TimerRunStatus.RUNNING -> {
                builder.addAction(
                    android.R.drawable.ic_media_pause,
                    getString(R.string.action_pause),
                    serviceActionPendingIntent(ACTION_TOGGLE_PLAY_PAUSE, 102),
                )
            }
            TimerRunStatus.PAUSED, TimerRunStatus.IDLE -> {
                builder.addAction(
                    android.R.drawable.ic_media_play,
                    if (state.status == TimerRunStatus.PAUSED) getString(R.string.action_resume)
                    else getString(R.string.action_start),
                    serviceActionPendingIntent(ACTION_TOGGLE_PLAY_PAUSE, 102),
                )
            }
            TimerRunStatus.AWAITING_NEXT -> {
                val nextLabel = if (state.nextPhase == TimerPhase.BREAK) {
                    getString(R.string.action_start_break)
                } else {
                    getString(R.string.action_start_work)
                }
                builder.addAction(
                    android.R.drawable.ic_media_play,
                    nextLabel,
                    serviceActionPendingIntent(ACTION_START_NEXT, 102),
                )
            }
        }

        if (state.status != TimerRunStatus.IDLE) {
            builder.addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.action_stop),
                serviceActionPendingIntent(ACTION_STOP_TIMER, 103),
            )
        }

        if (Settings.canDrawOverlays(this)) {
            builder.addAction(
                android.R.drawable.ic_menu_view,
                getString(R.string.notif_toggle_overlay),
                serviceActionPendingIntent(ACTION_TOGGLE_OVERLAY, 104),
            )
        }

        return builder.build()
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, TimerForegroundService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "focus_float_timer_live_channel"
        const val ALERT_CHANNEL_ID = "focus_float_alerts_channel"
        const val NOTIFICATION_ID = 4041
        const val STOPWATCH_GOAL_NOTIF_ID = 4042
        const val SCHEDULED_START_NOTIF_ID = 4043

        const val ACTION_START_TIMER = "com.example.action.START_TIMER"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.action.TOGGLE_PLAY_PAUSE"
        const val ACTION_START_NEXT = "com.example.action.START_NEXT"
        const val ACTION_STOP_TIMER = "com.example.action.STOP_TIMER"
        const val ACTION_STOP_SOUND = "com.example.action.STOP_SOUND"
        const val ACTION_SHOW_OVERLAY = "com.example.action.SHOW_OVERLAY"
        const val ACTION_HIDE_OVERLAY = "com.example.action.HIDE_OVERLAY"
        const val ACTION_TOGGLE_OVERLAY = "com.example.action.TOGGLE_OVERLAY"
        const val ACTION_REFRESH_NOTIFICATION = "com.example.action.REFRESH_NOTIFICATION"
        const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        const val EXTRA_SHOW_OVERLAY = "extra_show_overlay"

        fun formatTime(totalSeconds: Int): String {
            val safe = totalSeconds.coerceAtLeast(0)
            val hours = safe / 3600
            val mins = (safe % 3600) / 60
            val secs = safe % 60
            return if (hours > 0) {
                String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
            } else {
                String.format(Locale.US, "%02d:%02d", mins, secs)
            }
        }

        fun formatMinutesBrief(minutes: Int): String {
            val safe = minutes.coerceAtLeast(0)
            val h = safe / 60
            val m = safe % 60
            return when {
                h > 0 && m > 0 -> "${h}ч ${m}м"
                h > 0 -> "${h}ч"
                else -> "${m}м"
            }
        }

        fun sendAction(context: Context, action: String, showOverlay: Boolean = false) {
            val intent = Intent(context, TimerForegroundService::class.java).apply {
                this.action = action
                putExtra(EXTRA_SHOW_OVERLAY, showOverlay)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
