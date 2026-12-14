package com.example.data.repository

import com.example.data.backup.BackupPayload
import com.example.data.backup.ImportMode
import com.example.data.local.PresetDao
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryDao
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryDao
import com.example.data.local.TagHistoryEntity
import com.example.data.local.TitleColorDao
import com.example.data.local.TitleColorEntity
import com.example.data.model.IntervalType
import com.example.data.model.TitleColorHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FocusRepository(
    private val presetDao: PresetDao,
    private val sessionHistoryDao: SessionHistoryDao,
    private val tagHistoryDao: TagHistoryDao,
    private val titleColorDao: TitleColorDao,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() },
) {
    private val seedMutex = Mutex()

    val presets: Flow<List<PresetEntity>> = presetDao.observeAll()
    val history: Flow<List<SessionHistoryEntity>> = sessionHistoryDao.observeAll()
    val tagHistory: Flow<List<TagHistoryEntity>> = tagHistoryDao.observeAll()
    val titleColors: Flow<List<TitleColorEntity>> = titleColorDao.observeAll()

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
                            breakTitle = "Перерыв",
                            isDefault = true,
                            isPinned = true,
                            createdAt = now,
                        ),
                        PresetEntity(
                            title = "Classic Pomodoro",
                            workMinutes = 25,
                            breakMinutes = 5,
                            breakTitle = "Перерыв",
                            isDefault = true,
                            isPinned = true,
                            createdAt = now + 1,
                        ),
                        PresetEntity(
                            title = "Quick Sprint",
                            workMinutes = 15,
                            breakMinutes = 3,
                            breakTitle = "Перерыв",
                            isDefault = true,
                            isPinned = false,
                            createdAt = now + 2,
                        ),
                        PresetEntity(
                            title = "Study Block",
                            workMinutes = 45,
                            breakMinutes = 15,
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
        breakTitle: String,
        description: String,
        tags: List<String>,
    ): Boolean {
        val allPresets = presetDao.getAllOnce()
        val normalizedDesc = description.trim().lowercase()
        val normalizedTags = tags.map { it.trim().lowercase() }.sorted()

        val match = (if (presetId != null) allPresets.firstOrNull { it.id == presetId } else null)
            ?: allPresets.firstOrNull { candidate ->
                candidate.title.trim().equals(title.trim(), ignoreCase = true) &&
                    candidate.workMinutes == workMinutes &&
                    candidate.breakMinutes == breakMinutes &&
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
                    breakTitle = breakTitle.trim().ifEmpty { "Перерыв" },
                    description = description.trim(),
                    tags = tags,
                    isDefault = false,
                    isPinned = true,
                    createdAt = System.currentTimeMillis(),
                )
            )
            true
        }
    }

    suspend fun deletePreset(id: Long) {
        presetDao.deleteById(id)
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

    suspend fun updateHistoryItem(session: SessionHistoryEntity, explicitColorArgb: Long? = null) {
        if (session.type == IntervalType.WORK) {
            ensureTitleColor(session.title, explicitColorArgb)
        }
        if (session.tags.isNotEmpty()) {
            recordTagsUsed(session.tags)
        }
        sessionHistoryDao.update(session)
    }

    suspend fun deleteHistoryItem(id: Long) {
        sessionHistoryDao.deleteById(id)
    }

    suspend fun clearHistory() {
        sessionHistoryDao.deleteAll()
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
    }

    suspend fun exportBackup(settings: AppSettings): BackupPayload {
        return BackupPayload(
            schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtMillis = System.currentTimeMillis(),
            presets = presetDao.getAllOnce(),
            history = sessionHistoryDao.getAllOnce(),
            tagHistory = tagHistoryDao.getAllOnce(),
            titleColors = titleColorDao.getAllOnce(),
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
                    ensureColorsForExistingTitlesLocked()
                }
                settingsRepository.restoreAll(payload.settings)
            }
            ImportMode.MERGE -> {
                runInTransaction {
                    val existingPresets = presetDao.getAllOnce()
                    val existingPresetKeys = existingPresets.associateBy { presetSignature(it) }.toMutableMap()
                    val presetsToInsert = mutableListOf<PresetEntity>()

                    payload.presets.forEach { incoming ->
                        val sig = presetSignature(incoming)
                        val existing = existingPresetKeys[sig]
                        if (existing == null) {
                            presetsToInsert.add(incoming.copy(id = 0L))
                            existingPresetKeys[sig] = incoming
                        } else if (incoming.isPinned && !existing.isPinned) {
                            presetDao.update(existing.copy(isPinned = true))
                        }
                    }
                    if (presetsToInsert.isNotEmpty()) {
                        presetDao.insertAll(presetsToInsert)
                    }

                    val existingSessions = sessionHistoryDao.getAllOnce()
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
            return "${p.title.trim().lowercase()}|${p.workMinutes}|${p.breakMinutes}|${p.description.trim().lowercase()}|$normTags"
        }

        private fun sessionSignature(s: SessionHistoryEntity): String {
            return "${s.startTimeMillis}|${s.type.name}|${s.title.trim().lowercase()}|${s.actualDurationSec}"
        }
    }
}
