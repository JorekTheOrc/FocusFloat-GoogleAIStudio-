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
import com.example.data.local.TitleColorEntity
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
    val breakTitle: String,
    val description: String,
    val tags: List<String>,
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
    val breakTitle: String,
    val description: String,
    val tags: List<String>,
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
            breakTitle = breakTitle,
            description = description,
            tags = tags,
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

    val isSoundPlaying: StateFlow<Boolean> = soundAlertManager.isPlaying

    fun togglePlayPause(context: Context) {
        val current = timerEngine.state.value
        val showOverlay = settings.value.autoShowOverlay &&
            Settings.canDrawOverlays(context) &&
            current.phase == TimerPhase.WORK &&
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
        timerEngine.adjustTimeMinutes(5)
    }

    fun adjustTimerMinutes(deltaMinutes: Int) {
        timerEngine.adjustTimeMinutes(deltaMinutes)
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
        if (timerEngine.state.value.phase == TimerPhase.BREAK) {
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
        workTitle: String,
        breakTitle: String,
        description: String,
        tags: List<String>,
        workColorArgb: Long? = null,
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

    fun applyCatalogPreset(
        context: Context,
        item: PresetCatalogItem,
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

    fun toggleCatalogPresetPinned(item: PresetCatalogItem) {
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
                        breakTitle = preset.breakTitle,
                        description = preset.description,
                        tags = preset.tags,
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
                            breakTitle = breakFallback?.breakTitle ?: settings.breakTitle,
                            description = recent.session.description,
                            tags = recent.session.tags,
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
