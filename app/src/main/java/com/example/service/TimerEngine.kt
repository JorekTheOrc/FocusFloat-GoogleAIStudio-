package com.example.service

import android.os.SystemClock
import androidx.compose.runtime.Immutable
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.model.IntervalType
import com.example.data.model.SessionPurpose
import com.example.data.model.SessionStatus
import com.example.data.model.SessionTimingMode
import com.example.data.repository.AppSettings
import com.example.data.repository.FocusRepository
import com.example.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

enum class TimerPhase {
    WORK,
    BREAK,
}

enum class TimerRunStatus {
    IDLE,
    RUNNING,
    PAUSED,
    AWAITING_NEXT,
}

@Immutable
data class TimerState(
    val phase: TimerPhase = TimerPhase.WORK,
    val status: TimerRunStatus = TimerRunStatus.IDLE,
    val timingMode: SessionTimingMode = SessionTimingMode.TIMER,
    val stopwatchAlertMinutes: Int = 30,
    val stopwatchAlertFired: Boolean = false,
    val workTitle: String = "Фокус-сессия",
    val breakTitle: String = "Перерыв",
    val workPurpose: SessionPurpose = SessionPurpose.PRODUCTIVE,
    val sessionDescription: String = "",
    val sessionTags: List<String> = emptyList(),
    val workDurationSec: Int = 15 * 60,
    val breakDurationSec: Int = 5 * 60,
    val breakEnabled: Boolean = false,
    val remainingSec: Int = 15 * 60,
    val totalPhaseSec: Int = 15 * 60,
    val elapsedActiveSec: Int = 0,
    val sessionStartMillis: Long = 0L,
    val isSoundPlaying: Boolean = false,
    val isOverlayVisible: Boolean = false,
    val isOverlayAutoHiddenStandby: Boolean = false,
    val completedWorkCount: Int = 0,
    val nonWorkSinceMillis: Long = 0L,
) {
    val isStopwatch: Boolean
        get() = timingMode == SessionTimingMode.STOPWATCH

    val activeTitle: String
        get() = if (isStopwatch || phase == TimerPhase.WORK) workTitle else breakTitle

    val nextPhase: TimerPhase
        get() = if (phase == TimerPhase.WORK) TimerPhase.BREAK else TimerPhase.WORK

    val displaySeconds: Int
        get() = if (isStopwatch) elapsedActiveSec else remainingSec

    val progress: Float
        get() = if (isStopwatch) {
            val targetSec = stopwatchAlertMinutes * 60
            when {
                status == TimerRunStatus.IDLE -> 0f
                targetSec > 0 -> (elapsedActiveSec.toFloat() / targetSec.toFloat()).coerceIn(0f, 1f)
                else -> ((elapsedActiveSec % 60) / 60f).coerceIn(0.05f, 1f)
            }
        } else {
            if (totalPhaseSec <= 0) 0f else (1f - remainingSec.toFloat() / totalPhaseSec).coerceIn(0f, 1f)
        }
}

interface ClockProvider {
    fun elapsedRealtimeMs(): Long
    fun currentTimeMs(): Long
}

object SystemClockProvider : ClockProvider {
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()
    override fun currentTimeMs(): Long = System.currentTimeMillis()
}

class TimerEngine(
    private val focusRepository: FocusRepository,
    private val settingsRepository: SettingsRepository,
    private val soundAlertManager: SoundAlertManager,
    private val clock: ClockProvider = SystemClockProvider,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private var currentSettings: AppSettings = AppSettings()
    private var tickerJob: Job? = null
    private var segmentStartRealtimeMs: Long = 0L
    private var accumulatedActiveMsBeforeSegment: Long = 0L
    private var lastNonWorkSinceMs: Long = 0L
    private var pausedSessionTitle: String? = null
    private var hasSeededNonWorkTimestamp = false

    init {
        scope.launch {
            focusRepository.ensureDefaultPresetsSeeded()
        }
        scope.launch {
            if (_state.value.status == TimerRunStatus.IDLE && !_state.value.isOverlayVisible) {
                settingsRepository.resetSessionDraftToDefaults()
            }
            settingsRepository.settings.collect { settings ->
                currentSettings = settings
                if (!hasSeededNonWorkTimestamp) {
                    hasSeededNonWorkTimestamp = true
                    val nowMs = clock.currentTimeMs()
                    val persistedTs = settings.lastNonWorkSinceMillis
                    val initialIdleTs = if (
                        persistedTs > 0L &&
                        persistedTs <= nowMs &&
                        isSameCalendarDay(persistedTs, nowMs)
                    ) {
                        persistedTs
                    } else {
                        nowMs
                    }
                    if (lastNonWorkSinceMs == 0L && _state.value.status != TimerRunStatus.RUNNING) {
                        lastNonWorkSinceMs = initialIdleTs
                        if (initialIdleTs != persistedTs) {
                            scope.launch { settingsRepository.setLastNonWorkSince(initialIdleTs) }
                        }
                    }
                }
                _state.update { current ->
                    val workSec = settings.workDurationMinutes * 60
                    val breakSec = settings.breakDurationMinutes * 60
                    val nextBreakEnabled = settings.breakEnabled
                    val targetSec = settings.stopwatchAlertMinutes * 60
                    if (current.status == TimerRunStatus.IDLE) {
                        val isSw = settings.timingMode == SessionTimingMode.STOPWATCH
                        val effectivePhase = if (isSw || !nextBreakEnabled) TimerPhase.WORK else current.phase
                        val phaseSec = when {
                            isSw -> targetSec
                            effectivePhase == TimerPhase.WORK -> workSec
                            else -> breakSec
                        }
                        current.copy(
                            phase = effectivePhase,
                            timingMode = settings.timingMode,
                            stopwatchAlertMinutes = settings.stopwatchAlertMinutes,
                            stopwatchAlertFired = false,
                            workTitle = settings.workTitle,
                            breakTitle = settings.breakTitle,
                            workPurpose = settings.workPurpose,
                            sessionDescription = settings.sessionDescription,
                            sessionTags = settings.sessionTags,
                            workDurationSec = workSec,
                            breakDurationSec = breakSec,
                            breakEnabled = nextBreakEnabled,
                            totalPhaseSec = phaseSec,
                            remainingSec = if (isSw) 0 else phaseSec,
                            elapsedActiveSec = 0,
                            nonWorkSinceMillis = lastNonWorkSinceMs,
                        )
                    } else {
                        val keepFired = current.stopwatchAlertFired &&
                            settings.stopwatchAlertMinutes > 0 &&
                            current.elapsedActiveSec >= targetSec
                        current.copy(
                            stopwatchAlertMinutes = settings.stopwatchAlertMinutes,
                            stopwatchAlertFired = keepFired,
                            workTitle = settings.workTitle,
                            breakTitle = settings.breakTitle,
                            workPurpose = settings.workPurpose,
                            sessionDescription = settings.sessionDescription,
                            sessionTags = settings.sessionTags,
                            workDurationSec = workSec,
                            breakDurationSec = breakSec,
                            breakEnabled = nextBreakEnabled,
                            totalPhaseSec = if (current.isStopwatch) targetSec else current.totalPhaseSec,
                            nonWorkSinceMillis = lastNonWorkSinceMs,
                        )
                    }
                }
            }
        }
        scope.launch {
            soundAlertManager.isPlaying.collect { playing ->
                _state.update { it.copy(isSoundPlaying = playing) }
            }
        }
    }

    fun setTimingMode(mode: SessionTimingMode) {
        val current = _state.value
        if (current.timingMode == mode) return
        if (current.status != TimerRunStatus.IDLE) {
            stopAndReset()
        }
        currentSettings = currentSettings.copy(timingMode = mode)
        scope.launch {
            settingsRepository.setTimingMode(mode)
        }
        val latest = _state.value
        val isSw = mode == SessionTimingMode.STOPWATCH
        val nextSec = if (isSw) latest.stopwatchAlertMinutes * 60 else latest.workDurationSec
        _state.update {
            it.copy(
                timingMode = mode,
                phase = TimerPhase.WORK,
                status = TimerRunStatus.IDLE,
                stopwatchAlertFired = false,
                totalPhaseSec = nextSec,
                remainingSec = if (isSw) 0 else nextSec,
                elapsedActiveSec = 0,
                sessionStartMillis = 0L,
            )
        }
    }

    fun setStopwatchAlertMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(0, 720)
        currentSettings = currentSettings.copy(stopwatchAlertMinutes = clamped)
        scope.launch {
            settingsRepository.setStopwatchAlertMinutes(clamped)
        }
        _state.update { current ->
            val targetSec = clamped * 60
            val stillFired = current.stopwatchAlertFired && targetSec > 0 && current.elapsedActiveSec >= targetSec
            current.copy(
                stopwatchAlertMinutes = clamped,
                stopwatchAlertFired = stillFired,
                totalPhaseSec = if (current.isStopwatch) targetSec else current.totalPhaseSec,
            )
        }
    }

    fun startOrResume() {
        soundAlertManager.stop()
        val snapshot = _state.value
        when (snapshot.status) {
            TimerRunStatus.IDLE -> {
                if (snapshot.isStopwatch) {
                    startNewPhaseRun(TimerPhase.WORK, snapshot.stopwatchAlertMinutes * 60)
                } else {
                    val totalSec = if (snapshot.phase == TimerPhase.WORK) {
                        snapshot.workDurationSec
                    } else {
                        snapshot.breakDurationSec
                    }
                    startNewPhaseRun(snapshot.phase, totalSec)
                }
            }
            TimerRunStatus.PAUSED -> {
                resumeCurrentPhase()
            }
            TimerRunStatus.AWAITING_NEXT -> {
                val next = snapshot.nextPhase
                val totalSec = if (next == TimerPhase.WORK) {
                    snapshot.workDurationSec
                } else {
                    snapshot.breakDurationSec
                }
                startNewPhaseRun(next, totalSec)
            }
            TimerRunStatus.RUNNING -> Unit
        }
    }

    fun pause() {
        val snapshot = _state.value
        if (snapshot.status != TimerRunStatus.RUNNING) return

        val nowElapsed = clock.elapsedRealtimeMs()
        accumulatedActiveMsBeforeSegment += (nowElapsed - segmentStartRealtimeMs).coerceAtLeast(0L)
        tickerJob?.cancel()
        tickerJob = null

        val elapsedSec = (accumulatedActiveMsBeforeSegment / 1000L).toInt()
        val remaining = if (snapshot.isStopwatch) {
            0
        } else {
            (snapshot.totalPhaseSec - elapsedSec).coerceAtLeast(0)
        }

        pausedSessionTitle = snapshot.activeTitle
        markNonWorkSince(clock.currentTimeMs())

        _state.update {
            it.copy(
                status = TimerRunStatus.PAUSED,
                elapsedActiveSec = elapsedSec,
                remainingSec = remaining,
            )
        }
    }

    fun togglePlayPause() {
        val snapshot = _state.value
        if (snapshot.isSoundPlaying) {
            soundAlertManager.stop()
            return
        }
        when (snapshot.status) {
            TimerRunStatus.RUNNING -> pause()
            TimerRunStatus.IDLE, TimerRunStatus.PAUSED, TimerRunStatus.AWAITING_NEXT -> startOrResume()
        }
    }

    fun stopAndReset() {
        soundAlertManager.stop()
        tickerJob?.cancel()
        tickerJob = null

        val snapshot = _state.value
        if (snapshot.status == TimerRunStatus.RUNNING || snapshot.status == TimerRunStatus.PAUSED) {
            val activeSec = computeActiveElapsedSec(snapshot)
            if (activeSec >= MIN_LOGGABLE_SESSION_SEC) {
                val planned = if (snapshot.isStopwatch) {
                    (snapshot.stopwatchAlertMinutes * 60).takeIf { it > 0 } ?: activeSec
                } else {
                    snapshot.totalPhaseSec
                }
                val actual = if (snapshot.isStopwatch) activeSec else activeSec.coerceAtMost(snapshot.totalPhaseSec)
                logSession(
                    title = snapshot.activeTitle,
                    description = snapshot.sessionDescription,
                    tags = snapshot.sessionTags,
                    phase = if (snapshot.isStopwatch) TimerPhase.WORK else snapshot.phase,
                    purpose = if (snapshot.isStopwatch || snapshot.phase == TimerPhase.WORK) {
                        snapshot.workPurpose
                    } else {
                        SessionPurpose.RESTFUL
                    },
                    plannedSec = planned,
                    actualSec = actual,
                    startMillis = snapshot.sessionStartMillis,
                    status = SessionStatus.COMPLETED,
                )
            }
            pausedSessionTitle = null
            if (snapshot.status == TimerRunStatus.RUNNING || lastNonWorkSinceMs == 0L) {
                markNonWorkSince(clock.currentTimeMs())
            }
        }

        accumulatedActiveMsBeforeSegment = 0L
        val phaseSec = when {
            snapshot.isStopwatch -> snapshot.stopwatchAlertMinutes * 60
            snapshot.phase == TimerPhase.WORK -> snapshot.workDurationSec
            else -> snapshot.breakDurationSec
        }
        _state.update {
            it.copy(
                phase = if (snapshot.isStopwatch) TimerPhase.WORK else it.phase,
                status = TimerRunStatus.IDLE,
                stopwatchAlertFired = false,
                remainingSec = if (snapshot.isStopwatch) 0 else phaseSec,
                totalPhaseSec = phaseSec,
                elapsedActiveSec = 0,
                sessionStartMillis = 0L,
            )
        }
    }

    fun switchPhase(targetPhase: TimerPhase) {
        val snapshot = _state.value
        if (snapshot.isStopwatch && targetPhase == TimerPhase.BREAK) return
        if (targetPhase == TimerPhase.BREAK && !snapshot.breakEnabled) {
            return
        }
        soundAlertManager.stop()
        tickerJob?.cancel()
        tickerJob = null

        if (snapshot.status == TimerRunStatus.RUNNING || snapshot.status == TimerRunStatus.PAUSED) {
            val activeSec = computeActiveElapsedSec(snapshot)
            if (activeSec >= MIN_LOGGABLE_SESSION_SEC) {
                logSession(
                    title = snapshot.activeTitle,
                    description = snapshot.sessionDescription,
                    tags = snapshot.sessionTags,
                    phase = snapshot.phase,
                    purpose = if (snapshot.phase == TimerPhase.WORK) snapshot.workPurpose else SessionPurpose.RESTFUL,
                    plannedSec = snapshot.totalPhaseSec,
                    actualSec = activeSec.coerceAtMost(snapshot.totalPhaseSec),
                    startMillis = snapshot.sessionStartMillis,
                    status = SessionStatus.COMPLETED,
                )
            }
            pausedSessionTitle = null
            if (snapshot.status == TimerRunStatus.RUNNING || lastNonWorkSinceMs == 0L) {
                markNonWorkSince(clock.currentTimeMs())
            }
        }

        accumulatedActiveMsBeforeSegment = 0L
        val nextSec = if (targetPhase == TimerPhase.WORK) {
            snapshot.workDurationSec
        } else {
            snapshot.breakDurationSec
        }
        _state.update {
            it.copy(
                phase = targetPhase,
                status = TimerRunStatus.IDLE,
                remainingSec = nextSec,
                totalPhaseSec = nextSec,
                elapsedActiveSec = 0,
                sessionStartMillis = 0L,
            )
        }
    }

    fun skipToNextPhase() {
        val snapshot = _state.value
        if (!snapshot.breakEnabled) {
            stopAndReset()
            return
        }
        switchPhase(snapshot.nextPhase)
    }

    fun extendCurrentPhase(additionalMinutes: Int = 5) {
        val snapshot = _state.value
        if (snapshot.isStopwatch) {
            setStopwatchAlertMinutes((snapshot.stopwatchAlertMinutes + additionalMinutes).coerceIn(0, 720))
            return
        }
        val addSec = (additionalMinutes.coerceAtLeast(1)) * 60
        val maxTotalSec = 240 * 60

        when (snapshot.status) {
            TimerRunStatus.RUNNING -> {
                val activeSec = computeActiveElapsedSec(snapshot)
                val newTotal = (snapshot.totalPhaseSec + addSec).coerceAtMost(maxTotalSec)
                val newRemaining = (newTotal - activeSec).coerceAtLeast(0)
                _state.update {
                    it.copy(
                        totalPhaseSec = newTotal,
                        remainingSec = newRemaining,
                        elapsedActiveSec = activeSec,
                    )
                }
            }
            TimerRunStatus.PAUSED -> {
                val newTotal = (snapshot.totalPhaseSec + addSec).coerceAtMost(maxTotalSec)
                val newRemaining = (newTotal - snapshot.elapsedActiveSec).coerceAtLeast(0)
                _state.update {
                    it.copy(
                        totalPhaseSec = newTotal,
                        remainingSec = newRemaining,
                    )
                }
            }
            TimerRunStatus.AWAITING_NEXT -> {
                soundAlertManager.stop()
                tickerJob?.cancel()
                val startMs = clock.currentTimeMs()
                flushIdleIfNeeded(startMs)
                accumulatedActiveMsBeforeSegment = 0L
                segmentStartRealtimeMs = clock.elapsedRealtimeMs()
                _state.update {
                    it.copy(
                        status = TimerRunStatus.RUNNING,
                        totalPhaseSec = addSec,
                        remainingSec = addSec,
                        elapsedActiveSec = 0,
                        sessionStartMillis = startMs,
                    )
                }
                launchTicker()
            }
            TimerRunStatus.IDLE -> Unit
        }
    }

    fun adjustTimeMinutes(deltaMinutes: Int) {
        if (deltaMinutes == 0) return
        val snapshot = _state.value
        if (snapshot.isStopwatch) {
            setStopwatchAlertMinutes((snapshot.stopwatchAlertMinutes + deltaMinutes).coerceIn(0, 720))
            return
        }

        when (snapshot.status) {
            TimerRunStatus.IDLE -> {
                val isWork = snapshot.phase == TimerPhase.WORK
                val currentWorkMin = (snapshot.workDurationSec / 60).coerceIn(1, 180)
                val currentBreakMin = (snapshot.breakDurationSec / 60).coerceIn(1, 90)
                val nextWorkMin = if (isWork) {
                    computeAdjustedIdleMinutes(currentWorkMin, deltaMinutes, isWork = true)
                } else {
                    currentWorkMin
                }
                val nextBreakMin = if (!isWork) {
                    computeAdjustedIdleMinutes(currentBreakMin, deltaMinutes, isWork = false)
                } else {
                    currentBreakMin
                }
                val nextWorkSec = nextWorkMin * 60
                val nextBreakSec = nextBreakMin * 60
                val nextPhaseSec = if (isWork) nextWorkSec else nextBreakSec

                _state.update {
                    it.copy(
                        workDurationSec = nextWorkSec,
                        breakDurationSec = nextBreakSec,
                        totalPhaseSec = nextPhaseSec,
                        remainingSec = nextPhaseSec,
                    )
                }

                scope.launch {
                    settingsRepository.setIntervalConfiguration(
                        workMinutes = nextWorkMin,
                        breakMinutes = nextBreakMin,
                        workTitle = snapshot.workTitle,
                        breakTitle = snapshot.breakTitle,
                    )
                }
            }
            TimerRunStatus.RUNNING -> {
                val activeSec = computeActiveElapsedSec(snapshot)
                val adjusted = computeAdjustedActiveBounds(
                    totalPhaseSec = snapshot.totalPhaseSec,
                    elapsedActiveSec = activeSec,
                    deltaMinutes = deltaMinutes,
                )
                _state.update {
                    it.copy(
                        totalPhaseSec = adjusted.totalSec,
                        remainingSec = adjusted.remainingSec,
                        elapsedActiveSec = activeSec,
                    )
                }
            }
            TimerRunStatus.PAUSED -> {
                val adjusted = computeAdjustedActiveBounds(
                    totalPhaseSec = snapshot.totalPhaseSec,
                    elapsedActiveSec = snapshot.elapsedActiveSec,
                    deltaMinutes = deltaMinutes,
                )
                _state.update {
                    it.copy(
                        totalPhaseSec = adjusted.totalSec,
                        remainingSec = adjusted.remainingSec,
                    )
                }
            }
            TimerRunStatus.AWAITING_NEXT -> {
                if (deltaMinutes > 0) {
                    extendCurrentPhase(deltaMinutes)
                }
            }
        }
    }

    fun applyPreset(preset: PresetEntity, startImmediately: Boolean = true) {
        applySessionSetup(
            workTitle = preset.title,
            workMinutes = preset.workMinutes,
            breakMinutes = preset.breakMinutes,
            breakEnabled = preset.breakEnabled,
            breakTitle = preset.breakTitle,
            description = preset.description,
            tags = preset.tags,
            workPurpose = preset.purpose,
            preserveExistingNotesIfEmpty = true,
            startImmediately = startImmediately,
        )
    }

    fun applySessionSetup(
        workTitle: String,
        workMinutes: Int,
        breakMinutes: Int,
        breakEnabled: Boolean = _state.value.breakEnabled,
        breakTitle: String,
        description: String,
        tags: List<String>,
        workPurpose: SessionPurpose = _state.value.workPurpose,
        preserveExistingNotesIfEmpty: Boolean = false,
        startImmediately: Boolean = true,
    ) {
        soundAlertManager.stop()
        tickerJob?.cancel()
        tickerJob = null

        val snapshot = _state.value
        if (snapshot.status == TimerRunStatus.RUNNING || snapshot.status == TimerRunStatus.PAUSED) {
            val activeSec = computeActiveElapsedSec(snapshot)
            if (activeSec >= MIN_LOGGABLE_SESSION_SEC) {
                logSession(
                    title = snapshot.activeTitle,
                    description = snapshot.sessionDescription,
                    tags = snapshot.sessionTags,
                    phase = snapshot.phase,
                    purpose = if (snapshot.phase == TimerPhase.WORK) snapshot.workPurpose else SessionPurpose.RESTFUL,
                    plannedSec = snapshot.totalPhaseSec,
                    actualSec = activeSec.coerceAtMost(snapshot.totalPhaseSec),
                    startMillis = snapshot.sessionStartMillis,
                    status = SessionStatus.COMPLETED,
                )
            }
            pausedSessionTitle = null
            if (snapshot.status == TimerRunStatus.RUNNING || lastNonWorkSinceMs == 0L) {
                markNonWorkSince(clock.currentTimeMs())
            }
        }

        val workSec = workMinutes.coerceIn(1, 180) * 60
        val breakSec = breakMinutes.coerceIn(1, 90) * 60
        val useNewNotes = !preserveExistingNotesIfEmpty || description.isNotBlank() || tags.isNotEmpty()
        val finalDesc = if (useNewNotes) description else snapshot.sessionDescription
        val finalTags = if (useNewNotes) tags else snapshot.sessionTags

        scope.launch {
            settingsRepository.setIntervalConfiguration(
                workMinutes = workMinutes,
                breakMinutes = breakMinutes,
                workTitle = workTitle,
                breakTitle = breakTitle,
                breakEnabled = breakEnabled,
                workPurpose = workPurpose,
            )
            if (useNewNotes) {
                settingsRepository.setSessionNotes(finalDesc, finalTags)
            }
        }

        accumulatedActiveMsBeforeSegment = 0L
        _state.update {
            it.copy(
                phase = TimerPhase.WORK,
                status = TimerRunStatus.IDLE,
                workTitle = workTitle,
                breakTitle = breakTitle,
                workPurpose = workPurpose,
                sessionDescription = finalDesc,
                sessionTags = finalTags,
                workDurationSec = workSec,
                breakDurationSec = breakSec,
                breakEnabled = breakEnabled,
                totalPhaseSec = workSec,
                remainingSec = workSec,
                elapsedActiveSec = 0,
                sessionStartMillis = 0L,
            )
        }

        if (startImmediately) {
            startNewPhaseRun(TimerPhase.WORK, workSec)
        }
    }

    fun startScheduledSession(
        title: String,
        description: String,
        tags: List<String>,
        purpose: SessionPurpose,
        timingMode: SessionTimingMode,
        workMinutes: Int,
        stopwatchAlertMinutes: Int,
        breakMinutes: Int,
        breakEnabled: Boolean,
    ) {
        soundAlertManager.stop()
        tickerJob?.cancel()
        tickerJob = null

        val snapshot = _state.value
        if (snapshot.status == TimerRunStatus.RUNNING || snapshot.status == TimerRunStatus.PAUSED) {
            val activeSec = computeActiveElapsedSec(snapshot)
            if (activeSec >= MIN_LOGGABLE_SESSION_SEC) {
                val planned = if (snapshot.isStopwatch) {
                    (snapshot.stopwatchAlertMinutes * 60).takeIf { it > 0 } ?: activeSec
                } else {
                    snapshot.totalPhaseSec
                }
                val actual = if (snapshot.isStopwatch) activeSec else activeSec.coerceAtMost(snapshot.totalPhaseSec)
                logSession(
                    title = snapshot.activeTitle,
                    description = snapshot.sessionDescription,
                    tags = snapshot.sessionTags,
                    phase = if (snapshot.isStopwatch) TimerPhase.WORK else snapshot.phase,
                    purpose = if (snapshot.isStopwatch || snapshot.phase == TimerPhase.WORK) {
                        snapshot.workPurpose
                    } else {
                        SessionPurpose.RESTFUL
                    },
                    plannedSec = planned,
                    actualSec = actual,
                    startMillis = snapshot.sessionStartMillis,
                    status = SessionStatus.COMPLETED,
                )
            }
            pausedSessionTitle = null
        }

        val clampedWork = workMinutes.coerceIn(1, 180)
        val clampedBreak = breakMinutes.coerceIn(1, 90)
        val clampedAlert = stopwatchAlertMinutes.coerceIn(0, 720)
        val isSw = timingMode == SessionTimingMode.STOPWATCH
        val workSec = clampedWork * 60
        val breakSec = clampedBreak * 60
        val targetSec = if (isSw) clampedAlert * 60 else workSec

        currentSettings = currentSettings.copy(
            timingMode = timingMode,
            stopwatchAlertMinutes = clampedAlert,
            workDurationMinutes = clampedWork,
            breakDurationMinutes = clampedBreak,
            breakEnabled = breakEnabled,
            workTitle = title.trim().ifEmpty { currentSettings.workTitle },
            workPurpose = purpose,
            sessionDescription = description.trim(),
            sessionTags = tags,
        )

        scope.launch {
            settingsRepository.setIntervalConfiguration(
                workMinutes = clampedWork,
                breakMinutes = clampedBreak,
                workTitle = title.trim().ifEmpty { snapshot.workTitle },
                breakTitle = snapshot.breakTitle,
                breakEnabled = breakEnabled,
                workPurpose = purpose,
                timingMode = timingMode,
                stopwatchAlertMinutes = clampedAlert,
            )
            settingsRepository.setSessionNotes(description, tags)
        }

        accumulatedActiveMsBeforeSegment = 0L
        _state.update {
            it.copy(
                phase = TimerPhase.WORK,
                status = TimerRunStatus.IDLE,
                timingMode = timingMode,
                stopwatchAlertMinutes = clampedAlert,
                stopwatchAlertFired = false,
                workTitle = title.trim().ifEmpty { it.workTitle },
                workPurpose = purpose,
                sessionDescription = description.trim(),
                sessionTags = tags,
                workDurationSec = workSec,
                breakDurationSec = breakSec,
                breakEnabled = breakEnabled,
                totalPhaseSec = targetSec,
                remainingSec = if (isSw) 0 else workSec,
                elapsedActiveSec = 0,
                sessionStartMillis = 0L,
            )
        }
        startNewPhaseRun(TimerPhase.WORK, targetSec)
    }

    fun stopSoundOnly() {
        soundAlertManager.stop()
    }

    fun setOverlayVisible(visible: Boolean, autoHiddenStandby: Boolean = false) {
        _state.update {
            it.copy(
                isOverlayVisible = visible,
                isOverlayAutoHiddenStandby = autoHiddenStandby,
            )
        }
    }

    private fun startNewPhaseRun(phase: TimerPhase, totalSec: Int) {
        tickerJob?.cancel()
        val startMs = clock.currentTimeMs()
        flushIdleIfNeeded(startMs)
        pausedSessionTitle = null

        accumulatedActiveMsBeforeSegment = 0L
        segmentStartRealtimeMs = clock.elapsedRealtimeMs()

        val isSw = _state.value.isStopwatch
        _state.update {
            it.copy(
                phase = if (isSw) TimerPhase.WORK else phase,
                status = TimerRunStatus.RUNNING,
                stopwatchAlertFired = false,
                totalPhaseSec = totalSec,
                remainingSec = if (isSw) 0 else totalSec,
                elapsedActiveSec = 0,
                sessionStartMillis = startMs,
            )
        }
        launchTicker()
    }

    private fun resumeCurrentPhase() {
        tickerJob?.cancel()
        val pauseNote = pausedSessionTitle?.let { settingsRepository.pausedIdleDescription(it) } ?: ""
        flushIdleIfNeeded(clock.currentTimeMs(), description = pauseNote)
        pausedSessionTitle = null
        segmentStartRealtimeMs = clock.elapsedRealtimeMs()
        _state.update { it.copy(status = TimerRunStatus.RUNNING) }
        launchTicker()
    }

    private fun launchTicker() {
        tickerJob = scope.launch {
            while (isActive) {
                delay(250L)
                val snapshot = _state.value
                if (snapshot.status != TimerRunStatus.RUNNING) break

                val activeSec = computeActiveElapsedSec(snapshot)
                if (snapshot.isStopwatch) {
                    val targetSec = snapshot.stopwatchAlertMinutes * 60
                    val hitTargetNow = targetSec > 0 && !snapshot.stopwatchAlertFired && activeSec >= targetSec
                    if (hitTargetNow) {
                        _state.update {
                            it.copy(
                                elapsedActiveSec = activeSec,
                                remainingSec = 0,
                                stopwatchAlertFired = true,
                            )
                        }
                        soundAlertManager.startCrescendo(currentSettings, manualDismiss = false)
                    } else if (activeSec != snapshot.elapsedActiveSec) {
                        _state.update {
                            it.copy(
                                elapsedActiveSec = activeSec,
                                remainingSec = 0,
                            )
                        }
                    }
                } else {
                    val remaining = (snapshot.totalPhaseSec - activeSec).coerceAtLeast(0)

                    if (remaining <= 0) {
                        onPhaseCompleted(snapshot)
                        break
                    } else if (remaining != snapshot.remainingSec) {
                        _state.update {
                            it.copy(
                                remainingSec = remaining,
                                elapsedActiveSec = activeSec,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun onPhaseCompleted(snapshot: TimerState) {
        tickerJob?.cancel()
        tickerJob = null
        accumulatedActiveMsBeforeSegment = 0L

        val completedAtMs = clock.currentTimeMs()
        logSession(
            title = snapshot.activeTitle,
            description = snapshot.sessionDescription,
            tags = snapshot.sessionTags,
            phase = snapshot.phase,
            purpose = if (snapshot.phase == TimerPhase.WORK) snapshot.workPurpose else SessionPurpose.RESTFUL,
            plannedSec = snapshot.totalPhaseSec,
            actualSec = snapshot.totalPhaseSec,
            startMillis = snapshot.sessionStartMillis,
            status = SessionStatus.COMPLETED,
        )
        pausedSessionTitle = null
        markNonWorkSince(completedAtMs)

        val updatedCompletedWork = if (snapshot.phase == TimerPhase.WORK) {
            snapshot.completedWorkCount + 1
        } else {
            snapshot.completedWorkCount
        }

        if (snapshot.phase == TimerPhase.WORK && !snapshot.breakEnabled) {
            // Without break: immediately return to ready/idle (counting idle time) and alert until manually dismissed
            _state.update {
                it.copy(
                    phase = TimerPhase.WORK,
                    status = TimerRunStatus.IDLE,
                    completedWorkCount = updatedCompletedWork,
                    remainingSec = snapshot.workDurationSec,
                    totalPhaseSec = snapshot.workDurationSec,
                    elapsedActiveSec = 0,
                    sessionStartMillis = 0L,
                )
            }
            soundAlertManager.startCrescendo(currentSettings, manualDismiss = true)
            return
        }

        _state.update {
            it.copy(
                completedWorkCount = updatedCompletedWork,
                remainingSec = 0,
                elapsedActiveSec = snapshot.totalPhaseSec,
            )
        }

        soundAlertManager.startCrescendo(currentSettings, manualDismiss = false)

        val shouldAutoStartNext = when (snapshot.phase) {
            TimerPhase.WORK -> currentSettings.autoStartBreakAfterWork
            TimerPhase.BREAK -> currentSettings.autoStartWorkAfterBreak
        }

        if (shouldAutoStartNext) {
            val next = snapshot.nextPhase
            val nextSec = if (next == TimerPhase.WORK) {
                snapshot.workDurationSec
            } else {
                snapshot.breakDurationSec
            }
            startNewPhaseRun(next, nextSec)
        } else {
            _state.update { it.copy(status = TimerRunStatus.AWAITING_NEXT) }
        }
    }

    private fun flushIdleIfNeeded(nowMs: Long, description: String = "") {
        val gapEntry = buildIdleIntervalIfEligible(
            idleSinceMillis = lastNonWorkSinceMs,
            nowMillis = nowMs,
            idleTitle = settingsRepository.defaultIdleTitle(),
            description = description,
        )
        if (gapEntry != null) {
            scope.launch {
                focusRepository.logSession(gapEntry)
            }
        }
        clearNonWorkSince()
    }

    private fun markNonWorkSince(timestampMs: Long) {
        lastNonWorkSinceMs = timestampMs.coerceAtLeast(0L)
        _state.update { it.copy(nonWorkSinceMillis = lastNonWorkSinceMs) }
        scope.launch {
            settingsRepository.setLastNonWorkSince(lastNonWorkSinceMs)
        }
    }

    private fun clearNonWorkSince() {
        lastNonWorkSinceMs = 0L
        _state.update { it.copy(nonWorkSinceMillis = 0L) }
        scope.launch {
            settingsRepository.setLastNonWorkSince(0L)
        }
    }

    fun reconcileLiveIdleWithManualSession(manualStartMillis: Long, manualEndMillis: Long) {
        val nowMs = clock.currentTimeMs()
        val liveStart = lastNonWorkSinceMs
        if (liveStart <= 0L || _state.value.status == TimerRunStatus.RUNNING) return
        if (!isSameCalendarDay(liveStart, nowMs)) return
        if (manualEndMillis <= liveStart || manualStartMillis >= nowMs) return

        // Preserve any idle segment before manualStartMillis if >= 60s
        if (manualStartMillis > liveStart) {
            val preGap = buildIdleIntervalIfEligible(
                idleSinceMillis = liveStart,
                nowMillis = manualStartMillis,
                idleTitle = settingsRepository.defaultIdleTitle(),
            )
            if (preGap != null) {
                scope.launch { focusRepository.logSession(preGap) }
            }
        }
        val nextLiveStart = maxOf(liveStart, manualEndMillis).coerceAtMost(nowMs)
        markNonWorkSince(nextLiveStart)
    }

    private fun computeActiveElapsedSec(snapshot: TimerState): Int {
        val totalMs = if (snapshot.status == TimerRunStatus.RUNNING) {
            accumulatedActiveMsBeforeSegment + (clock.elapsedRealtimeMs() - segmentStartRealtimeMs).coerceAtLeast(0L)
        } else {
            accumulatedActiveMsBeforeSegment
        }
        return (totalMs / 1000L).toInt().coerceAtLeast(0)
    }

    private fun logSession(
        title: String,
        description: String,
        tags: List<String>,
        phase: TimerPhase,
        purpose: SessionPurpose = SessionPurpose.PRODUCTIVE,
        plannedSec: Int,
        actualSec: Int,
        startMillis: Long,
        status: SessionStatus,
    ) {
        if (actualSec < MIN_LOGGABLE_SESSION_SEC) return
        val now = clock.currentTimeMs()
        val safeStart = if (startMillis > 0L) startMillis else now - actualSec * 1000L
        val plannedEndMillis = safeStart + plannedSec.coerceAtLeast(0) * 1000L
        val isWork = phase == TimerPhase.WORK
        scope.launch {
            focusRepository.logSession(
                SessionHistoryEntity(
                    title = title,
                    // Break entries never copy work description or tags so tag stats reflect pure focus work
                    description = if (isWork) description.trim() else "",
                    tags = if (isWork) tags else emptyList(),
                    type = if (isWork) IntervalType.WORK else IntervalType.BREAK,
                    purpose = if (isWork) purpose else SessionPurpose.RESTFUL,
                    plannedDurationSec = plannedSec,
                    actualDurationSec = actualSec,
                    startTimeMillis = safeStart,
                    endTimeMillis = now,
                    status = status,
                    plannedEndTimeMillis = plannedEndMillis,
                )
            )
        }
    }

    data class AdjustedTimerBounds(
        val totalSec: Int,
        val remainingSec: Int,
    )

    companion object {
        const val MIN_LOGGABLE_SESSION_SEC = 60
        const val MIN_PASSIVE_BREAK_MS = 60_000L

        fun computeAdjustedIdleMinutes(
            currentMinutes: Int,
            deltaMinutes: Int,
            isWork: Boolean,
        ): Int {
            val maxMinutes = if (isWork) 180 else 90
            return (currentMinutes + deltaMinutes).coerceIn(1, maxMinutes)
        }

        fun computeAdjustedActiveBounds(
            totalPhaseSec: Int,
            elapsedActiveSec: Int,
            deltaMinutes: Int,
            maxTotalSec: Int = 240 * 60,
            minRemainingSec: Int = 60,
        ): AdjustedTimerBounds {
            val safeElapsed = elapsedActiveSec.coerceAtLeast(0)
            val currentRemaining = (totalPhaseSec - safeElapsed).coerceAtLeast(0)
            val deltaSec = deltaMinutes * 60
            val newRemaining = if (deltaSec >= 0) {
                (currentRemaining + deltaSec).coerceAtMost((maxTotalSec - safeElapsed).coerceAtLeast(0))
            } else {
                val floorRemaining = minOf(currentRemaining, minRemainingSec)
                (currentRemaining + deltaSec).coerceAtLeast(floorRemaining)
            }
            val newTotal = (safeElapsed + newRemaining).coerceAtLeast(safeElapsed).coerceAtMost(maxTotalSec)
            return AdjustedTimerBounds(totalSec = newTotal, remainingSec = newRemaining)
        }

        fun isSameCalendarDay(firstMillis: Long, secondMillis: Long): Boolean {
            if (firstMillis <= 0L || secondMillis <= 0L) return false
            val c1 = Calendar.getInstance().apply { timeInMillis = firstMillis }
            val c2 = Calendar.getInstance().apply { timeInMillis = secondMillis }
            return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
                c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
        }

        fun buildIdleIntervalIfEligible(
            idleSinceMillis: Long,
            nowMillis: Long,
            idleTitle: String = "Простой",
            description: String = "",
        ): SessionHistoryEntity? {
            if (idleSinceMillis <= 0L || nowMillis <= idleSinceMillis) return null
            if (!isSameCalendarDay(idleSinceMillis, nowMillis)) return null
            val gapMs = nowMillis - idleSinceMillis
            if (gapMs < MIN_PASSIVE_BREAK_MS) return null
            val gapSec = (gapMs / 1000L).toInt().coerceAtLeast(60)
            return SessionHistoryEntity(
                title = idleTitle.trim().ifEmpty { "Простой" },
                description = description.trim(),
                tags = emptyList(),
                type = IntervalType.IDLE,
                purpose = SessionPurpose.RESTFUL,
                plannedDurationSec = gapSec,
                actualDurationSec = gapSec,
                startTimeMillis = idleSinceMillis,
                endTimeMillis = nowMillis,
                status = SessionStatus.COMPLETED,
                plannedEndTimeMillis = nowMillis,
            )
        }
    }
}
