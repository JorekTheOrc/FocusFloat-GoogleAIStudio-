package com.example.ui

import android.app.Application
import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.FocusFloatApplication
import com.example.data.backup.BackupCodec
import com.example.data.backup.BackupPayload
import com.example.data.backup.ImportMode
import com.example.data.local.ActivityScheduleEntity
import com.example.data.local.DailyGoalItemEntity
import com.example.data.local.PresetEntity
import com.example.data.local.ScheduledSessionEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryEntity
import com.example.data.local.TitleColorEntity
import com.example.data.model.IntervalType
import com.example.data.model.SessionPurpose
import com.example.data.model.SessionTimingMode
import com.example.data.model.SoundSourceType
import com.example.data.model.TitleColorHelper
import com.example.data.model.TypicalActivityHelper
import com.example.data.model.TypicalActivityProfile
import com.example.data.model.TypicalActivitySuggestion
import com.example.data.repository.AppSettings
import com.example.data.repository.FocusRepository
import com.example.data.repository.SettingsRepository
import com.example.service.ScheduledSessionScheduler
import com.example.service.SoundAlertManager
import com.example.service.TimerEngine
import com.example.service.TimerForegroundService
import com.example.service.TimerPhase
import com.example.service.TimerRunStatus
import com.example.service.TimerState
import com.example.service.TypicalActivityReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class QuickPresetSource {
    RECENT,
    PINNED,
}

@Immutable
data class QuickPresetItem(
    val key: String,
    val title: String,
    val workMinutes: Int,
    val breakMinutes: Int,
    val breakEnabled: Boolean = false,
    val breakTitle: String,
    val description: String,
    val tags: List<String>,
    val purpose: SessionPurpose = SessionPurpose.PRODUCTIVE,
    val source: QuickPresetSource,
    val presetId: Long? = null,
    val isPinned: Boolean = false,
)

@Immutable
data class PresetCatalogItem(
    val key: String,
    val title: String,
    val workMinutes: Int,
    val breakMinutes: Int,
    val breakEnabled: Boolean = false,
    val breakTitle: String,
    val description: String,
    val tags: List<String>,
    val purpose: SessionPurpose = SessionPurpose.PRODUCTIVE,
    val isRecent: Boolean,
    val isPinned: Boolean,
    val isDefault: Boolean = false,
    val presetId: Long? = null,
    val createdAtMillis: Long = 0L,
    val sortTimestampMillis: Long = 0L,
) {
    fun toPresetEntity(defaultCreatedAtMillis: Long = System.currentTimeMillis()): PresetEntity {
        return PresetEntity(
            id = presetId ?: 0L,
            title = title,
            workMinutes = workMinutes,
            breakMinutes = breakMinutes,
            breakEnabled = breakEnabled,
            breakTitle = breakTitle,
            description = description,
            tags = tags,
            purpose = purpose,
            isDefault = if (presetId != null) isDefault else false,
            isPinned = isPinned,
            createdAt = if (presetId != null && createdAtMillis > 0L) createdAtMillis else defaultCreatedAtMillis,
        )
    }
}

class FocusViewModel(
    application: Application,
    private val focusRepository: FocusRepository,
    private val settingsRepository: SettingsRepository,
    private val timerEngine: TimerEngine,
    private val soundAlertManager: SoundAlertManager,
) : AndroidViewModel(application) {

    val timerState: StateFlow<TimerState> = timerEngine.state

    val nonWorkSinceMillis: StateFlow<Long> = timerEngine.state
        .map { it.nonWorkSinceMillis }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = timerEngine.state.value.nonWorkSinceMillis,
        )

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    val presets: StateFlow<List<PresetEntity>> = focusRepository.presets.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val trashedPresets: StateFlow<List<PresetEntity>> = focusRepository.trashedPresets.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val history: StateFlow<List<SessionHistoryEntity>> = focusRepository.history.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val trashedHistory: StateFlow<List<SessionHistoryEntity>> = focusRepository.trashedHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val tagHistory: StateFlow<List<TagHistoryEntity>> = focusRepository.tagHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val titleColors: StateFlow<List<TitleColorEntity>> = focusRepository.titleColors.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val titleColorMap: StateFlow<Map<String, Long>> = titleColors
        .map { entries -> entries.associate { it.normalizedTitle to it.colorArgb } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap(),
        )

    val quickPresets: StateFlow<List<QuickPresetItem>> = combine(
        history,
        presets,
        settings,
    ) { historyList, presetList, currentSettings ->
        buildQuickPresets(historyList, presetList, currentSettings)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val presetCatalog: StateFlow<List<PresetCatalogItem>> = combine(
        history,
        presets,
        settings,
    ) { historyList, presetList, currentSettings ->
        buildPresetCatalog(historyList, presetList, currentSettings)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val activitySchedules: StateFlow<List<ActivityScheduleEntity>> =
        (focusRepository.activitySchedules ?: flowOf(emptyList())).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val dailyGoalItems: StateFlow<List<DailyGoalItemEntity>> =
        (focusRepository.dailyGoalItems ?: flowOf(emptyList())).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val scheduledSessions: StateFlow<List<ScheduledSessionEntity>> =
        (focusRepository.scheduledSessions ?: flowOf(emptyList())).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val minuteTicker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000L)
        }
    }

    val typicalActivityProfiles: StateFlow<List<TypicalActivityProfile>> = combine(
        history,
        activitySchedules,
        titleColorMap,
        minuteTicker,
    ) { historyList, scheduleList, colorMap, nowMs ->
        TypicalActivityHelper.analyzeTypicalActivities(
            history = historyList,
            schedules = scheduleList,
            titleColorMap = colorMap,
            nowMillis = nowMs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val activeTimerMeta = timerState
        .map { it.workTitle to (it.status == TimerRunStatus.RUNNING || it.status == TimerRunStatus.PAUSED) }
        .distinctUntilChanged()

    val activeTypicalSuggestion: StateFlow<TypicalActivitySuggestion?> = combine(
        typicalActivityProfiles,
        settings,
        activeTimerMeta,
        minuteTicker,
    ) { profiles, currentSettings, (workTitle, isActive), nowMs ->
        TypicalActivityHelper.evaluateActiveSuggestion(
            profiles = profiles,
            trackingEnabled = currentSettings.trackTypicalActivities,
            nowMillis = nowMs,
            activeWorkTitle = workTitle,
            isTimerActive = isActive,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val isSoundPlaying: StateFlow<Boolean> = soundAlertManager.isPlaying

    init {
        viewModelScope.launch {
            combine(
                typicalActivityProfiles,
                settings,
            ) { profiles, currentSettings ->
                profiles to currentSettings.trackTypicalActivities
            }.collect { (profiles, trackingEnabled) ->
                TypicalActivityReminderScheduler.syncNextReminder(
                    context = getApplication(),
                    profiles = profiles,
                    trackingEnabled = trackingEnabled,
                )
            }
        }
        viewModelScope.launch {
            scheduledSessions.collect { sessions ->
                ScheduledSessionScheduler.syncNextAlarm(
                    context = getApplication(),
                    sessions = sessions,
                )
            }
        }
    }

    fun togglePlayPause(context: Context) {
        val current = timerEngine.state.value
        val showOverlay = settings.value.autoShowOverlay &&
            Settings.canDrawOverlays(context) &&
            (current.isStopwatch || current.phase == TimerPhase.WORK) &&
            current.status == TimerRunStatus.IDLE
        if (current.status == TimerRunStatus.IDLE) {
            TimerForegroundService.sendAction(
                context = context,
                action = TimerForegroundService.ACTION_START_TIMER,
                showOverlay = showOverlay,
            )
        } else {
            TimerForegroundService.sendAction(
                context = context,
                action = TimerForegroundService.ACTION_TOGGLE_PLAY_PAUSE,
            )
        }
    }

    fun refreshNotificationIfActive(context: Context) {
        val current = timerEngine.state.value
        if (current.status != TimerRunStatus.IDLE ||
            current.isOverlayVisible ||
            current.isOverlayAutoHiddenStandby ||
            current.isSoundPlaying
        ) {
            TimerForegroundService.sendAction(
                context = context,
                action = TimerForegroundService.ACTION_REFRESH_NOTIFICATION,
            )
        }
    }

    fun startNextPhase(context: Context) {
        TimerForegroundService.sendAction(
            context = context,
            action = TimerForegroundService.ACTION_START_NEXT,
        )
    }

    fun stopAndReset(context: Context) {
        val current = timerEngine.state.value
        if (current.status == TimerRunStatus.IDLE &&
            !current.isOverlayVisible &&
            !current.isOverlayAutoHiddenStandby &&
            !current.isSoundPlaying
        ) {
            timerEngine.stopAndReset()
        } else {
            TimerForegroundService.sendAction(context, TimerForegroundService.ACTION_STOP_TIMER)
        }
    }

    fun skipPhase() {
        timerEngine.skipToNextPhase()
    }

    fun extendTimerByFiveMinutes() {
        timerEngine.adjustTimeMinutes(5)
    }

    fun adjustTimerMinutes(deltaMinutes: Int) {
        timerEngine.adjustTimeMinutes(deltaMinutes)
    }

    fun switchPhase(phase: TimerPhase) {
        timerEngine.switchPhase(phase)
    }

    fun setTimingMode(mode: SessionTimingMode) {
        timerEngine.setTimingMode(mode)
    }

    fun setStopwatchAlertMinutes(minutes: Int) {
        timerEngine.setStopwatchAlertMinutes(minutes)
    }

    fun stopSound(context: Context) {
        soundAlertManager.stop()
        if (timerEngine.state.value.isOverlayVisible || timerEngine.state.value.status != TimerRunStatus.IDLE) {
            TimerForegroundService.sendAction(context, TimerForegroundService.ACTION_STOP_SOUND)
        }
    }

    fun toggleOverlay(context: Context) {
        if (!Settings.canDrawOverlays(context)) return
        if (!timerEngine.state.value.isStopwatch && timerEngine.state.value.phase == TimerPhase.BREAK) {
            if (timerEngine.state.value.isOverlayVisible) {
                TimerForegroundService.sendAction(context, TimerForegroundService.ACTION_HIDE_OVERLAY)
            }
            return
        }
        TimerForegroundService.sendAction(context, TimerForegroundService.ACTION_TOGGLE_OVERLAY)
    }

    fun saveSessionSetup(
        workMinutes: Int,
        breakMinutes: Int,
        breakEnabled: Boolean,
        workTitle: String,
        breakTitle: String,
        description: String,
        tags: List<String>,
        workPurpose: SessionPurpose = settings.value.workPurpose,
        workColorArgb: Long? = null,
    ) {
        viewModelScope.launch {
            settingsRepository.setIntervalConfiguration(
                workMinutes = workMinutes,
                breakMinutes = breakMinutes,
                workTitle = workTitle,
                breakTitle = breakTitle,
                breakEnabled = breakEnabled,
                workPurpose = workPurpose,
            )
            settingsRepository.setSessionNotes(description, tags)
            focusRepository.recordTagsUsed(tags)
            focusRepository.ensureTitleColor(workTitle, workColorArgb)
        }
    }

    fun recordTags(tags: List<String>) {
        viewModelScope.launch {
            focusRepository.recordTagsUsed(tags)
        }
    }

    fun renameTagEverywhere(oldTag: String, newTag: String) {
        val trimmedNew = newTag.trim().replace(Regex("\\s+"), " ")
        if (oldTag.isBlank() || trimmedNew.isEmpty() || oldTag.trim() == trimmedNew) return

        viewModelScope.launch {
            focusRepository.renameTagEverywhere(oldTag, trimmedNew)
            val currentTags = settings.value.sessionTags
            if (currentTags.any { it.equals(oldTag.trim(), ignoreCase = true) }) {
                val updated = FocusRepository.replaceTagInList(currentTags, oldTag.trim(), trimmedNew)
                settingsRepository.setSessionNotes(settings.value.sessionDescription, updated)
            }
        }
    }

    fun applyPreset(context: Context, preset: PresetEntity, startImmediately: Boolean = true) {
        timerEngine.applyPreset(preset, startImmediately = false)
        if (startImmediately) {
            val showOverlay = settings.value.autoShowOverlay && Settings.canDrawOverlays(context)
            TimerForegroundService.sendAction(
                context = context,
                action = TimerForegroundService.ACTION_START_TIMER,
                showOverlay = showOverlay,
            )
        }
    }

    fun applyQuickPreset(
        context: Context,
        item: QuickPresetItem,
        startImmediately: Boolean = true,
    ) {
        timerEngine.applySessionSetup(
            workTitle = item.title,
            workMinutes = item.workMinutes,
            breakMinutes = item.breakMinutes,
            breakEnabled = item.breakEnabled,
            breakTitle = item.breakTitle,
            description = item.description,
            tags = item.tags,
            workPurpose = item.purpose,
            preserveExistingNotesIfEmpty = false,
            startImmediately = false,
        )
        if (startImmediately) {
            val showOverlay = settings.value.autoShowOverlay && Settings.canDrawOverlays(context)
            TimerForegroundService.sendAction(
                context = context,
                action = TimerForegroundService.ACTION_START_TIMER,
                showOverlay = showOverlay,
            )
        }
    }

    fun toggleQuickPresetPinned(item: QuickPresetItem) {
        viewModelScope.launch {
            focusRepository.toggleQuickPresetPinned(
                presetId = item.presetId,
                title = item.title,
                workMinutes = item.workMinutes,
                breakMinutes = item.breakMinutes,
                breakEnabled = item.breakEnabled,
                breakTitle = item.breakTitle,
                description = item.description,
                tags = item.tags,
                purpose = item.purpose,
            )
        }
    }

    fun applyCatalogPreset(
        context: Context,
        item: PresetCatalogItem,
        startImmediately: Boolean = true,
    ) {
        timerEngine.applySessionSetup(
            workTitle = item.title,
            workMinutes = item.workMinutes,
            breakMinutes = item.breakMinutes,
            breakEnabled = item.breakEnabled,
            breakTitle = item.breakTitle,
            description = item.description,
            tags = item.tags,
            workPurpose = item.purpose,
            preserveExistingNotesIfEmpty = false,
            startImmediately = false,
        )
        if (startImmediately) {
            val showOverlay = settings.value.autoShowOverlay && Settings.canDrawOverlays(context)
            TimerForegroundService.sendAction(
                context = context,
                action = TimerForegroundService.ACTION_START_TIMER,
                showOverlay = showOverlay,
            )
        }
    }

    fun toggleCatalogPresetPinned(item: PresetCatalogItem) {
        viewModelScope.launch {
            focusRepository.toggleQuickPresetPinned(
                presetId = item.presetId,
                title = item.title,
                workMinutes = item.workMinutes,
                breakMinutes = item.breakMinutes,
                breakEnabled = item.breakEnabled,
                breakTitle = item.breakTitle,
                description = item.description,
                tags = item.tags,
                purpose = item.purpose,
            )
        }
    }

    suspend fun exportBackupToJson(): String = withContext(Dispatchers.IO) {
        val payload = focusRepository.exportBackup(settings.value)
        BackupCodec.encode(payload)
    }

    suspend fun importBackupFromPayload(payload: BackupPayload, mode: ImportMode) {
        withContext(Dispatchers.IO) {
            focusRepository.importBackup(
                payload = payload,
                mode = mode,
                settingsRepository = settingsRepository,
            )
        }
    }

    fun savePreset(preset: PresetEntity, explicitColorArgb: Long? = null) {
        viewModelScope.launch {
            focusRepository.savePreset(preset, explicitColorArgb)
        }
    }

    fun togglePresetPinned(preset: PresetEntity) {
        viewModelScope.launch {
            focusRepository.togglePresetPinned(preset)
        }
    }

    fun deletePreset(id: Long) {
        viewModelScope.launch {
            focusRepository.deletePreset(id)
        }
    }

    fun deletePresets(ids: Set<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            focusRepository.deletePresets(ids)
        }
    }

    fun restorePreset(id: Long) {
        viewModelScope.launch {
            focusRepository.restorePreset(id)
        }
    }

    fun permanentlyDeletePreset(id: Long) {
        viewModelScope.launch {
            focusRepository.permanentlyDeletePreset(id)
        }
    }

    fun emptyPresetTrash() {
        viewModelScope.launch {
            focusRepository.emptyPresetTrash()
        }
    }

    fun addManualHistorySession(session: SessionHistoryEntity, explicitColorArgb: Long? = null) {
        viewModelScope.launch {
            focusRepository.saveManualHistorySession(
                session = session.copy(id = 0L),
                explicitColorArgb = explicitColorArgb,
                reconcileIdle = session.type != IntervalType.IDLE,
            )
            if (session.type != IntervalType.IDLE) {
                timerEngine.reconcileLiveIdleWithManualSession(
                    manualStartMillis = session.startTimeMillis,
                    manualEndMillis = session.endTimeMillis,
                )
            }
        }
    }

    fun updateHistoryItem(session: SessionHistoryEntity, explicitColorArgb: Long? = null) {
        viewModelScope.launch {
            focusRepository.updateHistoryItem(session, explicitColorArgb)
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            focusRepository.deleteHistoryItem(id)
        }
    }

    fun deleteHistoryItems(ids: Set<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            focusRepository.deleteHistoryItems(ids)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            focusRepository.clearHistory()
        }
    }

    fun restoreHistoryItem(id: Long) {
        viewModelScope.launch {
            focusRepository.restoreHistoryItem(id)
        }
    }

    fun permanentlyDeleteHistoryItem(id: Long) {
        viewModelScope.launch {
            focusRepository.permanentlyDeleteHistoryItem(id)
        }
    }

    fun emptyHistoryTrash() {
        viewModelScope.launch {
            focusRepository.emptyHistoryTrash()
        }
    }

    fun setOverlayAlpha(alpha: Float) {
        viewModelScope.launch {
            settingsRepository.setOverlayAlpha(alpha)
        }
    }

    fun setOverlayScale(scale: Float) {
        viewModelScope.launch {
            settingsRepository.setOverlayScale(scale)
        }
    }

    fun setAutoShowOverlay(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoShowOverlay(enabled)
        }
    }

    fun setOverlayAutoHide5Sec(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setOverlayAutoHide5Sec(enabled)
        }
    }

    fun saveScheduledSession(session: ScheduledSessionEntity, explicitColorArgb: Long? = null) {
        viewModelScope.launch {
            focusRepository.saveScheduledSession(session, explicitColorArgb)
        }
    }

    fun toggleScheduledSessionEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            focusRepository.toggleScheduledSessionEnabled(id, enabled)
        }
    }

    fun deleteScheduledSession(id: Long) {
        viewModelScope.launch {
            focusRepository.deleteScheduledSession(id)
        }
    }

    fun setAutoStartBreakAfterWork(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoStartBreakAfterWork(enabled)
        }
    }

    fun setAutoStartWorkAfterBreak(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoStartWorkAfterBreak(enabled)
        }
    }

    fun setTrackTypicalActivities(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setTrackTypicalActivities(enabled)
        }
    }

    fun setActivitySnoozeMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepository.setActivitySnoozeMinutes(minutes)
        }
    }

    fun setDailyFocusGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepository.setDailyFocusGoalMinutes(minutes)
        }
    }

    fun saveDailyGoalPlan(items: List<DailyGoalItemEntity>) {
        viewModelScope.launch {
            focusRepository.replaceDailyGoalPlan(items)
        }
    }

    fun loadGoalTaskIntoTimer(taskTitle: String, remainingOrTargetMinutes: Int) {
        val key = TitleColorHelper.normalizeTitleKey(taskTitle)
        val matchedPreset = presets.value.firstOrNull {
            TitleColorHelper.normalizeTitleKey(it.title) == key && it.purpose == SessionPurpose.PRODUCTIVE
        }
        val matchedHistory = history.value
            .filter {
                it.type == IntervalType.WORK &&
                    it.purpose == SessionPurpose.PRODUCTIVE &&
                    TitleColorHelper.normalizeTitleKey(it.title) == key
            }
            .maxByOrNull { it.startTimeMillis }

        val workMinutes = (matchedPreset?.workMinutes ?: remainingOrTargetMinutes).coerceIn(1, 180)
        timerEngine.applySessionSetup(
            workTitle = matchedPreset?.title ?: taskTitle,
            workMinutes = workMinutes,
            breakMinutes = matchedPreset?.breakMinutes ?: settings.value.breakDurationMinutes,
            breakEnabled = matchedPreset?.breakEnabled ?: false,
            breakTitle = matchedPreset?.breakTitle ?: settings.value.breakTitle,
            description = matchedPreset?.description ?: matchedHistory?.description.orEmpty(),
            tags = matchedPreset?.tags ?: matchedHistory?.tags.orEmpty(),
            workPurpose = SessionPurpose.PRODUCTIVE,
            preserveExistingNotesIfEmpty = false,
            startImmediately = false,
        )
    }

    fun saveActivitySchedule(
        normalizedTitle: String,
        displayTitle: String,
        preferredHour: Int?,
        preferredMinute: Int,
        defaultWorkMinutes: Int,
    ) {
        viewModelScope.launch {
            focusRepository.saveActivitySchedule(
                normalizedTitle = normalizedTitle,
                displayTitle = displayTitle,
                preferredHour = preferredHour,
                preferredMinute = preferredMinute,
                defaultWorkMinutes = defaultWorkMinutes,
            )
        }
    }

    fun snoozeTypicalActivity(profile: TypicalActivityProfile, minutes: Int = settings.value.activitySnoozeMinutes) {
        val safeMinutes = minutes.coerceIn(5, 240)
        viewModelScope.launch {
            focusRepository.snoozeActivity(
                normalizedTitle = profile.normalizedTitle,
                displayTitle = profile.displayTitle,
                untilMillis = System.currentTimeMillis() + safeMinutes * 60_000L,
                defaultWorkMinutes = profile.typicalWorkMinutes,
            )
        }
    }

    fun dismissTypicalActivityToday(profile: TypicalActivityProfile) {
        viewModelScope.launch {
            focusRepository.dismissActivityForToday(
                normalizedTitle = profile.normalizedTitle,
                displayTitle = profile.displayTitle,
                dateKey = TypicalActivityHelper.dateKeyFor(),
                defaultWorkMinutes = profile.typicalWorkMinutes,
            )
        }
    }

    fun clearActivitySchedule(normalizedTitle: String) {
        viewModelScope.launch {
            focusRepository.clearActivitySchedule(normalizedTitle)
        }
    }

    fun startTypicalActivitySuggestion(context: Context, profile: TypicalActivityProfile) {
        val presetMatch = presets.value.firstOrNull {
            TitleColorHelper.normalizeTitleKey(it.title) == profile.normalizedTitle
        }
        timerEngine.applySessionSetup(
            workTitle = profile.displayTitle,
            workMinutes = profile.typicalWorkMinutes,
            breakMinutes = presetMatch?.breakMinutes ?: settings.value.breakDurationMinutes,
            breakEnabled = presetMatch?.breakEnabled ?: false,
            breakTitle = presetMatch?.breakTitle ?: settings.value.breakTitle,
            description = profile.typicalDescription,
            tags = profile.typicalTags,
            workPurpose = profile.purpose,
            preserveExistingNotesIfEmpty = false,
            startImmediately = false,
        )
        val showOverlay = settings.value.autoShowOverlay && Settings.canDrawOverlays(context)
        TimerForegroundService.sendAction(
            context = context,
            action = TimerForegroundService.ACTION_START_TIMER,
            showOverlay = showOverlay,
        )
    }

    fun setSoundSourceType(type: SoundSourceType) {
        viewModelScope.launch {
            settingsRepository.setSoundSourceType(type)
        }
    }

    fun setCustomSound(uri: String?, name: String?) {
        viewModelScope.launch {
            settingsRepository.setCustomSound(uri, name)
        }
    }

    fun toggleTestCrescendoSound() {
        if (soundAlertManager.isPlaying.value) {
            soundAlertManager.stop()
        } else {
            soundAlertManager.startCrescendo(settings.value)
        }
    }

    companion object {
        fun buildQuickPresets(
            history: List<SessionHistoryEntity>,
            presets: List<PresetEntity>,
            settings: AppSettings,
        ): List<QuickPresetItem> {
            val seenSignatures = mutableSetOf<String>()
            val result = mutableListOf<QuickPresetItem>()

            // 1. Recent unique WORK sessions from history (carrying exact title, duration, description & tags)
            val recentWork = history
                .filter { it.type == IntervalType.WORK }
                .sortedByDescending { it.startTimeMillis }

            for (session in recentWork) {
                val workMins = (session.plannedDurationSec / 60).coerceIn(1, 180)
                val normalizedTags = session.tags.map { it.trim().lowercase() }.sorted()
                val signature = "${session.title.trim().lowercase()}|$workMins|${session.description.trim().lowercase()}|${normalizedTags.joinToString(",")}"
                if (seenSignatures.add(signature)) {
                    val matchingPreset = presets.firstOrNull {
                        it.title.equals(session.title, ignoreCase = true) && it.workMinutes == workMins
                    }
                    result.add(
                        QuickPresetItem(
                            key = "recent_${session.id}",
                            title = session.title,
                            workMinutes = workMins,
                            breakMinutes = matchingPreset?.breakMinutes ?: settings.breakDurationMinutes,
                            breakEnabled = matchingPreset?.breakEnabled ?: false,
                            breakTitle = matchingPreset?.breakTitle ?: settings.breakTitle,
                            description = session.description,
                            tags = session.tags,
                            purpose = session.purpose,
                            source = QuickPresetSource.RECENT,
                            presetId = matchingPreset?.id,
                            isPinned = matchingPreset?.isPinned == true,
                        )
                    )
                    if (result.size >= 6) break
                }
            }

            // 2. Manually pinned presets
            presets.filter { it.isPinned }.forEach { preset ->
                val normalizedTags = preset.tags.map { it.trim().lowercase() }.sorted()
                val signature = "${preset.title.trim().lowercase()}|${preset.workMinutes}|${preset.description.trim().lowercase()}|${normalizedTags.joinToString(",")}"
                if (seenSignatures.add(signature)) {
                    result.add(
                        QuickPresetItem(
                            key = "pinned_${preset.id}",
                            title = preset.title,
                            workMinutes = preset.workMinutes,
                            breakMinutes = preset.breakMinutes,
                            breakEnabled = preset.breakEnabled,
                            breakTitle = preset.breakTitle,
                            description = preset.description,
                            tags = preset.tags,
                            purpose = preset.purpose,
                            source = QuickPresetSource.PINNED,
                            presetId = preset.id,
                            isPinned = true,
                        )
                    )
                }
            }

            return result
        }

        private data class RecentWorkEntry(
            val signature: String,
            val session: SessionHistoryEntity,
            val workMinutes: Int,
        )

        private fun sessionSignature(
            title: String,
            workMinutes: Int,
            description: String,
            tags: List<String>,
        ): String {
            val normalizedTags = tags.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.sorted()
            return "${title.trim().lowercase()}|$workMinutes|${description.trim().lowercase()}|${normalizedTags.joinToString(",")}"
        }

        private fun collectRecentWorkEntries(
            history: List<SessionHistoryEntity>,
            limit: Int = 6,
        ): List<RecentWorkEntry> {
            val seenSignatures = mutableSetOf<String>()
            val entries = mutableListOf<RecentWorkEntry>()
            val recentWork = history
                .filter { it.type == IntervalType.WORK }
                .sortedByDescending { it.startTimeMillis }

            for (session in recentWork) {
                val workMins = (session.plannedDurationSec / 60).coerceIn(1, 180)
                val sig = sessionSignature(session.title, workMins, session.description, session.tags)
                if (seenSignatures.add(sig)) {
                    entries.add(RecentWorkEntry(signature = sig, session = session, workMinutes = workMins))
                    if (entries.size >= limit) break
                }
            }
            return entries
        }

        fun buildPresetCatalog(
            history: List<SessionHistoryEntity>,
            presets: List<PresetEntity>,
            settings: AppSettings,
            recentLimit: Int = 6,
        ): List<PresetCatalogItem> {
            val recentEntries = collectRecentWorkEntries(history, limit = recentLimit)
            val recentBySignature = recentEntries.associateBy { it.signature }
            val matchedSignatures = mutableSetOf<String>()
            val catalog = mutableListOf<PresetCatalogItem>()

            // 1. Saved presets (marked Recent if also matching a recent launched WORK session)
            presets.forEach { preset ->
                val sig = sessionSignature(preset.title, preset.workMinutes, preset.description, preset.tags)
                val recentMatch = recentBySignature[sig]
                if (recentMatch != null) {
                    matchedSignatures.add(sig)
                }
                val sortTs = maxOf(preset.createdAt, recentMatch?.session?.startTimeMillis ?: 0L)
                catalog.add(
                    PresetCatalogItem(
                        key = "preset_${preset.id}",
                        title = preset.title,
                        workMinutes = preset.workMinutes,
                        breakMinutes = preset.breakMinutes,
                        breakEnabled = preset.breakEnabled,
                        breakTitle = preset.breakTitle,
                        description = preset.description,
                        tags = preset.tags,
                        purpose = preset.purpose,
                        isRecent = recentMatch != null,
                        isPinned = preset.isPinned,
                        isDefault = preset.isDefault,
                        presetId = preset.id,
                        createdAtMillis = preset.createdAt,
                        sortTimestampMillis = sortTs,
                    )
                )
            }

            // 2. Unsaved recent launched WORK sessions (auto-added into Presets with Recent badge)
            recentEntries.forEach { recent ->
                if (recent.signature !in matchedSignatures) {
                    val breakFallback = presets.firstOrNull {
                        it.title.equals(recent.session.title, ignoreCase = true) && it.workMinutes == recent.workMinutes
                    }
                    catalog.add(
                        PresetCatalogItem(
                            key = "recent_${recent.signature}",
                            title = recent.session.title,
                            workMinutes = recent.workMinutes,
                            breakMinutes = breakFallback?.breakMinutes ?: settings.breakDurationMinutes,
                            breakEnabled = breakFallback?.breakEnabled ?: false,
                            breakTitle = breakFallback?.breakTitle ?: settings.breakTitle,
                            description = recent.session.description,
                            tags = recent.session.tags,
                            purpose = recent.session.purpose,
                            isRecent = true,
                            isPinned = false,
                            isDefault = false,
                            presetId = null,
                            createdAtMillis = 0L,
                            sortTimestampMillis = recent.session.startTimeMillis,
                        )
                    )
                }
            }

            return catalog.sortedWith(
                compareByDescending<PresetCatalogItem> { it.sortTimestampMillis }
                    .thenByDescending { it.isRecent }
                    .thenBy { it.title.lowercase() }
            )
        }

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as FocusFloatApplication
                FocusViewModel(
                    application = app,
                    focusRepository = app.container.focusRepository,
                    settingsRepository = app.container.settingsRepository,
                    timerEngine = app.container.timerEngine,
                    soundAlertManager = app.container.soundAlertManager,
                )
            }
        }
    }
}
