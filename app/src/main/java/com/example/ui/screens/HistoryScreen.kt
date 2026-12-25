package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ActivityScheduleEntity
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryEntity
import com.example.data.local.TitleColorEntity
import com.example.data.backup.BackupCodec
import com.example.data.backup.BackupPayload
import com.example.data.backup.ImportMode
import com.example.data.model.IntervalType
import com.example.data.model.PastWorkTemplate
import com.example.data.model.PauseIntervalKind
import com.example.data.model.SessionPauseInterval
import com.example.data.model.SessionPurpose
import com.example.data.model.SessionStatus
import com.example.data.model.TitleColorHelper
import com.example.data.model.TypicalActivityHelper
import com.example.service.TimerEngine
import com.example.ui.components.ClearFieldTrailingIcon
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.DurationHmField
import com.example.ui.components.FullTextPreviewHost
import com.example.ui.components.HeaderIconActionButton
import com.example.ui.components.HistoryTrashModalDialog
import com.example.ui.components.SelectionActionBar
import com.example.ui.components.SessionPurposeBadge
import com.example.ui.components.SessionPurposeSelector
import com.example.ui.components.TimeOfDayField
import com.example.ui.components.TitleColorPickerSection
import com.example.ui.components.TitleFieldWithSuggestionsAndAutofill
import com.example.ui.components.TrashHeaderButton
import com.example.ui.components.formatDurationHm
import com.example.ui.components.longPressTextPreview
import com.example.ui.components.parseDurationMinutes
import com.example.ui.components.rememberFullTextPreviewTrigger
import com.example.ui.components.resolveSessionDisplayColor
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.IdleAmber
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WorkIndigo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

const val UNTAGGED_FILTER_KEY = "__untagged__"

enum class BreakdownMode {
    TAGS,
    TITLES,
}

private enum class TimeFilter {
    TODAY,
    WEEK,
    ALL,
}

private enum class TypeFilter {
    ALL,
    WORK,
    BREAK,
    IDLE,
}

@Immutable
data class DayFocusBar(
    val dayLabel: String,
    val focusSeconds: Int,
    val isToday: Boolean,
)

@Immutable
data class DailyWeeklyFocusSummary(
    val todayWorkSeconds: Int,
    val todayBreakSeconds: Int,
    val todayIdleSeconds: Int,
    val todayCompletedWorkCount: Int,
    val weekWorkSeconds: Int,
    val weekBreakSeconds: Int,
    val weekIdleSeconds: Int,
    val weekCompletedWorkCount: Int,
    val liveIdleSeconds: Int,
    val bars: List<DayFocusBar>,
)

@Immutable
data class CategoryBreakdownItem(
    val key: String,
    val label: String,
    val totalSeconds: Int,
    val sessionCount: Int,
    val shareFraction: Float,
    val isUntaggedBucket: Boolean = false,
)

sealed class ParsedTimeRangeResult {
    data class Valid(
        val startMillis: Long,
        val endMillis: Long,
        val durationSeconds: Int,
    ) : ParsedTimeRangeResult()

    data class InvalidFormat(val isEndField: Boolean) : ParsedTimeRangeResult()
    data object EndBeforeOrEqualStart : ParsedTimeRangeResult()
}

fun computeDailyWeeklyFocusSummary(
    sessions: List<SessionHistoryEntity>,
    nonWorkSinceMillis: Long = 0L,
    nowMillis: Long = System.currentTimeMillis(),
    locale: Locale = Locale.getDefault(),
): DailyWeeklyFocusSummary {
    val cal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayStart = cal.timeInMillis
    val dayStarts = LongArray(8)
    val cursorCal = Calendar.getInstance().apply {
        timeInMillis = todayStart
        add(Calendar.DAY_OF_YEAR, -6)
    }
    for (i in 0..7) {
        dayStarts[i] = cursorCal.timeInMillis
        cursorCal.add(Calendar.DAY_OF_YEAR, 1)
    }
    val weekStart = dayStarts[0]
    val tomorrowStart = dayStarts[7]

    var todayWorkSec = 0
    var todayBreakSec = 0
    var todayIdleSec = 0
    var todayCompleted = 0
    var weekWorkSec = 0
    var weekBreakSec = 0
    var weekIdleSec = 0
    var weekCompleted = 0
    val dayBuckets = IntArray(7)

    sessions.forEach { session ->
        val ts = session.startTimeMillis
        val inToday = ts in todayStart until tomorrowStart
        val inWeek = ts in weekStart until tomorrowStart
        when (session.type) {
            IntervalType.WORK -> {
                if (inToday) {
                    todayWorkSec += session.actualDurationSec
                    if (session.status != SessionStatus.IN_PROGRESS) {
                        todayCompleted++
                    }
                }
                if (inWeek) {
                    weekWorkSec += session.actualDurationSec
                    if (session.status != SessionStatus.IN_PROGRESS) {
                        weekCompleted++
                    }
                    for (bucketIndex in 0..6) {
                        if (ts >= dayStarts[bucketIndex] && ts < dayStarts[bucketIndex + 1]) {
                            dayBuckets[bucketIndex] += session.actualDurationSec
                            break
                        }
                    }
                }
            }
            IntervalType.BREAK -> {
                if (inToday) {
                    todayBreakSec += session.actualDurationSec
                }
                if (inWeek) {
                    weekBreakSec += session.actualDurationSec
                }
            }
            IntervalType.IDLE -> {
                if (inToday) {
                    todayIdleSec += session.actualDurationSec
                }
                if (inWeek) {
                    weekIdleSec += session.actualDurationSec
                }
            }
        }
    }

    val liveIdleSec = if (
        nonWorkSinceMillis > 0L &&
        nowMillis > nonWorkSinceMillis &&
        TimerEngine.isSameCalendarDay(nonWorkSinceMillis, nowMillis) &&
        (nowMillis - nonWorkSinceMillis) >= TimerEngine.MIN_PASSIVE_BREAK_MS
    ) {
        ((nowMillis - nonWorkSinceMillis) / 1000L).toInt().coerceAtLeast(0)
    } else {
        0
    }

    todayIdleSec += liveIdleSec
    weekIdleSec += liveIdleSec

    val dayFormat = SimpleDateFormat("EE", locale)
    val bars = (0..6).map { offset ->
        val dayCal = Calendar.getInstance().apply {
            timeInMillis = dayStarts[offset]
        }
        val rawLabel = dayFormat.format(dayCal.time).replace(".", "")
        DayFocusBar(
            dayLabel = rawLabel.take(2),
            focusSeconds = dayBuckets[offset],
            isToday = offset == 6,
        )
    }

    return DailyWeeklyFocusSummary(
        todayWorkSeconds = todayWorkSec,
        todayBreakSeconds = todayBreakSec,
        todayIdleSeconds = todayIdleSec,
        todayCompletedWorkCount = todayCompleted,
        weekWorkSeconds = weekWorkSec,
        weekBreakSeconds = weekBreakSec,
        weekIdleSeconds = weekIdleSec,
        weekCompletedWorkCount = weekCompleted,
        liveIdleSeconds = liveIdleSec,
        bars = bars,
    )
}

fun computeCategoryBreakdown(
    sessions: List<SessionHistoryEntity>,
    mode: BreakdownMode,
    untaggedLabel: String = "Untagged",
): List<CategoryBreakdownItem> {
    val workSessions = sessions.filter { it.type == IntervalType.WORK && it.actualDurationSec > 0 }
    if (workSessions.isEmpty()) return emptyList()

    val totalWorkSeconds = workSessions.sumOf { it.actualDurationSec }.coerceAtLeast(1)

    data class Accumulator(
        val key: String,
        val displayLabel: String,
        var seconds: Int = 0,
        var count: Int = 0,
        val isUntagged: Boolean = false,
    )

    val buckets = linkedMapOf<String, Accumulator>()

    when (mode) {
        BreakdownMode.TAGS -> {
            workSessions.forEach { session ->
                val cleanedTags = session.tags
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }

                if (cleanedTags.isEmpty()) {
                    val acc = buckets.getOrPut(UNTAGGED_FILTER_KEY) {
                        Accumulator(
                            key = UNTAGGED_FILTER_KEY,
                            displayLabel = untaggedLabel,
                            isUntagged = true,
                        )
                    }
                    acc.seconds += session.actualDurationSec
                    acc.count += 1
                } else {
                    cleanedTags.forEach { tag ->
                        val normalizedKey = tag.lowercase()
                        val acc = buckets.getOrPut(normalizedKey) {
                            Accumulator(
                                key = tag,
                                displayLabel = tag,
                            )
                        }
                        acc.seconds += session.actualDurationSec
                        acc.count += 1
                    }
                }
            }
        }
        BreakdownMode.TITLES -> {
            workSessions.forEach { session ->
                val title = session.title.trim().ifEmpty { untaggedLabel }
                val normalizedKey = title.lowercase()
                val acc = buckets.getOrPut(normalizedKey) {
                    Accumulator(
                        key = title,
                        displayLabel = title,
                    )
                }
                acc.seconds += session.actualDurationSec
                acc.count += 1
            }
        }
    }

    return buckets.values
        .map { acc ->
            CategoryBreakdownItem(
                key = acc.key,
                label = acc.displayLabel,
                totalSeconds = acc.seconds,
                sessionCount = acc.count,
                shareFraction = (acc.seconds.toFloat() / totalWorkSeconds.toFloat()).coerceIn(0f, 1f),
                isUntaggedBucket = acc.isUntagged,
            )
        }
        .sortedWith(compareByDescending<CategoryBreakdownItem> { it.totalSeconds }.thenBy { it.label.lowercase() })
}

fun formatClockForEdit(millis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val minute = cal.get(Calendar.MINUTE)
    val second = cal.get(Calendar.SECOND)
    return if (second == 0) {
        String.format(Locale.US, "%02d:%02d", hour, minute)
    } else {
        String.format(Locale.US, "%02d:%02d:%02d", hour, minute, second)
    }
}

fun parseSessionTimePairOnSameDay(
    baseDateMillis: Long,
    startText: String,
    endText: String,
): ParsedTimeRangeResult {
    val startClock = parseClockParts(startText)
        ?: return ParsedTimeRangeResult.InvalidFormat(isEndField = false)
    val endClock = parseClockParts(endText)
        ?: return ParsedTimeRangeResult.InvalidFormat(isEndField = true)

    val startMillis = buildMillisOnDay(baseDateMillis, startClock.first, startClock.second, startClock.third)
    val endMillis = buildMillisOnDay(baseDateMillis, endClock.first, endClock.second, endClock.third)
    if (endMillis <= startMillis) {
        return ParsedTimeRangeResult.EndBeforeOrEqualStart
    }

    val durationSec = ((endMillis - startMillis) / 1000L).toInt().coerceAtLeast(1)
    return ParsedTimeRangeResult.Valid(
        startMillis = startMillis,
        endMillis = endMillis,
        durationSeconds = durationSec,
    )
}

private fun parseClockParts(raw: String): Triple<Int, Int, Int>? {
    val cleaned = raw.trim()
    val match = Regex("^(\\d{1,2}):(\\d{2})(?::(\\d{2}))?$").matchEntire(cleaned) ?: return null
    val hour = match.groupValues[1].toIntOrNull() ?: return null
    val minute = match.groupValues[2].toIntOrNull() ?: return null
    val second = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
    if (hour !in 0..23 || minute !in 0..59 || second !in 0..59) return null
    return Triple(hour, minute, second)
}

private fun buildMillisOnDay(baseDateMillis: Long, hour: Int, minute: Int, second: Int): Long {
    return Calendar.getInstance().apply {
        timeInMillis = baseDateMillis
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, second)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(
    sessions: List<SessionHistoryEntity>,
    trashedSessions: List<SessionHistoryEntity> = emptyList(),
    presets: List<PresetEntity>,
    tagHistory: List<TagHistoryEntity>,
    titleColors: List<TitleColorEntity>,
    titleColorMap: Map<String, Long>,
    nonWorkSinceMillis: Long,
    activitySchedules: List<ActivityScheduleEntity> = emptyList(),
    onAddSession: (SessionHistoryEntity, Long?) -> Unit = { _, _ -> },
    onUpdateSession: (SessionHistoryEntity, Long?) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onDeleteSessions: (Set<Long>) -> Unit = {},
    onClearHistory: () -> Unit,
    onRestoreSession: (Long) -> Unit = {},
    onPermanentlyDeleteSession: (Long) -> Unit = {},
    onEmptyHistoryTrash: () -> Unit = {},
    onRenameTagEverywhere: (String, String) -> Unit,
    onExportBackup: suspend () -> String = { "{}" },
    onImportBackup: suspend (BackupPayload, ImportMode) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var timeFilter by remember { mutableStateOf(TimeFilter.TODAY) }
    var typeFilter by remember { mutableStateOf(TypeFilter.ALL) }
    var selectedTagFilter by remember { mutableStateOf<String?>(null) }
    var selectedTitleFilter by remember { mutableStateOf<String?>(null) }
    var breakdownMode by remember { mutableStateOf(BreakdownMode.TAGS) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showTrashDialog by remember { mutableStateOf(false) }
    var pendingDeleteSession by remember { mutableStateOf<SessionHistoryEntity?>(null) }
    var renamingTag by remember { mutableStateOf<String?>(null) }
    var editingSession by remember { mutableStateOf<SessionHistoryEntity?>(null) }
    var isAddingManualSession by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedSessionIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var pendingImportPayload by remember { mutableStateOf<BackupPayload?>(null) }
    var backupStatusMessage by remember { mutableStateOf<String?>(null) }
    var backupStatusError by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onExportBackup()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot open output stream")
                    }
                }.onSuccess {
                    backupStatusError = false
                    backupStatusMessage = context.getString(R.string.backup_export_success)
                }.onFailure { err ->
                    backupStatusError = true
                    backupStatusMessage = context.getString(R.string.backup_error_generic, err.message ?: "IO")
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText()
                        } ?: error("Cannot read file")
                    }
                    BackupCodec.decode(json)
                }.onSuccess { payload ->
                    pendingImportPayload = payload
                }.onFailure { err ->
                    backupStatusError = true
                    backupStatusMessage = context.getString(R.string.backup_error_generic, err.message ?: "Invalid JSON")
                }
            }
        }
    }

    LaunchedEffect(nonWorkSinceMillis) {
        nowMillis = System.currentTimeMillis()
        if (nonWorkSinceMillis > 0L) {
            while (true) {
                delay(15_000L)
                nowMillis = System.currentTimeMillis()
            }
        }
    }

    val existingSessionIds = remember(sessions) { sessions.map { it.id }.toSet() }
    LaunchedEffect(existingSessionIds, isSelectionMode) {
        val pruned = selectedSessionIds.intersect(existingSessionIds)
        if (pruned != selectedSessionIds) {
            selectedSessionIds = pruned
        }
        if (isSelectionMode && existingSessionIds.isEmpty()) {
            isSelectionMode = false
        }
    }

    BackHandler(enabled = isSelectionMode) {
        isSelectionMode = false
        selectedSessionIds = emptySet()
    }

    val availableTags = remember(sessions) {
        sessions.flatMap { it.tags }.distinct().sorted()
    }

    val overviewSummary = remember(sessions, nonWorkSinceMillis, nowMillis) {
        computeDailyWeeklyFocusSummary(
            sessions = sessions,
            nonWorkSinceMillis = nonWorkSinceMillis,
            nowMillis = nowMillis,
        )
    }

    val timeFiltered = remember(sessions, timeFilter, nowMillis) {
        val cutoffMillis = when (timeFilter) {
            TimeFilter.TODAY -> startOfTodayMillis(nowMillis)
            TimeFilter.WEEK -> nowMillis - 7L * 24L * 60L * 60L * 1000L
            TimeFilter.ALL -> 0L
        }
        sessions.filter { it.startTimeMillis >= cutoffMillis }
    }

    val untaggedLabel = stringResource(R.string.breakdown_untagged)
    val breakdownItems = remember(timeFiltered, breakdownMode, untaggedLabel) {
        computeCategoryBreakdown(
            sessions = timeFiltered,
            mode = breakdownMode,
            untaggedLabel = untaggedLabel,
        )
    }

    val filtered = remember(timeFiltered, typeFilter, selectedTagFilter, selectedTitleFilter) {
        timeFiltered.filter { session ->
            val matchesType = when (typeFilter) {
                TypeFilter.ALL -> true
                TypeFilter.WORK -> session.type == IntervalType.WORK
                TypeFilter.BREAK -> session.type == IntervalType.BREAK
                TypeFilter.IDLE -> session.type == IntervalType.IDLE
            }
            val matchesTag = when (selectedTagFilter) {
                null -> true
                UNTAGGED_FILTER_KEY -> session.type == IntervalType.WORK && session.tags.isEmpty()
                else -> session.tags.any { it.equals(selectedTagFilter, ignoreCase = true) }
            }
            val matchesTitle = selectedTitleFilter == null ||
                session.title.trim().equals(selectedTitleFilter, ignoreCase = true)
            matchesType && matchesTag && matchesTitle
        }
    }

    val completedCount = filtered.size
    val completionRate = if (filtered.isEmpty()) 0 else 100

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 920.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            if (isSelectionMode) {
                val visibleIds = remember(filtered) { filtered.map { it.id }.toSet() }
                val allSelected = visibleIds.isNotEmpty() && selectedSessionIds.containsAll(visibleIds)
                SelectionActionBar(
                    selectedCount = selectedSessionIds.size,
                    allSelected = allSelected,
                    onToggleSelectAll = {
                        selectedSessionIds = if (allSelected) {
                            selectedSessionIds - visibleIds
                        } else {
                            selectedSessionIds + visibleIds
                        }
                    },
                    onCancel = {
                        isSelectionMode = false
                        selectedSessionIds = emptySet()
                    },
                    onDeleteSelected = {
                        if (selectedSessionIds.isNotEmpty()) {
                            showBatchDeleteConfirm = true
                        }
                    },
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        HeaderIconActionButton(
                            icon = Icons.Rounded.FileDownload,
                            descriptionTitle = stringResource(R.string.backup_import_btn),
                            descriptionBody = stringResource(R.string.header_action_import_json_desc),
                            onClick = {
                                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            testTag = "history_import_json_button",
                        )
                        HeaderIconActionButton(
                            icon = Icons.Rounded.FileUpload,
                            descriptionTitle = stringResource(R.string.backup_export_btn),
                            descriptionBody = stringResource(R.string.header_action_export_json_desc),
                            onClick = {
                                val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                exportBackupLauncher.launch("focusfloat-backup-$dateStamp.json")
                            },
                            testTag = "history_export_json_button",
                        )
                        if (sessions.isNotEmpty()) {
                            HeaderIconActionButton(
                                icon = Icons.Rounded.DeleteSweep,
                                descriptionTitle = stringResource(R.string.history_clear),
                                descriptionBody = stringResource(R.string.header_action_clear_history_desc),
                                onClick = { showClearDialog = true },
                                tint = MaterialTheme.colorScheme.error,
                                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                                testTag = "clear_history_button",
                            )
                        }
                        TrashHeaderButton(
                            count = trashedSessions.size,
                            onClick = { showTrashDialog = true },
                            testTag = "history_trash_button",
                        )
                    }
                }
            }

            backupStatusMessage?.let { status ->
                Spacer(modifier = Modifier.height(6.dp))
                val accent = if (backupStatusError) AlertCoral else BreakEmerald
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_backup_status_banner"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    ) {
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { backupStatusMessage = null },
                            modifier = Modifier.testTag("history_backup_status_dismiss"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.close),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Time & Type Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = timeFilter == TimeFilter.TODAY,
                        onClick = { timeFilter = TimeFilter.TODAY },
                        label = { Text(stringResource(R.string.filter_today)) },
                        modifier = Modifier.testTag("filter_today"),
                    )
                }
                item {
                    FilterChip(
                        selected = timeFilter == TimeFilter.WEEK,
                        onClick = { timeFilter = TimeFilter.WEEK },
                        label = { Text(stringResource(R.string.filter_week)) },
                        modifier = Modifier.testTag("filter_week"),
                    )
                }
                item {
                    FilterChip(
                        selected = timeFilter == TimeFilter.ALL,
                        onClick = { timeFilter = TimeFilter.ALL },
                        label = { Text(stringResource(R.string.filter_all)) },
                        modifier = Modifier.testTag("filter_all"),
                    )
                }
                item {
                    FilterChip(
                        selected = typeFilter == TypeFilter.WORK,
                        onClick = {
                            typeFilter = if (typeFilter == TypeFilter.WORK) TypeFilter.ALL else TypeFilter.WORK
                        },
                        label = { Text(stringResource(R.string.filter_type_work)) },
                        modifier = Modifier.testTag("filter_work"),
                    )
                }
                item {
                    FilterChip(
                        selected = typeFilter == TypeFilter.BREAK,
                        onClick = {
                            typeFilter = if (typeFilter == TypeFilter.BREAK) TypeFilter.ALL else TypeFilter.BREAK
                        },
                        label = { Text(stringResource(R.string.filter_type_break)) },
                        modifier = Modifier.testTag("filter_break"),
                    )
                }
                item {
                    FilterChip(
                        selected = typeFilter == TypeFilter.IDLE,
                        onClick = {
                            typeFilter = if (typeFilter == TypeFilter.IDLE) TypeFilter.ALL else TypeFilter.IDLE
                        },
                        label = { Text(stringResource(R.string.filter_type_idle)) },
                        modifier = Modifier.testTag("filter_idle"),
                    )
                }
            }

            if (availableTags.isNotEmpty() || selectedTagFilter != null || selectedTitleFilter != null) {
                Spacer(modifier = Modifier.height(4.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selectedTitleFilter != null) {
                        item(key = "active_title_filter") {
                            InputChip(
                                selected = true,
                                onClick = { selectedTitleFilter = null },
                                label = {
                                    Text(
                                        stringResource(R.string.filter_title_chip, selectedTitleFilter.orEmpty()),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cancel),
                                        modifier = Modifier.size(15.dp),
                                    )
                                },
                                modifier = Modifier.testTag("clear_title_filter_chip"),
                            )
                        }
                    }
                    if (selectedTagFilter == UNTAGGED_FILTER_KEY) {
                        item(key = "active_untagged_filter") {
                            InputChip(
                                selected = true,
                                onClick = { selectedTagFilter = null },
                                label = { Text(stringResource(R.string.breakdown_untagged)) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cancel),
                                        modifier = Modifier.size(15.dp),
                                    )
                                },
                                modifier = Modifier.testTag("clear_untagged_filter_chip"),
                            )
                        }
                    } else if (selectedTagFilter != null) {
                        item(key = "rename_selected_tag") {
                            AssistChip(
                                onClick = { renamingTag = selectedTagFilter },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.rename_tag_title),
                                        modifier = Modifier.size(15.dp),
                                    )
                                },
                                label = { Text(stringResource(R.string.rename_tag_title)) },
                                modifier = Modifier.testTag("history_rename_selected_tag"),
                            )
                        }
                    }
                    items(availableTags, key = { it }) { tag ->
                        val active = selectedTagFilter.equals(tag, ignoreCase = true)
                        val triggerPreview = rememberFullTextPreviewTrigger()
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                1.dp,
                                if (active) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                },
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = { selectedTagFilter = if (active) null else tag },
                                    onLongClick = { triggerPreview("# $tag", tag, WorkIndigo) },
                                )
                                .minimumInteractiveComponentSize()
                                .testTag("history_tag_filter_$tag"),
                        ) {
                            Text(
                                text = "# $tag",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 180.dp)
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 88.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("history_lazy_list"),
            ) {
                item(key = "unified_summary_analytics") {
                    HistorySummaryAnalyticsCard(
                        summary = overviewSummary,
                        filteredCompletedCount = completedCount,
                        filteredTotalCount = filtered.size,
                        filteredCompletionRate = completionRate,
                        breakdownMode = breakdownMode,
                        breakdownItems = breakdownItems,
                        selectedTagFilter = selectedTagFilter,
                        selectedTitleFilter = selectedTitleFilter,
                        onBreakdownModeChange = { breakdownMode = it },
                        onBreakdownItemClick = { item ->
                            when (breakdownMode) {
                                BreakdownMode.TAGS -> {
                                    val matchesCurrent = if (item.isUntaggedBucket) {
                                        selectedTagFilter == UNTAGGED_FILTER_KEY
                                    } else {
                                        selectedTagFilter.equals(item.key, ignoreCase = true)
                                    }
                                    selectedTagFilter = if (matchesCurrent) null else item.key
                                }
                                BreakdownMode.TITLES -> {
                                    val matchesCurrent = selectedTitleFilter.equals(item.key, ignoreCase = true)
                                    selectedTitleFilter = if (matchesCurrent) null else item.key
                                }
                            }
                        },
                    )
                }

                if (filtered.isEmpty()) {
                    item(key = "history_empty_state") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 20.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.history_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.history_empty_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { session ->
                        val titleColor = resolveSessionDisplayColor(
                            title = session.title,
                            isWork = session.type == IntervalType.WORK,
                            titleColorMap = titleColorMap,
                        )
                        val isSelected = session.id in selectedSessionIds
                        SessionHistoryRow(
                            session = session,
                            titleColor = titleColor,
                            isSelectionMode = isSelectionMode,
                            isSelected = isSelected,
                            onToggleSelect = {
                                selectedSessionIds = if (session.id in selectedSessionIds) {
                                    selectedSessionIds - session.id
                                } else {
                                    selectedSessionIds + session.id
                                }
                            },
                            onEnterSelection = {
                                isSelectionMode = true
                                selectedSessionIds = selectedSessionIds + session.id
                            },
                            onEdit = { editingSession = session },
                            onTagClick = { clicked ->
                                selectedTagFilter = if (selectedTagFilter.equals(clicked, ignoreCase = true)) {
                                    null
                                } else {
                                    clicked
                                }
                            },
                            onDelete = { pendingDeleteSession = session },
                        )
                    }
                }
            }
        }
        if (!isSelectionMode) {
            ExtendedFloatingActionButton(
                onClick = { isAddingManualSession = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.history_add_manual)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 16.dp)
                    .testTag("add_manual_session_fab"),
            )
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.history_clear_confirm_title)) },
            text = { Text(stringResource(R.string.history_clear_confirm_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.history_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    pendingDeleteSession?.let { target ->
        val rangeText = remember(target.startTimeMillis, target.endTimeMillis) {
            val dateFmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
            val endFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            "${dateFmt.format(Date(target.startTimeMillis))}–${endFmt.format(Date(target.endTimeMillis))}"
        }
        DeleteConfirmDialog(
            title = stringResource(R.string.delete_session_confirm_title),
            message = stringResource(R.string.delete_session_confirm_msg, target.title, rangeText),
            confirmLabel = stringResource(R.string.move_to_trash_action),
            confirmTag = "confirm_delete_session_button",
            dismissTag = "cancel_delete_session_button",
            onConfirm = {
                onDeleteSession(target.id)
                pendingDeleteSession = null
            },
            onDismiss = { pendingDeleteSession = null },
        )
    }

    if (showBatchDeleteConfirm && selectedSessionIds.isNotEmpty()) {
        DeleteConfirmDialog(
            title = stringResource(R.string.delete_selected_sessions_confirm_title, selectedSessionIds.size),
            message = stringResource(R.string.delete_selected_sessions_confirm_msg, selectedSessionIds.size),
            confirmLabel = stringResource(R.string.move_to_trash_action),
            confirmTag = "confirm_batch_delete_sessions_button",
            dismissTag = "cancel_batch_delete_sessions_button",
            onConfirm = {
                val toDelete = selectedSessionIds
                showBatchDeleteConfirm = false
                isSelectionMode = false
                selectedSessionIds = emptySet()
                onDeleteSessions(toDelete)
            },
            onDismiss = { showBatchDeleteConfirm = false },
        )
    }

    if (showTrashDialog) {
        HistoryTrashModalDialog(
            trashedSessions = trashedSessions,
            titleColorMap = titleColorMap,
            onRestoreSession = onRestoreSession,
            onPermanentlyDeleteSession = onPermanentlyDeleteSession,
            onEmptyTrash = onEmptyHistoryTrash,
            onDismiss = { showTrashDialog = false },
        )
    }

    renamingTag?.let { oldTag ->
        RenameTagDialog(
            currentName = oldTag,
            onDismiss = { renamingTag = null },
            onConfirm = { newName ->
                onRenameTagEverywhere(oldTag, newName)
                if (selectedTagFilter.equals(oldTag, ignoreCase = true)) {
                    selectedTagFilter = newName.trim().replace(Regex("\\s+"), " ")
                }
                renamingTag = null
            },
        )
    }

    if (isAddingManualSession || editingSession != null) {
        EditHistorySessionDialog(
            session = editingSession,
            presets = presets,
            allHistory = sessions,
            activitySchedules = activitySchedules,
            tagHistory = tagHistory,
            titleColors = titleColors,
            titleColorMap = titleColorMap,
            onRenameTagEverywhere = onRenameTagEverywhere,
            onDismiss = {
                isAddingManualSession = false
                editingSession = null
            },
            onSave = { saved, chosenColorArgb ->
                if (editingSession == null) {
                    onAddSession(saved, chosenColorArgb)
                } else {
                    onUpdateSession(saved, chosenColorArgb)
                }
                isAddingManualSession = false
                editingSession = null
            },
        )
    }

    pendingImportPayload?.let { payload ->
        AlertDialog(
            onDismissRequest = { pendingImportPayload = null },
            title = { Text(stringResource(R.string.backup_import_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(
                            R.string.backup_import_summary,
                            payload.presets.size,
                            payload.history.size,
                            payload.tagHistory.size,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(R.string.backup_import_choice_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val selected = payload
                            pendingImportPayload = null
                            scope.launch {
                                runCatching {
                                    onImportBackup(selected, ImportMode.REPLACE)
                                }.onSuccess {
                                    backupStatusError = false
                                    backupStatusMessage = context.getString(R.string.backup_import_success)
                                }.onFailure { err ->
                                    backupStatusError = true
                                    backupStatusMessage = context.getString(R.string.backup_error_generic, err.message ?: "Import")
                                }
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCoral),
                        modifier = Modifier.testTag("history_import_replace_button"),
                    ) {
                        Text(stringResource(R.string.backup_import_replace))
                    }
                    Button(
                        onClick = {
                            val selected = payload
                            pendingImportPayload = null
                            scope.launch {
                                runCatching {
                                    onImportBackup(selected, ImportMode.MERGE)
                                }.onSuccess {
                                    backupStatusError = false
                                    backupStatusMessage = context.getString(R.string.backup_import_success)
                                }.onFailure { err ->
                                    backupStatusError = true
                                    backupStatusMessage = context.getString(R.string.backup_error_generic, err.message ?: "Import")
                                }
                            }
                        },
                        modifier = Modifier.testTag("history_import_merge_button"),
                    ) {
                        Text(stringResource(R.string.backup_import_merge))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportPayload = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
            modifier = Modifier.testTag("history_import_mode_dialog"),
        )
    }
}

@Composable
private fun HistorySummaryAnalyticsCard(
    summary: DailyWeeklyFocusSummary,
    filteredCompletedCount: Int,
    filteredTotalCount: Int,
    filteredCompletionRate: Int,
    breakdownMode: BreakdownMode,
    breakdownItems: List<CategoryBreakdownItem>,
    selectedTagFilter: String?,
    selectedTitleFilter: String?,
    onBreakdownModeChange: (BreakdownMode) -> Unit,
    onBreakdownItemClick: (CategoryBreakdownItem) -> Unit,
) {
    val maxSeconds = remember(summary.bars) {
        (summary.bars.maxOfOrNull { it.focusSeconds } ?: 0).coerceAtLeast(1)
    }
    var isStatsExpanded by remember { mutableStateOf(false) }
    var showAllBreakdown by remember(breakdownMode, breakdownItems.size) { mutableStateOf(false) }
    val visibleItems = remember(breakdownItems, showAllBreakdown) {
        if (showAllBreakdown || breakdownItems.size <= 5) breakdownItems else breakdownItems.take(5)
    }
    val todayFocusShort = formatDurationCompact(summary.todayWorkSeconds)
    val weekFocusShort = formatDurationCompact(summary.weekWorkSeconds)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, WorkIndigo.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("unified_history_summary_card"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isStatsExpanded = !isStatsExpanded }
                    .minimumInteractiveComponentSize()
                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                    .testTag("history_stats_toggle_header"),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.history_stats_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isStatsExpanded && filteredTotalCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = "$filteredCompletedCount/$filteredTotalCount • $filteredCompletionRate%",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(
                            R.string.history_stats_compact_summary,
                            todayFocusShort,
                            weekFocusShort,
                        ),
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("history_stats_expand_icon"),
                ) {
                    Icon(
                        imageVector = if (isStatsExpanded) {
                            Icons.Rounded.KeyboardArrowUp
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = stringResource(
                            if (isStatsExpanded) R.string.history_stats_collapse_cd else R.string.history_stats_expand_cd
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = isStatsExpanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ) + fadeIn(tween(180)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ) + fadeOut(tween(140)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                        .testTag("history_stats_expanded_content"),
                ) {
                    if (summary.liveIdleSeconds >= 60) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = IdleAmber.copy(alpha = 0.14f),
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .testTag("live_idle_badge"),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.history_live_idle,
                                    formatDurationCompact(summary.liveIdleSeconds),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = IdleAmber,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SummaryPeriodTile(
                            label = stringResource(R.string.history_today_label),
                            workText = todayFocusShort,
                            breakText = stringResource(
                                R.string.history_breaks_value,
                                formatDurationCompact(summary.todayBreakSeconds),
                            ),
                            idleText = stringResource(
                                R.string.history_idle_value,
                                formatDurationCompact(summary.todayIdleSeconds),
                            ),
                            sessionsText = stringResource(
                                R.string.history_sessions_count,
                                summary.todayCompletedWorkCount,
                            ),
                            accent = WorkIndigo,
                            modifier = Modifier.weight(1f),
                        )
                        SummaryPeriodTile(
                            label = stringResource(R.string.history_week_label),
                            workText = weekFocusShort,
                            breakText = stringResource(
                                R.string.history_breaks_value,
                                formatDurationCompact(summary.weekBreakSeconds),
                            ),
                            idleText = stringResource(
                                R.string.history_idle_value,
                                formatDurationCompact(summary.weekIdleSeconds),
                            ),
                            sessionsText = stringResource(
                                R.string.history_sessions_count,
                                summary.weekCompletedWorkCount,
                            ),
                            accent = BreakEmerald,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                    ) {
                        summary.bars.forEach { bar ->
                            val fraction = if (bar.focusSeconds <= 0) 0.12f
                            else (0.18f + 0.82f * (bar.focusSeconds.toFloat() / maxSeconds.toFloat())).coerceIn(0.18f, 1f)
                            val barColor = when {
                                bar.focusSeconds <= 0 -> MaterialTheme.colorScheme.surfaceContainerHighest
                                bar.isToday -> WorkIndigo
                                else -> BreakEmerald.copy(alpha = 0.78f)
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(16.dp)
                                        .height((22f * fraction).dp)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                        .background(barColor),
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = bar.dayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (bar.isToday) WorkIndigo else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (bar.isToday) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f))
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.history_breakdown_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        ) {
                            Row(modifier = Modifier.padding(2.dp)) {
                                BreakdownToggleTab(
                                    label = stringResource(R.string.breakdown_by_tags),
                                    selected = breakdownMode == BreakdownMode.TAGS,
                                    onClick = { onBreakdownModeChange(BreakdownMode.TAGS) },
                                    modifier = Modifier.testTag("breakdown_mode_tags"),
                                )
                                BreakdownToggleTab(
                                    label = stringResource(R.string.breakdown_by_titles),
                                    selected = breakdownMode == BreakdownMode.TITLES,
                                    onClick = { onBreakdownModeChange(BreakdownMode.TITLES) },
                                    modifier = Modifier.testTag("breakdown_mode_titles"),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    if (breakdownItems.isEmpty()) {
                        Text(
                            text = stringResource(R.string.breakdown_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            visibleItems.forEach { item ->
                                val isSelected = when (breakdownMode) {
                                    BreakdownMode.TAGS -> if (item.isUntaggedBucket) {
                                        selectedTagFilter == UNTAGGED_FILTER_KEY
                                    } else {
                                        selectedTagFilter.equals(item.key, ignoreCase = true)
                                    }
                                    BreakdownMode.TITLES -> selectedTitleFilter.equals(item.key, ignoreCase = true)
                                }
                                BreakdownProgressRow(
                                    item = item,
                                    isTagMode = breakdownMode == BreakdownMode.TAGS,
                                    isSelected = isSelected,
                                    onClick = { onBreakdownItemClick(item) },
                                )
                            }

                            if (breakdownItems.size > 5) {
                                TextButton(
                                    onClick = { showAllBreakdown = !showAllBreakdown },
                                    modifier = Modifier.align(Alignment.End),
                                ) {
                                    Text(
                                        text = if (showAllBreakdown) {
                                            "−"
                                        } else {
                                            "+${breakdownItems.size - 5}"
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryPeriodTile(
    label: String,
    workText: String,
    breakText: String,
    idleText: String,
    sessionsText: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.10f),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                )
                Text(
                    text = sessionsText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = workText,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = breakText,
                style = MaterialTheme.typography.labelSmall,
                color = BreakEmerald,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = idleText,
                style = MaterialTheme.typography.labelSmall,
                color = IdleAmber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BreakdownToggleTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) WorkIndigo else Color.Transparent,
        animationSpec = tween(150),
        label = "breakdownTabBg",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BreakdownProgressRow(
    item: CategoryBreakdownItem,
    isTagMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val accent = when {
        item.isUntaggedBucket -> MaterialTheme.colorScheme.onSurfaceVariant
        isSelected -> WorkIndigo
        else -> MaterialTheme.colorScheme.primary
    }
    val pct = (item.shareFraction * 100f).roundToInt().coerceIn(0, 100)
    val triggerPreview = rememberFullTextPreviewTrigger()
    val displayTitle = if (isTagMode && !item.isUntaggedBucket) "# ${item.label}" else item.label
    val summaryStats = "${formatDurationCompact(item.totalSeconds)} • ${item.sessionCount} • $pct%"

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) WorkIndigo.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
        border = if (isSelected) BorderStroke(1.dp, WorkIndigo.copy(alpha = 0.55f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { triggerPreview(displayTitle, "$displayTitle\n$summaryStats", accent) },
            )
            .testTag("breakdown_item_${item.key}"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isTagMode && !item.isUntaggedBucket) "# ${item.label}" else item.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${formatDurationCompact(item.totalSeconds)} • ${item.sessionCount} • $pct%",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(item.shareFraction.coerceIn(0.03f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(accent.copy(alpha = if (item.isUntaggedBucket) 0.55f else 0.85f)),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun SessionHistoryRow(
    session: SessionHistoryEntity,
    titleColor: Color,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onEnterSelection: () -> Unit,
    onEdit: () -> Unit,
    onTagClick: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val isWork = session.type == IntervalType.WORK
    val isIdle = session.type == IntervalType.IDLE
    val accentColor = when (session.type) {
        IntervalType.WORK -> titleColor
        IntervalType.BREAK -> BreakEmerald
        IntervalType.IDLE -> IdleAmber
    }
    val statusColor = when (session.status) {
        SessionStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primary
        SessionStatus.INTERRUPTED -> IdleAmber
        SessionStatus.COMPLETED -> if (isIdle) IdleAmber else BreakEmerald
    }
    val statusLabel = when (session.status) {
        SessionStatus.IN_PROGRESS -> stringResource(R.string.status_in_progress)
        SessionStatus.INTERRUPTED -> stringResource(R.string.status_interrupted)
        SessionStatus.COMPLETED -> stringResource(R.string.status_completed)
    }
    val plannedEndMillis = session.resolvedPlannedEndTimeMillis()

    val dateTimeParts = remember(session.startTimeMillis, session.endTimeMillis, plannedEndMillis) {
        val dateFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        listOf(
            dateFmt.format(Date(session.startTimeMillis)),
            timeFmt.format(Date(session.startTimeMillis)),
            timeFmt.format(Date(session.endTimeMillis)),
            timeFmt.format(Date(plannedEndMillis)),
        )
    }
    val dateTimeText = if (isIdle) {
        stringResource(
            R.string.history_time_plain,
            dateTimeParts[0],
            dateTimeParts[1],
            dateTimeParts[2],
        )
    } else {
        stringResource(
            R.string.history_time_with_planned,
            dateTimeParts[0],
            dateTimeParts[1],
            dateTimeParts[2],
            dateTimeParts[3],
        )
    }

    val cardContainerColor = if (isSelectionMode && isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val cardBorderColor = when {
        isSelectionMode && isSelected -> MaterialTheme.colorScheme.primary
        session.status == SessionStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
        isWork -> accentColor.copy(alpha = 0.45f)
        isIdle -> IdleAmber.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = cardContainerColor,
        ),
        border = BorderStroke(
            width = if (isSelectionMode && isSelected) 2.dp else 1.dp,
            color = cardBorderColor,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) onToggleSelect() else onEdit()
                },
                onLongClick = {
                    if (!isSelectionMode) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onEnterSelection()
                    }
                },
            )
            .testTag("history_item_${session.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(accentColor),
            )
            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isWork) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accentColor),
                        )
                    }
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    val phaseLabel = when (session.type) {
                        IntervalType.WORK -> stringResource(R.string.phase_work)
                        IntervalType.BREAK -> stringResource(R.string.phase_break)
                        IntervalType.IDLE -> stringResource(R.string.phase_idle)
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accentColor.copy(alpha = 0.16f),
                        modifier = Modifier.longPressTextPreview(
                            title = session.title,
                            body = "$phaseLabel • $dateTimeText",
                            accentColor = accentColor,
                            enabled = !isSelectionMode,
                            onClick = if (isSelectionMode) onToggleSelect else onEdit,
                        ),
                    ) {
                        Text(
                            text = phaseLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (isWork) {
                        SessionPurposeBadge(
                            purpose = session.purpose,
                            compact = true,
                            enableLongPressPreview = !isSelectionMode,
                            onClick = if (isSelectionMode) onToggleSelect else onEdit,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = dateTimeText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (session.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = session.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.longPressTextPreview(
                            title = session.title,
                            body = session.description,
                            accentColor = accentColor,
                            enabled = !isSelectionMode,
                            onClick = if (isSelectionMode) onToggleSelect else onEdit,
                        ),
                    )
                }

                if (session.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        session.tags.forEach { tag ->
                            TagChipBadge(
                                text = tag,
                                accent = accentColor,
                                enableLongPressPreview = !isSelectionMode,
                                onClick = if (isSelectionMode) onToggleSelect else { { onTagClick(tag) } },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isIdle) {
                            stringResource(
                                R.string.history_idle_duration,
                                formatDurationCompact(session.actualDurationSec),
                            )
                        } else {
                            stringResource(
                                R.string.history_planned_actual,
                                formatDurationCompact(session.plannedDurationSec),
                                formatDurationCompact(session.actualDurationSec),
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.16f),
                        modifier = Modifier
                            .testTag("history_status_badge_${session.id}")
                            .longPressTextPreview(
                                title = statusLabel,
                                body = "${session.title} — $statusLabel\n$dateTimeText",
                                accentColor = statusColor,
                                enabled = !isSelectionMode,
                                onClick = if (isSelectionMode) onToggleSelect else onEdit,
                            ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            if (session.status == SessionStatus.IN_PROGRESS) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(statusColor),
                                )
                            }
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor,
                            )
                        }
                    }
                    if (session.pauseIntervals.isNotEmpty()) {
                        val totalPauseSec = session.pauseIntervals.sumOf { it.durationSec.coerceAtLeast(0) }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = IdleAmber.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.history_pause_count_badge,
                                    session.pauseIntervals.size,
                                    formatPauseDuration(totalPauseSec),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = IdleAmber,
                                fontFamily = MonoFontFamily,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            if (isSelectionMode) {
                val selectCd = stringResource(R.string.cd_selection_checkbox, session.title)
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = selectCd }
                        .testTag("session_select_checkbox_${session.id}"),
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_history_${session.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_session),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_history_${session.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun EditHistorySessionDialog(
    session: SessionHistoryEntity?,
    presets: List<PresetEntity>,
    allHistory: List<SessionHistoryEntity>,
    activitySchedules: List<ActivityScheduleEntity>,
    tagHistory: List<TagHistoryEntity>,
    titleColors: List<TitleColorEntity>,
    titleColorMap: Map<String, Long>,
    onRenameTagEverywhere: (String, String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (SessionHistoryEntity, Long?) -> Unit,
) {
    val isCreating = session == null
    val dialogKey = session?.id ?: -1L
    val creationNowMillis = remember(dialogKey) { System.currentTimeMillis() }
    val todayStartMillis = remember(creationNowMillis) { startOfTodayMillis(creationNowMillis) }
    val yesterdayStartMillis = remember(todayStartMillis) {
        Calendar.getInstance().apply {
            timeInMillis = todayStartMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis
    }

    val initialDateStartMillis = remember(dialogKey, session?.startTimeMillis, todayStartMillis) {
        startOfTodayMillis(session?.startTimeMillis ?: todayStartMillis)
    }
    val initialStartText = remember(dialogKey, session?.startTimeMillis, creationNowMillis) {
        if (session != null) {
            formatClockForEdit(session.startTimeMillis)
        } else {
            val defaultEnd = creationNowMillis
            val defaultStart = maxOf(todayStartMillis, defaultEnd - 15 * 60_000L)
            formatHourMinuteFixed(defaultStart)
        }
    }
    val initialEndText = remember(dialogKey, session?.endTimeMillis, creationNowMillis) {
        if (session != null) {
            formatClockForEdit(session.endTimeMillis)
        } else {
            val defaultEnd = maxOf(todayStartMillis + 60_000L, creationNowMillis)
            formatHourMinuteFixed(defaultEnd)
        }
    }
    val initialPlannedMinutes = remember(dialogKey, session?.plannedDurationSec) {
        if (session != null) {
            formatDurationHm((session.plannedDurationSec / 60).coerceAtLeast(1))
        } else {
            formatDurationHm(15)
        }
    }

    var selectedDateMillis by remember(dialogKey) { mutableLongStateOf(initialDateStartMillis) }
    var showDatePicker by remember { mutableStateOf(false) }

    var title by remember(dialogKey) { mutableStateOf(session?.title ?: "") }
    var type by remember(dialogKey) { mutableStateOf(session?.type ?: IntervalType.WORK) }
    var purpose by remember(dialogKey) {
        mutableStateOf<SessionPurpose?>(if (isCreating) null else session?.purpose)
    }
    var startText by remember(dialogKey) { mutableStateOf(initialStartText) }
    var endText by remember(dialogKey) { mutableStateOf(initialEndText) }
    var plannedMinutesText by remember(dialogKey) { mutableStateOf(initialPlannedMinutes) }
    var description by remember(dialogKey) { mutableStateOf(session?.description ?: "") }
    val tags = remember(dialogKey) { mutableStateListOf<String>().apply { addAll(session?.tags.orEmpty()) } }

    var titleEditedByUser by remember(dialogKey) { mutableStateOf(false) }
    var autofillAppliedKey by remember(dialogKey) { mutableStateOf<String?>(null) }
    var manuallyPickedColor by remember(dialogKey) { mutableStateOf(false) }

    val initialKey = remember(dialogKey, session?.title) {
        TitleColorHelper.normalizeTitleKey(session?.title.orEmpty())
    }
    val usedColors = remember(titleColors) { titleColors.map { it.colorArgb }.toSet() }
    var selectedColorArgb by remember(dialogKey) {
        mutableLongStateOf(
            titleColorMap[initialKey]
                ?: TitleColorHelper.pickColorForNewTitle(session?.title.orEmpty(), usedColors)
        )
    }

    val currentKey = TitleColorHelper.normalizeTitleKey(title)
    LaunchedEffect(currentKey, titleColorMap, manuallyPickedColor) {
        if (!manuallyPickedColor && currentKey.isNotEmpty() && type == IntervalType.WORK) {
            val mapped = titleColorMap[currentKey]
            selectedColorArgb = mapped ?: TitleColorHelper.pickColorForNewTitle(title, usedColors)
        }
    }

    val suppressAutofill = (!titleEditedByUser && !isCreating && currentKey == initialKey) ||
        autofillAppliedKey == currentKey

    val dateChanged = selectedDateMillis != initialDateStartMillis
    val timeChanged = startText.trim() != initialStartText || endText.trim() != initialEndText
    val parsedRange = remember(isCreating, dateChanged, timeChanged, selectedDateMillis, session?.startTimeMillis, session?.endTimeMillis, startText, endText) {
        if (!isCreating && !dateChanged && !timeChanged && session != null) {
            ParsedTimeRangeResult.Valid(
                startMillis = session.startTimeMillis,
                endMillis = session.endTimeMillis,
                durationSeconds = session.actualDurationSec.coerceAtLeast(1),
            )
        } else {
            parseSessionTimePairOnSameDay(
                baseDateMillis = selectedDateMillis,
                startText = startText,
                endText = endText,
            )
        }
    }

    val isDurationTooShort = parsedRange is ParsedTimeRangeResult.Valid &&
        parsedRange.durationSeconds < TimerEngine.MIN_LOGGABLE_SESSION_SEC

    val maxPlannedMin = when (type) {
        IntervalType.WORK -> 180
        IntervalType.BREAK -> 90
        IntervalType.IDLE -> 720
    }
    val parsedPlannedMin = parseDurationMinutes(plannedMinutesText)?.takeIf { it in 1..maxPlannedMin }

    val defaultBreakTitle = stringResource(R.string.default_break_title)
    val defaultWorkTitle = stringResource(R.string.default_work_title)
    val defaultIdleTitle = stringResource(R.string.default_idle_title)

    val enteredStartMinutesOfDay = remember(startText) { parseClockMinutesOfDay(startText) }
    val enteredDurationMinutes = remember(parsedRange) {
        (parsedRange as? ParsedTimeRangeResult.Valid)?.let { (it.durationSeconds / 60).coerceAtLeast(1) }
    }

    val basePastTemplates = remember(allHistory, presets, titleColorMap, activitySchedules, session?.id) {
        TypicalActivityHelper.buildPastWorkTemplates(
            history = allHistory,
            presets = presets,
            titleColorMap = titleColorMap,
            schedules = activitySchedules,
            excludedHistoryId = session?.id,
        )
    }
    val rankedTemplates = remember(
        basePastTemplates,
        title,
        enteredStartMinutesOfDay,
        enteredDurationMinutes,
    ) {
        TypicalActivityHelper.rankTemplatesForManualEntry(
            templates = basePastTemplates,
            queryTitle = title,
            enteredStartMinutesOfDay = enteredStartMinutesOfDay,
            enteredDurationMinutes = enteredDurationMinutes,
        )
    }
    var appliedTemplate by remember(dialogKey) { mutableStateOf<PastWorkTemplate?>(null) }

    val idleOverlapPlan = remember(parsedRange, allHistory, session?.id, type) {
        if (parsedRange is ParsedTimeRangeResult.Valid && type != IntervalType.IDLE) {
            TypicalActivityHelper.computeIdleReconciliationPlan(
                manualStartMillis = parsedRange.startMillis,
                manualEndMillis = parsedRange.endMillis,
                existingSessions = allHistory,
                excludedSessionId = session?.id?.takeIf { it > 0L },
            )
        } else {
            null
        }
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    FullTextPreviewHost {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(
                    if (isCreating) stringResource(R.string.history_add_manual_title)
                    else stringResource(R.string.edit_history_session_title),
                )
            },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                if (rankedTemplates.isNotEmpty()) {
                    val hasSmartMatch = rankedTemplates.any {
                        it.matchedByTime || it.matchedByTitle || it.matchedByDuration
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (session?.type == IntervalType.IDLE || type == IntervalType.IDLE) {
                            IdleAmber.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = BorderStroke(
                            1.dp,
                            if (session?.type == IntervalType.IDLE || type == IntervalType.IDLE) {
                                IdleAmber.copy(alpha = 0.45f)
                            } else if (hasSmartMatch) {
                                WorkIndigo.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_past_templates_card"),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = WorkIndigo,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (hasSmartMatch) {
                                            stringResource(R.string.history_smart_templates_title)
                                        } else {
                                            stringResource(R.string.history_apply_past_template)
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                items(rankedTemplates, key = { it.template.normalizedTitle }) { ranked ->
                                    val tpl = ranked.template
                                    val dotColor = tpl.colorArgb?.let { Color(it) } ?: WorkIndigo
                                    val selected = appliedTemplate?.normalizedTitle == tpl.normalizedTitle
                                    val usualTime = tpl.formattedUsualTime()
                                    val chipLabel = buildString {
                                        append(tpl.title)
                                        append(" • ")
                                        append(formatDurationCompact(tpl.typicalDurationSec))
                                        if (usualTime != null) {
                                            append(" • ")
                                            append(usualTime)
                                        }
                                    }
                                    val triggerPreview = rememberFullTextPreviewTrigger()
                                    val templateDetails = buildString {
                                        append(formatDurationCompact(tpl.typicalDurationSec))
                                        if (usualTime != null) {
                                            append(" • ")
                                            append(usualTime)
                                        }
                                        if (tpl.description.isNotBlank()) {
                                            append("\n\n")
                                            append(tpl.description)
                                        }
                                        if (tpl.tags.isNotEmpty()) {
                                            append("\n\n")
                                            append(tpl.tags.joinToString(", ") { "#$it" })
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) {
                                            dotColor.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) dotColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.38f),
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    type = IntervalType.WORK
                                                    purpose = tpl.purpose
                                                    title = tpl.title
                                                    description = tpl.description
                                                    tags.clear()
                                                    tags.addAll(tpl.tags)
                                                    tpl.colorArgb?.let {
                                                        selectedColorArgb = it
                                                        manuallyPickedColor = false
                                                    }
                                                    plannedMinutesText = formatDurationHm(tpl.avgActualMinutes.coerceAtLeast(1))
                                                    autofillAppliedKey = TitleColorHelper.normalizeTitleKey(tpl.title)
                                                    appliedTemplate = tpl
                                                    if (isCreating && parsedRange is ParsedTimeRangeResult.Valid) {
                                                        val maxEndOfDay = selectedDateMillis + 23L * 3600_000L + 59L * 60_000L
                                                        val suggestedEnd = (parsedRange.startMillis + tpl.typicalDurationSec * 1000L)
                                                            .coerceAtMost(maxEndOfDay)
                                                        if (suggestedEnd > parsedRange.startMillis) {
                                                            endText = formatHourMinuteFixed(suggestedEnd)
                                                        }
                                                    }
                                                },
                                                onLongClick = {
                                                    triggerPreview(tpl.title, templateDetails, dotColor)
                                                },
                                            )
                                            .minimumInteractiveComponentSize()
                                            .testTag("past_template_chip_${tpl.normalizedTitle}"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor),
                                            )
                                            Text(
                                                text = chipLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 220.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            val topRanked = rankedTemplates.firstOrNull()
                            if (topRanked != null && (topRanked.matchedByTime || topRanked.matchedByTitle || topRanked.matchedByDuration)) {
                                val reasonText = when {
                                    topRanked.matchedByTime && topRanked.template.formattedUsualTime() != null ->
                                        stringResource(
                                            R.string.history_template_match_time,
                                            topRanked.template.title,
                                            topRanked.template.formattedUsualTime()!!,
                                        )
                                    topRanked.matchedByTitle ->
                                        stringResource(R.string.history_template_match_title, topRanked.template.title)
                                    else ->
                                        stringResource(
                                            R.string.history_template_match_duration,
                                            topRanked.template.title,
                                            topRanked.template.avgActualMinutes,
                                        )
                                }
                                Text(
                                    text = reasonText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WorkIndigo,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            appliedTemplate?.let { chosen ->
                                val currentRange = parsedRange
                                if (currentRange is ParsedTimeRangeResult.Valid) {
                                    AssistChip(
                                        onClick = {
                                            val maxEndOfDay = selectedDateMillis + 23L * 3600_000L + 59L * 60_000L
                                            val targetEnd = (currentRange.startMillis + chosen.typicalDurationSec * 1000L)
                                                .coerceAtMost(maxEndOfDay)
                                            if (targetEnd > currentRange.startMillis) {
                                                endText = formatClockForEdit(targetEnd)
                                            }
                                        },
                                        label = {
                                            Text(
                                                stringResource(
                                                    R.string.history_apply_template_duration,
                                                    formatDurationCompact(chosen.typicalDurationSec),
                                                )
                                            )
                                        },
                                        modifier = Modifier.testTag("apply_template_duration_button"),
                                    )
                                }
                            }
                        }
                    }
                }

                // Date Selector (Today / Yesterday / Calendar Picker)
                Text(
                    text = stringResource(R.string.history_date_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "date_today") {
                        FilterChip(
                            selected = selectedDateMillis == todayStartMillis,
                            onClick = { selectedDateMillis = todayStartMillis },
                            label = { Text(stringResource(R.string.filter_today)) },
                            modifier = Modifier.testTag("manual_date_today"),
                        )
                    }
                    item(key = "date_yesterday") {
                        FilterChip(
                            selected = selectedDateMillis == yesterdayStartMillis,
                            onClick = { selectedDateMillis = yesterdayStartMillis },
                            label = { Text(stringResource(R.string.history_date_yesterday)) },
                            modifier = Modifier.testTag("manual_date_yesterday"),
                        )
                    }
                    item(key = "date_calendar") {
                        val isCustomDate = selectedDateMillis != todayStartMillis && selectedDateMillis != yesterdayStartMillis
                        FilterChip(
                            selected = isCustomDate,
                            onClick = { showDatePicker = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                            label = { Text(dateFormatter.format(Date(selectedDateMillis))) },
                            modifier = Modifier.testTag("manual_date_calendar"),
                        )
                    }
                }

                if (type == IntervalType.WORK) {
                    TitleFieldWithSuggestionsAndAutofill(
                        title = title,
                        onTitleChange = { updated ->
                            title = updated
                            titleEditedByUser = true
                            autofillAppliedKey = null
                        },
                        label = stringResource(R.string.session_title_label),
                        presets = presets,
                        history = allHistory,
                        titleColorMap = titleColorMap,
                        excludedHistoryId = session?.id,
                        suppressAutofillPrompt = suppressAutofill,
                        onApplyAutofill = { match ->
                            title = match.title
                            purpose = match.purpose
                            plannedMinutesText = formatDurationHm(match.workMinutes.coerceAtLeast(1))
                            description = match.description
                            tags.clear()
                            tags.addAll(match.tags)
                            match.colorArgb?.let {
                                selectedColorArgb = it
                                manuallyPickedColor = false
                            }
                            autofillAppliedKey = TitleColorHelper.normalizeTitleKey(match.title)
                        },
                        fieldTestTag = "edit_session_title_input",
                    )
                    TitleColorPickerSection(
                        title = title,
                        selectedColorArgb = selectedColorArgb,
                        manuallyPickedColor = manuallyPickedColor,
                        titleColors = titleColors,
                        presets = presets,
                        history = allHistory,
                        excludedHistoryId = session?.id,
                        onSelectColor = { chosen ->
                            selectedColorArgb = chosen
                            manuallyPickedColor = true
                        },
                    )
                } else {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.session_title_label)) },
                        singleLine = true,
                        trailingIcon = {
                            ClearFieldTrailingIcon(
                                text = title,
                                onClear = { title = "" },
                                testTag = "edit_session_title_input_clear",
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_session_title_input"),
                    )
                }

                Text(
                    text = stringResource(R.string.session_type_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == IntervalType.WORK,
                        onClick = { type = IntervalType.WORK },
                        label = { Text(stringResource(R.string.phase_work)) },
                        modifier = Modifier.testTag("edit_session_type_work"),
                    )
                    FilterChip(
                        selected = type == IntervalType.BREAK,
                        onClick = { type = IntervalType.BREAK },
                        label = { Text(stringResource(R.string.phase_break)) },
                        modifier = Modifier.testTag("edit_session_type_break"),
                    )
                    if (!isCreating) {
                        FilterChip(
                            selected = type == IntervalType.IDLE,
                            onClick = { type = IntervalType.IDLE },
                            label = { Text(stringResource(R.string.phase_idle)) },
                            modifier = Modifier.testTag("edit_session_type_idle"),
                        )
                    }
                }
                if (type == IntervalType.WORK) {
                    SessionPurposeSelector(
                        selectedPurpose = purpose,
                        onSelect = { purpose = it },
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TimeOfDayField(
                        value = startText,
                        onValueChange = { startText = it },
                        label = stringResource(R.string.session_start_time_label),
                        dialTitle = stringResource(R.string.dial_pick_start_time_title),
                        isError = parsedRange is ParsedTimeRangeResult.InvalidFormat && !parsedRange.isEndField ||
                            parsedRange is ParsedTimeRangeResult.EndBeforeOrEqualStart,
                        fieldTestTag = "edit_session_start_input",
                        dialButtonTestTag = "edit_session_start_dial_button",
                        clearTestTag = "edit_session_start_clear",
                        defaultHour = 9,
                        defaultMinute = 0,
                        modifier = Modifier.weight(1f),
                    )
                    TimeOfDayField(
                        value = endText,
                        onValueChange = { endText = it },
                        label = stringResource(R.string.session_end_time_label),
                        dialTitle = stringResource(R.string.dial_pick_end_time_title),
                        isError = parsedRange is ParsedTimeRangeResult.InvalidFormat && parsedRange.isEndField ||
                            parsedRange is ParsedTimeRangeResult.EndBeforeOrEqualStart ||
                            isDurationTooShort,
                        fieldTestTag = "edit_session_end_input",
                        dialButtonTestTag = "edit_session_end_dial_button",
                        clearTestTag = "edit_session_end_clear",
                        defaultHour = 9,
                        defaultMinute = 30,
                        modifier = Modifier.weight(1f),
                    )
                }

                DurationHmField(
                    value = plannedMinutesText,
                    onValueChange = { plannedMinutesText = it },
                    label = stringResource(R.string.session_planned_minutes_label),
                    dialTitle = stringResource(R.string.dial_pick_duration_title),
                    minMinutes = 1,
                    maxMinutes = maxPlannedMin,
                    isError = parsedPlannedMin == null,
                    fieldTestTag = "edit_session_planned_input",
                    dialButtonTestTag = "edit_session_planned_dial_button",
                    clearTestTag = "edit_session_planned_clear",
                )

                when (parsedRange) {
                    is ParsedTimeRangeResult.Valid -> {
                        if (isDurationTooShort) {
                            Text(
                                text = stringResource(R.string.history_min_one_minute_error),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.session_computed_duration,
                                        formatDurationCompact(parsedRange.durationSeconds),
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = MonoFontFamily,
                                    color = WorkIndigo,
                                    modifier = Modifier.testTag("edit_session_computed_duration"),
                                )
                                if (parsedPlannedMin != null) {
                                    val plannedEndPreview = formatClockForEdit(
                                        parsedRange.startMillis + parsedPlannedMin * 60_000L
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.session_planned_end_preview,
                                            plannedEndPreview,
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = MonoFontFamily,
                                        color = BreakEmerald,
                                        modifier = Modifier.testTag("edit_session_planned_end_preview"),
                                    )
                                }
                            }
                        }
                    }
                    is ParsedTimeRangeResult.InvalidFormat -> {
                        Text(
                            text = stringResource(R.string.session_time_format_error),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    ParsedTimeRangeResult.EndBeforeOrEqualStart -> {
                        Text(
                            text = stringResource(R.string.session_time_order_error),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                if (idleOverlapPlan != null && idleOverlapPlan.hasOverlap && !isDurationTooShort) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = IdleAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, IdleAmber.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("idle_reconciliation_preview"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = IdleAmber,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    R.string.manual_idle_trim_notice,
                                    formatDurationCompact(idleOverlapPlan.trimmedSeconds),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                if (parsedPlannedMin == null) {
                    Text(
                        text = stringResource(R.string.session_planned_minutes_error, maxPlannedMin),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (type == IntervalType.WORK) {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(R.string.session_description_label)) },
                        placeholder = { Text(stringResource(R.string.session_description_hint)) },
                        minLines = 2,
                        maxLines = 4,
                        trailingIcon = {
                            ClearFieldTrailingIcon(
                                text = description,
                                onClear = { description = "" },
                                testTag = "edit_session_description_clear",
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_session_description_input"),
                    )

                    MultiWordTagEditor(
                        tags = tags,
                        tagHistory = tagHistory,
                        onRenameTagEverywhere = onRenameTagEverywhere,
                    )
                }

                if (!isCreating && session != null) {
                    SessionPauseBreakdownCard(
                        intervals = session.pauseIntervals,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                enabled = parsedRange is ParsedTimeRangeResult.Valid &&
                    !isDurationTooShort &&
                    parsedPlannedMin != null &&
                    (type != IntervalType.WORK || purpose != null),
                onClick = {
                    val valid = parsedRange as? ParsedTimeRangeResult.Valid ?: return@FilledTonalButton
                    val plannedMin = parsedPlannedMin ?: return@FilledTonalButton
                    val resolvedPurpose = if (type == IntervalType.WORK) {
                        purpose ?: return@FilledTonalButton
                    } else {
                        SessionPurpose.RESTFUL
                    }
                    val plannedSec = plannedMin * 60
                    val plannedEndMillis = valid.startMillis + plannedSec * 1000L
                    val fallbackTitle = when (type) {
                        IntervalType.WORK -> defaultWorkTitle
                        IntervalType.BREAK -> defaultBreakTitle
                        IntervalType.IDLE -> defaultIdleTitle
                    }
                    val cleanedTitle = title.trim().ifEmpty { fallbackTitle }
                    val finalDescription = if (type == IntervalType.BREAK) "" else description.trim()
                    val finalTags = if (type == IntervalType.WORK) tags.toList() else emptyList()
                    val baseEntity = session ?: SessionHistoryEntity(
                        id = 0L,
                        title = cleanedTitle,
                        type = type,
                        purpose = resolvedPurpose,
                        plannedDurationSec = plannedSec,
                        actualDurationSec = valid.durationSeconds,
                        startTimeMillis = valid.startMillis,
                        endTimeMillis = valid.endMillis,
                        status = SessionStatus.COMPLETED,
                    )
                    onSave(
                        baseEntity.copy(
                            title = cleanedTitle,
                            type = type,
                            purpose = resolvedPurpose,
                            status = baseEntity.status,
                            startTimeMillis = valid.startMillis,
                            endTimeMillis = valid.endMillis,
                            plannedEndTimeMillis = plannedEndMillis,
                            actualDurationSec = valid.durationSeconds,
                            plannedDurationSec = plannedSec,
                            description = finalDescription,
                            tags = finalTags,
                        ),
                        if (type == IntervalType.WORK) selectedColorArgb else null,
                    )
                },
                modifier = Modifier.testTag("save_edited_session_button"),
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )

    if (showDatePicker) {
        val maxUtcMillis = remember(todayStartMillis) { localDayToUtcMidnight(todayStartMillis) }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = localDayToUtcMidnight(selectedDateMillis),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis <= maxUtcMillis
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { pickedUtc ->
                            selectedDateMillis = utcMidnightToLocalDay(pickedUtc)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
    }
}

private fun parseClockMinutesOfDay(raw: String): Int? {
    val parts = parseClockParts(raw) ?: return null
    return parts.first * 60 + parts.second
}

private fun formatHourMinuteFixed(millis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
}

private fun localDayToUtcMidnight(localMillis: Long): Long {
    val localCal = Calendar.getInstance().apply { timeInMillis = localMillis }
    val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            localCal.get(Calendar.YEAR),
            localCal.get(Calendar.MONTH),
            localCal.get(Calendar.DAY_OF_MONTH),
            0,
            0,
            0,
        )
    }
    return utcCal.timeInMillis
}

private fun utcMidnightToLocalDay(utcMillis: Long): Long {
    val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcMillis
    }
    val localCal = Calendar.getInstance().apply {
        clear()
        set(
            utcCal.get(Calendar.YEAR),
            utcCal.get(Calendar.MONTH),
            utcCal.get(Calendar.DAY_OF_MONTH),
            0,
            0,
            0,
        )
    }
    return localCal.timeInMillis
}

private fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
    return Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun formatDurationCompact(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return when {
        hours > 0 -> "${hours}h ${mins}m"
        mins > 0 && secs > 0 -> "${mins}m ${secs}s"
        mins > 0 -> "${mins}m"
        else -> "${secs}s"
    }
}

private fun formatPauseDuration(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return when {
        hours > 0 -> String.format(Locale.getDefault(), "%d:%02d:%02d", hours, mins, secs)
        mins > 0 && secs > 0 -> "${mins}m ${secs}s"
        mins > 0 -> "${mins}m"
        else -> "${secs}s"
    }
}

@Composable
private fun SessionPauseBreakdownCard(
    intervals: List<SessionPauseInterval>,
    modifier: Modifier = Modifier,
) {
    val totalSec = remember(intervals) { intervals.sumOf { it.durationSec.coerceAtLeast(0) } }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        border = BorderStroke(
            width = 1.dp,
            color = if (intervals.isNotEmpty()) {
                IdleAmber.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
            },
        ),
        modifier = modifier.testTag("session_pause_breakdown_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PauseCircleOutline,
                        contentDescription = null,
                        tint = if (intervals.isNotEmpty()) IdleAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.history_pause_breakdown_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (intervals.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = IdleAmber.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.history_pause_count_badge,
                                intervals.size,
                                formatPauseDuration(totalSec),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = IdleAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            if (intervals.isEmpty()) {
                Text(
                    text = stringResource(R.string.history_pause_breakdown_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                intervals.sortedBy { it.startMillis }.forEachIndexed { idx, interval ->
                    val isDeducted = interval.kind == PauseIntervalKind.DEDUCTED
                    val itemColor = if (isDeducted) AlertCoral else IdleAmber
                    val kindLabel = if (isDeducted) {
                        stringResource(R.string.history_pause_kind_deducted)
                    } else {
                        stringResource(R.string.history_pause_kind_pause)
                    }
                    val startLabel = timeFmt.format(Date(interval.startMillis))
                    val endLabel = timeFmt.format(Date(interval.endMillis))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pause_interval_row_$idx"),
                    ) {
                        Icon(
                            imageVector = if (isDeducted) {
                                Icons.Rounded.RemoveCircleOutline
                            } else {
                                Icons.Rounded.PauseCircleOutline
                            },
                            contentDescription = kindLabel,
                            tint = itemColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$startLabel – $endLabel",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = MonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = kindLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = itemColor,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = itemColor.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = formatPauseDuration(interval.durationSec),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = itemColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

