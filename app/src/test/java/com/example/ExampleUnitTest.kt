package com.example

import com.example.data.backup.BackupCodec
import com.example.data.backup.BackupPayload
import com.example.data.local.Converters
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryEntity
import com.example.data.model.IntervalType
import com.example.data.model.SessionStatus
import com.example.data.model.SoundSourceType
import com.example.data.repository.AppSettings
import com.example.data.repository.FocusRepository
import com.example.service.TimerForegroundService
import com.example.service.TimerPhase
import com.example.service.TimerRunStatus
import com.example.service.TimerState
import com.example.ui.FocusViewModel
import com.example.ui.QuickPresetSource
import com.example.ui.screens.computeDailyWeeklyFocusSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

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
        assertEquals(1, summary.todayCompletedWorkCount)
        assertEquals(2400, summary.weekWorkSeconds)
        assertEquals(1, summary.weekCompletedWorkCount)
        assertEquals(7, summary.bars.size)
        assertEquals(1500, summary.bars.last().focusSeconds)
    }
}


