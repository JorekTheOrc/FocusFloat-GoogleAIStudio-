package com.example

import com.example.data.backup.BackupCodec
import com.example.data.backup.BackupPayload
import com.example.data.local.ActivityScheduleEntity
import com.example.data.local.Converters
import com.example.data.local.DailyGoalItemEntity
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryEntity
import com.example.data.local.TitleColorEntity
import com.example.data.model.DailyFocusGoalHelper
import com.example.data.model.IntervalType
import com.example.data.model.SessionPurpose
import com.example.data.model.SessionStatus
import com.example.data.model.SoundSourceType
import com.example.data.model.TitleColorHelper
import com.example.data.model.TypicalActivityHelper
import com.example.data.model.TypicalActivitySuggestionKind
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
import com.example.ui.screens.SettingsSectionKey
import com.example.ui.screens.UNTAGGED_FILTER_KEY
import com.example.ui.screens.computeCategoryBreakdown
import com.example.ui.screens.computeDailyWeeklyFocusSummary
import com.example.ui.screens.parseSessionTimePairOnSameDay
import com.example.ui.screens.resolveActiveSettingsSection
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
        assertEquals(IntervalType.IDLE, converters.toIntervalType(converters.fromIntervalType(IntervalType.IDLE)))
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
                title = "Простой",
                type = IntervalType.IDLE,
                plannedDurationSec = 420,
                actualDurationSec = 420,
                startTimeMillis = now - 20_000L,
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
        assertEquals(420, summary.todayIdleSeconds)
        assertEquals(1, summary.todayCompletedWorkCount)
        assertEquals(2400, summary.weekWorkSeconds)
        assertEquals(300, summary.weekBreakSeconds)
        assertEquals(420, summary.weekIdleSeconds)
        assertEquals(2, summary.weekCompletedWorkCount)
        assertEquals(7, summary.bars.size)
        assertEquals(1500, summary.bars.last().focusSeconds)
    }

    @Test
    fun idleTracking_requiresSameDayAndAtLeastOneMinute() {
        val baseCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = baseCal.timeInMillis

        // Too short (< 60s)
        assertNull(
            TimerEngine.buildIdleIntervalIfEligible(
                idleSinceMillis = startMs,
                nowMillis = startMs + 59_000L,
                idleTitle = "Простой",
            )
        )

        // Overnight / different calendar day
        val nextMorningMs = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 11, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertNull(
            TimerEngine.buildIdleIntervalIfEligible(
                idleSinceMillis = startMs,
                nowMillis = nextMorningMs,
                idleTitle = "Простой",
            )
        )

        // Eligible same-day idle/pause >= 60s
        val idleEntry = TimerEngine.buildIdleIntervalIfEligible(
            idleSinceMillis = startMs,
            nowMillis = startMs + 10 * 60_000L,
            idleTitle = "Простой",
            description = "Пауза внутри сессии: Deep Work",
        )
        assertNotNull(idleEntry)
        assertEquals(IntervalType.IDLE, idleEntry!!.type)
        assertEquals("Простой", idleEntry.title)
        assertEquals(600, idleEntry.actualDurationSec)
        assertEquals("Пауза внутри сессии: Deep Work", idleEntry.description)
        assertTrue(idleEntry.tags.isEmpty())
    }

    @Test
    fun computeDailyWeeklyFocusSummary_includesLiveSameDayIdleSeparatelyFromBreaks() {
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
        assertEquals(180, summary.liveIdleSeconds)
        assertEquals(180, summary.todayIdleSeconds)
        assertEquals(180, summary.weekIdleSeconds)
        assertEquals(0, summary.todayBreakSeconds)
        assertEquals(0, summary.weekBreakSeconds)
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

    @Test
    fun appDefaults_startAtFifteenFiveWithStandardTitle() {
        val settings = AppSettings()
        assertEquals(15, settings.workDurationMinutes)
        assertEquals(5, settings.breakDurationMinutes)
        assertEquals("Фокус-сессия", settings.workTitle)
        assertEquals("Перерыв", settings.breakTitle)
        assertEquals("", settings.sessionDescription)
        assertTrue(settings.sessionTags.isEmpty())

        val timerState = TimerState()
        assertEquals(15 * 60, timerState.workDurationSec)
        assertEquals(5 * 60, timerState.breakDurationSec)
        assertEquals(15 * 60, timerState.remainingSec)
        assertEquals(15 * 60, timerState.totalPhaseSec)
        assertEquals("Фокус-сессия", timerState.workTitle)
        assertFalse(settings.breakEnabled)
        assertFalse(timerState.breakEnabled)
        assertEquals(60, TimerEngine.MIN_LOGGABLE_SESSION_SEC)
    }

    @Test
    fun typicalActivityHelper_detectsClustersTemplatesAndRespectsSnoozeOrDismiss() {
        val dayOne = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 8, 10, 5, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dayTwo = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 9, 10, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val nowAtMorning = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 10, 20, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val history = listOf(
            SessionHistoryEntity(
                id = 1,
                title = "Алгоритмы",
                description = "Задачи на графы",
                tags = listOf("Учеба"),
                type = IntervalType.WORK,
                plannedDurationSec = 30 * 60,
                actualDurationSec = 28 * 60,
                startTimeMillis = dayOne,
                endTimeMillis = dayOne + 28 * 60_000L,
                status = SessionStatus.COMPLETED,
            ),
            SessionHistoryEntity(
                id = 2,
                title = "Алгоритмы",
                description = "Деревья отрезков",
                tags = listOf("Учеба", "Code"),
                type = IntervalType.WORK,
                plannedDurationSec = 30 * 60,
                actualDurationSec = 32 * 60,
                startTimeMillis = dayTwo,
                endTimeMillis = dayTwo + 32 * 60_000L,
                status = SessionStatus.COMPLETED,
            ),
            SessionHistoryEntity(
                id = 3,
                title = "Быстрый фикс",
                type = IntervalType.WORK,
                plannedDurationSec = 15 * 60,
                actualDurationSec = 45, // < 60s must be excluded
                startTimeMillis = dayTwo + 3_600_000L,
                endTimeMillis = dayTwo + 3_645_000L,
                status = SessionStatus.INTERRUPTED,
            ),
        )
        val colorMap = mapOf("алгоритмы" to 0xFF6366F1L)

        val templates = TypicalActivityHelper.buildPastWorkTemplates(
            history = history,
            presets = emptyList(),
            titleColorMap = colorMap,
        )
        assertEquals(1, templates.size)
        assertEquals("Алгоритмы", templates[0].title)
        assertEquals(30 * 60, templates[0].typicalDurationSec)
        assertEquals(30, templates[0].avgActualMinutes)
        assertEquals(10, templates[0].usualHour)

        val profiles = TypicalActivityHelper.analyzeTypicalActivities(
            history = history,
            schedules = emptyList(),
            titleColorMap = colorMap,
            nowMillis = nowAtMorning,
        )
        assertEquals(1, profiles.size)
        assertEquals(10, profiles[0].suggestedHour)
        assertFalse(profiles[0].doneToday)

        val suggestion = TypicalActivityHelper.evaluateActiveSuggestion(
            profiles = profiles,
            trackingEnabled = true,
            nowMillis = nowAtMorning,
            isTimerActive = false,
        )
        assertNotNull(suggestion)
        assertEquals(TypicalActivitySuggestionKind.TIME_WINDOW_DUE, suggestion!!.kind)

        // Snoozed activity should be suppressed until snoozedUntilMillis passes
        val snoozedSchedules = listOf(
            ActivityScheduleEntity(
                normalizedTitle = "алгоритмы",
                displayTitle = "Алгоритмы",
                snoozedUntilMillis = nowAtMorning + 30 * 60_000L,
            )
        )
        val snoozedProfiles = TypicalActivityHelper.analyzeTypicalActivities(
            history = history,
            schedules = snoozedSchedules,
            titleColorMap = colorMap,
            nowMillis = nowAtMorning,
        )
        assertNull(
            TypicalActivityHelper.evaluateActiveSuggestion(
                profiles = snoozedProfiles,
                trackingEnabled = true,
                nowMillis = nowAtMorning,
            )
        )

        // Next notification trigger picks explicit snooze wakeup time
        val nextTrigger = TypicalActivityHelper.computeNextNotificationTriggerMillis(
            profiles = snoozedProfiles,
            nowMillis = nowAtMorning,
        )
        assertNotNull(nextTrigger)
        assertEquals(nowAtMorning + 30 * 60_000L, nextTrigger!!.second)
    }

    @Test
    fun typicalActivityHelper_ranksTemplatesByTitleTimeAndDuration() {
        val morningDay = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 8, 9, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val eveningDay1 = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 8, 19, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val eveningDay2 = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 9, 19, 5, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val templates = TypicalActivityHelper.buildPastWorkTemplates(
            history = listOf(
                SessionHistoryEntity(
                    id = 1,
                    title = "Алгоритмы",
                    tags = listOf("Code"),
                    type = IntervalType.WORK,
                    plannedDurationSec = 50 * 60,
                    actualDurationSec = 50 * 60,
                    startTimeMillis = morningDay,
                    endTimeMillis = morningDay + 50 * 60_000L,
                    status = SessionStatus.COMPLETED,
                ),
                SessionHistoryEntity(
                    id = 2,
                    title = "Турецкий",
                    tags = listOf("Языки"),
                    type = IntervalType.WORK,
                    plannedDurationSec = 20 * 60,
                    actualDurationSec = 20 * 60,
                    startTimeMillis = eveningDay1,
                    endTimeMillis = eveningDay1 + 20 * 60_000L,
                    status = SessionStatus.COMPLETED,
                ),
                SessionHistoryEntity(
                    id = 3,
                    title = "Турецкий",
                    tags = listOf("Языки"),
                    type = IntervalType.WORK,
                    plannedDurationSec = 20 * 60,
                    actualDurationSec = 20 * 60,
                    startTimeMillis = eveningDay2,
                    endTimeMillis = eveningDay2 + 20 * 60_000L,
                    status = SessionStatus.COMPLETED,
                ),
            ),
            presets = listOf(
                PresetEntity(
                    id = 10,
                    title = "Глубокий фокус",
                    workMinutes = 50,
                    breakMinutes = 10,
                )
            ),
            titleColorMap = emptyMap(),
        )

        // 1. Time-of-day + duration match around 19:05 & 20 min prioritizes "Турецкий"
        val rankedByTimeAndDuration = TypicalActivityHelper.rankTemplatesForManualEntry(
            templates = templates,
            queryTitle = "",
            enteredStartMinutesOfDay = 19 * 60 + 5,
            enteredDurationMinutes = 20,
        )
        assertEquals("Турецкий", rankedByTimeAndDuration.first().template.title)
        assertTrue(rankedByTimeAndDuration.first().matchedByTime)
        assertTrue(rankedByTimeAndDuration.first().matchedByDuration)

        // 2. Partial title/tag query prioritizes matching template even at another hour
        val rankedByTitle = TypicalActivityHelper.rankTemplatesForManualEntry(
            templates = templates,
            queryTitle = "алго",
            enteredStartMinutesOfDay = 19 * 60,
            enteredDurationMinutes = 20,
        )
        assertEquals("Алгоритмы", rankedByTitle.first().template.title)
        assertTrue(rankedByTitle.first().matchedByTitle)

        // 3. Duration match boosts 50-minute template when title is empty and no usual time matches
        val rankedByDuration = TypicalActivityHelper.rankTemplatesForManualEntry(
            templates = templates,
            queryTitle = "",
            enteredStartMinutesOfDay = 14 * 60,
            enteredDurationMinutes = 50,
        )
        assertTrue(
            rankedByDuration.first().template.avgActualMinutes == 50 &&
                rankedByDuration.first().matchedByDuration
        )
    }

    @Test
    fun typicalActivityHelper_reconcilesOverlappingIdleIntervals() {
        val base = 1_760_000_000_000L
        fun idle(id: Long, startMin: Int, endMin: Int): SessionHistoryEntity {
            val start = base + startMin * 60_000L
            val end = base + endMin * 60_000L
            val sec = (endMin - startMin) * 60
            return SessionHistoryEntity(
                id = id,
                title = "Простой",
                type = IntervalType.IDLE,
                plannedDurationSec = sec,
                actualDurationSec = sec,
                startTimeMillis = start,
                endTimeMillis = end,
                plannedEndTimeMillis = end,
                status = SessionStatus.COMPLETED,
            )
        }

        // Case 1: Full cover [10m..40m] over IDLE [15m..35m] -> delete id=1
        val fullCover = TypicalActivityHelper.computeIdleReconciliationPlan(
            manualStartMillis = base + 10 * 60_000L,
            manualEndMillis = base + 40 * 60_000L,
            existingSessions = listOf(idle(1L, 15, 35)),
        )
        assertEquals(listOf(1L), fullCover.deleteIds)
        assertTrue(fullCover.updateItems.isEmpty())
        assertTrue(fullCover.insertItems.isEmpty())
        assertEquals(20 * 60, fullCover.trimmedSeconds)

        // Case 2: Left overlap [10m..20m] on IDLE [15m..30m] -> trims right tail [20m..30m]
        val leftOverlap = TypicalActivityHelper.computeIdleReconciliationPlan(
            manualStartMillis = base + 10 * 60_000L,
            manualEndMillis = base + 20 * 60_000L,
            existingSessions = listOf(idle(2L, 15, 30)),
        )
        assertTrue(leftOverlap.deleteIds.isEmpty())
        assertEquals(1, leftOverlap.updateItems.size)
        assertEquals(base + 20 * 60_000L, leftOverlap.updateItems[0].startTimeMillis)
        assertEquals(10 * 60, leftOverlap.updateItems[0].actualDurationSec)
        assertEquals(5 * 60, leftOverlap.trimmedSeconds)

        // Case 3: Right overlap [20m..35m] on IDLE [10m..30m] -> trims left tail [10m..20m]
        val rightOverlap = TypicalActivityHelper.computeIdleReconciliationPlan(
            manualStartMillis = base + 20 * 60_000L,
            manualEndMillis = base + 35 * 60_000L,
            existingSessions = listOf(idle(3L, 10, 30)),
        )
        assertTrue(rightOverlap.deleteIds.isEmpty())
        assertEquals(1, rightOverlap.updateItems.size)
        assertEquals(base + 20 * 60_000L, rightOverlap.updateItems[0].endTimeMillis)
        assertEquals(10 * 60, rightOverlap.updateItems[0].actualDurationSec)
        assertEquals(10 * 60, rightOverlap.trimmedSeconds)

        // Case 4: Interior split [20m..40m] on IDLE [10m..50m] -> updates [10m..20m] and inserts [40m..50m]
        val interiorSplit = TypicalActivityHelper.computeIdleReconciliationPlan(
            manualStartMillis = base + 20 * 60_000L,
            manualEndMillis = base + 40 * 60_000L,
            existingSessions = listOf(idle(4L, 10, 50)),
        )
        assertTrue(interiorSplit.deleteIds.isEmpty())
        assertEquals(1, interiorSplit.updateItems.size)
        assertEquals(1, interiorSplit.insertItems.size)
        assertEquals(10 * 60, interiorSplit.updateItems[0].actualDurationSec)
        assertEquals(base + 20 * 60_000L, interiorSplit.updateItems[0].endTimeMillis)
        assertEquals(0L, interiorSplit.insertItems[0].id)
        assertEquals(base + 40 * 60_000L, interiorSplit.insertItems[0].startTimeMillis)
        assertEquals(10 * 60, interiorSplit.insertItems[0].actualDurationSec)
        assertEquals(20 * 60, interiorSplit.trimmedSeconds)

        // Case 5: Sub-minute remnants (< 60s) are discarded rather than kept
        val shortRemnant = TypicalActivityHelper.computeIdleReconciliationPlan(
            manualStartMillis = base + 10 * 60_000L + 30_000L,
            manualEndMillis = base + 20 * 60_000L - 40_000L,
            existingSessions = listOf(idle(5L, 10, 20)),
        )
        assertEquals(listOf(5L), shortRemnant.deleteIds)
        assertTrue(shortRemnant.updateItems.isEmpty())
        assertTrue(shortRemnant.insertItems.isEmpty())
    }

    @Test
    fun backupCodec_roundTripsBreakEnabledAndActivitySchedules() {
        val payload = BackupPayload(
            presets = listOf(
                PresetEntity(
                    id = 1,
                    title = "Sprint",
                    workMinutes = 25,
                    breakMinutes = 5,
                    breakEnabled = true,
                )
            ),
            activitySchedules = listOf(
                ActivityScheduleEntity(
                    normalizedTitle = "sprint",
                    displayTitle = "Sprint",
                    preferredHour = 14,
                    preferredMinute = 30,
                    snoozedUntilMillis = 1_760_000_500_000L,
                    dismissedDateKey = "2026-05-10",
                    lastNotifiedDateKey = "2026-05-09",
                    defaultWorkMinutes = 25,
                )
            ),
            settings = AppSettings(
                breakEnabled = true,
                trackTypicalActivities = false,
                activitySnoozeMinutes = 45,
                dailyFocusGoalMinutes = 180,
            ),
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(payload))
        assertTrue(decoded.presets[0].breakEnabled)
        assertTrue(decoded.settings.breakEnabled)
        assertFalse(decoded.settings.trackTypicalActivities)
        assertEquals(45, decoded.settings.activitySnoozeMinutes)
        assertEquals(180, decoded.settings.dailyFocusGoalMinutes)
        assertEquals(1, decoded.activitySchedules.size)
        assertEquals(14, decoded.activitySchedules[0].preferredHour)
        assertEquals(30, decoded.activitySchedules[0].preferredMinute)
        assertEquals("2026-05-10", decoded.activitySchedules[0].dismissedDateKey)
    }

    @Test
    fun dailyFocusGoalHelper_accumulatesTodayWorkPlusLiveSessionAndDetectsGoalReached() {
        val todayMorning = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 15, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 15, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val yesterday = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 14, 21, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val history = listOf(
            SessionHistoryEntity(
                id = 1,
                title = "Yesterday Focus",
                type = IntervalType.WORK,
                plannedDurationSec = 60 * 60,
                actualDurationSec = 60 * 60,
                startTimeMillis = yesterday,
                endTimeMillis = yesterday + 3_600_000L,
                status = SessionStatus.COMPLETED,
            ),
            SessionHistoryEntity(
                id = 2,
                title = "Morning Deep Work",
                type = IntervalType.WORK,
                plannedDurationSec = 50 * 60,
                actualDurationSec = 50 * 60,
                startTimeMillis = todayMorning,
                endTimeMillis = todayMorning + 3_000_000L,
                status = SessionStatus.COMPLETED,
            ),
            SessionHistoryEntity(
                id = 3,
                title = "Break",
                type = IntervalType.BREAK,
                plannedDurationSec = 10 * 60,
                actualDurationSec = 10 * 60,
                startTimeMillis = todayMorning + 3_000_000L,
                endTimeMillis = todayMorning + 3_600_000L,
                status = SessionStatus.COMPLETED,
            ),
            SessionHistoryEntity(
                id = 4,
                title = "Idle",
                type = IntervalType.IDLE,
                plannedDurationSec = 15 * 60,
                actualDurationSec = 15 * 60,
                startTimeMillis = todayMorning + 3_600_000L,
                endTimeMillis = todayMorning + 4_500_000L,
                status = SessionStatus.COMPLETED,
            ),
        )

        // 1. Running WORK session adds live elapsedActiveSec on top of today's 50m logged work
        val runningProgress = DailyFocusGoalHelper.computeTodayProgress(
            history = history,
            timerState = TimerState(
                phase = TimerPhase.WORK,
                status = TimerRunStatus.RUNNING,
                elapsedActiveSec = 10 * 60 + 25,
            ),
            targetMinutes = 120,
            nowMillis = now,
        )
        assertEquals(50 * 60, runningProgress.loggedWorkSeconds)
        assertEquals(10 * 60 + 25, runningProgress.activeWorkSeconds)
        assertEquals(60 * 60 + 25, runningProgress.totalFocusSeconds)
        assertFalse(runningProgress.isGoalReached)
        assertEquals(50, runningProgress.percentComplete)

        // 2. Paused WORK retains elapsedActiveSec; BREAK or AWAITING_NEXT must NOT add active seconds
        val pausedProgress = DailyFocusGoalHelper.computeTodayProgress(
            history = history,
            timerState = TimerState(
                phase = TimerPhase.WORK,
                status = TimerRunStatus.PAUSED,
                elapsedActiveSec = 10 * 60,
            ),
            targetMinutes = 120,
            nowMillis = now,
        )
        assertEquals(60 * 60, pausedProgress.totalFocusSeconds)

        val awaitingBreakProgress = DailyFocusGoalHelper.computeTodayProgress(
            history = history,
            timerState = TimerState(
                phase = TimerPhase.WORK,
                status = TimerRunStatus.AWAITING_NEXT,
                elapsedActiveSec = 25 * 60,
            ),
            targetMinutes = 120,
            nowMillis = now,
        )
        assertEquals(0, awaitingBreakProgress.activeWorkSeconds)
        assertEquals(50 * 60, awaitingBreakProgress.totalFocusSeconds)

        // 3. Reaching or exceeding the configurable target triggers isGoalReached & bonusSeconds
        val reachedProgress = DailyFocusGoalHelper.computeTodayProgress(
            history = history,
            timerState = TimerState(
                phase = TimerPhase.WORK,
                status = TimerRunStatus.RUNNING,
                elapsedActiveSec = 85 * 60, // 50m + 85m = 135m vs 120m goal -> +15m bonus
            ),
            targetMinutes = 120,
            nowMillis = now,
        )
        assertTrue(reachedProgress.isGoalReached)
        assertEquals(1f, reachedProgress.progressFraction)
        assertEquals(0, reachedProgress.remainingSeconds)
        assertEquals(15 * 60, reachedProgress.bonusSeconds)
        assertEquals(112, reachedProgress.percentComplete)
    }

    @Test
    fun dailyFocusGoalHelper_multiTaskPlan_countsOnlyProductiveAndCapsPerTask() {
        val converters = Converters()
        assertEquals(SessionPurpose.RESTFUL, converters.toSessionPurpose(converters.fromSessionPurpose(SessionPurpose.RESTFUL)))
        assertEquals(SessionPurpose.PRODUCTIVE, converters.toSessionPurpose("INVALID"))

        val todayMorning = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 15, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 15, 16, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val yesterday = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 14, 20, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val goalPlan = listOf(
            DailyGoalItemEntity(
                id = 1L,
                normalizedTitle = "турецкий",
                displayTitle = "Турецкий",
                targetMinutes = 30,
                sortOrder = 0,
            ),
            DailyGoalItemEntity(
                id = 2L,
                normalizedTitle = "алгоритмы",
                displayTitle = "Алгоритмы",
                targetMinutes = 60,
                sortOrder = 1,
            ),
        )

        val history = listOf(
            // Extra time on Turkish (45m logged vs 30m target -> capped at 30m for plan progress)
            SessionHistoryEntity(
                id = 1,
                title = "Турецкий",
                type = IntervalType.WORK,
                purpose = SessionPurpose.PRODUCTIVE,
                plannedDurationSec = 45 * 60,
                actualDurationSec = 45 * 60,
                startTimeMillis = todayMorning,
                endTimeMillis = todayMorning + 45 * 60_000L,
                status = SessionStatus.COMPLETED,
            ),
            // Restful work session MUST NOT count toward daily goal even if it shares the title or is today
            SessionHistoryEntity(
                id = 2,
                title = "Видеоигры",
                type = IntervalType.WORK,
                purpose = SessionPurpose.RESTFUL,
                plannedDurationSec = 90 * 60,
                actualDurationSec = 90 * 60,
                startTimeMillis = todayMorning + 3_600_000L,
                endTimeMillis = todayMorning + 9_000_000L,
                status = SessionStatus.COMPLETED,
            ),
            // Yesterday's Algorithms work resets at midnight
            SessionHistoryEntity(
                id = 3,
                title = "Алгоритмы",
                type = IntervalType.WORK,
                purpose = SessionPurpose.PRODUCTIVE,
                plannedDurationSec = 60 * 60,
                actualDurationSec = 60 * 60,
                startTimeMillis = yesterday,
                endTimeMillis = yesterday + 3_600_000L,
                status = SessionStatus.COMPLETED,
            ),
        )

        // Running live Algorithms for 30m (half of 60m target) + 30m capped Turkish = 60m / 90m (66%)
        val progress = DailyFocusGoalHelper.computeTodayProgress(
            history = history,
            timerState = TimerState(
                phase = TimerPhase.WORK,
                status = TimerRunStatus.RUNNING,
                workTitle = "алгоритмы",
                workPurpose = SessionPurpose.PRODUCTIVE,
                elapsedActiveSec = 30 * 60,
            ),
            targetMinutes = 120,
            goalItems = goalPlan,
            nowMillis = now,
        )

        assertTrue(progress.isMultiTaskPlan)
        assertEquals(2, progress.totalTaskCount)
        assertEquals(1, progress.completedTaskCount)
        assertFalse(progress.isGoalReached)
        assertEquals(45 * 60, progress.loggedWorkSeconds)
        assertEquals(30 * 60, progress.activeWorkSeconds)
        assertEquals(75 * 60, progress.totalFocusSeconds)
        assertEquals(90, progress.targetMinutes)
        assertEquals(30 * 60, progress.remainingSeconds)
        assertEquals(66, progress.percentComplete)
        assertTrue(progress.tasks[0].isCompleted)
        assertFalse(progress.tasks[1].isCompleted)
        assertTrue(progress.tasks[1].isLiveActive)

        // Live RESTFUL session must NOT add active seconds to goal progress
        val restfulLiveProgress = DailyFocusGoalHelper.computeTodayProgress(
            history = history,
            timerState = TimerState(
                phase = TimerPhase.WORK,
                status = TimerRunStatus.RUNNING,
                workTitle = "Чтение",
                workPurpose = SessionPurpose.RESTFUL,
                elapsedActiveSec = 40 * 60,
            ),
            targetMinutes = 120,
            goalItems = goalPlan,
            nowMillis = now,
        )
        assertEquals(0, restfulLiveProgress.activeWorkSeconds)
        assertEquals(45 * 60, restfulLiveProgress.totalFocusSeconds)
    }

    @Test
    fun dailyFocusGoalHelper_candidatesAndBackup_filterRestfulAndRoundTripMultiTaskPlan() {
        val candidates = DailyFocusGoalHelper.buildProductiveGoalCandidates(
            presets = listOf(
                PresetEntity(id = 1, title = "Глубокий код", workMinutes = 50, breakMinutes = 5, purpose = SessionPurpose.PRODUCTIVE),
                PresetEntity(id = 2, title = "Сериалы", workMinutes = 40, breakMinutes = 5, purpose = SessionPurpose.RESTFUL),
            ),
            history = listOf(
                SessionHistoryEntity(
                    id = 10,
                    title = "Турецкий",
                    type = IntervalType.WORK,
                    purpose = SessionPurpose.PRODUCTIVE,
                    plannedDurationSec = 20 * 60,
                    actualDurationSec = 20 * 60,
                    startTimeMillis = 5_000L,
                    endTimeMillis = 6_200_000L,
                    status = SessionStatus.COMPLETED,
                ),
                SessionHistoryEntity(
                    id = 11,
                    title = "Прогулка",
                    type = IntervalType.WORK,
                    purpose = SessionPurpose.RESTFUL,
                    plannedDurationSec = 30 * 60,
                    actualDurationSec = 30 * 60,
                    startTimeMillis = 7_000L,
                    endTimeMillis = 9_000_000L,
                    status = SessionStatus.COMPLETED,
                ),
            ),
            titleColorMap = emptyMap(),
        )
        assertEquals(listOf("Глубокий код", "Турецкий"), candidates.map { it.displayTitle })

        val payload = BackupPayload(
            presets = listOf(
                PresetEntity(id = 1, title = "Отдых с книгой", workMinutes = 25, breakMinutes = 5, purpose = SessionPurpose.RESTFUL),
            ),
            history = listOf(
                SessionHistoryEntity(
                    id = 2,
                    title = "Отдых с книгой",
                    type = IntervalType.WORK,
                    purpose = SessionPurpose.RESTFUL,
                    plannedDurationSec = 1500,
                    actualDurationSec = 1500,
                    startTimeMillis = 10_000L,
                    endTimeMillis = 1_510_000L,
                    status = SessionStatus.COMPLETED,
                ),
            ),
            dailyGoalItems = listOf(
                DailyGoalItemEntity(
                    id = 3,
                    normalizedTitle = "глубокий код",
                    displayTitle = "Глубокий код",
                    targetMinutes = 90,
                    presetId = 1L,
                    sortOrder = 0,
                ),
            ),
            settings = AppSettings(workPurpose = SessionPurpose.RESTFUL),
        )

        val decoded = BackupCodec.decode(BackupCodec.encode(payload))
        assertEquals(SessionPurpose.RESTFUL, decoded.presets[0].purpose)
        assertEquals(SessionPurpose.RESTFUL, decoded.history[0].purpose)
        assertEquals(SessionPurpose.RESTFUL, decoded.settings.workPurpose)
        assertEquals(1, decoded.dailyGoalItems.size)
        assertEquals("глубокий код", decoded.dailyGoalItems[0].normalizedTitle)
        assertEquals("Глубокий код", decoded.dailyGoalItems[0].displayTitle)
        assertEquals(90, decoded.dailyGoalItems[0].targetMinutes)
    }

    @Test
    fun settingsQuickNav_resolveActiveSectionTracksScrollAndBottom() {
        val offsets = mapOf(
            SettingsSectionKey.GOAL to 120,
            SettingsSectionKey.OVERLAY to 480,
            SettingsSectionKey.TRANSITIONS to 1050,
            SettingsSectionKey.SOUND to 1400,
            SettingsSectionKey.ACTIVITIES to 1900,
            SettingsSectionKey.BACKUP to 2450,
            SettingsSectionKey.PERMISSIONS to 2900,
        )
        val maxScroll = 2600
        val thresholdPx = 96

        assertEquals(
            SettingsSectionKey.GOAL,
            resolveActiveSettingsSection(0, maxScroll, offsets, thresholdPx),
        )
        assertEquals(
            SettingsSectionKey.OVERLAY,
            resolveActiveSettingsSection(420, maxScroll, offsets, thresholdPx),
        )
        assertEquals(
            SettingsSectionKey.SOUND,
            resolveActiveSettingsSection(1350, maxScroll, offsets, thresholdPx),
        )
        assertEquals(
            SettingsSectionKey.BACKUP,
            resolveActiveSettingsSection(2400, maxScroll, offsets, thresholdPx),
        )
        assertEquals(
            SettingsSectionKey.PERMISSIONS,
            resolveActiveSettingsSection(2598, maxScroll, offsets, thresholdPx),
        )
    }

    @Test
    fun backupCodec_preservesDeletedAtMillisForTrashedItems() {
        val payload = BackupPayload(
            presets = listOf(
                PresetEntity(
                    id = 1,
                    title = "Active Preset",
                    workMinutes = 25,
                    breakMinutes = 5,
                    deletedAtMillis = null,
                ),
                PresetEntity(
                    id = 2,
                    title = "Trashed Preset",
                    workMinutes = 40,
                    breakMinutes = 10,
                    deletedAtMillis = 1_760_000_123_000L,
                ),
            ),
            history = listOf(
                SessionHistoryEntity(
                    id = 10,
                    title = "Trashed Session",
                    type = IntervalType.WORK,
                    purpose = SessionPurpose.PRODUCTIVE,
                    plannedDurationSec = 1500,
                    actualDurationSec = 1500,
                    startTimeMillis = 1_760_000_000_000L,
                    endTimeMillis = 1_760_001_500_000L,
                    status = SessionStatus.COMPLETED,
                    deletedAtMillis = 1_760_002_000_000L,
                ),
            ),
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(payload))
        assertNull(decoded.presets[0].deletedAtMillis)
        assertEquals(1_760_000_123_000L, decoded.presets[1].deletedAtMillis)
        assertEquals(1_760_002_000_000L, decoded.history[0].deletedAtMillis)
    }
}



