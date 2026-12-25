package com.example.data.repository

import com.example.data.backup.BackupPayload
import com.example.data.backup.ImportMode
import com.example.data.local.ActivityScheduleDao
import com.example.data.local.ActivityScheduleEntity
import com.example.data.local.DailyGoalItemDao
import com.example.data.local.DailyGoalItemEntity
import com.example.data.local.PresetDao
import com.example.data.local.PresetEntity
import com.example.data.local.ScheduledSessionDao
import com.example.data.local.ScheduledSessionEntity
import com.example.data.local.SessionHistoryDao
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryDao
import com.example.data.local.TagHistoryEntity
import com.example.data.local.TitleColorDao
import com.example.data.local.TitleColorEntity
import com.example.data.model.IntervalType
import com.example.data.model.SessionPauseInterval
import com.example.data.model.SessionPurpose
import com.example.data.model.SessionStatus
import com.example.data.model.TitleColorHelper
import com.example.data.model.TypicalActivityHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FocusRepository(
    private val presetDao: PresetDao,
    private val sessionHistoryDao: SessionHistoryDao,
    private val tagHistoryDao: TagHistoryDao,
    private val titleColorDao: TitleColorDao,
    private val activityScheduleDao: ActivityScheduleDao? = null,
    private val dailyGoalItemDao: DailyGoalItemDao? = null,
    private val scheduledSessionDao: ScheduledSessionDao? = null,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() },
) {
    private val seedMutex = Mutex()

    val presets: Flow<List<PresetEntity>> = presetDao.observeAll()
    val trashedPresets: Flow<List<PresetEntity>> = presetDao.observeTrash()
    val history: Flow<List<SessionHistoryEntity>> = sessionHistoryDao.observeAll()
    val trashedHistory: Flow<List<SessionHistoryEntity>> = sessionHistoryDao.observeTrash()
    val tagHistory: Flow<List<TagHistoryEntity>> = tagHistoryDao.observeAll()
    val titleColors: Flow<List<TitleColorEntity>> = titleColorDao.observeAll()
    val activitySchedules: Flow<List<ActivityScheduleEntity>>? = activityScheduleDao?.observeAll()
    val dailyGoalItems: Flow<List<DailyGoalItemEntity>>? = dailyGoalItemDao?.observeAll()
    val scheduledSessions: Flow<List<ScheduledSessionEntity>>? = scheduledSessionDao?.observeAll()

    suspend fun ensureDefaultPresetsSeeded() {
        seedMutex.withLock {
            if (presetDao.getCount() == 0) {
                val now = System.currentTimeMillis()
                presetDao.insertAll(
                    listOf(
                        PresetEntity(
                            title = "Deep Focus",
                            workMinutes = 50,
                            breakMinutes = 10,
                            breakEnabled = true,
                            breakTitle = "Перерыв",
                            isDefault = true,
                            isPinned = true,
                            createdAt = now,
                        ),
                        PresetEntity(
                            title = "Classic Pomodoro",
                            workMinutes = 25,
                            breakMinutes = 5,
                            breakEnabled = true,
                            breakTitle = "Перерыв",
                            isDefault = true,
                            isPinned = true,
                            createdAt = now + 1,
                        ),
                        PresetEntity(
                            title = "Quick Sprint",
                            workMinutes = 15,
                            breakMinutes = 3,
                            breakEnabled = true,
                            breakTitle = "Перерыв",
                            isDefault = true,
                            isPinned = false,
                            createdAt = now + 2,
                        ),
                        PresetEntity(
                            title = "Study Block",
                            workMinutes = 45,
                            breakMinutes = 15,
                            breakEnabled = true,
                            breakTitle = "Перерыв",
                            isDefault = true,
                            isPinned = false,
                            createdAt = now + 3,
                        ),
                    )
                )
            }
            ensureColorsForExistingTitlesLocked()
        }
    }

    private suspend fun ensureColorsForExistingTitlesLocked() {
        val existingMap = titleColorDao.getAllOnce().associateBy { it.normalizedTitle }.toMutableMap()
        val usedColors = existingMap.values.map { it.colorArgb }.toMutableSet()
        val toInsert = mutableListOf<TitleColorEntity>()
        val now = System.currentTimeMillis()

        presetDao.getAllOnce().forEach { preset ->
            val clean = TitleColorHelper.cleanDisplayTitle(preset.title)
            val key = clean.lowercase()
            if (key.isNotEmpty() && !existingMap.containsKey(key)) {
                val color = TitleColorHelper.pickColorForNewTitle(clean, usedColors)
                usedColors.add(color)
                val entry = TitleColorEntity(key, clean, color, now)
                existingMap[key] = entry
                toInsert.add(entry)
            }
        }
        sessionHistoryDao.getAllOnce()
            .asSequence()
            .filter { it.type == IntervalType.WORK }
            .forEach { session ->
                val clean = TitleColorHelper.cleanDisplayTitle(session.title)
                val key = clean.lowercase()
                if (key.isNotEmpty() && !existingMap.containsKey(key)) {
                    val color = TitleColorHelper.pickColorForNewTitle(clean, usedColors)
                    usedColors.add(color)
                    val entry = TitleColorEntity(key, clean, color, now)
                    existingMap[key] = entry
                    toInsert.add(entry)
                }
            }
        if (toInsert.isNotEmpty()) {
            titleColorDao.upsertAll(toInsert)
        }
    }

    suspend fun ensureTitleColor(title: String, explicitColorArgb: Long? = null) {
        val clean = TitleColorHelper.cleanDisplayTitle(title)
        val key = clean.lowercase()
        if (key.isEmpty()) return

        if (explicitColorArgb != null) {
            titleColorDao.upsert(
                TitleColorEntity(
                    normalizedTitle = key,
                    title = clean,
                    colorArgb = explicitColorArgb,
                    updatedAt = System.currentTimeMillis(),
                )
            )
            return
        }

        if (titleColorDao.getByNormalizedTitle(key) == null) {
            val used = titleColorDao.getAllOnce().map { it.colorArgb }.toSet()
            val picked = TitleColorHelper.pickColorForNewTitle(clean, used)
            titleColorDao.upsert(
                TitleColorEntity(
                    normalizedTitle = key,
                    title = clean,
                    colorArgb = picked,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun savePreset(preset: PresetEntity, explicitColorArgb: Long? = null): Long {
        recordTagsUsed(preset.tags)
        ensureTitleColor(preset.title, explicitColorArgb)
        return if (preset.id == 0L) {
            presetDao.insert(preset)
        } else {
            presetDao.update(preset)
            preset.id
        }
    }

    suspend fun togglePresetPinned(preset: PresetEntity) {
        presetDao.update(preset.copy(isPinned = !preset.isPinned))
    }

    suspend fun toggleQuickPresetPinned(
        presetId: Long?,
        title: String,
        workMinutes: Int,
        breakMinutes: Int,
        breakEnabled: Boolean,
        breakTitle: String,
        description: String,
        tags: List<String>,
        purpose: SessionPurpose = SessionPurpose.PRODUCTIVE,
    ): Boolean {
        val allPresets = presetDao.getAllOnce()
        val normalizedDesc = description.trim().lowercase()
        val normalizedTags = tags.map { it.trim().lowercase() }.sorted()

        val match = (if (presetId != null) allPresets.firstOrNull { it.id == presetId } else null)
            ?: allPresets.firstOrNull { candidate ->
                candidate.title.trim().equals(title.trim(), ignoreCase = true) &&
                    candidate.workMinutes == workMinutes &&
                    candidate.breakMinutes == breakMinutes &&
                    candidate.breakEnabled == breakEnabled &&
                    candidate.purpose == purpose &&
                    candidate.description.trim().lowercase() == normalizedDesc &&
                    candidate.tags.map { it.trim().lowercase() }.sorted() == normalizedTags
            }

        return if (match != null) {
            val nextPinned = !match.isPinned
            presetDao.update(match.copy(isPinned = nextPinned))
            nextPinned
        } else {
            recordTagsUsed(tags)
            presetDao.insert(
                PresetEntity(
                    title = title.trim(),
                    workMinutes = workMinutes.coerceIn(1, 180),
                    breakMinutes = breakMinutes.coerceIn(1, 90),
                    breakEnabled = breakEnabled,
                    breakTitle = breakTitle.trim().ifEmpty { "Перерыв" },
                    description = description.trim(),
                    tags = tags,
                    purpose = purpose,
                    isDefault = false,
                    isPinned = true,
                    createdAt = System.currentTimeMillis(),
                )
            )
            true
        }
    }

    suspend fun replaceDailyGoalPlan(items: List<DailyGoalItemEntity>) {
        val dao = dailyGoalItemDao ?: return
        val now = System.currentTimeMillis()
        val normalized = items.mapIndexedNotNull { index, item ->
            val clean = TitleColorHelper.cleanDisplayTitle(item.displayTitle)
            val key = TitleColorHelper.normalizeTitleKey(clean)
            if (key.isEmpty()) return@mapIndexedNotNull null
            item.copy(
                id = 0L,
                normalizedTitle = key,
                displayTitle = clean,
                targetMinutes = item.targetMinutes.coerceIn(1, 720),
                sortOrder = index,
                createdAt = if (item.createdAt > 0L) item.createdAt else now,
            )
        }
        runInTransaction {
            dao.deleteAll()
            if (normalized.isNotEmpty()) {
                dao.insertAll(normalized)
            }
        }
        normalized.forEach { ensureTitleColor(it.displayTitle) }
    }

    suspend fun deletePreset(id: Long) {
        presetDao.softDeleteById(id, System.currentTimeMillis())
    }

    suspend fun deletePresets(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        presetDao.softDeleteByIds(ids.toList(), System.currentTimeMillis())
    }

    suspend fun restorePreset(id: Long) {
        presetDao.restoreById(id)
    }

    suspend fun permanentlyDeletePreset(id: Long) {
        presetDao.deleteById(id)
    }

    suspend fun emptyPresetTrash() {
        presetDao.emptyTrash()
    }

    suspend fun getScheduledSessionsOnce(): List<ScheduledSessionEntity> {
        return scheduledSessionDao?.getAllOnce() ?: emptyList()
    }

    suspend fun getScheduledSessionById(id: Long): ScheduledSessionEntity? {
        return scheduledSessionDao?.getById(id)
    }

    suspend fun saveScheduledSession(
        session: ScheduledSessionEntity,
        explicitColorArgb: Long? = null,
    ): Long {
        val dao = scheduledSessionDao ?: return 0L
        recordTagsUsed(session.tags)
        ensureTitleColor(session.title, explicitColorArgb)
        val normalized = session.copy(
            title = session.title.trim(),
            description = session.description.trim(),
            startMinuteOfDay = session.startMinuteOfDay.coerceIn(0, 23 * 60 + 58),
            endMinuteOfDay = session.endMinuteOfDay.coerceIn(
                (session.startMinuteOfDay + 1).coerceAtMost(23 * 60 + 59),
                23 * 60 + 59,
            ),
            stopwatchAlertMinutes = session.stopwatchAlertMinutes.coerceIn(0, 720),
            breakMinutes = session.breakMinutes.coerceIn(1, 90),
        )
        return if (normalized.id == 0L) {
            dao.insert(normalized)
        } else {
            dao.update(normalized)
            normalized.id
        }
    }

    suspend fun toggleScheduledSessionEnabled(id: Long, enabled: Boolean) {
        scheduledSessionDao?.setEnabled(id, enabled)
    }

    suspend fun markScheduledSessionTriggered(id: Long, dateKey: String) {
        scheduledSessionDao?.markTriggered(id, dateKey)
    }

    suspend fun deleteScheduledSession(id: Long) {
        scheduledSessionDao?.deleteById(id)
    }

    suspend fun saveActivitySchedule(
        normalizedTitle: String,
        displayTitle: String,
        preferredHour: Int?,
        preferredMinute: Int,
        defaultWorkMinutes: Int,
    ) {
        val dao = activityScheduleDao ?: return
        val existing = dao.getByNormalizedTitle(normalizedTitle)
        val now = System.currentTimeMillis()
        dao.upsert(
            (existing ?: ActivityScheduleEntity(
                normalizedTitle = normalizedTitle,
                displayTitle = displayTitle,
            )).copy(
                displayTitle = displayTitle,
                preferredHour = preferredHour?.coerceIn(0, 23),
                preferredMinute = preferredMinute.coerceIn(0, 59),
                defaultWorkMinutes = defaultWorkMinutes.coerceIn(1, 180),
                dismissedDateKey = null,
                snoozedUntilMillis = 0L,
                updatedAt = now,
            )
        )
    }

    suspend fun snoozeActivity(
        normalizedTitle: String,
        displayTitle: String,
        untilMillis: Long,
        defaultWorkMinutes: Int,
    ) {
        val dao = activityScheduleDao ?: return
        val existing = dao.getByNormalizedTitle(normalizedTitle)
        dao.upsert(
            (existing ?: ActivityScheduleEntity(
                normalizedTitle = normalizedTitle,
                displayTitle = displayTitle,
                defaultWorkMinutes = defaultWorkMinutes.coerceIn(1, 180),
            )).copy(
                displayTitle = displayTitle,
                snoozedUntilMillis = untilMillis.coerceAtLeast(0L),
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun dismissActivityForToday(
        normalizedTitle: String,
        displayTitle: String,
        dateKey: String = TypicalActivityHelper.dateKeyFor(),
        defaultWorkMinutes: Int = 15,
    ) {
        val dao = activityScheduleDao ?: return
        val existing = dao.getByNormalizedTitle(normalizedTitle)
        dao.upsert(
            (existing ?: ActivityScheduleEntity(
                normalizedTitle = normalizedTitle,
                displayTitle = displayTitle,
                defaultWorkMinutes = defaultWorkMinutes.coerceIn(1, 180),
            )).copy(
                displayTitle = displayTitle,
                dismissedDateKey = dateKey,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun markActivityNotifiedToday(
        normalizedTitle: String,
        displayTitle: String,
        dateKey: String = TypicalActivityHelper.dateKeyFor(),
        defaultWorkMinutes: Int = 15,
    ) {
        val dao = activityScheduleDao ?: return
        val existing = dao.getByNormalizedTitle(normalizedTitle)
        dao.upsert(
            (existing ?: ActivityScheduleEntity(
                normalizedTitle = normalizedTitle,
                displayTitle = displayTitle,
                defaultWorkMinutes = defaultWorkMinutes.coerceIn(1, 180),
            )).copy(
                displayTitle = displayTitle,
                lastNotifiedDateKey = dateKey,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun clearActivitySchedule(normalizedTitle: String) {
        activityScheduleDao?.deleteByNormalizedTitle(normalizedTitle)
    }

    suspend fun logSession(session: SessionHistoryEntity): Long {
        if (session.type == IntervalType.WORK) {
            ensureTitleColor(session.title)
            if (session.tags.isNotEmpty()) {
                recordTagsUsed(session.tags)
            }
        }
        return sessionHistoryDao.insert(session)
    }

    suspend fun getInProgressSessionsOnce(): List<SessionHistoryEntity> {
        return sessionHistoryDao.getInProgressOnce()
    }

    suspend fun updateLiveSessionCheckpoint(
        id: Long,
        actualDurationSec: Int,
        endTimeMillis: Long,
        plannedDurationSec: Int,
        plannedEndTimeMillis: Long,
        pauseIntervals: List<SessionPauseInterval>,
        status: SessionStatus,
    ) {
        sessionHistoryDao.updateLiveCheckpoint(
            id = id,
            actualDurationSec = actualDurationSec,
            endTimeMillis = endTimeMillis,
            plannedDurationSec = plannedDurationSec,
            plannedEndTimeMillis = plannedEndTimeMillis,
            pauseIntervals = pauseIntervals,
            status = status,
        )
    }

    suspend fun markSessionInterrupted(id: Long) {
        sessionHistoryDao.updateStatusById(id, SessionStatus.INTERRUPTED)
    }

    suspend fun deleteDraftSessionHard(id: Long) {
        sessionHistoryDao.deleteById(id)
    }

    suspend fun saveManualHistorySession(
        session: SessionHistoryEntity,
        explicitColorArgb: Long? = null,
        reconcileIdle: Boolean = true,
    ): Long {
        if (session.type == IntervalType.WORK) {
            ensureTitleColor(session.title, explicitColorArgb)
        }
        if (session.tags.isNotEmpty()) {
            recordTagsUsed(session.tags)
        }
        var savedId = session.id
        runInTransaction {
            if (reconcileIdle && session.type != IntervalType.IDLE) {
                val existing = sessionHistoryDao.getAllOnce()
                val plan = TypicalActivityHelper.computeIdleReconciliationPlan(
                    manualStartMillis = session.startTimeMillis,
                    manualEndMillis = session.endTimeMillis,
                    existingSessions = existing,
                    excludedSessionId = session.id.takeIf { it > 0L },
                )
                plan.deleteIds.forEach { id -> sessionHistoryDao.deleteById(id) }
                plan.updateItems.forEach { updatedIdle -> sessionHistoryDao.update(updatedIdle) }
                if (plan.insertItems.isNotEmpty()) {
                    sessionHistoryDao.insertAll(plan.insertItems)
                }
            }
            savedId = if (session.id == 0L) {
                sessionHistoryDao.insert(session)
            } else {
                sessionHistoryDao.update(session)
                session.id
            }
        }
        return savedId
    }

    suspend fun updateHistoryItem(session: SessionHistoryEntity, explicitColorArgb: Long? = null) {
        saveManualHistorySession(
            session = session,
            explicitColorArgb = explicitColorArgb,
            reconcileIdle = session.type != IntervalType.IDLE,
        )
    }

    suspend fun deleteHistoryItem(id: Long) {
        sessionHistoryDao.softDeleteById(id, System.currentTimeMillis())
    }

    suspend fun deleteHistoryItems(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        sessionHistoryDao.softDeleteByIds(ids.toList(), System.currentTimeMillis())
    }

    suspend fun clearHistory() {
        sessionHistoryDao.softDeleteAll(System.currentTimeMillis())
    }

    suspend fun restoreHistoryItem(id: Long) {
        sessionHistoryDao.restoreById(id)
    }

    suspend fun permanentlyDeleteHistoryItem(id: Long) {
        sessionHistoryDao.deleteById(id)
    }

    suspend fun emptyHistoryTrash() {
        sessionHistoryDao.emptyTrash()
    }

    suspend fun recordTagsUsed(tags: List<String>) {
        val now = System.currentTimeMillis()
        tags.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .forEach { tagName ->
                val existing = tagHistoryDao.getByName(tagName)
                if (existing != null) {
                    tagHistoryDao.upsert(
                        existing.copy(
                            useCount = existing.useCount + 1,
                            lastUsedMillis = now,
                        )
                    )
                } else {
                    tagHistoryDao.upsert(
                        TagHistoryEntity(
                            name = tagName,
                            useCount = 1,
                            lastUsedMillis = now,
                        )
                    )
                }
            }
    }

    suspend fun renameTagEverywhere(oldTag: String, newTag: String) {
        val oldTrimmed = oldTag.trim()
        val newTrimmed = newTag.trim().replace(Regex("\\s+"), " ")
        if (oldTrimmed.isEmpty() || newTrimmed.isEmpty() || oldTrimmed == newTrimmed) return

        val now = System.currentTimeMillis()
        val oldEntity = tagHistoryDao.getByName(oldTrimmed)
        val targetEntity = tagHistoryDao.getByName(newTrimmed)
        if (oldEntity != null) {
            tagHistoryDao.deleteByName(oldTrimmed)
        }
        val mergedCount = (oldEntity?.useCount ?: 0) + (targetEntity?.useCount ?: 0)
        tagHistoryDao.upsert(
            TagHistoryEntity(
                name = newTrimmed,
                useCount = mergedCount.coerceAtLeast(1),
                lastUsedMillis = maxOf(oldEntity?.lastUsedMillis ?: 0L, targetEntity?.lastUsedMillis ?: 0L, now),
            )
        )

        sessionHistoryDao.getAllOnce().forEach { session ->
            if (session.tags.any { it.equals(oldTrimmed, ignoreCase = true) }) {
                val updatedTags = replaceTagInList(session.tags, oldTrimmed, newTrimmed)
                sessionHistoryDao.update(session.copy(tags = updatedTags))
            }
        }

        presetDao.getAllOnce().forEach { preset ->
            if (preset.tags.any { it.equals(oldTrimmed, ignoreCase = true) }) {
                val updatedTags = replaceTagInList(preset.tags, oldTrimmed, newTrimmed)
                presetDao.update(preset.copy(tags = updatedTags))
            }
        }

        scheduledSessionDao?.getAllOnce()?.forEach { scheduled ->
            if (scheduled.tags.any { it.equals(oldTrimmed, ignoreCase = true) }) {
                val updatedTags = replaceTagInList(scheduled.tags, oldTrimmed, newTrimmed)
                scheduledSessionDao.update(scheduled.copy(tags = updatedTags))
            }
        }
    }

    suspend fun exportBackup(settings: AppSettings): BackupPayload {
        return BackupPayload(
            schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtMillis = System.currentTimeMillis(),
            presets = presetDao.getAllIncludingTrashOnce(),
            history = sessionHistoryDao.getAllIncludingTrashOnce(),
            tagHistory = tagHistoryDao.getAllOnce(),
            titleColors = titleColorDao.getAllOnce(),
            activitySchedules = activityScheduleDao?.getAllOnce() ?: emptyList(),
            dailyGoalItems = dailyGoalItemDao?.getAllOnce() ?: emptyList(),
            scheduledSessions = scheduledSessionDao?.getAllOnce() ?: emptyList(),
            settings = settings,
        )
    }

    suspend fun importBackup(
        payload: BackupPayload,
        mode: ImportMode,
        settingsRepository: SettingsRepository,
    ) {
        when (mode) {
            ImportMode.REPLACE -> {
                runInTransaction {
                    sessionHistoryDao.deleteAll()
                    presetDao.deleteAll()
                    tagHistoryDao.deleteAll()
                    titleColorDao.deleteAll()
                    activityScheduleDao?.deleteAll()
                    dailyGoalItemDao?.deleteAll()
                    scheduledSessionDao?.deleteAll()

                    if (payload.presets.isNotEmpty()) {
                        presetDao.insertAll(payload.presets.map { it.copy(id = 0L) })
                    }
                    if (payload.history.isNotEmpty()) {
                        sessionHistoryDao.insertAll(payload.history.map { it.copy(id = 0L) })
                    }
                    if (payload.tagHistory.isNotEmpty()) {
                        tagHistoryDao.upsertAll(payload.tagHistory)
                    }
                    if (payload.titleColors.isNotEmpty()) {
                        titleColorDao.upsertAll(payload.titleColors)
                    }
                    if (payload.activitySchedules.isNotEmpty()) {
                        activityScheduleDao?.upsertAll(payload.activitySchedules)
                    }
                    if (payload.dailyGoalItems.isNotEmpty()) {
                        dailyGoalItemDao?.insertAll(payload.dailyGoalItems.mapIndexed { index, item ->
                            item.copy(id = 0L, sortOrder = index)
                        })
                    }
                    if (payload.scheduledSessions.isNotEmpty()) {
                        scheduledSessionDao?.insertAll(payload.scheduledSessions.map { it.copy(id = 0L) })
                    }
                    ensureColorsForExistingTitlesLocked()
                }
                settingsRepository.restoreAll(payload.settings)
            }
            ImportMode.MERGE -> {
                runInTransaction {
                    val existingPresets = presetDao.getAllIncludingTrashOnce()
                    val existingPresetKeys = existingPresets.associateBy { presetSignature(it) }.toMutableMap()
                    val presetsToInsert = mutableListOf<PresetEntity>()

                    payload.presets.forEach { incoming ->
                        val sig = presetSignature(incoming)
                        val existing = existingPresetKeys[sig]
                        if (existing == null) {
                            presetsToInsert.add(incoming.copy(id = 0L))
                            existingPresetKeys[sig] = incoming
                        } else if (existing.deletedAtMillis == null && incoming.isPinned && !existing.isPinned) {
                            presetDao.update(existing.copy(isPinned = true))
                        }
                    }
                    if (presetsToInsert.isNotEmpty()) {
                        presetDao.insertAll(presetsToInsert)
                    }

                    val existingSessions = sessionHistoryDao.getAllIncludingTrashOnce()
                    val existingSessionKeys = existingSessions.map { sessionSignature(it) }.toMutableSet()
                    val sessionsToInsert = payload.history.filter { incoming ->
                        existingSessionKeys.add(sessionSignature(incoming))
                    }.map { it.copy(id = 0L) }
                    if (sessionsToInsert.isNotEmpty()) {
                        sessionHistoryDao.insertAll(sessionsToInsert)
                    }

                    val existingTags = tagHistoryDao.getAllOnce().associateBy { it.name.lowercase() }
                    val mergedTags = payload.tagHistory.map { incoming ->
                        val cur = existingTags[incoming.name.lowercase()]
                        if (cur != null) {
                            cur.copy(
                                useCount = maxOf(cur.useCount, incoming.useCount),
                                lastUsedMillis = maxOf(cur.lastUsedMillis, incoming.lastUsedMillis),
                            )
                        } else {
                            incoming
                        }
                    }
                    if (mergedTags.isNotEmpty()) {
                        tagHistoryDao.upsertAll(mergedTags)
                    }

                    // Ensure tags referenced in imported presets/history are also present in tag history
                    val derivedTags = (payload.presets.flatMap { it.tags } + payload.history.flatMap { it.tags })
                        .distinctBy { it.lowercase() }
                    if (derivedTags.isNotEmpty()) {
                        recordTagsUsed(derivedTags)
                    }

                    val existingColors = titleColorDao.getAllOnce().associateBy { it.normalizedTitle }
                    val mergedColors = payload.titleColors.mapNotNull { incoming ->
                        val cur = existingColors[incoming.normalizedTitle]
                        if (cur == null || incoming.updatedAt > cur.updatedAt) incoming else null
                    }
                    if (mergedColors.isNotEmpty()) {
                        titleColorDao.upsertAll(mergedColors)
                    }

                    val scheduleDao = activityScheduleDao
                    if (scheduleDao != null && payload.activitySchedules.isNotEmpty()) {
                        val existingSchedules = scheduleDao.getAllOnce().associateBy { it.normalizedTitle }
                        val mergedSchedules = payload.activitySchedules.mapNotNull { incoming ->
                            val cur = existingSchedules[incoming.normalizedTitle]
                            if (cur == null || incoming.updatedAt > cur.updatedAt) incoming else null
                        }
                        if (mergedSchedules.isNotEmpty()) {
                            scheduleDao.upsertAll(mergedSchedules)
                        }
                    }

                    val goalDao = dailyGoalItemDao
                    if (goalDao != null && payload.dailyGoalItems.isNotEmpty()) {
                        val existingGoalKeys = goalDao.getAllOnce().map { it.normalizedTitle }.toMutableSet()
                        var nextOrder = existingGoalKeys.size
                        val newGoals = payload.dailyGoalItems.filter { incoming ->
                            val key = TitleColorHelper.normalizeTitleKey(incoming.displayTitle)
                            key.isNotEmpty() && existingGoalKeys.add(key)
                        }.map { incoming ->
                            val clean = TitleColorHelper.cleanDisplayTitle(incoming.displayTitle)
                            incoming.copy(
                                id = 0L,
                                normalizedTitle = TitleColorHelper.normalizeTitleKey(clean),
                                displayTitle = clean,
                                sortOrder = nextOrder++,
                            )
                        }
                        if (newGoals.isNotEmpty()) {
                            goalDao.insertAll(newGoals)
                        }
                    }
                    val schedSessionDao = scheduledSessionDao
                    if (schedSessionDao != null && payload.scheduledSessions.isNotEmpty()) {
                        val existingKeys = schedSessionDao.getAllOnce()
                            .map { scheduledSessionSignature(it) }
                            .toMutableSet()
                        val toInsert = payload.scheduledSessions.filter { incoming ->
                            existingKeys.add(scheduledSessionSignature(incoming))
                        }.map { it.copy(id = 0L) }
                        if (toInsert.isNotEmpty()) {
                            schedSessionDao.insertAll(toInsert)
                        }
                    }
                    ensureColorsForExistingTitlesLocked()
                }
            }
        }
    }

    companion object {
        fun replaceTagInList(tags: List<String>, oldTag: String, newTag: String): List<String> {
            val result = mutableListOf<String>()
            tags.forEach { current ->
                val candidate = if (current.equals(oldTag, ignoreCase = true)) newTag else current
                if (result.none { it.equals(candidate, ignoreCase = true) }) {
                    result.add(candidate)
                }
            }
            return result
        }

        private fun presetSignature(p: PresetEntity): String {
            val normTags = p.tags.map { it.trim().lowercase() }.sorted().joinToString(",")
            return "${p.title.trim().lowercase()}|${p.workMinutes}|${p.breakMinutes}|${p.breakEnabled}|${p.breakTitle.trim().lowercase()}|${p.purpose.name}|${p.description.trim().lowercase()}|$normTags"
        }

        private fun sessionSignature(s: SessionHistoryEntity): String {
            return "${s.startTimeMillis}|${s.type.name}|${s.purpose.name}|${s.title.trim().lowercase()}|${s.actualDurationSec}"
        }

        private fun scheduledSessionSignature(s: ScheduledSessionEntity): String {
            return "${s.title.trim().lowercase()}|${s.dateKey}|${s.startMinuteOfDay}|${s.endMinuteOfDay}|${s.timingMode.name}|${s.repeatType.name}|${s.weekdaysMask}"
        }
    }
}
