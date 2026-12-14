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
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryEntity
import com.example.data.model.IntervalType
import com.example.data.model.SoundSourceType
import com.example.data.repository.AppSettings
import com.example.data.repository.FocusRepository
import com.example.data.repository.SettingsRepository
import com.example.service.SoundAlertManager
import com.example.service.TimerEngine
import com.example.service.TimerForegroundService
import com.example.service.TimerPhase
import com.example.service.TimerRunStatus
import com.example.service.TimerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    val breakTitle: String,
    val description: String,
    val tags: List<String>,
    val source: QuickPresetSource,
    val presetId: Long? = null,
    val isPinned: Boolean = false,
)

class FocusViewModel(
    application: Application,
    private val focusRepository: FocusRepository,
    private val settingsRepository: SettingsRepository,
    private val timerEngine: TimerEngine,
    private val soundAlertManager: SoundAlertManager,
) : AndroidViewModel(application) {

    val timerState: StateFlow<TimerState> = timerEngine.state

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

    val history: StateFlow<List<SessionHistoryEntity>> = focusRepository.history.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val tagHistory: StateFlow<List<TagHistoryEntity>> = focusRepository.tagHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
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

    val isSoundPlaying: StateFlow<Boolean> = soundAlertManager.isPlaying

    fun togglePlayPause(context: Context) {
        val current = timerEngine.state.value
        val showOverlay = settings.value.autoShowOverlay &&
            Settings.canDrawOverlays(context) &&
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
        if (current.status != TimerRunStatus.IDLE || current.isOverlayVisible || current.isSoundPlaying) {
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
        if (current.status == TimerRunStatus.IDLE && !current.isOverlayVisible && !current.isSoundPlaying) {
            timerEngine.stopAndReset()
        } else {
            TimerForegroundService.sendAction(context, TimerForegroundService.ACTION_STOP_TIMER)
        }
    }

    fun skipPhase() {
        timerEngine.skipToNextPhase()
    }

    fun extendTimerByFiveMinutes() {
        timerEngine.extendCurrentPhase(5)
    }

    fun switchPhase(phase: TimerPhase) {
        timerEngine.switchPhase(phase)
    }

    fun stopSound(context: Context) {
        soundAlertManager.stop()
        if (timerEngine.state.value.isOverlayVisible || timerEngine.state.value.status != TimerRunStatus.IDLE) {
            TimerForegroundService.sendAction(context, TimerForegroundService.ACTION_STOP_SOUND)
        }
    }

    fun toggleOverlay(context: Context) {
        if (!Settings.canDrawOverlays(context)) return
        TimerForegroundService.sendAction(context, TimerForegroundService.ACTION_TOGGLE_OVERLAY)
    }

    fun saveSessionSetup(
        workMinutes: Int,
        breakMinutes: Int,
        workTitle: String,
        breakTitle: String,
        description: String,
        tags: List<String>,
    ) {
        viewModelScope.launch {
            settingsRepository.setIntervalConfiguration(
                workMinutes = workMinutes,
                breakMinutes = breakMinutes,
                workTitle = workTitle,
                breakTitle = breakTitle,
            )
            settingsRepository.setSessionNotes(description, tags)
            focusRepository.recordTagsUsed(tags)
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
            breakTitle = item.breakTitle,
            description = item.description,
            tags = item.tags,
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
                breakTitle = item.breakTitle,
                description = item.description,
                tags = item.tags,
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

    fun savePreset(preset: PresetEntity) {
        viewModelScope.launch {
            focusRepository.savePreset(preset)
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

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            focusRepository.deleteHistoryItem(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            focusRepository.clearHistory()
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
                            breakTitle = matchingPreset?.breakTitle ?: settings.breakTitle,
                            description = session.description,
                            tags = session.tags,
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
                            breakTitle = preset.breakTitle,
                            description = preset.description,
                            tags = preset.tags,
                            source = QuickPresetSource.PINNED,
                            presetId = preset.id,
                            isPinned = true,
                        )
                    )
                }
            }

            return result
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
