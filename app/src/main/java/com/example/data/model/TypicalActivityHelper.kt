package com.example.data.model

import androidx.compose.runtime.Immutable
import com.example.data.local.ActivityScheduleEntity
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class PastWorkTemplate(
    val normalizedTitle: String,
    val title: String,
    val description: String,
    val tags: List<String>,
    val typicalDurationSec: Int,
    val typicalWorkMinutes: Int,
    val colorArgb: Long?,
    val usageCount: Int,
    val lastUsedMillis: Long,
    val usualHour: Int? = null,
    val usualMinute: Int = 0,
    val avgActualMinutes: Int = typicalWorkMinutes,
    val purpose: SessionPurpose = SessionPurpose.PRODUCTIVE,
) {
    fun formattedUsualTime(): String? {
        val h = usualHour ?: return null
        return String.format(Locale.US, "%02d:%02d", h, usualMinute)
    }
}

@Immutable
data class RankedPastTemplate(
    val template: PastWorkTemplate,
    val score: Int,
    val matchedByTitle: Boolean,
    val matchedByTime: Boolean,
    val matchedByDuration: Boolean,
)

data class IdleReconciliationPlan(
    val deleteIds: List<Long>,
    val updateItems: List<SessionHistoryEntity>,
    val insertItems: List<SessionHistoryEntity>,
    val trimmedSeconds: Int,
) {
    val hasOverlap: Boolean
        get() = trimmedSeconds > 0 || deleteIds.isNotEmpty() || updateItems.isNotEmpty()
}

enum class TypicalActivitySuggestionKind {
    TIME_WINDOW_DUE,
    FLEXIBLE_SUGGESTION,
}

@Immutable
data class TypicalActivityProfile(
    val normalizedTitle: String,
    val displayTitle: String,
    val sessionCount: Int,
    val typicalWorkMinutes: Int,
    val typicalDescription: String,
    val typicalTags: List<String>,
    val colorArgb: Long?,
    val suggestedHour: Int?,
    val suggestedMinute: Int,
    val isUserConfiguredTime: Boolean,
    val snoozedUntilMillis: Long,
    val dismissedDateKey: String?,
    val lastNotifiedDateKey: String?,
    val doneToday: Boolean,
    val purpose: SessionPurpose = SessionPurpose.PRODUCTIVE,
) {
    fun formattedPreferredTime(): String? {
        val h = suggestedHour ?: return null
        return String.format(Locale.US, "%02d:%02d", h, suggestedMinute)
    }
}

@Immutable
data class TypicalActivitySuggestion(
    val profile: TypicalActivityProfile,
    val kind: TypicalActivitySuggestionKind,
)

object TypicalActivityHelper {
    private const val MIN_OCCURRENCES = 2
    private const val MIN_WORK_SEC = 60

    fun dateKeyFor(millis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date(millis))
    }

    fun buildPastWorkTemplates(
        history: List<SessionHistoryEntity>,
        presets: List<PresetEntity>,
        titleColorMap: Map<String, Long>,
        schedules: List<ActivityScheduleEntity> = emptyList(),
        excludedHistoryId: Long? = null,
        limit: Int = 12,
    ): List<PastWorkTemplate> {
        val scheduleByKey = schedules.associateBy { it.normalizedTitle }
        val workHistory = history
            .filter {
                it.type == IntervalType.WORK &&
                    it.status != SessionStatus.IN_PROGRESS &&
                    it.id != excludedHistoryId &&
                    it.actualDurationSec >= MIN_WORK_SEC &&
                    TitleColorHelper.normalizeTitleKey(it.title).isNotEmpty()
            }
            .sortedByDescending { it.startTimeMillis }

        val grouped = workHistory.groupBy { TitleColorHelper.normalizeTitleKey(it.title) }
        val result = mutableListOf<PastWorkTemplate>()
        val seenKeys = mutableSetOf<String>()

        grouped.values
            .sortedByDescending { sessions -> sessions.maxOf { it.startTimeMillis } }
            .forEach { sessions ->
                val latest = sessions.first()
                val key = TitleColorHelper.normalizeTitleKey(latest.title)
                if (seenKeys.add(key)) {
                    val avgActualSec = sessions
                        .map { it.actualDurationSec.coerceAtLeast(MIN_WORK_SEC) }
                        .average()
                        .roundToInt()
                        .coerceAtLeast(MIN_WORK_SEC)
                    val avgActualMinutes = (avgActualSec / 60).coerceIn(1, 180)
                    val presetFallback = presets.firstOrNull {
                        TitleColorHelper.normalizeTitleKey(it.title) == key
                    }
                    val savedSchedule = scheduleByKey[key]
                    val detectedTime = detectPreferredTimeOfDay(sessions)
                    val usualHour = savedSchedule?.preferredHour ?: detectedTime?.first
                    val usualMinute = if (savedSchedule?.preferredHour != null) {
                        savedSchedule.preferredMinute
                    } else {
                        detectedTime?.second ?: 0
                    }
                    result.add(
                        PastWorkTemplate(
                            normalizedTitle = key,
                            title = TitleColorHelper.cleanDisplayTitle(latest.title),
                            description = latest.description.ifBlank { presetFallback?.description.orEmpty() },
                            tags = latest.tags.ifEmpty { presetFallback?.tags.orEmpty() },
                            typicalDurationSec = avgActualSec,
                            typicalWorkMinutes = avgActualMinutes,
                            colorArgb = titleColorMap[key],
                            usageCount = sessions.size,
                            lastUsedMillis = latest.startTimeMillis,
                            usualHour = usualHour,
                            usualMinute = usualMinute,
                            avgActualMinutes = avgActualMinutes,
                            purpose = latest.purpose,
                        )
                    )
                }
            }

        presets.forEach { preset ->
            val key = TitleColorHelper.normalizeTitleKey(preset.title)
            if (key.isNotEmpty() && seenKeys.add(key)) {
                val savedSchedule = scheduleByKey[key]
                result.add(
                    PastWorkTemplate(
                        normalizedTitle = key,
                        title = TitleColorHelper.cleanDisplayTitle(preset.title),
                        description = preset.description,
                        tags = preset.tags,
                        typicalDurationSec = preset.workMinutes * 60,
                        typicalWorkMinutes = preset.workMinutes.coerceIn(1, 180),
                        colorArgb = titleColorMap[key],
                        usageCount = 0,
                        lastUsedMillis = preset.createdAt,
                        usualHour = savedSchedule?.preferredHour,
                        usualMinute = savedSchedule?.preferredMinute ?: 0,
                        avgActualMinutes = preset.workMinutes.coerceIn(1, 180),
                        purpose = preset.purpose,
                    )
                )
            }
        }

        return result.take(limit)
    }

    fun rankTemplatesForManualEntry(
        templates: List<PastWorkTemplate>,
        queryTitle: String = "",
        enteredStartMinutesOfDay: Int? = null,
        enteredDurationMinutes: Int? = null,
    ): List<RankedPastTemplate> {
        val normalizedQuery = TitleColorHelper.cleanDisplayTitle(queryTitle).lowercase()
        return templates.map { tpl ->
            var score = 0
            var matchedByTitle = false
            var matchedByTime = false
            var matchedByDuration = false

            if (normalizedQuery.isNotEmpty()) {
                val lowerTitle = tpl.normalizedTitle
                when {
                    lowerTitle == normalizedQuery -> {
                        score += 140
                        matchedByTitle = true
                    }
                    lowerTitle.startsWith(normalizedQuery) -> {
                        score += 110
                        matchedByTitle = true
                    }
                    lowerTitle.contains(normalizedQuery) ||
                        tpl.tags.any { it.lowercase().contains(normalizedQuery) } -> {
                        score += 85
                        matchedByTitle = true
                    }
                }
            }

            if (enteredStartMinutesOfDay != null && tpl.usualHour != null) {
                val usualMinOfDay = tpl.usualHour * 60 + tpl.usualMinute
                val diffMin = circularMinuteDiff(enteredStartMinutesOfDay, usualMinOfDay)
                when {
                    diffMin <= 30 -> {
                        score += 55
                        matchedByTime = true
                    }
                    diffMin <= 90 -> {
                        score += 35
                        matchedByTime = true
                    }
                    diffMin <= 150 -> {
                        score += 12
                    }
                }
            }

            if (enteredDurationMinutes != null && enteredDurationMinutes > 0) {
                val durDiff = abs(enteredDurationMinutes - tpl.avgActualMinutes)
                when {
                    durDiff <= 3 -> {
                        score += 28
                        matchedByDuration = true
                    }
                    durDiff <= 7 -> {
                        score += 14
                        matchedByDuration = true
                    }
                }
            }

            score += minOf(tpl.usageCount, 6) * 2

            RankedPastTemplate(
                template = tpl,
                score = score,
                matchedByTitle = matchedByTitle,
                matchedByTime = matchedByTime,
                matchedByDuration = matchedByDuration,
            )
        }.sortedWith(
            compareByDescending<RankedPastTemplate> { it.score }
                .thenByDescending { it.template.usageCount }
                .thenByDescending { it.template.lastUsedMillis }
        )
    }

    fun computeIdleReconciliationPlan(
        manualStartMillis: Long,
        manualEndMillis: Long,
        existingSessions: List<SessionHistoryEntity>,
        excludedSessionId: Long? = null,
        minRemainingSec: Int = MIN_WORK_SEC,
    ): IdleReconciliationPlan {
        if (manualEndMillis <= manualStartMillis) {
            return IdleReconciliationPlan(emptyList(), emptyList(), emptyList(), 0)
        }

        val deleteIds = mutableListOf<Long>()
        val updateItems = mutableListOf<SessionHistoryEntity>()
        val insertItems = mutableListOf<SessionHistoryEntity>()
        var trimmedSeconds = 0

        existingSessions.forEach { session ->
            if (session.type != IntervalType.IDLE) return@forEach
            if (excludedSessionId != null && session.id == excludedSessionId) return@forEach
            if (session.endTimeMillis <= manualStartMillis || session.startTimeMillis >= manualEndMillis) {
                return@forEach
            }

            val overlapStart = maxOf(session.startTimeMillis, manualStartMillis)
            val overlapEnd = minOf(session.endTimeMillis, manualEndMillis)
            if (overlapEnd > overlapStart) {
                trimmedSeconds += ((overlapEnd - overlapStart) / 1000L).toInt().coerceAtLeast(0)
            }

            val leftMs = (manualStartMillis - session.startTimeMillis).coerceAtLeast(0L)
            val rightMs = (session.endTimeMillis - manualEndMillis).coerceAtLeast(0L)
            val leftSec = (leftMs / 1000L).toInt()
            val rightSec = (rightMs / 1000L).toInt()
            val keepLeft = leftSec >= minRemainingSec
            val keepRight = rightSec >= minRemainingSec

            when {
                !keepLeft && !keepRight -> {
                    if (session.id > 0L) deleteIds.add(session.id)
                }
                keepLeft && !keepRight -> {
                    updateItems.add(
                        session.copy(
                            endTimeMillis = manualStartMillis,
                            plannedEndTimeMillis = manualStartMillis,
                            actualDurationSec = leftSec,
                            plannedDurationSec = leftSec,
                        )
                    )
                }
                !keepLeft && keepRight -> {
                    updateItems.add(
                        session.copy(
                            startTimeMillis = manualEndMillis,
                            actualDurationSec = rightSec,
                            plannedDurationSec = rightSec,
                        )
                    )
                }
                else -> {
                    updateItems.add(
                        session.copy(
                            endTimeMillis = manualStartMillis,
                            plannedEndTimeMillis = manualStartMillis,
                            actualDurationSec = leftSec,
                            plannedDurationSec = leftSec,
                        )
                    )
                    insertItems.add(
                        session.copy(
                            id = 0L,
                            startTimeMillis = manualEndMillis,
                            actualDurationSec = rightSec,
                            plannedDurationSec = rightSec,
                        )
                    )
                }
            }
        }

        return IdleReconciliationPlan(
            deleteIds = deleteIds,
            updateItems = updateItems,
            insertItems = insertItems,
            trimmedSeconds = trimmedSeconds,
        )
    }

    fun analyzeTypicalActivities(
        history: List<SessionHistoryEntity>,
        schedules: List<ActivityScheduleEntity>,
        titleColorMap: Map<String, Long>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<TypicalActivityProfile> {
        val todayKey = dateKeyFor(nowMillis)
        val scheduleByKey = schedules.associateBy { it.normalizedTitle }

        val workByKey = history
            .filter {
                it.type == IntervalType.WORK &&
                    it.status != SessionStatus.IN_PROGRESS &&
                    it.actualDurationSec >= MIN_WORK_SEC &&
                    TitleColorHelper.normalizeTitleKey(it.title).isNotEmpty()
            }
            .sortedByDescending { it.startTimeMillis }
            .groupBy { TitleColorHelper.normalizeTitleKey(it.title) }

        val allKeys = (workByKey.keys + scheduleByKey.keys).distinct()
        val profiles = mutableListOf<TypicalActivityProfile>()

        allKeys.forEach { key ->
            val sessions = workByKey[key].orEmpty()
            val savedSchedule = scheduleByKey[key]
            val hasCustomSchedule = savedSchedule?.preferredHour != null

            if (sessions.size < MIN_OCCURRENCES && !hasCustomSchedule) {
                return@forEach
            }

            val latest = sessions.firstOrNull()
            val displayTitle = savedSchedule?.displayTitle
                ?.takeIf { it.isNotBlank() }
                ?: latest?.let { TitleColorHelper.cleanDisplayTitle(it.title) }
                ?: return@forEach

            val typicalWorkMinutes = if (sessions.isNotEmpty()) {
                val sortedMins = sessions
                    .map { (it.actualDurationSec / 60).coerceIn(1, 180) }
                    .sorted()
                sortedMins[sortedMins.size / 2]
            } else {
                savedSchedule?.defaultWorkMinutes?.coerceIn(1, 180) ?: 15
            }

            val detectedTime = detectPreferredTimeOfDay(sessions)
            val suggestedHour = savedSchedule?.preferredHour ?: detectedTime?.first
            val suggestedMinute = if (savedSchedule?.preferredHour != null) {
                savedSchedule.preferredMinute
            } else {
                detectedTime?.second ?: 0
            }

            val doneToday = sessions.any { dateKeyFor(it.startTimeMillis) == todayKey }

            profiles.add(
                TypicalActivityProfile(
                    normalizedTitle = key,
                    displayTitle = displayTitle,
                    sessionCount = sessions.size,
                    typicalWorkMinutes = typicalWorkMinutes,
                    typicalDescription = latest?.description.orEmpty(),
                    typicalTags = latest?.tags.orEmpty(),
                    colorArgb = titleColorMap[key],
                    suggestedHour = suggestedHour,
                    suggestedMinute = suggestedMinute,
                    isUserConfiguredTime = hasCustomSchedule,
                    snoozedUntilMillis = savedSchedule?.snoozedUntilMillis ?: 0L,
                    dismissedDateKey = savedSchedule?.dismissedDateKey,
                    lastNotifiedDateKey = savedSchedule?.lastNotifiedDateKey,
                    doneToday = doneToday,
                    purpose = latest?.purpose ?: SessionPurpose.PRODUCTIVE,
                )
            )
        }

        return profiles.sortedWith(
            compareByDescending<TypicalActivityProfile> { it.isUserConfiguredTime }
                .thenByDescending { it.sessionCount }
                .thenBy { it.displayTitle.lowercase() }
        )
    }

    fun evaluateActiveSuggestion(
        profiles: List<TypicalActivityProfile>,
        trackingEnabled: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        activeWorkTitle: String? = null,
        isTimerActive: Boolean = false,
    ): TypicalActivitySuggestion? {
        if (!trackingEnabled || profiles.isEmpty()) return null
        val todayKey = dateKeyFor(nowMillis)
        val activeKey = activeWorkTitle?.let { TitleColorHelper.normalizeTitleKey(it) }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMinutesOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val eligible = profiles.filter { profile ->
            val notDismissedToday = profile.dismissedDateKey != todayKey
            val notSnoozed = profile.snoozedUntilMillis <= nowMillis
            val notCurrentlyRunning = !(isTimerActive && profile.normalizedTitle == activeKey)
            notDismissedToday && notSnoozed && notCurrentlyRunning && !profile.doneToday
        }

        // 1. Prioritize activities whose scheduled/detected time window is near now (-20m to +60m)
        val dueScheduled = eligible
            .mapNotNull { profile ->
                val hour = profile.suggestedHour ?: return@mapNotNull null
                val targetMin = hour * 60 + profile.suggestedMinute
                val delta = nowMinutesOfDay - targetMin
                if (delta in -20..60) {
                    profile to abs(delta)
                } else {
                    null
                }
            }
            .minByOrNull { it.second }
            ?.first

        if (dueScheduled != null) {
            return TypicalActivitySuggestion(
                profile = dueScheduled,
                kind = TypicalActivitySuggestionKind.TIME_WINDOW_DUE,
            )
        }

        // 2. Otherwise suggest a frequent activity without fixed time (only while idle)
        if (!isTimerActive) {
            val flexibleCandidate = eligible
                .firstOrNull { !it.isUserConfiguredTime && it.sessionCount >= MIN_OCCURRENCES }
                ?: eligible.firstOrNull { it.suggestedHour == null }
            if (flexibleCandidate != null) {
                return TypicalActivitySuggestion(
                    profile = flexibleCandidate,
                    kind = TypicalActivitySuggestionKind.FLEXIBLE_SUGGESTION,
                )
            }
        }

        return null
    }

    fun computeNextNotificationTriggerMillis(
        profiles: List<TypicalActivityProfile>,
        nowMillis: Long = System.currentTimeMillis(),
    ): Pair<TypicalActivityProfile, Long>? {
        val todayKey = dateKeyFor(nowMillis)
        var best: Pair<TypicalActivityProfile, Long>? = null

        profiles.forEach { profile ->
            if (profile.dismissedDateKey == todayKey) return@forEach

            // If user explicitly snoozed for a specific time in the future, schedule for wake-up
            val triggerMillis = if (profile.snoozedUntilMillis > nowMillis) {
                profile.snoozedUntilMillis
            } else {
                val hour = profile.suggestedHour ?: return@forEach
                val leadMinutes = 10
                val targetCal = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, profile.suggestedMinute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    add(Calendar.MINUTE, -leadMinutes)
                }
                if (profile.doneToday || profile.lastNotifiedDateKey == todayKey || targetCal.timeInMillis <= nowMillis) {
                    targetCal.add(Calendar.DAY_OF_YEAR, 1)
                }
                targetCal.timeInMillis
            }

            if (best == null || triggerMillis < best!!.second) {
                best = profile to triggerMillis
            }
        }
        return best
    }

    private fun detectPreferredTimeOfDay(sessions: List<SessionHistoryEntity>): Pair<Int, Int>? {
        if (sessions.size < MIN_OCCURRENCES) return null
        val minsOfDay = sessions.map { s ->
            val cal = Calendar.getInstance().apply { timeInMillis = s.startTimeMillis }
            cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        }

        // Check for a tight cluster where at least 2 sessions occur within +-60 minutes
        val anchor = minsOfDay
            .firstOrNull { candidate ->
                minsOfDay.count { other -> circularMinuteDiff(candidate, other) <= 60 } >= MIN_OCCURRENCES
            } ?: return null

        val clustered = minsOfDay.filter { circularMinuteDiff(anchor, it) <= 60 }
        val avgMin = (clustered.average().roundToInt()).coerceIn(0, 23 * 60 + 59)
        val roundedQuarter = ((avgMin + 7) / 15) * 15
        val clamped = roundedQuarter.coerceIn(0, 23 * 60 + 45)
        return (clamped / 60) to (clamped % 60)
    }

    private fun circularMinuteDiff(a: Int, b: Int): Int {
        val diff = abs(a - b)
        return minOf(diff, 1440 - diff)
    }
}
