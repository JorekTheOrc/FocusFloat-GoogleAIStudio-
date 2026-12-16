package com.example.data.model

import androidx.compose.runtime.Immutable
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TitleColorEntity
import kotlin.math.abs
import kotlin.random.Random

@Immutable
data class TitleAutofillTemplate(
    val title: String,
    val workMinutes: Int,
    val breakMinutes: Int?,
    val breakEnabled: Boolean? = null,
    val breakTitle: String?,
    val description: String,
    val tags: List<String>,
    val purpose: SessionPurpose = SessionPurpose.PRODUCTIVE,
    val colorArgb: Long?,
    val sourceIsPreset: Boolean,
)

@Immutable
data class ColorConflictEvaluation(
    val usedByOtherTitle: String?,
    val sharedTitleExists: Boolean,
    val currentAssignedColorForTitle: Long?,
    val freeColorSuggestions: List<Long>,
) {
    fun hasNotice(selectedColorArgb: Long, manuallyEditedColor: Boolean): Boolean {
        if (usedByOtherTitle != null) return true
        return manuallyEditedColor && sharedTitleExists && selectedColorArgb != currentAssignedColorForTitle
    }
}

object TitleColorHelper {
    val PALETTE: List<Long> = listOf(
        0xFF4F6DFFL, // Indigo
        0xFF10B981L, // Emerald
        0xFFF97316L, // Coral Orange
        0xFF8B5CF6L, // Violet
        0xFFEC4899L, // Rose Pink
        0xFF06B6D4L, // Cyan
        0xFFF59E0BL, // Amber Gold
        0xFF3B82F6L, // Cobalt Blue
        0xFF14B8A6L, // Teal
        0xFFEF4444L, // Crimson
        0xFF84CC16L, // Lime
        0xFFA855F7L, // Orchid
        0xFF0EA5E9L, // Sky Blue
        0xFFF43F5EL, // Raspberry
        0xFF22C55EL, // Fresh Green
        0xFF6366F1L, // Periwinkle
    )

    fun cleanDisplayTitle(raw: String): String {
        return raw.trim().replace(Regex("\\s+"), " ")
    }

    fun normalizeTitleKey(raw: String): String {
        return cleanDisplayTitle(raw).lowercase()
    }

    fun pickColorForNewTitle(
        title: String,
        usedColors: Set<Long>,
    ): Long {
        val free = PALETTE.firstOrNull { it !in usedColors }
        if (free != null) return free
        val key = normalizeTitleKey(title)
        return PALETTE[abs(key.hashCode()) % PALETTE.size]
    }

    fun pickRandomFreeColors(
        usedColors: Set<Long>,
        count: Int = 3,
        excludeColor: Long? = null,
        random: Random = Random.Default,
    ): List<Long> {
        val unused = PALETTE.filter { it !in usedColors && it != excludeColor }.shuffled(random)
        if (unused.size >= count) return unused.take(count)

        val fallback = PALETTE.filter { it != excludeColor && it !in unused }.shuffled(random)
        return (unused + fallback).take(count)
    }

    fun buildTitleSuggestions(
        presets: List<PresetEntity>,
        history: List<SessionHistoryEntity>,
        query: String,
        limit: Int = 8,
    ): List<String> {
        val cleanedQuery = cleanDisplayTitle(query).lowercase()
        val seenKeys = mutableSetOf<String>()
        val candidates = mutableListOf<Pair<Long, String>>()

        history
            .asSequence()
            .filter { it.type == IntervalType.WORK }
            .sortedByDescending { it.startTimeMillis }
            .forEach { session ->
                val clean = cleanDisplayTitle(session.title)
                val key = clean.lowercase()
                if (clean.isNotEmpty() && seenKeys.add(key)) {
                    candidates.add(session.startTimeMillis to clean)
                }
            }

        presets
            .asSequence()
            .sortedByDescending { it.createdAt }
            .forEach { preset ->
                val clean = cleanDisplayTitle(preset.title)
                val key = clean.lowercase()
                if (clean.isNotEmpty() && seenKeys.add(key)) {
                    candidates.add(preset.createdAt to clean)
                }
            }

        return candidates
            .sortedByDescending { it.first }
            .map { it.second }
            .filter { title ->
                cleanedQuery.isEmpty() || title.lowercase().contains(cleanedQuery)
            }
            .take(limit)
    }

    fun findExactTitleMatch(
        rawTitle: String,
        presets: List<PresetEntity>,
        history: List<SessionHistoryEntity>,
        titleColors: Map<String, Long>,
        excludedPresetId: Long? = null,
        excludedHistoryId: Long? = null,
    ): TitleAutofillTemplate? {
        val key = normalizeTitleKey(rawTitle)
        if (key.isEmpty()) return null

        val matchingPreset = presets
            .filter { it.id != excludedPresetId && normalizeTitleKey(it.title) == key }
            .maxByOrNull { it.createdAt }

        val matchingSession = history
            .filter {
                it.type == IntervalType.WORK &&
                    it.id != excludedHistoryId &&
                    normalizeTitleKey(it.title) == key
            }
            .maxByOrNull { it.startTimeMillis }

        if (matchingPreset == null && matchingSession == null) return null

        val sharedColor = titleColors[key]

        return when {
            matchingSession != null && matchingPreset != null -> {
                val useSessionPrimary = matchingSession.startTimeMillis >= matchingPreset.createdAt
                TitleAutofillTemplate(
                    title = if (useSessionPrimary) matchingSession.title else matchingPreset.title,
                    workMinutes = if (useSessionPrimary) {
                        (matchingSession.plannedDurationSec / 60).coerceIn(1, 180)
                    } else {
                        matchingPreset.workMinutes
                    },
                    breakMinutes = matchingPreset.breakMinutes,
                    breakEnabled = matchingPreset.breakEnabled,
                    breakTitle = matchingPreset.breakTitle,
                    description = if (useSessionPrimary && matchingSession.description.isNotBlank()) {
                        matchingSession.description
                    } else {
                        matchingPreset.description
                    },
                    tags = if (useSessionPrimary && matchingSession.tags.isNotEmpty()) {
                        matchingSession.tags
                    } else {
                        matchingPreset.tags
                    },
                    purpose = if (useSessionPrimary) matchingSession.purpose else matchingPreset.purpose,
                    colorArgb = sharedColor,
                    sourceIsPreset = !useSessionPrimary,
                )
            }
            matchingPreset != null -> TitleAutofillTemplate(
                title = matchingPreset.title,
                workMinutes = matchingPreset.workMinutes,
                breakMinutes = matchingPreset.breakMinutes,
                breakEnabled = matchingPreset.breakEnabled,
                breakTitle = matchingPreset.breakTitle,
                description = matchingPreset.description,
                tags = matchingPreset.tags,
                purpose = matchingPreset.purpose,
                colorArgb = sharedColor,
                sourceIsPreset = true,
            )
            else -> {
                val s = matchingSession!!
                TitleAutofillTemplate(
                    title = s.title,
                    workMinutes = (s.plannedDurationSec / 60).coerceIn(1, 180),
                    breakMinutes = null,
                    breakEnabled = false,
                    breakTitle = null,
                    description = s.description,
                    tags = s.tags,
                    purpose = s.purpose,
                    colorArgb = sharedColor,
                    sourceIsPreset = false,
                )
            }
        }
    }

    fun evaluateColorConflict(
        rawTitle: String,
        candidateColorArgb: Long,
        titleColors: List<TitleColorEntity>,
        presets: List<PresetEntity>,
        history: List<SessionHistoryEntity>,
        excludedPresetId: Long? = null,
        excludedHistoryId: Long? = null,
        random: Random = Random.Default,
    ): ColorConflictEvaluation {
        val key = normalizeTitleKey(rawTitle)
        val otherColorHolder = titleColors.firstOrNull {
            it.normalizedTitle != key && it.colorArgb == candidateColorArgb
        }
        val currentAssigned = if (key.isNotEmpty()) {
            titleColors.firstOrNull { it.normalizedTitle == key }?.colorArgb
        } else {
            null
        }
        val sharedExists = key.isNotEmpty() && (
            presets.any { it.id != excludedPresetId && normalizeTitleKey(it.title) == key } ||
                history.any {
                    it.type == IntervalType.WORK &&
                        it.id != excludedHistoryId &&
                        normalizeTitleKey(it.title) == key
                }
            )

        val usedColors = titleColors.map { it.colorArgb }.toSet()
        val freeSuggestions = pickRandomFreeColors(
            usedColors = usedColors,
            count = 3,
            excludeColor = candidateColorArgb,
            random = random,
        )

        return ColorConflictEvaluation(
            usedByOtherTitle = otherColorHolder?.title,
            sharedTitleExists = sharedExists,
            currentAssignedColorForTitle = currentAssigned,
            freeColorSuggestions = freeSuggestions,
        )
    }
}
