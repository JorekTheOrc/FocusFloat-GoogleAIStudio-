package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupCodec
import com.example.data.backup.BackupPayload
import com.example.data.local.AppDatabase
import com.example.data.local.PresetEntity
import com.example.data.local.ScheduledSessionEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.model.IntervalType
import com.example.data.model.ScheduleRepeatType
import com.example.data.model.SessionPurpose
import com.example.data.model.SessionStatus
import com.example.data.model.SessionTimingMode
import com.example.data.repository.AppSettings
import com.example.data.repository.FocusRepository
import com.example.data.repository.SettingsRepository
import com.example.service.CalendarScheduleHelper
import com.example.service.ClockProvider
import com.example.service.FloatingTimerOverlayCard
import com.example.service.SoundAlertManager
import com.example.service.TimerEngine
import com.example.service.TimerForegroundService
import com.example.service.TimerPhase
import com.example.service.TimerRunStatus
import com.example.service.TimerState
import com.example.ui.PresetCatalogItem
import com.example.ui.components.FullTextPreviewHost
import com.example.ui.components.HistoryTrashModalDialog
import com.example.ui.components.PresetsTrashModalDialog
import com.example.ui.components.SessionPurposeSelector
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PresetsScreen
import com.example.ui.theme.FocusFloatTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import android.os.Looper
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("FocusFloat", appName)
    }

    @Test
    fun `collapsed overlay hugs short content width without trailing dead space`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                FloatingTimerOverlayCard(
                    state = TimerState(
                        phase = TimerPhase.WORK,
                        status = TimerRunStatus.RUNNING,
                        workTitle = "Код",
                        remainingSec = 1500,
                        totalPhaseSec = 1500,
                    ),
                    scale = 1.0f,
                    isExpanded = false,
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100)

        val bounds = composeRule.onNodeWithTag("floating_overlay_card").getUnclippedBoundsInRoot()
        assertTrue("Expected compact width < 110.dp, was ${bounds.width}", bounds.width < 110.dp)
        composeRule.onNodeWithTag("overlay_status_bulb", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `collapsed overlay caps width on long titles and expands to 248dp`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                FloatingTimerOverlayCard(
                    state = TimerState(
                        phase = TimerPhase.WORK,
                        status = TimerRunStatus.PAUSED,
                        workTitle = "Очень длинное название рабочей сессии для проверки обрезки",
                        remainingSec = 1500,
                        totalPhaseSec = 1500,
                    ),
                    scale = 1.0f,
                    isExpanded = false,
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100)

        val collapsedBounds = composeRule.onNodeWithTag("floating_overlay_card").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected collapsed max width <= 145.dp, was ${collapsedBounds.width}",
            collapsedBounds.width <= 145.dp,
        )
    }

    @Test
    fun `expanded overlay renders at 248dp width`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                FloatingTimerOverlayCard(
                    state = TimerState(
                        phase = TimerPhase.WORK,
                        status = TimerRunStatus.PAUSED,
                        workTitle = "Код",
                        remainingSec = 1500,
                        totalPhaseSec = 1500,
                    ),
                    scale = 1.0f,
                    isExpanded = true,
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100)

        val expandedBounds = composeRule.onNodeWithTag("floating_overlay_card").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected expanded width around 248.dp, was ${expandedBounds.width}",
            expandedBounds.width >= 246.dp && expandedBounds.width <= 250.dp,
        )
    }

    @Test
    fun `repository moves deleted sessions and presets to trash and restores them cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = FocusRepository(
                presetDao = db.presetDao(),
                sessionHistoryDao = db.sessionHistoryDao(),
                tagHistoryDao = db.tagHistoryDao(),
                titleColorDao = db.titleColorDao(),
                activityScheduleDao = db.activityScheduleDao(),
                dailyGoalItemDao = db.dailyGoalItemDao(),
            )

            val presetId = repo.savePreset(
                PresetEntity(
                    title = "Deep Code",
                    workMinutes = 45,
                    breakMinutes = 10,
                    purpose = SessionPurpose.PRODUCTIVE,
                )
            )
            val now = System.currentTimeMillis()
            val sessionId = repo.logSession(
                SessionHistoryEntity(
                    title = "Deep Code",
                    type = IntervalType.WORK,
                    purpose = SessionPurpose.PRODUCTIVE,
                    plannedDurationSec = 45 * 60,
                    actualDurationSec = 45 * 60,
                    startTimeMillis = now - 2_700_000L,
                    endTimeMillis = now,
                    status = SessionStatus.COMPLETED,
                )
            )

            repo.deletePreset(presetId)
            repo.deleteHistoryItem(sessionId)

            assertTrue(repo.presets.first().isEmpty())
            assertTrue(repo.history.first().isEmpty())
            assertEquals(1, repo.trashedPresets.first().size)
            assertEquals(1, repo.trashedHistory.first().size)

            repo.restorePreset(presetId)
            repo.restoreHistoryItem(sessionId)

            assertEquals(1, repo.presets.first().size)
            assertEquals(1, repo.history.first().size)
            assertTrue(repo.trashedPresets.first().isEmpty())
            assertTrue(repo.trashedHistory.first().isEmpty())

            repo.clearHistory()
            assertTrue(repo.history.first().isEmpty())
            assertEquals(1, repo.trashedHistory.first().size)

            repo.emptyHistoryTrash()
            assertTrue(repo.trashedHistory.first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `repository batch deletes multiple presets and sessions to trash and restores them`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = FocusRepository(
                presetDao = db.presetDao(),
                sessionHistoryDao = db.sessionHistoryDao(),
                tagHistoryDao = db.tagHistoryDao(),
                titleColorDao = db.titleColorDao(),
                activityScheduleDao = db.activityScheduleDao(),
                dailyGoalItemDao = db.dailyGoalItemDao(),
            )

            val p1 = repo.savePreset(PresetEntity(title = "P1", workMinutes = 25, breakMinutes = 5))
            val p2 = repo.savePreset(PresetEntity(title = "P2", workMinutes = 40, breakMinutes = 10))
            val p3 = repo.savePreset(PresetEntity(title = "P3", workMinutes = 15, breakMinutes = 5))

            val now = System.currentTimeMillis()
            val s1 = repo.logSession(
                SessionHistoryEntity(
                    title = "S1",
                    type = IntervalType.WORK,
                    plannedDurationSec = 1500,
                    actualDurationSec = 1500,
                    startTimeMillis = now - 5_000_000L,
                    endTimeMillis = now - 3_500_000L,
                    status = SessionStatus.COMPLETED,
                )
            )
            val s2 = repo.logSession(
                SessionHistoryEntity(
                    title = "S2",
                    type = IntervalType.WORK,
                    plannedDurationSec = 1800,
                    actualDurationSec = 1800,
                    startTimeMillis = now - 2_000_000L,
                    endTimeMillis = now - 200_000L,
                    status = SessionStatus.COMPLETED,
                )
            )

            repo.deletePresets(listOf(p1, p3))
            repo.deleteHistoryItems(listOf(s1, s2))

            assertEquals(listOf("P2"), repo.presets.first().map { it.title })
            assertEquals(2, repo.trashedPresets.first().size)
            assertTrue(repo.history.first().isEmpty())
            assertEquals(2, repo.trashedHistory.first().size)

            repo.restorePreset(p1)
            repo.restoreHistoryItem(s2)

            assertEquals(2, repo.presets.first().size)
            assertEquals(1, repo.trashedPresets.first().size)
            assertEquals(listOf("S2"), repo.history.first().map { it.title })
            assertEquals(1, repo.trashedHistory.first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `long press on purpose pill opens full text preview dialog and closes cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val expectedFullDesc = context.getString(R.string.purpose_productive_full_desc)

        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                FullTextPreviewHost {
                    SessionPurposeSelector(
                        selectedPurpose = SessionPurpose.PRODUCTIVE,
                        onSelect = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("purpose_choice_productive")
            .performTouchInput { longClick() }

        composeRule.onNodeWithTag("full_text_preview_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("full_text_preview_body").assertTextContains(expectedFullDesc)
        composeRule.onNodeWithTag("close_full_text_preview_button").performClick()
        composeRule.onNodeWithTag("full_text_preview_dialog").assertDoesNotExist()
    }

    @Test
    fun `history screen requires confirmation before deleting session and opens trash restore dialog`() {
        val now = System.currentTimeMillis()
        val activeSession = SessionHistoryEntity(
            id = 1L,
            title = "Active Focus",
            type = IntervalType.WORK,
            purpose = SessionPurpose.PRODUCTIVE,
            plannedDurationSec = 1500,
            actualDurationSec = 1500,
            startTimeMillis = now - 1_500_000L,
            endTimeMillis = now,
            status = SessionStatus.COMPLETED,
        )
        val trashedSession = SessionHistoryEntity(
            id = 2L,
            title = "Deleted Focus",
            type = IntervalType.WORK,
            purpose = SessionPurpose.PRODUCTIVE,
            plannedDurationSec = 1800,
            actualDurationSec = 1800,
            startTimeMillis = now - 5_000_000L,
            endTimeMillis = now - 3_200_000L,
            status = SessionStatus.COMPLETED,
            deletedAtMillis = now - 60_000L,
        )

        var deletedId: Long? = null
        var restoredId: Long? = null

        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                HistoryScreen(
                    sessions = listOf(activeSession),
                    trashedSessions = listOf(trashedSession),
                    presets = emptyList(),
                    tagHistory = emptyList(),
                    titleColors = emptyList(),
                    titleColorMap = emptyMap(),
                    nonWorkSinceMillis = 0L,
                    onUpdateSession = { _, _ -> },
                    onDeleteSession = { deletedId = it },
                    onClearHistory = {},
                    onRestoreSession = { restoredId = it },
                    onRenameTagEverywhere = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithTag("history_lazy_list")
            .performScrollToNode(hasTestTag("delete_history_1"))
        composeRule.onNodeWithTag("delete_history_1").performClick()
        composeRule.onNodeWithTag("confirm_delete_session_button").assertIsDisplayed()
        composeRule.onNodeWithTag("cancel_delete_session_button").performClick()
        assertEquals(null, deletedId)

        composeRule.onNodeWithTag("delete_history_1").performClick()
        composeRule.onNodeWithTag("confirm_delete_session_button").performClick()
        assertEquals(1L, deletedId)

        composeRule.onNodeWithTag("history_trash_button").performClick()
        composeRule.onNodeWithTag("history_trash_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("restore_trashed_session_2").performClick()
        assertEquals(2L, restoredId)
    }

    @Test
    fun `history screen long press enters multi-select mode and confirms batch deletion`() {
        val now = System.currentTimeMillis()
        val session1 = SessionHistoryEntity(
            id = 1L,
            title = "Morning Code",
            type = IntervalType.WORK,
            purpose = SessionPurpose.PRODUCTIVE,
            plannedDurationSec = 1500,
            actualDurationSec = 1500,
            startTimeMillis = now - 3_000_000L,
            endTimeMillis = now - 1_500_000L,
            status = SessionStatus.COMPLETED,
        )
        val session2 = SessionHistoryEntity(
            id = 2L,
            title = "Afternoon Review",
            type = IntervalType.WORK,
            purpose = SessionPurpose.PRODUCTIVE,
            plannedDurationSec = 1200,
            actualDurationSec = 1200,
            startTimeMillis = now - 1_200_000L,
            endTimeMillis = now,
            status = SessionStatus.COMPLETED,
        )

        var deletedBatch: Set<Long>? = null

        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                FullTextPreviewHost {
                    HistoryScreen(
                        sessions = listOf(session1, session2),
                        trashedSessions = emptyList(),
                        presets = emptyList(),
                        tagHistory = emptyList(),
                        titleColors = emptyList(),
                        titleColorMap = emptyMap(),
                        nonWorkSinceMillis = 0L,
                        onUpdateSession = { _, _ -> },
                        onDeleteSession = {},
                        onDeleteSessions = { deletedBatch = it },
                        onClearHistory = {},
                        onRenameTagEverywhere = { _, _ -> },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("history_lazy_list")
            .performScrollToNode(hasTestTag("history_item_1"))
        composeRule.onNodeWithTag("history_item_1")
            .performTouchInput { longClick() }

        composeRule.onNodeWithTag("selection_action_bar").assertIsDisplayed()

        composeRule.onNodeWithTag("history_lazy_list")
            .performScrollToNode(hasTestTag("session_select_checkbox_2"))
        composeRule.onNodeWithTag("session_select_checkbox_2").performClick()

        composeRule.onNodeWithTag("selection_delete_button").performClick()
        composeRule.onNodeWithTag("confirm_batch_delete_sessions_button").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_batch_delete_sessions_button").performClick()

        assertEquals(setOf(1L, 2L), deletedBatch)
    }

    @Test
    fun `presets screen requires confirmation before deleting preset and opens trash restore dialog`() {
        val activeCatalog = PresetCatalogItem(
            key = "preset_10",
            title = "Sprint 25",
            workMinutes = 25,
            breakMinutes = 5,
            breakEnabled = true,
            breakTitle = "Перерыв",
            description = "",
            tags = emptyList(),
            purpose = SessionPurpose.PRODUCTIVE,
            isRecent = false,
            isPinned = false,
            presetId = 10L,
        )
        val trashedPreset = PresetEntity(
            id = 20L,
            title = "Old Template",
            workMinutes = 35,
            breakMinutes = 5,
            purpose = SessionPurpose.PRODUCTIVE,
            deletedAtMillis = System.currentTimeMillis() - 30_000L,
        )

        var deletedPresetId: Long? = null
        var restoredPresetId: Long? = null

        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                PresetsScreen(
                    catalogItems = listOf(activeCatalog),
                    presets = emptyList(),
                    trashedPresets = listOf(trashedPreset),
                    history = emptyList(),
                    tagHistory = emptyList(),
                    titleColors = emptyList(),
                    titleColorMap = emptyMap(),
                    onStartItem = {},
                    onSavePreset = { _, _ -> },
                    onTogglePin = {},
                    onDeletePreset = { deletedPresetId = it },
                    onRestorePreset = { restoredPresetId = it },
                    onRenameTagEverywhere = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithTag("delete_preset_preset_10").performClick()
        composeRule.onNodeWithTag("confirm_delete_preset_button").assertIsDisplayed()
        composeRule.onNodeWithTag("cancel_delete_preset_button").performClick()
        assertEquals(null, deletedPresetId)

        composeRule.onNodeWithTag("delete_preset_preset_10").performClick()
        composeRule.onNodeWithTag("confirm_delete_preset_button").performClick()
        assertEquals(10L, deletedPresetId)

        composeRule.onNodeWithTag("presets_trash_button").performClick()
        composeRule.onNodeWithTag("presets_trash_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("restore_trashed_preset_20").performClick()
        assertEquals(20L, restoredPresetId)
    }

    @Test
    fun `presets screen long press on badge previews text and long press on card selects for batch deletion`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val productiveLabel = context.getString(R.string.purpose_productive)
        val productiveFullDesc = context.getString(R.string.purpose_productive_full_desc)

        val item1 = PresetCatalogItem(
            key = "preset_10",
            title = "Sprint 25",
            workMinutes = 25,
            breakMinutes = 5,
            breakEnabled = true,
            breakTitle = "Перерыв",
            description = "",
            tags = emptyList(),
            purpose = SessionPurpose.PRODUCTIVE,
            isRecent = false,
            isPinned = false,
            presetId = 10L,
        )
        val item2 = PresetCatalogItem(
            key = "preset_11",
            title = "Reading 40",
            workMinutes = 40,
            breakMinutes = 10,
            breakEnabled = true,
            breakTitle = "Отдых",
            description = "",
            tags = emptyList(),
            purpose = SessionPurpose.RESTFUL,
            isRecent = false,
            isPinned = false,
            presetId = 11L,
        )

        var deletedBatch: Set<Long>? = null

        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                FullTextPreviewHost {
                    PresetsScreen(
                        catalogItems = listOf(item1, item2),
                        presets = emptyList(),
                        trashedPresets = emptyList(),
                        history = emptyList(),
                        tagHistory = emptyList(),
                        titleColors = emptyList(),
                        titleColorMap = emptyMap(),
                        onStartItem = {},
                        onSavePreset = { _, _ -> },
                        onTogglePin = {},
                        onDeletePreset = {},
                        onDeletePresets = { deletedBatch = it },
                        onRenameTagEverywhere = { _, _ -> },
                    )
                }
            }
        }

        // Long-press on pill badge opens full text preview dialog
        composeRule.onNodeWithText(productiveLabel)
            .performTouchInput { longClick() }
        composeRule.onNodeWithTag("full_text_preview_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("full_text_preview_body").assertTextContains(productiveFullDesc)
        composeRule.onNodeWithTag("close_full_text_preview_button").performClick()
        composeRule.onNodeWithTag("full_text_preview_dialog").assertDoesNotExist()

        // Long-press on preset card starts multi-select deletion mode
        composeRule.onNodeWithTag("preset_card_preset_10")
            .performTouchInput { longClick() }
        composeRule.onNodeWithTag("selection_action_bar").assertIsDisplayed()

        // Select all & confirm batch delete
        composeRule.onNodeWithTag("selection_select_all_button").performClick()
        composeRule.onNodeWithTag("selection_delete_button").performClick()
        composeRule.onNodeWithTag("confirm_batch_delete_presets_button").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_batch_delete_presets_button").performClick()

        assertEquals(setOf(10L, 11L), deletedBatch)
    }

    @Test
    fun `formatTime formats minutes and hours properly`() {
        assertEquals("00:00", TimerForegroundService.formatTime(0))
        assertEquals("01:05", TimerForegroundService.formatTime(65))
        assertEquals("1:01:05", TimerForegroundService.formatTime(3665))
    }

    @Test
    fun `expanded overlay shows stopwatch time and toggles 5s auto-hide`() {
        composeRule.mainClock.autoAdvance = false
        var toggleCount = 0
        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                FloatingTimerOverlayCard(
                    state = TimerState(
                        phase = TimerPhase.WORK,
                        status = TimerRunStatus.RUNNING,
                        timingMode = SessionTimingMode.STOPWATCH,
                        stopwatchAlertMinutes = 15,
                        workTitle = "Чтение",
                        elapsedActiveSec = 65,
                    ),
                    scale = 1.0f,
                    isExpanded = true,
                    autoHide5Sec = true,
                    onToggleAutoHide5Sec = { toggleCount++ },
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100)

        composeRule.onNodeWithTag("overlay_time_text", useUnmergedTree = true).assertTextContains("01:05")
        composeRule.onNodeWithTag("overlay_autohide_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("overlay_autohide_toggle").performClick()
        assertEquals(1, toggleCount)
    }

    @Test
    fun `unified trash dialogs render both history and presets restore controls`() {
        val now = System.currentTimeMillis()
        val trashedSession = SessionHistoryEntity(
            id = 5L,
            title = "Focus Block",
            type = IntervalType.WORK,
            plannedDurationSec = 1500,
            actualDurationSec = 1500,
            startTimeMillis = now - 2_000_000L,
            endTimeMillis = now - 500_000L,
            status = SessionStatus.COMPLETED,
            deletedAtMillis = now - 10_000L,
        )
        val trashedPreset = PresetEntity(
            id = 7L,
            title = "Study 45",
            workMinutes = 45,
            breakMinutes = 5,
            deletedAtMillis = now - 10_000L,
        )

        var restoredHistoryId: Long? = null
        var restoredPresetId: Long? = null

        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                HistoryTrashModalDialog(
                    trashedSessions = listOf(trashedSession),
                    titleColorMap = emptyMap(),
                    onRestoreSession = { restoredHistoryId = it },
                    onPermanentlyDeleteSession = {},
                    onEmptyTrash = {},
                    onDismiss = {},
                )
                PresetsTrashModalDialog(
                    trashedPresets = listOf(trashedPreset),
                    titleColorMap = emptyMap(),
                    onRestorePreset = { restoredPresetId = it },
                    onPermanentlyDeletePreset = {},
                    onEmptyTrash = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithTag("restore_trashed_session_5").performClick()
        composeRule.onNodeWithTag("restore_trashed_preset_7").performClick()
        assertEquals(5L, restoredHistoryId)
        assertEquals(7L, restoredPresetId)
    }

    @Test
    fun `stopwatch engine counts up, alerts at target without stopping, and logs completed session`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        var elapsedClockMs = 1_000L
        var wallClockMs = 1_700_000_000_000L
        val fakeClock = object : ClockProvider {
            override fun elapsedRealtimeMs(): Long = elapsedClockMs
            override fun currentTimeMs(): Long = wallClockMs
        }
        try {
            val repo = FocusRepository(
                presetDao = db.presetDao(),
                sessionHistoryDao = db.sessionHistoryDao(),
                tagHistoryDao = db.tagHistoryDao(),
                titleColorDao = db.titleColorDao(),
                activityScheduleDao = db.activityScheduleDao(),
                dailyGoalItemDao = db.dailyGoalItemDao(),
                scheduledSessionDao = db.scheduledSessionDao(),
            )
            val engine = TimerEngine(
                focusRepository = repo,
                settingsRepository = SettingsRepository(context),
                soundAlertManager = SoundAlertManager(context),
                clock = fakeClock,
            )

            engine.setTimingMode(SessionTimingMode.STOPWATCH)
            engine.setStopwatchAlertMinutes(1)
            engine.startOrResume()

            assertEquals(TimerRunStatus.RUNNING, engine.state.value.status)
            assertTrue(engine.state.value.isStopwatch)
            assertEquals(0, engine.state.value.displaySeconds)

            elapsedClockMs += 65_000L
            wallClockMs += 65_000L
            // Pump ticker coroutine (250ms delay) on main looper to verify goal alert fires while still RUNNING
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(300L, java.util.concurrent.TimeUnit.MILLISECONDS)

            assertEquals(TimerRunStatus.RUNNING, engine.state.value.status)
            assertTrue(engine.state.value.stopwatchAlertFired)
            assertEquals(65, engine.state.value.elapsedActiveSec)
            assertEquals(65, engine.state.value.displaySeconds)

            engine.stopAndReset()
            repeat(20) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                if (repo.history.first().isNotEmpty()) return@repeat
                kotlinx.coroutines.delay(50L)
            }

            val saved = repo.history.first()
            assertEquals(1, saved.size)
            assertEquals(65, saved.first().actualDurationSec)
            assertEquals(SessionStatus.COMPLETED, saved.first().status)
        } finally {
            db.close()
        }
    }

    @Test
    fun `calendar schedule helper evaluates repeat rules and picks next upcoming trigger`() {
        // 2026-06-15 is Monday (bit 0)
        val monMorningSession = ScheduledSessionEntity(
            id = 1L,
            title = "Morning Deep Work",
            dateKey = "2026-06-15",
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 10 * 60,
            repeatType = ScheduleRepeatType.WEEKDAYS,
            weekdaysMask = (1 shl 0) or (1 shl 2), // Mon & Wed
            isEnabled = true,
        )
        val disabledSession = ScheduledSessionEntity(
            id = 2L,
            title = "Disabled",
            dateKey = "2026-06-15",
            startMinuteOfDay = 8 * 60,
            endMinuteOfDay = 8 * 60 + 30,
            repeatType = ScheduleRepeatType.DAILY,
            isEnabled = false,
        )

        assertTrue(CalendarScheduleHelper.occursOnDate(monMorningSession, "2026-06-15"))
        assertFalse(CalendarScheduleHelper.occursOnDate(monMorningSession, "2026-06-16")) // Tue
        assertTrue(CalendarScheduleHelper.occursOnDate(monMorningSession, "2026-06-17")) // Wed

        val anchorCal = CalendarScheduleHelper.parseDateKey("2026-06-15")!!
        val beforeMonNineMs = anchorCal.timeInMillis + 8 * 60 * 60_000L

        val next = CalendarScheduleHelper.computeNextTrigger(
            sessions = listOf(disabledSession, monMorningSession),
            nowMillis = beforeMonNineMs,
        )
        assertNotNull(next)
        assertEquals(1L, next!!.session.id)
        assertEquals("2026-06-15", next.triggerDateKey)
    }

    @Test
    fun `calendar screen creates scheduled stopwatch window cleanly`() {
        var savedSession: ScheduledSessionEntity? = null
        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                CalendarScreen(
                    scheduledSessions = emptyList(),
                    presets = emptyList(),
                    history = emptyList(),
                    tagHistory = emptyList(),
                    titleColors = emptyList(),
                    titleColorMap = emptyMap(),
                    onSaveScheduledSession = { session, _ -> savedSession = session },
                    onToggleScheduledEnabled = { _, _ -> },
                    onDeleteScheduledSession = {},
                )
            }
        }

        composeRule.onNodeWithTag("calendar_lazy_list")
            .performScrollToNode(hasTestTag("calendar_empty_day_card"))
        composeRule.onNodeWithTag("calendar_empty_day_card").assertIsDisplayed()
        composeRule.onNodeWithTag("add_calendar_event_fab").performClick()

        composeRule.onNodeWithTag("calendar_title_input").performTextReplacement("Вечерняя практика")
        composeRule.onNodeWithTag("calendar_mode_stopwatch").performScrollTo().performClick()
        composeRule.onNodeWithTag("calendar_start_time_input").performScrollTo().performTextReplacement("18:00")
        composeRule.onNodeWithTag("calendar_end_time_input").performScrollTo().performTextReplacement("19:30")
        composeRule.onNodeWithTag("calendar_repeat_daily").performScrollTo().performClick()
        composeRule.onNodeWithTag("save_calendar_event_button").performClick()

        assertNotNull(savedSession)
        val saved = savedSession!!
        assertEquals("Вечерняя практика", saved.title)
        assertEquals(SessionTimingMode.STOPWATCH, saved.timingMode)
        assertEquals(18 * 60, saved.startMinuteOfDay)
        assertEquals(19 * 60 + 30, saved.endMinuteOfDay)
        assertEquals(ScheduleRepeatType.DAILY, saved.repeatType)
    }

    @Test
    fun `backup codec preserves scheduled sessions, stopwatch settings, and 5s auto-hide`() {
        val original = BackupPayload(
            scheduledSessions = listOf(
                ScheduledSessionEntity(
                    id = 42L,
                    title = "Morning Focus",
                    description = "Plan day",
                    tags = listOf("deep work"),
                    purpose = SessionPurpose.PRODUCTIVE,
                    timingMode = SessionTimingMode.STOPWATCH,
                    dateKey = "2026-06-15",
                    startMinuteOfDay = 540,
                    endMinuteOfDay = 600,
                    stopwatchAlertMinutes = 45,
                    repeatType = ScheduleRepeatType.WEEKDAYS,
                    weekdaysMask = 0b0011111,
                    autoStartWithOverlay = true,
                    isEnabled = true,
                )
            ),
            settings = AppSettings(
                overlayAutoHide5Sec = false,
                timingMode = SessionTimingMode.STOPWATCH,
                stopwatchAlertMinutes = 45,
            ),
        )

        val encoded = BackupCodec.encode(original)
        val decoded = BackupCodec.decode(encoded)

        assertEquals(false, decoded.settings.overlayAutoHide5Sec)
        assertEquals(SessionTimingMode.STOPWATCH, decoded.settings.timingMode)
        assertEquals(45, decoded.settings.stopwatchAlertMinutes)
        assertEquals(1, decoded.scheduledSessions.size)
        assertEquals("Morning Focus", decoded.scheduledSessions.first().title)
        assertEquals(SessionTimingMode.STOPWATCH, decoded.scheduledSessions.first().timingMode)
        assertEquals(45, decoded.scheduledSessions.first().stopwatchAlertMinutes)
        assertEquals(ScheduleRepeatType.WEEKDAYS, decoded.scheduledSessions.first().repeatType)
    }
}
