package com.example

import com.example.data.backup.BackupCodec
import com.example.data.backup.BackupPayload
import com.example.data.local.Converters
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryEntity
import com.example.data.local.TitleColorEntity
import com.example.data.model.IntervalType
import com.example.data.model.SessionStatus
import com.example.data.model.SoundSourceType
import com.example.data.model.TitleColorHelper
import com.example.data.repository.AppSettings
import com.example.data.repository.FocusRepository
import com.example.service.TimerEngine
import com.example.service.TimerForegroundService
import com.example.service.TimerPhase
import com.example.service.TimerRunStatus
import com.example.service.TimerState
import com.example.ui.FocusViewModel
import com.example.ui.QuickPresetSource
import com.example.ui.screens.BreakdownMode
import com.example.ui.screens.ParsedTimeRangeResult
import com.example.ui.screens.UNTAGGED_FILTER_KEY
import com.example.ui.screens.computeCategoryBreakdown
import com.example.ui.screens.computeDailyWeeklyFocusSummary
import com.example.ui.screens.parseSessionTimePairOnSameDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

class ExampleUnitTest {
    @Test
    fun formatTime_rendersZeroPaddedMmSs() {
        assertEquals("25:00", TimerForegroundService.formatTime(25 * 60))
        assertEquals("09:05", TimerForegroundService.formatTime(9 * 60 + 5))
        assertEquals("00:00", TimerForegroundService.formatTime(-10))
    }

    @Test
    fun timerState_computesActiveTitleNextPhaseAndProgress() {
        val workState = TimerState(
            phase = TimerPhase.WORK,
            status = TimerRunStatus.RUNNING,
            workTitle = "Deep Work",
            breakTitle = "Перерыв",
            totalPhaseSec = 100,
            remainingSec = 25,
        )
        assertEquals("Deep Work", workState.activeTitle)
        assertEquals(TimerPhase.BREAK, workState.nextPhase)
        assertEquals(0.75f, workState.progress, 0.001f)

        val breakState = workState.copy(phase = TimerPhase.BREAK)
        assertEquals("Перерыв", breakState.activeTitle)
        assertEquals(TimerPhase.WORK, breakState.nextPhase)
    }

    @Test
    fun converters_roundTripEnumsAndMultiWordTags() {
        val converters = Converters()
        assertEquals(IntervalType.BREAK, converters.toIntervalType(converters.fromIntervalType(IntervalType.BREAK)))
        assertEquals(SessionStatus.COMPLETED, converters.toSessionStatus(converters.fromSessionStatus(SessionStatus.COMPLETED)))
        assertEquals(IntervalType.WORK, converters.toIntervalType("UNKNOWN"))
        assertEquals(SessionStatus.INTERRUPTED, converters.toSessionStatus("UNKNOWN"))

        val tags = listOf("Deep work & code", "Client | Review", "Чтение документации")
        val encoded = converters.fromTagList(tags)
        assertEquals(tags, converters.toTagList(encoded))
    }

    @Test
    fun replaceTagInList_renamesCaseInsensitivelyAndDeduplicates() {
        val original = listOf("Deep Focus", "Client Call", "deep focus")
        val renamed = FocusRepository.replaceTagInList(original, "deep focus", "Backend API")
        assertEquals(listOf("Backend API", "Client Call"), renamed)

        val merged = FocusRepository.replaceTagInList(
            listOf("Client Call", "Sprint Planning"),
            "Client Call",
            "sprint planning",
        )
        assertEquals(listOf("sprint planning"), merged)
    }

    @Test
    fun buildQuickPresets_combinesRecentUniqueWorkAndPinnedWithoutDuplicates() {
        val history = listOf(
            SessionHistoryEntity(
                id = 1,
                type = IntervalType.WORK,
                title = "API Refactoring",
                plannedDurationSec = 40 * 60,
                actualDurationSec = 40 * 60,
                startTimeMillis = 3_000L,
                endTimeMillis = 4_000L,
                status = SessionStatus.COMPLETED,
                description = "Finish auth endpoints",
                tags = listOf("Backend API", "Deep Work"),
            ),
            SessionHistoryEntity(
                id = 2,
                type = IntervalType.BREAK,
                title = "Перерыв",
                plannedDurationSec = 5 * 60,
                actualDurationSec = 5 * 60,
                startTimeMillis = 2_500L,
                endTimeMillis = 2_800L,
                status = SessionStatus.COMPLETED,
            ),
            SessionHistoryEntity(
                id = 3,
                type = IntervalType.WORK,
                title = "API Refactoring",
                plannedDurationSec = 40 * 60,
                actualDurationSec = 20 * 60,
                startTimeMillis = 1_000L,
                endTimeMillis = 2_000L,
                status = SessionStatus.INTERRUPTED,
                description = "Finish auth endpoints",
                tags = listOf("Deep Work", "Backend API"),
            ),
        )
        val presets = listOf(
            PresetEntity(
                id = 10,
                title = "API Refactoring",
                workMinutes = 40,
                breakMinutes = 10,
                description = "Finish auth endpoints",
                tags = listOf("Backend API", "Deep Work"),
                isPinned = true,
            ),
            PresetEntity(
                id = 11,
                title = "Classic Pomodoro",
                workMinutes = 25,
                breakMinutes = 5,
                tags = listOf("General"),
                isPinned = true,
            ),
            PresetEntity(
                id = 12,
                title = "Unpinned Template",
                workMinutes = 15,
                breakMinutes = 3,
                isPinned = false,
            ),
        )

        val quick = FocusViewModel.buildQuickPresets(history, presets, AppSettings())
        assertEquals(2, quick.size)
        assertEquals(QuickPresetSource.RECENT, quick[0].source)
        assertEquals(true, quick[0].isPinned)
        assertEquals(10L, quick[0].presetId)
        assertEquals("API Refactoring", quick[0].title)
        assertEquals(10, quick[0].breakMinutes)
        assertEquals(QuickPresetSource.PINNED, quick[1].source)
        assertEquals("Classic Pomodoro", quick[1].title)
    }

    @Test
    fun backupCodec_roundTripsRussianQuotesAndComplexPayloads() {
        val payload = BackupPayload(
            schemaVersion = 1,
            exportedAtMillis = 1_760_000_000_000L,
            presets = listOf(
                PresetEntity(
                    id = 5,
                    title = "Код \"Focus\" & Анализ",
                    workMinutes = 45,
                    breakMinutes = 12,
                    breakTitle = "Перерыв",
                    description = "Строка 1\nСтрока 2",
                    tags = listOf("Backend API", "Срочная задача"),
                    isDefault = false,
                    isPinned = true,
                    createdAt = 1_750_000_000_000L,
                )
            ),
            history = listOf(
                SessionHistoryEntity(
                    id = 8,
                    title = "Код \"Focus\" & Анализ",
                    description = "Выполнено без отвлечений",
                    tags = listOf("Backend API"),
                    type = IntervalType.WORK,
                    plannedDurationSec = 45 * 60,
                    actualDurationSec = 45 * 60,
                    startTimeMillis = 1_755_000_000_000L,
                    endTimeMillis = 1_755_002_700_000L,
                    status = SessionStatus.COMPLETED,
                )
            ),
            tagHistory = listOf(
                TagHistoryEntity(name = "Backend API", useCount = 4, lastUsedMillis = 1_755_002_700_000L)
            ),
            settings = AppSettings(
                overlayAlpha = 0.75f,
                overlayScale = 1.2f,
                autoStartBreakAfterWork = true,
                autoStartWorkAfterBreak = false,
                autoShowOverlay = false,
                soundSourceType = SoundSourceType.SYSTEM_NOTIFICATION,
                workDurationMinutes = 45,
                breakDurationMinutes = 12,
                workTitle = "Глубокая работа",
                breakTitle = "Перерыв",
                sessionDescription = "План дня",
                sessionTags = listOf("Backend API"),
                overlayX = 120,
                overlayY = 340,
            ),
        )

        val json = BackupCodec.encode(payload)
        val decoded = BackupCodec.decode(json)

        assertEquals(payload.schemaVersion, decoded.schemaVersion)
        assertEquals(payload.exportedAtMillis, decoded.exportedAtMillis)
        assertEquals(1, decoded.presets.size)
        assertEquals("Код \"Focus\" & Анализ", decoded.presets[0].title)
        assertEquals("Строка 1\nСтрока 2", decoded.presets[0].description)
        assertEquals(true, decoded.presets[0].isPinned)
        assertEquals(1, decoded.history.size)
        assertEquals(SessionStatus.COMPLETED, decoded.history[0].status)
        assertEquals(1, decoded.tagHistory.size)
        assertEquals(4, decoded.tagHistory[0].useCount)
        assertEquals(0.75f, decoded.settings.overlayAlpha, 0.001f)
        assertEquals(1.2f, decoded.settings.overlayScale, 0.001f)
        assertEquals(SoundSourceType.SYSTEM_NOTIFICATION, decoded.settings.soundSourceType)
        assertEquals(listOf("Backend API"), decoded.settings.sessionTags)
    }

    @Test
    fun backupCodec_rejectsUnrelatedJson() {
        val result = runCatching { BackupCodec.decode("{\"foo\": 123}") }
        assertTrue(result.isFailure)
    }

    @Test
    fun computeDailyWeeklyFocusSummary_aggregatesTodayAndSevenDays() {
        val now = 1_760_000_000_000L
        val oneDayMs = 24L * 60L * 60L * 1000L
        val sessions = listOf(
            SessionHistoryEntity(
                title = "Today Work",
                type = IntervalType.WORK,
                plannedDurationSec = 1500,
                actualDurationSec = 1500,
                startTimeMillis = now - 30_000L,
                endTimeMillis = now,
                status = SessionStatus.COMPLETED,
            ),
            SessionHistoryEntity(
                title = "Today Break",
                type = IntervalType.BREAK,
                plannedDurationSec = 300,
                actualDurationSec = 300,
                startTimeMillis = now - 10_000L,
                endTimeMillis = now,
                status = SessionStatus.COMPLETED,
            ),
            SessionHistoryEntity(
                title = "3 Days Ago Work",
                type = IntervalType.WORK,
                plannedDurationSec = 1800,
                actualDurationSec = 900,
                startTimeMillis = now - 3L * oneDayMs,
                endTimeMillis = now - 3L * oneDayMs + 900_000L,
                status = SessionStatus.INTERRUPTED,
            ),
        )

        val summary = computeDailyWeeklyFocusSummary(sessions, nowMillis = now, locale = Locale.US)
        assertEquals(1500, summary.todayWorkSeconds)
        assertEquals(300, summary.todayBreakSeconds)
        assertEquals(1, summary.todayCompletedWorkCount)
        assertEquals(2400, summary.weekWorkSeconds)
        assertEquals(300, summary.weekBreakSeconds)
        assertEquals(2, summary.weekCompletedWorkCount)
        assertEquals(7, summary.bars.size)
        assertEquals(1500, summary.bars.last().focusSeconds)
    }

    @Test
    fun passiveBreak_requiresSameDayAndAtLeastOneMinute() {
        val baseCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = baseCal.timeInMillis

        // Too short (< 60s)
        assertNull(
            TimerEngine.buildPassiveBreakIfEligible(
                lastNonWorkSinceMillis = startMs,
                nowMillis = startMs + 59_000L,
                breakTitle = "Перерыв",
            )
        )

        // Overnight / different calendar day
        val nextMorningMs = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 11, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertNull(
            TimerEngine.buildPassiveBreakIfEligible(
                lastNonWorkSinceMillis = startMs,
                nowMillis = nextMorningMs,
                breakTitle = "Перерыв",
            )
        )

        // Eligible same-day break >= 60s
        val breakEntry = TimerEngine.buildPassiveBreakIfEligible(
            lastNonWorkSinceMillis = startMs,
            nowMillis = startMs + 10 * 60_000L,
            breakTitle = "Перерыв",
        )
        assertNotNull(breakEntry)
        assertEquals(IntervalType.BREAK, breakEntry!!.type)
        assertEquals(600, breakEntry.actualDurationSec)
        assertEquals("", breakEntry.description)
        assertTrue(breakEntry.tags.isEmpty())
    }

    @Test
    fun computeDailyWeeklyFocusSummary_includesLiveSameDayBreakWhenOverOneMinute() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val summary = computeDailyWeeklyFocusSummary(
            sessions = emptyList(),
            nonWorkSinceMillis = now - 180_000L,
            nowMillis = now,
            locale = Locale.US,
        )
        assertEquals(180, summary.liveBreakSeconds)
        assertEquals(180, summary.todayBreakSeconds)
        assertEquals(180, summary.weekBreakSeconds)
    }

    @Test
    fun computeCategoryBreakdown_groupsWorkByTagsAndTitles() {
        val sessions = listOf(
            SessionHistoryEntity(
                title = "API Auth",
                type = IntervalType.WORK,
                plannedDurationSec = 1800,
                actualDurationSec = 1800,
                startTimeMillis = 10_000L,
                endTimeMillis = 20_000L,
                status = SessionStatus.COMPLETED,
                tags = listOf("Backend", "Deep Work"),
            ),
            SessionHistoryEntity(
                title = "API Auth",
                type = IntervalType.WORK,
                plannedDurationSec = 1200,
                actualDurationSec = 1200,
                startTimeMillis = 30_000L,
                endTimeMillis = 40_000L,
                status = SessionStatus.COMPLETED,
                tags = emptyList(),
            ),
            SessionHistoryEntity(
                title = "Перерыв",
                type = IntervalType.BREAK,
                plannedDurationSec = 600,
                actualDurationSec = 600,
                startTimeMillis = 41_000L,
                endTimeMillis = 42_000L,
                status = SessionStatus.COMPLETED,
                tags = listOf("Should Be Ignored"),
            ),
        )

        val byTags = computeCategoryBreakdown(sessions, BreakdownMode.TAGS, untaggedLabel = "Без тега")
        assertEquals(3, byTags.size)
        assertTrue(byTags.any { it.key == "Backend" && it.totalSeconds == 1800 })
        assertTrue(byTags.any { it.key == "Deep Work" && it.totalSeconds == 1800 })
        val untagged = byTags.first { it.isUntaggedBucket }
        assertEquals(UNTAGGED_FILTER_KEY, untagged.key)
        assertEquals(1200, untagged.totalSeconds)

        val byTitles = computeCategoryBreakdown(sessions, BreakdownMode.TITLES, untaggedLabel = "Без тега")
        assertEquals(1, byTitles.size)
        assertEquals("API Auth", byTitles[0].label)
        assertEquals(3000, byTitles[0].totalSeconds)
        assertEquals(2, byTitles[0].sessionCount)
        assertEquals(1.0f, byTitles[0].shareFraction, 0.001f)
    }

    @Test
    fun parseSessionTimePairOnSameDay_computesDurationAndRejectsInvalidOrder() {
        val baseDate = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val valid = parseSessionTimePairOnSameDay(baseDate, "09:15", "10:00")
        assertTrue(valid is ParsedTimeRangeResult.Valid)
        assertEquals(45 * 60, (valid as ParsedTimeRangeResult.Valid).durationSeconds)

        val invalidOrder = parseSessionTimePairOnSameDay(baseDate, "10:00", "09:59")
        assertTrue(invalidOrder is ParsedTimeRangeResult.EndBeforeOrEqualStart)

        val invalidFormat = parseSessionTimePairOnSameDay(baseDate, "25:00", "10:00")
        assertTrue(invalidFormat is ParsedTimeRangeResult.InvalidFormat)
    }

    @Test
    fun adjustTimeHelpers_clampIdleDurationsAndActiveBoundsSafely() {
        // IDLE mode clamping
        assertEquals(20, TimerEngine.computeAdjustedIdleMinutes(25, -5, isWork = true))
        assertEquals(1, TimerEngine.computeAdjustedIdleMinutes(3, -5, isWork = true))
        assertEquals(180, TimerEngine.computeAdjustedIdleMinutes(178, 5, isWork = true))
        assertEquals(90, TimerEngine.computeAdjustedIdleMinutes(88, 5, isWork = false))

        // Active mode: 25m total with 5m elapsed -> 20m remaining
        val added = TimerEngine.computeAdjustedActiveBounds(
            totalPhaseSec = 25 * 60,
            elapsedActiveSec = 5 * 60,
            deltaMinutes = 1,
        )
        assertEquals(26 * 60, added.totalSec)
        assertEquals(21 * 60, added.remainingSec)

        // Subtracting when 3m remain clamps safely to 60s remaining (not triggering abrupt completion)
        val subtractedToFloor = TimerEngine.computeAdjustedActiveBounds(
            totalPhaseSec = 10 * 60,
            elapsedActiveSec = 7 * 60,
            deltaMinutes = -5,
        )
        assertEquals(60, subtractedToFloor.remainingSec)
        assertEquals(8 * 60, subtractedToFloor.totalSec)

        // Subtracting when < 60s remains never jumps upward
        val subMinuteFloor = TimerEngine.computeAdjustedActiveBounds(
            totalPhaseSec = 10 * 60,
            elapsedActiveSec = 9 * 60 + 20,
            deltaMinutes = -1,
        )
        assertEquals(40, subMinuteFloor.remainingSec)
        assertEquals(10 * 60, subMinuteFloor.totalSec)
    }

    @Test
    fun resolvedPlannedEndTimeMillis_computesFallbackAndRoundTripsInBackup() {
        val start = 1_760_000_000_000L
        val legacySession = SessionHistoryEntity(
            title = "Legacy Session",
            type = IntervalType.WORK,
            plannedDurationSec = 25 * 60,
            actualDurationSec = 15 * 60,
            startTimeMillis = start,
            endTimeMillis = start + 15 * 60 * 1000L,
            status = SessionStatus.INTERRUPTED,
            plannedEndTimeMillis = 0L,
        )
        assertEquals(start + 25 * 60 * 1000L, legacySession.resolvedPlannedEndTimeMillis())

        val payload = BackupPayload(history = listOf(legacySession))
        val encoded = BackupCodec.encode(payload)
        val decoded = BackupCodec.decode(encoded)
        assertEquals(1, decoded.history.size)
        assertEquals(start + 25 * 60 * 1000L, decoded.history[0].plannedEndTimeMillis)
    }

    @Test
    fun buildPresetCatalog_includesRecentWorkAndManualPresetsSortedNewestFirstWithoutDuplicates() {
        val history = listOf(
            SessionHistoryEntity(
                id = 1,
                type = IntervalType.WORK,
                title = "Deep Focus",
                plannedDurationSec = 50 * 60,
                actualDurationSec = 50 * 60,
                startTimeMillis = 5_000L,
                endTimeMillis = 8_000L,
                status = SessionStatus.COMPLETED,
                description = "",
                tags = emptyList(),
            ),
            SessionHistoryEntity(
                id = 2,
                type = IntervalType.WORK,
                title = "Ad-hoc Bugfix",
                plannedDurationSec = 30 * 60,
                actualDurationSec = 25 * 60,
                startTimeMillis = 6_000L,
                endTimeMillis = 7_500L,
                status = SessionStatus.COMPLETED,
                description = "Fix crash",
                tags = listOf("Android"),
            ),
            SessionHistoryEntity(
                id = 3,
                type = IntervalType.BREAK,
                title = "Перерыв",
                plannedDurationSec = 5 * 60,
                actualDurationSec = 5 * 60,
                startTimeMillis = 9_000L,
                endTimeMillis = 9_300L,
                status = SessionStatus.COMPLETED,
            ),
        )
        val presets = listOf(
            PresetEntity(
                id = 10,
                title = "Old Template",
                workMinutes = 15,
                breakMinutes = 3,
                createdAt = 1_000L,
            ),
            PresetEntity(
                id = 11,
                title = "Deep Focus",
                workMinutes = 50,
                breakMinutes = 10,
                isPinned = true,
                createdAt = 2_000L,
            ),
            PresetEntity(
                id = 12,
                title = "New Manual Preset",
                workMinutes = 45,
                breakMinutes = 10,
                createdAt = 7_000L,
            ),
        )

        val catalog = FocusViewModel.buildPresetCatalog(history, presets, AppSettings())

        // 3 saved presets + 1 unsaved recent session (Deep Focus deduplicated; Break ignored)
        assertEquals(4, catalog.size)

        // Newest-first: New Manual (7000) -> Ad-hoc Bugfix recent (6000) -> Deep Focus recent+pinned (5000) -> Old Template (1000)
        assertEquals("New Manual Preset", catalog[0].title)
        assertEquals(false, catalog[0].isRecent)
        assertEquals(12L, catalog[0].presetId)

        assertEquals("Ad-hoc Bugfix", catalog[1].title)
        assertEquals(true, catalog[1].isRecent)
        assertEquals(false, catalog[1].isPinned)
        assertNull(catalog[1].presetId)
        val savedFromRecent = catalog[1].toPresetEntity(defaultCreatedAtMillis = 8_000L)
        assertEquals(0L, savedFromRecent.id)
        assertEquals(8_000L, savedFromRecent.createdAt)

        assertEquals("Deep Focus", catalog[2].title)
        assertEquals(true, catalog[2].isRecent)
        assertEquals(true, catalog[2].isPinned)
        assertEquals(11L, catalog[2].presetId)

        assertEquals("Old Template", catalog[3].title)
        assertEquals(false, catalog[3].isRecent)
        assertEquals(10L, catalog[3].presetId)
    }

    @Test
    fun titleColorHelper_suggestsTitlesAndFindsExactWordForWordMatch() {
        val presets = listOf(
            PresetEntity(
                id = 1L,
                title = "Deep Focus",
                workMinutes = 50,
                breakMinutes = 10,
                breakTitle = "Stretch",
                description = "Preset desc",
                tags = listOf("Focus", "Coding"),
                createdAt = 1_000L,
            ),
            PresetEntity(
                id = 2L,
                title = "Code Review",
                workMinutes = 25,
                breakMinutes = 5,
                createdAt = 2_000L,
            ),
        )
        val history = listOf(
            SessionHistoryEntity(
                id = 10L,
                title = "Deep Focus",
                description = "Latest API task",
                tags = listOf("Backend"),
                type = IntervalType.WORK,
                plannedDurationSec = 45 * 60,
                actualDurationSec = 45 * 60,
                startTimeMillis = 3_000L,
                endTimeMillis = 5_700_000L,
                status = SessionStatus.COMPLETED,
            ),
            SessionHistoryEntity(
                id = 11L,
                title = "Перерыв",
                type = IntervalType.BREAK,
                plannedDurationSec = 300,
                actualDurationSec = 300,
                startTimeMillis = 6_000L,
                endTimeMillis = 6_300L,
                status = SessionStatus.COMPLETED,
            ),
        )
        val titleColors = mapOf("deep focus" to 0xFF10B981L)

        // Query suggestions ignore BREAK intervals and deduplicate case-insensitively
        val suggestions = TitleColorHelper.buildTitleSuggestions(presets, history, query = "deep")
        assertEquals(listOf("Deep Focus"), suggestions)

        // Word-for-word match ignores extra whitespace and casing
        val match = TitleColorHelper.findExactTitleMatch(
            rawTitle = "  deep   FOCUS ",
            presets = presets,
            history = history,
            titleColors = titleColors,
        )
        assertNotNull(match)
        assertEquals(45, match!!.workMinutes)
        assertEquals(10, match.breakMinutes)
        assertEquals("Stretch", match.breakTitle)
        assertEquals("Latest API task", match.description)
        assertEquals(listOf("Backend"), match.tags)
        assertEquals(0xFF10B981L, match.colorArgb)

        // Partial title is NOT a word-for-word match
        assertNull(
            TitleColorHelper.findExactTitleMatch(
                rawTitle = "Deep",
                presets = presets,
                history = history,
                titleColors = titleColors,
            )
        )
    }

    @Test
    fun titleColorHelper_detectsBothColorConflictCasesAndSuggestsThreeFreeColors() {
        val colorA = TitleColorHelper.PALETTE[0]
        val colorB = TitleColorHelper.PALETTE[1]
        val colorC = TitleColorHelper.PALETTE[2]

        val existingColors = listOf(
            TitleColorEntity(normalizedTitle = "deep focus", title = "Deep Focus", colorArgb = colorA),
            TitleColorEntity(normalizedTitle = "code review", title = "Code Review", colorArgb = colorB),
        )
        val presets = listOf(
            PresetEntity(id = 1L, title = "Deep Focus", workMinutes = 40, breakMinutes = 10, createdAt = 1_000L),
            PresetEntity(id = 2L, title = "Code Review", workMinutes = 25, breakMinutes = 5, createdAt = 2_000L),
        )

        // Case 1: New/other title tries to use a color already occupied by "Code Review"
        val occupiedEval = TitleColorHelper.evaluateColorConflict(
            rawTitle = "Sprint Planning",
            candidateColorArgb = colorB,
            titleColors = existingColors,
            presets = presets,
            history = emptyList(),
            random = Random(42),
        )
        assertEquals("Code Review", occupiedEval.usedByOtherTitle)
        assertTrue(occupiedEval.hasNotice(selectedColorArgb = colorB, manuallyEditedColor = false))
        assertEquals(3, occupiedEval.freeColorSuggestions.size)
        assertFalse(colorA in occupiedEval.freeColorSuggestions)
        assertFalse(colorB in occupiedEval.freeColorSuggestions)

        // Case 2: Existing shared title ("Deep Focus") manually switched to a free color (colorC)
        val sharedTitleEditEval = TitleColorHelper.evaluateColorConflict(
            rawTitle = "Deep Focus",
            candidateColorArgb = colorC,
            titleColors = existingColors,
            presets = presets,
            history = emptyList(),
            random = Random(42),
        )
        assertNull(sharedTitleEditEval.usedByOtherTitle)
        assertTrue(sharedTitleEditEval.sharedTitleExists)
        assertEquals(colorA, sharedTitleEditEval.currentAssignedColorForTitle)
        assertTrue(sharedTitleEditEval.hasNotice(selectedColorArgb = colorC, manuallyEditedColor = true))
        assertFalse(sharedTitleEditEval.hasNotice(selectedColorArgb = colorA, manuallyEditedColor = true))
        assertEquals(3, sharedTitleEditEval.freeColorSuggestions.size)
        assertFalse(colorC in sharedTitleEditEval.freeColorSuggestions)
    }

    @Test
    fun backupCodec_roundTripsTitleColors() {
        val payload = BackupPayload(
            titleColors = listOf(
                TitleColorEntity(
                    normalizedTitle = "глубокая работа",
                    title = "Глубокая работа",
                    colorArgb = 0xFF8B5CF6L,
                    updatedAt = 1_760_000_000_000L,
                ),
            ),
        )

        val encoded = BackupCodec.encode(payload)
        val decoded = BackupCodec.decode(encoded)
        assertEquals(1, decoded.titleColors.size)
        assertEquals("глубокая работа", decoded.titleColors[0].normalizedTitle)
        assertEquals("Глубокая работа", decoded.titleColors[0].title)
        assertEquals(0xFF8B5CF6L, decoded.titleColors[0].colorArgb)
        assertEquals(1_760_000_000_000L, decoded.titleColors[0].updatedAt)
    }
}
