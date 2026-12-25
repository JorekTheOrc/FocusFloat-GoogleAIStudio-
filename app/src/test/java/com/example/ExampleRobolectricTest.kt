package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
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
import com.example.data.backup.ImportMode
import com.example.data.local.AppDatabase
import com.example.data.local.DailyGoalItemEntity
import com.example.data.local.PauseIntervalCodec
import com.example.data.local.PresetEntity
import com.example.data.local.ScheduledSessionEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.model.DailyFocusGoalHelper
import com.example.data.model.IntervalType
import com.example.data.model.PauseIntervalKind
import com.example.data.model.ScheduleRepeatType
import com.example.data.model.SessionPauseInterval
import com.example.data.model.SessionPurpose
import com.example.data.model.SessionStatus
import com.example.data.model.SessionTimingMode
import com.example.data.repository.AppSettings
import com.example.data.repository.FocusRepository
import com.example.data.repository.SettingsRepository
import com.example.service.CalendarScheduleHelper
import com.example.service.ClockProvider
import com.example.service.FloatingTimerOverlayCard
import com.example.service.OverlayVisibilityMode
import com.example.service.ScreenActivityAction
import com.example.service.ScreenActivitySource
import com.example.service.ScreenActivityTracker
import com.example.service.SoundAlertManager
import com.example.service.TimerEngine
import com.example.service.TimerForegroundService
import com.example.service.TimerPhase
import com.example.service.TimerRunStatus
import com.example.service.TimerState
import androidx.compose.runtime.mutableStateListOf
import com.example.data.model.DailyGoalTaskCandidate
import com.example.data.model.TypicalActivityProfile
import com.example.data.model.TypicalActivitySuggestion
import com.example.data.model.TypicalActivitySuggestionKind
import com.example.ui.PresetCatalogItem
import com.example.ui.components.DailyFocusGoalConfigDialog
import com.example.ui.components.DurationHmField
import com.example.ui.components.FullTextPreviewHost
import com.example.ui.components.HistoryTrashModalDialog
import com.example.ui.components.PresetsTrashModalDialog
import com.example.ui.components.SessionPurposeSelector
import com.example.ui.components.TimeOfDayField
import com.example.ui.components.formatDurationHm
import com.example.ui.components.parseDurationMinutes
import com.example.ui.screens.AccessibilityDisclosureDialog
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MainTimerScreen
import com.example.ui.screens.MultiWordTagEditor
import com.example.ui.screens.OverlayWakeStatusCard
import com.example.ui.screens.PermissionRow
import com.example.ui.screens.PresetsScreen
import com.example.ui.screens.computeDailyWeeklyFocusSummary
import com.example.ui.theme.FocusFloatTheme
import kotlinx.coroutines.delay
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

        composeRule.onNodeWithTag("filter_all").performClick()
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

        composeRule.onNodeWithTag("filter_all").performClick()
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

    @Test
    fun `screen activity tracker wakes auto-hidden overlay on touch and keeps manual dismiss hidden`() {
        var nowMs = 1_000L
        val tracker = ScreenActivityTracker(uptimeMsProvider = { nowMs })

        // Hidden manually at start -> activity ignored
        assertEquals(OverlayVisibilityMode.HIDDEN_MANUAL, tracker.mode.value)
        assertEquals(
            ScreenActivityAction.IGNORED,
            tracker.recordScreenActivity(ScreenActivitySource.ACCESSIBILITY),
        )

        // Overlay shown -> external taps & swipes reset inactivity timer (with 200ms debounce)
        tracker.onShown()
        assertEquals(OverlayVisibilityMode.VISIBLE, tracker.mode.value)
        nowMs += 250L
        assertEquals(
            ScreenActivityAction.RESET_INACTIVITY_TIMER,
            tracker.recordScreenActivity(ScreenActivitySource.OUTSIDE_TOUCH),
        )
        nowMs += 50L
        assertEquals(
            ScreenActivityAction.IGNORED,
            tracker.recordScreenActivity(ScreenActivitySource.ACCESSIBILITY),
        )
        nowMs += 200L
        assertEquals(
            ScreenActivityAction.RESET_INACTIVITY_TIMER,
            tracker.recordScreenActivity(ScreenActivitySource.ACCESSIBILITY),
        )

        // 5s inactivity -> enters standby; events within 400ms cooldown do not self-wake
        nowMs += 5_000L
        tracker.onAutoHidden()
        assertEquals(OverlayVisibilityMode.AUTO_HIDDEN_STANDBY, tracker.mode.value)
        nowMs += 100L
        assertEquals(
            ScreenActivityAction.IGNORED,
            tracker.recordScreenActivity(ScreenActivitySource.ACCESSIBILITY),
        )

        // Screen off ignores signals while preserving standby until screen turns on
        nowMs += 500L
        tracker.onScreenInteractiveChanged(false)
        assertEquals(
            ScreenActivityAction.IGNORED,
            tracker.recordScreenActivity(ScreenActivitySource.ACCESSIBILITY),
        )
        tracker.onScreenInteractiveChanged(true)

        // Touch / movement after cooldown wakes overlay
        assertEquals(
            ScreenActivityAction.WAKE_OVERLAY,
            tracker.recordScreenActivity(ScreenActivitySource.ACCESSIBILITY),
        )
        tracker.onShown()
        assertEquals(OverlayVisibilityMode.VISIBLE, tracker.mode.value)

        // Manual hide prevents screen taps from reopening overlay
        tracker.onManuallyHidden()
        assertEquals(OverlayVisibilityMode.HIDDEN_MANUAL, tracker.mode.value)
        nowMs += 1_000L
        assertEquals(
            ScreenActivityAction.IGNORED,
            tracker.recordScreenActivity(ScreenActivitySource.OUTSIDE_TOUCH),
        )
        assertEquals(
            ScreenActivityAction.IGNORED,
            tracker.recordScreenActivity(ScreenActivitySource.ACCESSIBILITY),
        )
    }

    @Test
    fun `settings wake status card opens accessibility disclosure dialog and enforces 48dp touch target`() {
        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                var showDialog by remember { mutableStateOf(false) }
                Column {
                    OverlayWakeStatusCard(
                        hasAccessibilityEnabled = false,
                        onEnableClick = { showDialog = true },
                    )
                    PermissionRow(
                        icon = Icons.Rounded.TouchApp,
                        title = "Screen Touch & Swipe Wake",
                        subtitle = "Wakes auto-hidden overlay",
                        granted = false,
                        onClick = { showDialog = true },
                        testTag = "perm_accessibility_button",
                    )
                }
                if (showDialog) {
                    AccessibilityDisclosureDialog(
                        onConfirm = { showDialog = false },
                        onDismiss = { showDialog = false },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("overlay_wake_status_card").assertIsDisplayed()
        val permBtn = composeRule.onNodeWithTag("perm_accessibility_button")
        permBtn.assertIsDisplayed()
        val bounds = permBtn.getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top >= 48.dp)

        composeRule.onNodeWithTag("overlay_wake_enable_btn").performClick()
        composeRule.onNodeWithTag("accessibility_disclosure_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("accessibility_disclosure_cancel_btn").performClick()
        composeRule.onNodeWithTag("accessibility_disclosure_dialog").assertDoesNotExist()
    }

    @Test
    fun `parseDurationMinutes and formatDurationHm handle flexible formats`() {
        assertEquals("01h 30m", formatDurationHm(90))
        assertEquals("00h 45m", formatDurationHm(45))
        assertEquals("00h 00m", formatDurationHm(0))

        assertEquals(90, parseDurationMinutes("01h 30m"))
        assertEquals(90, parseDurationMinutes("1h30m"))
        assertEquals(90, parseDurationMinutes("1ч 30м"))
        assertEquals(90, parseDurationMinutes("1ч30"))
        assertEquals(120, parseDurationMinutes("2h"))
        assertEquals(120, parseDurationMinutes("2ч"))
        assertEquals(45, parseDurationMinutes("45m"))
        assertEquals(45, parseDurationMinutes("45м"))
        assertEquals(90, parseDurationMinutes("1:30"))
        assertEquals(90, parseDurationMinutes("90"))

        assertEquals(null, parseDurationMinutes(""))
        assertEquals(null, parseDurationMinutes("1h 75m"))
        assertEquals(null, parseDurationMinutes("abc"))
    }

    @Test
    fun `multi word tag editor places full width add button below tag input`() {
        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                val tags = remember { mutableStateListOf<String>() }
                MultiWordTagEditor(
                    tags = tags,
                    tagHistory = emptyList(),
                    onRenameTagEverywhere = { _, _ -> },
                )
            }
        }

        val inputBounds = composeRule.onNodeWithTag("tag_input_field").getUnclippedBoundsInRoot()
        val addBtnBounds = composeRule.onNodeWithTag("add_tag_button").getUnclippedBoundsInRoot()
        assertTrue(addBtnBounds.top >= inputBounds.bottom)
        assertEquals(inputBounds.width.value, addBtnBounds.width.value, 2f)
    }

    @Test
    fun `history header shows icon only backup clear and trash buttons with long press descriptions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val trashDesc = context.getString(R.string.header_action_trash_desc)
        val now = System.currentTimeMillis()
        val session = SessionHistoryEntity(
            id = 1L,
            title = "Focus Block",
            type = IntervalType.WORK,
            purpose = SessionPurpose.PRODUCTIVE,
            plannedDurationSec = 1500,
            actualDurationSec = 1500,
            startTimeMillis = now - 1_500_000L,
            endTimeMillis = now,
            status = SessionStatus.COMPLETED,
        )

        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                FullTextPreviewHost {
                    HistoryScreen(
                        sessions = listOf(session),
                        trashedSessions = emptyList(),
                        presets = emptyList(),
                        tagHistory = emptyList(),
                        titleColors = emptyList(),
                        titleColorMap = emptyMap(),
                        nonWorkSinceMillis = 0L,
                        onUpdateSession = { _, _ -> },
                        onDeleteSession = {},
                        onClearHistory = {},
                        onRenameTagEverywhere = { _, _ -> },
                    )
                }
            }
        }

        val importBounds = composeRule.onNodeWithTag("history_import_json_button").getUnclippedBoundsInRoot()
        val exportBounds = composeRule.onNodeWithTag("history_export_json_button").getUnclippedBoundsInRoot()
        val clearBounds = composeRule.onNodeWithTag("clear_history_button").getUnclippedBoundsInRoot()
        val trashBounds = composeRule.onNodeWithTag("history_trash_button").getUnclippedBoundsInRoot()

        assertTrue(importBounds.left < exportBounds.left)
        assertTrue(exportBounds.left < clearBounds.left)
        assertTrue(clearBounds.left < trashBounds.left)

        composeRule.onNodeWithTag("history_trash_button").performTouchInput { longClick() }
        composeRule.onNodeWithTag("full_text_preview_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("full_text_preview_body").assertTextContains(trashDesc)
    }

    @Test
    fun `duration and time fields open M3 clock dial dialogs`() {
        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                var dur by remember { mutableStateOf("00h 45m") }
                var start by remember { mutableStateOf("09:00") }
                Column {
                    DurationHmField(
                        value = dur,
                        onValueChange = { dur = it },
                        label = "Plan",
                        dialTitle = "Pick duration",
                        minMinutes = 1,
                        maxMinutes = 180,
                        fieldTestTag = "test_dur_input",
                        dialButtonTestTag = "test_dur_dial",
                    )
                    TimeOfDayField(
                        value = start,
                        onValueChange = { start = it },
                        label = "Start",
                        dialTitle = "Pick start",
                        fieldTestTag = "test_time_input",
                        dialButtonTestTag = "test_time_dial",
                    )
                }
            }
        }

        composeRule.onNodeWithTag("test_dur_dial").performClick()
        composeRule.onNodeWithTag("duration_dial_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("duration_dial_picker_confirm").performClick()
        composeRule.onNodeWithTag("duration_dial_picker_dialog").assertDoesNotExist()

        composeRule.onNodeWithTag("test_time_dial").performClick()
        composeRule.onNodeWithTag("time_dial_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("time_dial_picker_confirm").performClick()
        composeRule.onNodeWithTag("time_dial_picker_dialog").assertDoesNotExist()
    }

    @Test
    fun `daily goal dialog starts empty and adds candidate on tap`() {
        val candidate = DailyGoalTaskCandidate(
            normalizedTitle = "deep work",
            displayTitle = "Deep Work",
            suggestedMinutes = 50,
            presetId = 1L,
        )
        var savedPlanSize = -1

        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                DailyFocusGoalConfigDialog(
                    currentTargetMinutes = 60,
                    currentGoalItems = emptyList(),
                    productiveCandidates = listOf(candidate),
                    onDismiss = {},
                    onSaveMinutes = {},
                    onSavePlan = { savedPlanSize = it.size },
                )
            }
        }

        composeRule.onNodeWithTag("daily_goal_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("goal_candidate_deep work").performClick()
        composeRule.onNodeWithTag("save_daily_goal_button").performClick()
        assertEquals(1, savedPlanSize)
    }

    @Test
    fun `applying timer preset during stopwatch preserves elapsed session and switches back to timer`() = runBlocking {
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
            engine.setStopwatchAlertMinutes(0) // no target (totalPhaseSec = 0)
            engine.startOrResume()

            elapsedClockMs += 120_000L
            wallClockMs += 120_000L
            engine.pause()

            engine.applySessionSetup(
                workTitle = "Deep Focus",
                workMinutes = 50,
                breakMinutes = 10,
                breakEnabled = true,
                breakTitle = "Перерыв",
                description = "",
                tags = emptyList(),
                startImmediately = false,
            )

            assertEquals(SessionTimingMode.TIMER, engine.state.value.timingMode)
            assertEquals(50 * 60, engine.state.value.remainingSec)
            assertEquals(50 * 60, engine.state.value.totalPhaseSec)

            repeat(20) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                if (repo.history.first().isNotEmpty()) return@repeat
                kotlinx.coroutines.delay(50L)
            }
            val saved = repo.history.first()
            assertEquals(1, saved.size)
            assertEquals(120, saved.first().actualDurationSec)
            assertEquals(120, saved.first().plannedDurationSec)
        } finally {
            db.close()
        }
    }

    @Test
    fun `renameTagEverywhere updates scheduled sessions and merge ignores trashed duplicates`() = runBlocking {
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
                scheduledSessionDao = db.scheduledSessionDao(),
            )
            val schedId = repo.saveScheduledSession(
                ScheduledSessionEntity(
                    title = "Morning Plan",
                    tags = listOf("old tag"),
                    dateKey = "2026-06-15",
                    startMinuteOfDay = 540,
                    endMinuteOfDay = 600,
                )
            )
            repo.renameTagEverywhere("old tag", "new tag")
            val updatedSched = repo.getScheduledSessionById(schedId)
            assertNotNull(updatedSched)
            assertEquals(listOf("new tag"), updatedSched!!.tags)

            val trashedPreset = PresetEntity(
                title = "Deleted Sprint",
                workMinutes = 25,
                breakMinutes = 5,
                breakEnabled = true,
                deletedAtMillis = System.currentTimeMillis(),
            )
            db.presetDao().insert(trashedPreset)
            val mergePayload = BackupPayload(
                presets = listOf(trashedPreset.copy(id = 0L, deletedAtMillis = null)),
            )
            repo.importBackup(mergePayload, ImportMode.MERGE, SettingsRepository(context))
            assertEquals(0, repo.presets.first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `backup codec defaults break purpose to restful and rejects invalid schedule dateKey`() {
        val json = """
            {
              "history": [
                {"title": "Short Break", "type": "BREAK", "purpose": "UNKNOWN", "plannedDurationSec": 300, "actualDurationSec": 300, "startTimeMillis": 1000, "endTimeMillis": 301000}
              ],
              "scheduledSessions": [
                {"title": "Bad Date", "dateKey": "not-a-date", "startMinuteOfDay": 540, "endMinuteOfDay": 600}
              ]
            }
        """.trimIndent()
        val decoded = BackupCodec.decode(json)
        assertEquals(SessionPurpose.RESTFUL, decoded.history.first().purpose)
        assertEquals(0, decoded.scheduledSessions.size)
    }

    @Test
    fun `daily weekly summary excludes future sessions beyond today`() {
        val now = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.JUNE, 15, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todaySession = SessionHistoryEntity(
            id = 1L,
            title = "Today",
            type = IntervalType.WORK,
            plannedDurationSec = 600,
            actualDurationSec = 600,
            startTimeMillis = now - 600_000L,
            endTimeMillis = now,
            status = SessionStatus.COMPLETED,
        )
        val futureSession = SessionHistoryEntity(
            id = 2L,
            title = "Tomorrow",
            type = IntervalType.WORK,
            plannedDurationSec = 900,
            actualDurationSec = 900,
            startTimeMillis = now + 24L * 60 * 60_000L,
            endTimeMillis = now + 24L * 60 * 60_000L + 900_000L,
            status = SessionStatus.COMPLETED,
        )

        val summary = computeDailyWeeklyFocusSummary(
            sessions = listOf(todaySession, futureSession),
            nowMillis = now,
        )
        assertEquals(600, summary.todayWorkSeconds)
        assertEquals(600, summary.weekWorkSeconds)
        assertEquals(1, summary.todayCompletedWorkCount)
    }

    private suspend fun pumpMainLooperUntil(
        attempts: Int = 30,
        condition: suspend () -> Boolean,
    ) {
        repeat(attempts) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            delay(40L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `live session inserts IN_PROGRESS immediately, deletes draft if stopped under 60s, and finalizes pause records`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            var elapsedClockMs = 5_000L
            var wallClockMs = 1_750_000_000_000L
            val fakeClock = object : ClockProvider {
                override fun elapsedRealtimeMs(): Long = elapsedClockMs
                override fun currentTimeMs(): Long = wallClockMs
            }
            val repo = FocusRepository(
                presetDao = db.presetDao(),
                sessionHistoryDao = db.sessionHistoryDao(),
                tagHistoryDao = db.tagHistoryDao(),
                titleColorDao = db.titleColorDao(),
            )
            val settingsRepo = SettingsRepository(context)
            val sound = SoundAlertManager(context)
            val engine = TimerEngine(repo, settingsRepo, sound, fakeClock)

            // 1. Start and immediately verify IN_PROGRESS row exists
            engine.setTimingMode(SessionTimingMode.TIMER)
            engine.startOrResume()
            pumpMainLooperUntil { db.sessionHistoryDao().getAllOnce().isNotEmpty() }
            val draftRows = db.sessionHistoryDao().getAllOnce()
            assertEquals(1, draftRows.size)
            assertEquals(SessionStatus.IN_PROGRESS, draftRows.first().status)

            // 2. Stop before 60 seconds -> draft row is deleted
            elapsedClockMs += 25_000L
            wallClockMs += 25_000L
            engine.stopAndReset()
            pumpMainLooperUntil { db.sessionHistoryDao().getAllOnce().isEmpty() }
            assertEquals(0, db.sessionHistoryDao().getAllOnce().size)

            // 3. Start again, pause at 30s, resume after 45s pause, run past 60s, and stop -> single COMPLETED row with PAUSE interval
            engine.startOrResume()
            pumpMainLooperUntil { db.sessionHistoryDao().getAllOnce().isNotEmpty() }
            elapsedClockMs += 30_000L
            wallClockMs += 30_000L
            engine.pause()
            pumpMainLooperUntil { db.sessionHistoryDao().getAllOnce().firstOrNull()?.actualDurationSec == 30 }

            val pausedRow = db.sessionHistoryDao().getAllOnce().single()
            assertEquals(SessionStatus.IN_PROGRESS, pausedRow.status)
            assertEquals(30, pausedRow.actualDurationSec)

            // Stay paused for 45 wall seconds
            wallClockMs += 45_000L
            engine.startOrResume()
            pumpMainLooperUntil { db.sessionHistoryDao().getAllOnce().firstOrNull()?.pauseIntervals?.size == 1 }

            elapsedClockMs += 50_000L
            wallClockMs += 50_000L
            engine.stopAndReset()
            pumpMainLooperUntil { db.sessionHistoryDao().getAllOnce().firstOrNull()?.status == SessionStatus.COMPLETED }

            val finalRows = db.sessionHistoryDao().getAllOnce()
            assertEquals(1, finalRows.size)
            val finalSession = finalRows.single()
            assertEquals(SessionStatus.COMPLETED, finalSession.status)
            assertEquals(80, finalSession.actualDurationSec)
            assertEquals(1, finalSession.pauseIntervals.size)
            assertEquals(PauseIntervalKind.PAUSE, finalSession.pauseIntervals.first().kind)
            assertEquals(45, finalSession.pauseIntervals.first().durationSec)
            sound.stop()
        } finally {
            db.close()
        }
    }

    @Test
    fun `orphaned IN_PROGRESS recovery keeps 10s+ sessions as INTERRUPTED and removes tiny drafts`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val now = 1_750_000_000_000L
            db.sessionHistoryDao().insert(
                SessionHistoryEntity(
                    title = "Killed Run",
                    type = IntervalType.WORK,
                    plannedDurationSec = 1500,
                    actualDurationSec = 40,
                    startTimeMillis = now - 40_000L,
                    endTimeMillis = now,
                    status = SessionStatus.IN_PROGRESS,
                )
            )
            db.sessionHistoryDao().insert(
                SessionHistoryEntity(
                    title = "Tiny Draft",
                    type = IntervalType.WORK,
                    plannedDurationSec = 1500,
                    actualDurationSec = 5,
                    startTimeMillis = now - 5_000L,
                    endTimeMillis = now,
                    status = SessionStatus.IN_PROGRESS,
                )
            )
            val repo = FocusRepository(
                presetDao = db.presetDao(),
                sessionHistoryDao = db.sessionHistoryDao(),
                tagHistoryDao = db.tagHistoryDao(),
                titleColorDao = db.titleColorDao(),
            )
            val settingsRepo = SettingsRepository(context)
            val sound = SoundAlertManager(context)
            TimerEngine(repo, settingsRepo, sound)
            pumpMainLooperUntil { db.sessionHistoryDao().getInProgressOnce().isEmpty() }

            val remaining = db.sessionHistoryDao().getAllOnce()
            assertEquals(1, remaining.size)
            assertEquals("Killed Run", remaining.single().title)
            assertEquals(SessionStatus.INTERRUPTED, remaining.single().status)
            assertEquals(40, remaining.single().actualDurationSec)
            sound.stop()
        } finally {
            db.close()
        }
    }

    @Test
    fun `running stopwatch adjustTimeMinutes deducts elapsed time, clamps at zero, records DEDUCTED, and rearms alert`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            var elapsedClockMs = 1_000L
            var wallClockMs = 1_750_000_000_000L
            val fakeClock = object : ClockProvider {
                override fun elapsedRealtimeMs(): Long = elapsedClockMs
                override fun currentTimeMs(): Long = wallClockMs
            }
            val repo = FocusRepository(
                presetDao = db.presetDao(),
                sessionHistoryDao = db.sessionHistoryDao(),
                tagHistoryDao = db.tagHistoryDao(),
                titleColorDao = db.titleColorDao(),
            )
            val settingsRepo = SettingsRepository(context)
            val sound = SoundAlertManager(context)
            val engine = TimerEngine(repo, settingsRepo, sound, fakeClock)

            engine.setTimingMode(SessionTimingMode.STOPWATCH)
            engine.setStopwatchAlertMinutes(5)
            engine.startOrResume()
            pumpMainLooperUntil { db.sessionHistoryDao().getAllOnce().isNotEmpty() }

            // Jump forward +6m -> elapsed 360s, add +1m -> 420s, alert target stays 5m and fires
            elapsedClockMs += 6 * 60_000L
            wallClockMs += 6 * 60_000L
            engine.adjustTimeMinutes(1)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            assertEquals(5, engine.state.value.stopwatchAlertMinutes)
            assertEquals(420, engine.state.value.elapsedActiveSec)
            assertEquals(true, engine.state.value.stopwatchAlertFired)

            // Deduct 5 minutes -> elapsed 120s, alert re-armed, alert target still 5m
            engine.adjustTimeMinutes(-5)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            assertEquals(5, engine.state.value.stopwatchAlertMinutes)
            assertEquals(120, engine.state.value.elapsedActiveSec)
            assertEquals(false, engine.state.value.stopwatchAlertFired)

            // Deduct another 5 minutes -> clamps at 0s (never negative)
            engine.adjustTimeMinutes(-5)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            assertEquals(0, engine.state.value.elapsedActiveSec)

            // Add 2 minutes so session >= 60s and stop -> verify DEDUCTED intervals saved
            engine.adjustTimeMinutes(2)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            engine.stopAndReset()
            pumpMainLooperUntil { db.sessionHistoryDao().getAllOnce().firstOrNull()?.status == SessionStatus.COMPLETED }

            val saved = db.sessionHistoryDao().getAllOnce().single()
            assertEquals(120, saved.actualDurationSec)
            val deducted = saved.pauseIntervals.filter { it.kind == PauseIntervalKind.DEDUCTED }
            assertEquals(2, deducted.size)
            assertEquals(300, deducted[0].durationSec)
            assertEquals(120, deducted[1].durationSec)

            // DailyFocusGoalHelper must not double-count IN_PROGRESS rows
            val inProgress = saved.copy(id = 99L, status = SessionStatus.IN_PROGRESS, actualDurationSec = 300)
            val goal = DailyFocusGoalHelper.computeTodayProgress(
                history = listOf(saved, inProgress),
                timerState = TimerState(
                    phase = TimerPhase.WORK,
                    status = TimerRunStatus.RUNNING,
                    workPurpose = SessionPurpose.PRODUCTIVE,
                    elapsedActiveSec = 300,
                ),
                targetMinutes = 60,
                nowMillis = saved.startTimeMillis + 1000L,
            )
            assertEquals(120, goal.loggedWorkSeconds)
            assertEquals(300, goal.activeWorkSeconds)
            assertEquals(420, goal.totalFocusSeconds)
            sound.stop()
        } finally {
            db.close()
        }
    }

    @Test
    fun `pause interval codec and backup codec round-trip PAUSE and DEDUCTED entries`() {
        val intervals = listOf(
            SessionPauseInterval(1000L, 46_000L, 45, PauseIntervalKind.PAUSE),
            SessionPauseInterval(120_000L, 420_000L, 300, PauseIntervalKind.DEDUCTED),
        )
        val encoded = PauseIntervalCodec.encode(intervals)
        val decoded = PauseIntervalCodec.decode(encoded)
        assertEquals(intervals, decoded)

        val payload = BackupPayload(
            history = listOf(
                SessionHistoryEntity(
                    title = "Deep Work",
                    type = IntervalType.WORK,
                    plannedDurationSec = 1800,
                    actualDurationSec = 1500,
                    startTimeMillis = 1000L,
                    endTimeMillis = 1_800_000L,
                    status = SessionStatus.COMPLETED,
                    pauseIntervals = intervals,
                )
            ),
        )
        val json = BackupCodec.encode(payload)
        val parsed = BackupCodec.decode(json)
        assertEquals(intervals, parsed.history.single().pauseIntervals)
    }

    @Test
    fun `regular activity banner integrates arrows and goal toggle without extra strip`() {
        val soprano = TypicalActivityProfile(
            normalizedTitle = "soprano",
            displayTitle = "Soprano",
            sessionCount = 5,
            typicalWorkMinutes = 34,
            typicalDescription = "",
            typicalTags = emptyList(),
            colorArgb = null,
            suggestedHour = 22,
            suggestedMinute = 45,
            isUserConfiguredTime = true,
            snoozedUntilMillis = 0L,
            dismissedDateKey = null,
            lastNotifiedDateKey = null,
            doneToday = false,
            purpose = SessionPurpose.PRODUCTIVE,
        )
        val suggestion = TypicalActivitySuggestion(
            profile = soprano,
            kind = TypicalActivitySuggestionKind.TIME_WINDOW_DUE,
        )
        val codingPreset = PresetEntity(
            id = 1L,
            title = "Coding",
            workMinutes = 50,
            breakMinutes = 10,
            breakEnabled = true,
            purpose = SessionPurpose.PRODUCTIVE,
        )
        var selected by mutableStateOf<List<DailyGoalItemEntity>>(emptyList())

        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                FullTextPreviewHost {
                    MainTimerScreen(
                        timerState = TimerState(),
                        settings = AppSettings(),
                        quickPresets = emptyList(),
                        presets = listOf(codingPreset),
                        history = emptyList(),
                        tagHistory = emptyList(),
                        titleColors = emptyList(),
                        titleColorMap = emptyMap(),
                        dailyGoalItems = selected,
                        typicalActivityProfiles = listOf(soprano),
                        activeTypicalSuggestion = suggestion,
                        hasOverlayPermission = true,
                        hasNotificationPermission = true,
                        onTogglePlayPause = {},
                        onStartNextPhase = {},
                        onStopAndReset = {},
                        onSkipPhase = {},
                        onAdjustMinutes = {},
                        onSwitchPhase = {},
                        onToggleOverlay = {},
                        onRequestOverlayPermission = {},
                        onRequestNotificationPermission = {},
                        onStopSound = {},
                        onSaveSessionSetup = { _, _, _, _, _, _, _, _, _ -> },
                        onRenameTagEverywhere = { _, _ -> },
                        onApplyQuickPreset = { _, _ -> },
                        onToggleQuickPresetPinned = {},
                        onSaveDailyGoalPlan = { selected = it },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("daily_goal_candidate_carousel").assertDoesNotExist()
        composeRule.onNodeWithTag("typical_activity_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Soprano", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("typical_activity_next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Coding", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("typical_activity_goal_toggle").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("coding"), selected.map { it.normalizedTitle })

        composeRule.onNodeWithTag("typical_activity_goal_toggle").performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<String>(), selected.map { it.normalizedTitle })

        composeRule.onNodeWithTag("typical_activity_prev").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Soprano", substring = true).assertIsDisplayed()
    }

    @Test
    fun `history edit dialog displays detailed pause and deducted breakdown`() {
        val now = 1_750_000_000_000L
        val session = SessionHistoryEntity(
            id = 42L,
            title = "Focus Block",
            type = IntervalType.WORK,
            purpose = SessionPurpose.PRODUCTIVE,
            plannedDurationSec = 1800,
            actualDurationSec = 1200,
            startTimeMillis = now - 1_500_000L,
            endTimeMillis = now,
            status = SessionStatus.INTERRUPTED,
            pauseIntervals = listOf(
                SessionPauseInterval(now - 900_000L, now - 840_000L, 60, PauseIntervalKind.PAUSE),
                SessionPauseInterval(now - 600_000L, now - 300_000L, 300, PauseIntervalKind.DEDUCTED),
            ),
        )

        composeRule.setContent {
            FocusFloatTheme {
                FullTextPreviewHost {
                    HistoryScreen(
                        sessions = listOf(session),
                        trashedSessions = emptyList(),
                        presets = emptyList(),
                        tagHistory = emptyList(),
                        titleColors = emptyList(),
                        titleColorMap = emptyMap(),
                        nonWorkSinceMillis = 0L,
                        onUpdateSession = { _, _ -> },
                        onDeleteSession = {},
                        onClearHistory = {},
                        onRenameTagEverywhere = { _, _ -> },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("filter_all").performClick()
        composeRule.onNodeWithTag("history_lazy_list")
            .performScrollToNode(hasTestTag("history_item_42"))
        composeRule.onNodeWithTag("history_status_badge_42", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("history_item_42").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("session_pause_breakdown_card").assertExists()
        composeRule.onNodeWithTag("pause_interval_row_0").assertExists()
        composeRule.onNodeWithTag("pause_interval_row_1").assertExists()
    }

    @Test
    fun `calendar defaults to 7 day week strip and toggles month expansion`() {
        val calendarDayMatcher = SemanticsMatcher("testTag starts with calendar_day_") { node ->
            node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("calendar_day_") == true
        }
        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                CalendarScreen(
                    scheduledSessions = emptyList(),
                    presets = emptyList(),
                    history = emptyList(),
                    tagHistory = emptyList(),
                    titleColors = emptyList(),
                    titleColorMap = emptyMap(),
                    onSaveScheduledSession = { _, _ -> },
                    onToggleScheduledEnabled = { _, _ -> },
                    onDeleteScheduledSession = {},
                )
            }
        }

        composeRule.onNodeWithTag("calendar_prev_week_button").assertExists()
        composeRule.onNodeWithTag("calendar_next_week_button").assertExists()
        composeRule.onAllNodes(calendarDayMatcher).assertCountEquals(7)

        composeRule.onNodeWithTag("calendar_toggle_expand_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_prev_month_button").assertExists()
        val monthDayCount = composeRule.onAllNodes(calendarDayMatcher).fetchSemanticsNodes().size
        assert(monthDayCount >= 28) { "Expected full month days >= 28, got $monthDayCount" }

        composeRule.onNodeWithTag("calendar_toggle_expand_button").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(calendarDayMatcher).assertCountEquals(7)
    }

    @Test
    fun `history statistics card starts collapsed and expands on tap`() {
        val now = System.currentTimeMillis()
        val session = SessionHistoryEntity(
            id = 77L,
            title = "Focus Block",
            type = IntervalType.WORK,
            startTimeMillis = now - 1_500_000L,
            endTimeMillis = now,
            plannedDurationSec = 1500,
            actualDurationSec = 1500,
            status = SessionStatus.COMPLETED,
            tags = listOf("deep"),
        )
        composeRule.setContent {
            FocusFloatTheme(darkTheme = true) {
                FullTextPreviewHost {
                    HistoryScreen(
                        sessions = listOf(session),
                        trashedSessions = emptyList(),
                        presets = emptyList(),
                        tagHistory = emptyList(),
                        titleColors = emptyList(),
                        titleColorMap = emptyMap(),
                        nonWorkSinceMillis = 0L,
                        onUpdateSession = { _, _ -> },
                        onDeleteSession = {},
                        onClearHistory = {},
                        onRenameTagEverywhere = { _, _ -> },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("history_stats_toggle_header").assertIsDisplayed()
        composeRule.onNodeWithTag("history_stats_expanded_content").assertDoesNotExist()
        composeRule.onNodeWithTag("breakdown_mode_tags").assertDoesNotExist()

        composeRule.onNodeWithTag("history_stats_toggle_header").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_stats_expanded_content").assertIsDisplayed()
        composeRule.onNodeWithTag("breakdown_mode_tags").assertExists()

        composeRule.onNodeWithTag("history_stats_toggle_header").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_stats_expanded_content").assertDoesNotExist()
    }
}
