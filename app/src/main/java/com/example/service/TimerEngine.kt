package com.example.service

import android.os.SystemClock
import androidx.compose.runtime.Immutable
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.model.IntervalType
import com.example.data.model.SessionStatus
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
    val workTitle: String = "Focus Session",
    val breakTitle: String = "Перерыв",
    val sessionDescription: String = "",
    val sessionTags: List<String> = emptyList(),
    val workDurationSec: Int = 25 * 60,
    val breakDurationSec: Int = 5 * 60,
    val remainingSec: Int = 25 * 60,
    val totalPhaseSec: Int = 25 * 60,
    val elapsedActiveSec: Int = 0,
    val sessionStartMillis: Long = 0L,
    val isSoundPlaying: Boolean = false,
    val isOverlayVisible: Boolean = false,
    val completedWorkCount: Int = 0,
    val nonWorkSinceMillis: Long = 0L,
) {
    val activeTitle: String
        get() = if (phase == TimerPhase.WORK) workTitle else breakTitle

    val nextPhase: TimerPhase
        get() = if (phase == TimerPhase.WORK) TimerPhase.BREAK else TimerPhase.WORK

    val progress: Float
        get() = if (totalPhaseSec <= 0) 0f else (1f - remainingSec.toFloat() / totalPhaseSec).coerceIn(0f, 1f)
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
    private var hasSeededNonWorkTimestamp = false

    init {
        scope.launch {
            focusRepository.ensureDefaultPresetsSeeded()
        }
        scope.launch {
            settingsRepository.settings.collect { settings ->
                currentSettings = settings
                if (!hasSeededNonWorkTimestamp) {
                    hasSeededNonWorkTimestamp = true
                    if (lastNonWorkSinceMs == 0L && settings.lastNonWorkSinceMillis > 0L) {
                        lastNonWorkSinceMs = settings.lastNonWorkSinceMillis
                    }
                }
                _state.update { current ->
                    val workSec = settings.workDurationMinutes * 60
                    val breakSec = settings.breakDurationMinutes * 60
                    if (current.status == TimerRunStatus.IDLE) {
                        val phaseSec = if (current.phase == TimerPhase.WORK) workSec else breakSec
                        current.copy(
                            workTitle = settings.workTitle,
                            breakTitle = settings.breakTitle,
                            sessionDescription = settings.sessionDescription,
                            sessionTags = settings.sessionTags,
                            workDurationSec = workSec,
                            breakDurationSec = breakSec,
                            totalPhaseSec = phaseSec,
                            remainingSec = phaseSec,
                            nonWorkSinceMillis = lastNonWorkSinceMs,
                        )
                    } else {
                        current.copy(
                            workTitle = settings.workTitle,
                            breakTitle = settings.breakTitle,
                            sessionDescription = settings.sessionDescription,
                            sessionTags = settings.sessionTags,
                            workDurationSec = workSec,
                            breakDurationSec = breakSec,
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

    fun startOrResume() {
        soundAlertManager.stop()
        val snapshot = _state.value
        when (snapshot.status) {
            TimerRunStatus.IDLE -> {
                val totalSec = if (snapshot.phase == TimerPhase.WORK) {
                    snapshot.workDurationSec
                } else {
                    snapshot.breakDurationSec
                }
                startNewPhaseRun(snapshot.phase, totalSec)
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
        val remaining = (snapshot.totalPhaseSec - elapsedSec).coerceAtLeast(0)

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
            if (activeSec > 0) {
                logSession(
                    title = snapshot.activeTitle,
                    description = snapshot.sessionDescription,
                    tags = snapshot.sessionTags,
                    phase = snapshot.phase,
                    plannedSec = snapshot.totalPhaseSec,
                    actualSec = activeSec.coerceAtMost(snapshot.totalPhaseSec),
                    startMillis = snapshot.sessionStartMillis,
                    status = SessionStatus.COMPLETED,
                )
            }
            if (snapshot.status == TimerRunStatus.RUNNING) {
                markNonWorkSince(clock.currentTimeMs())
            }
        }

        accumulatedActiveMsBeforeSegment = 0L
        val phaseSec = if (snapshot.phase == TimerPhase.WORK) {
            snapshot.workDurationSec
        } else {
            snapshot.breakDurationSec
        }
        _state.update {
            it.copy(
                status = TimerRunStatus.IDLE,
                remainingSec = phaseSec,
                totalPhaseSec = phaseSec,
                elapsedActiveSec = 0,
                sessionStartMillis = 0L,
            )
        }
    }

    fun switchPhase(targetPhase: TimerPhase) {
        soundAlertManager.stop()
        tickerJob?.cancel()
        tickerJob = null

        val snapshot = _state.value
        if (snapshot.status == TimerRunStatus.RUNNING || snapshot.status == TimerRunStatus.PAUSED) {
            val activeSec = computeActiveElapsedSec(snapshot)
            if (activeSec > 0) {
                logSession(
                    title = snapshot.activeTitle,
                    description = snapshot.sessionDescription,
                    tags = snapshot.sessionTags,
                    phase = snapshot.phase,
                    plannedSec = snapshot.totalPhaseSec,
                    actualSec = activeSec.coerceAtMost(snapshot.totalPhaseSec),
                    startMillis = snapshot.sessionStartMillis,
                    status = SessionStatus.COMPLETED,
                )
            }
            if (snapshot.status == TimerRunStatus.RUNNING) {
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
        val next = _state.value.nextPhase
        switchPhase(next)
    }

    fun extendCurrentPhase(additionalMinutes: Int = 5) {
        val addSec = (additionalMinutes.coerceAtLeast(1)) * 60
        val snapshot = _state.value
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
                flushPassiveBreakIfNeeded(startMs)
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
            breakTitle = preset.breakTitle,
            description = preset.description,
            tags = preset.tags,
            preserveExistingNotesIfEmpty = true,
            startImmediately = startImmediately,
        )
    }

    fun applySessionSetup(
        workTitle: String,
        workMinutes: Int,
        breakMinutes: Int,
        breakTitle: String,
        description: String,
        tags: List<String>,
        preserveExistingNotesIfEmpty: Boolean = false,
        startImmediately: Boolean = true,
    ) {
        soundAlertManager.stop()
        tickerJob?.cancel()
        tickerJob = null

        val snapshot = _state.value
        if (snapshot.status == TimerRunStatus.RUNNING || snapshot.status == TimerRunStatus.PAUSED) {
            val activeSec = computeActiveElapsedSec(snapshot)
            if (activeSec > 0) {
                logSession(
                    title = snapshot.activeTitle,
                    description = snapshot.sessionDescription,
                    tags = snapshot.sessionTags,
                    phase = snapshot.phase,
                    plannedSec = snapshot.totalPhaseSec,
                    actualSec = activeSec.coerceAtMost(snapshot.totalPhaseSec),
                    startMillis = snapshot.sessionStartMillis,
                    status = SessionStatus.COMPLETED,
                )
            }
            if (snapshot.status == TimerRunStatus.RUNNING) {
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
                sessionDescription = finalDesc,
                sessionTags = finalTags,
                workDurationSec = workSec,
                breakDurationSec = breakSec,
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

    fun stopSoundOnly() {
        soundAlertManager.stop()
    }

    fun setOverlayVisible(visible: Boolean) {
        _state.update { it.copy(isOverlayVisible = visible) }
    }

    private fun startNewPhaseRun(phase: TimerPhase, totalSec: Int) {
        tickerJob?.cancel()
        val startMs = clock.currentTimeMs()
        flushPassiveBreakIfNeeded(startMs)

        accumulatedActiveMsBeforeSegment = 0L
        segmentStartRealtimeMs = clock.elapsedRealtimeMs()

        _state.update {
            it.copy(
                phase = phase,
                status = TimerRunStatus.RUNNING,
                totalPhaseSec = totalSec,
                remainingSec = totalSec,
                elapsedActiveSec = 0,
                sessionStartMillis = startMs,
            )
        }
        launchTicker()
    }

    private fun resumeCurrentPhase() {
        tickerJob?.cancel()
        flushPassiveBreakIfNeeded(clock.currentTimeMs())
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
            plannedSec = snapshot.totalPhaseSec,
            actualSec = snapshot.totalPhaseSec,
            startMillis = snapshot.sessionStartMillis,
            status = SessionStatus.COMPLETED,
        )
        markNonWorkSince(completedAtMs)

        val updatedCompletedWork = if (snapshot.phase == TimerPhase.WORK) {
            snapshot.completedWorkCount + 1
        } else {
            snapshot.completedWorkCount
        }

        _state.update {
            it.copy(
                completedWorkCount = updatedCompletedWork,
                remainingSec = 0,
                elapsedActiveSec = snapshot.totalPhaseSec,
            )
        }

        soundAlertManager.startCrescendo(currentSettings)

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

    private fun flushPassiveBreakIfNeeded(nowMs: Long) {
        val gapEntry = buildPassiveBreakIfEligible(
            lastNonWorkSinceMillis = lastNonWorkSinceMs,
            nowMillis = nowMs,
            breakTitle = currentSettings.breakTitle,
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
        plannedSec: Int,
        actualSec: Int,
        startMillis: Long,
        status: SessionStatus,
    ) {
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

        fun buildPassiveBreakIfEligible(
            lastNonWorkSinceMillis: Long,
            nowMillis: Long,
            breakTitle: String,
        ): SessionHistoryEntity? {
            if (lastNonWorkSinceMillis <= 0L || nowMillis <= lastNonWorkSinceMillis) return null
            if (!isSameCalendarDay(lastNonWorkSinceMillis, nowMillis)) return null
            val gapMs = nowMillis - lastNonWorkSinceMillis
            if (gapMs < MIN_PASSIVE_BREAK_MS) return null
            val gapSec = (gapMs / 1000L).toInt().coerceAtLeast(60)
            return SessionHistoryEntity(
                title = breakTitle.trim().ifEmpty { "Перерыв" },
                description = "",
                tags = emptyList(),
                type = IntervalType.BREAK,
                plannedDurationSec = gapSec,
                actualDurationSec = gapSec,
                startTimeMillis = lastNonWorkSinceMillis,
                endTimeMillis = nowMillis,
                status = SessionStatus.COMPLETED,
                plannedEndTimeMillis = nowMillis,
            )
        }
    }
}
