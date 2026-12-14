package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryEntity
import com.example.data.local.TitleColorEntity
import com.example.data.model.IntervalType
import com.example.data.model.SessionStatus
import com.example.data.model.TitleColorHelper
import com.example.service.TimerEngine
import com.example.ui.components.TitleColorPickerSection
import com.example.ui.components.TitleFieldWithSuggestionsAndAutofill
import com.example.ui.components.resolveSessionDisplayColor
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WorkIndigo
import kotlinx.coroutines.delay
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
    val todayCompletedWorkCount: Int,
    val weekWorkSeconds: Int,
    val weekBreakSeconds: Int,
    val weekCompletedWorkCount: Int,
    val liveBreakSeconds: Int,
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
    val weekStartCal = Calendar.getInstance().apply {
        timeInMillis = todayStart
        add(Calendar.DAY_OF_YEAR, -6)
    }
    val weekStart = weekStartCal.timeInMillis
    val dayMs = 24L * 60L * 60L * 1000L

    var todayWorkSec = 0
    var todayBreakSec = 0
    var todayCompleted = 0
    var weekWorkSec = 0
    var weekBreakSec = 0
    var weekCompleted = 0
    val dayBuckets = IntArray(7)

    sessions.forEach { session ->
        val inToday = session.startTimeMillis >= todayStart
        val inWeek = session.startTimeMillis >= weekStart
        when (session.type) {
            IntervalType.WORK -> {
                if (inToday) {
                    todayWorkSec += session.actualDurationSec
                    todayCompleted++
                }
                if (inWeek) {
                    weekWorkSec += session.actualDurationSec
                    weekCompleted++
                    val bucketIndex = ((session.startTimeMillis - weekStart) / dayMs).toInt()
                    if (bucketIndex in 0..6) {
                        dayBuckets[bucketIndex] += session.actualDurationSec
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
        }
    }

    val liveBreakSec = if (
        nonWorkSinceMillis > 0L &&
        nowMillis > nonWorkSinceMillis &&
        TimerEngine.isSameCalendarDay(nonWorkSinceMillis, nowMillis) &&
        (nowMillis - nonWorkSinceMillis) >= TimerEngine.MIN_PASSIVE_BREAK_MS
    ) {
        ((nowMillis - nonWorkSinceMillis) / 1000L).toInt().coerceAtLeast(0)
    } else {
        0
    }

    todayBreakSec += liveBreakSec
    weekBreakSec += liveBreakSec

    val dayFormat = SimpleDateFormat("EE", locale)
    val bars = (0..6).map { offset ->
        val dayCal = Calendar.getInstance().apply {
            timeInMillis = weekStart + offset * dayMs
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
        todayCompletedWorkCount = todayCompleted,
        weekWorkSeconds = weekWorkSec,
        weekBreakSeconds = weekBreakSec,
        weekCompletedWorkCount = weekCompleted,
        liveBreakSeconds = liveBreakSec,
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

@Composable
fun HistoryScreen(
    sessions: List<SessionHistoryEntity>,
    presets: List<PresetEntity>,
    tagHistory: List<TagHistoryEntity>,
    titleColors: List<TitleColorEntity>,
    titleColorMap: Map<String, Long>,
    nonWorkSinceMillis: Long,
    onUpdateSession: (SessionHistoryEntity, Long?) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onRenameTagEverywhere: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var timeFilter by remember { mutableStateOf(TimeFilter.TODAY) }
    var typeFilter by remember { mutableStateOf(TypeFilter.ALL) }
    var selectedTagFilter by remember { mutableStateOf<String?>(null) }
    var selectedTitleFilter by remember { mutableStateOf<String?>(null) }
    var breakdownMode by remember { mutableStateOf(BreakdownMode.TAGS) }
    var showClearDialog by remember { mutableStateOf(false) }
    var renamingTag by remember { mutableStateOf<String?>(null) }
    var editingSession by remember { mutableStateOf<SessionHistoryEntity?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(nonWorkSinceMillis) {
        nowMillis = System.currentTimeMillis()
        if (nonWorkSinceMillis > 0L) {
            while (true) {
                delay(15_000L)
                nowMillis = System.currentTimeMillis()
            }
        }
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
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (sessions.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearDialog = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("clear_history_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.history_clear))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Time & Type Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        FilterChip(
                            selected = active,
                            onClick = { selectedTagFilter = if (active) null else tag },
                            label = { Text("# $tag") },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize(),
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
                        SessionHistoryRow(
                            session = session,
                            titleColor = titleColor,
                            onEdit = { editingSession = session },
                            onTagClick = { clicked ->
                                selectedTagFilter = if (selectedTagFilter.equals(clicked, ignoreCase = true)) {
                                    null
                                } else {
                                    clicked
                                }
                            },
                            onDelete = { onDeleteSession(session.id) },
                        )
                    }
                }
            }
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

    editingSession?.let { target ->
        EditHistorySessionDialog(
            session = target,
            presets = presets,
            allHistory = sessions,
            tagHistory = tagHistory,
            titleColors = titleColors,
            titleColorMap = titleColorMap,
            onRenameTagEverywhere = onRenameTagEverywhere,
            onDismiss = { editingSession = null },
            onSave = { updated, chosenColorArgb ->
                onUpdateSession(updated, chosenColorArgb)
                editingSession = null
            },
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
    var showAllBreakdown by remember(breakdownMode, breakdownItems.size) { mutableStateOf(false) }
    val visibleItems = remember(breakdownItems, showAllBreakdown) {
        if (showAllBreakdown || breakdownItems.size <= 5) breakdownItems else breakdownItems.take(5)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, WorkIndigo.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("unified_history_summary_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.history_overview_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (filteredTotalCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = "$filteredCompletedCount/$filteredTotalCount • $filteredCompletionRate%",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            if (summary.liveBreakSeconds >= 60) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BreakEmerald.copy(alpha = 0.14f),
                    modifier = Modifier.testTag("live_break_badge"),
                ) {
                    Text(
                        text = stringResource(
                            R.string.history_live_break,
                            formatDurationCompact(summary.liveBreakSeconds),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = MonoFontFamily,
                        color = BreakEmerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SummaryPeriodTile(
                    label = stringResource(R.string.history_today_label),
                    workText = formatDurationCompact(summary.todayWorkSeconds),
                    breakText = stringResource(
                        R.string.history_breaks_value,
                        formatDurationCompact(summary.todayBreakSeconds),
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
                    workText = formatDurationCompact(summary.weekWorkSeconds),
                    breakText = stringResource(
                        R.string.history_breaks_value,
                        formatDurationCompact(summary.weekBreakSeconds),
                    ),
                    sessionsText = stringResource(
                        R.string.history_sessions_count,
                        summary.weekCompletedWorkCount,
                    ),
                    accent = BreakEmerald,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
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
                                .width(18.dp)
                                .height((26f * fraction).dp)
                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                .background(barColor),
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = bar.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (bar.isToday) WorkIndigo else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (bar.isToday) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.history_breakdown_title),
                    style = MaterialTheme.typography.titleSmall,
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

            Spacer(modifier = Modifier.height(8.dp))

            if (breakdownItems.isEmpty()) {
                Text(
                    text = stringResource(R.string.breakdown_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

@Composable
private fun SummaryPeriodTile(
    label: String,
    workText: String,
    breakText: String,
    sessionsText: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.11f),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                )
                Text(
                    text = sessionsText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = workText,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = breakText,
                style = MaterialTheme.typography.labelMedium,
                color = BreakEmerald,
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

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) WorkIndigo.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
        border = if (isSelected) BorderStroke(1.dp, WorkIndigo.copy(alpha = 0.55f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionHistoryRow(
    session: SessionHistoryEntity,
    titleColor: Color,
    onEdit: () -> Unit,
    onTagClick: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val isWork = session.type == IntervalType.WORK
    val accentColor = if (isWork) titleColor else BreakEmerald
    val statusColor = BreakEmerald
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
    val dateTimeText = stringResource(
        R.string.history_time_with_planned,
        dateTimeParts[0],
        dateTimeParts[1],
        dateTimeParts[2],
        dateTimeParts[3],
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isWork) accentColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit)
            .testTag("history_item_${session.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor),
            )
            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isWork) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accentColor),
                        )
                    }
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accentColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = if (isWork) stringResource(R.string.phase_work) else stringResource(R.string.phase_break),
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = dateTimeText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (session.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = session.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (session.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        session.tags.forEach { tag ->
                            TagChipBadge(
                                text = tag,
                                accent = accentColor,
                                modifier = Modifier.clickable { onTagClick(tag) },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.history_planned_actual,
                            formatDurationCompact(session.plannedDurationSec),
                            formatDurationCompact(session.actualDurationSec),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = stringResource(R.string.status_completed),
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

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
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditHistorySessionDialog(
    session: SessionHistoryEntity,
    presets: List<PresetEntity>,
    allHistory: List<SessionHistoryEntity>,
    tagHistory: List<TagHistoryEntity>,
    titleColors: List<TitleColorEntity>,
    titleColorMap: Map<String, Long>,
    onRenameTagEverywhere: (String, String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (SessionHistoryEntity, Long?) -> Unit,
) {
    val initialStartText = remember(session.id, session.startTimeMillis) {
        formatClockForEdit(session.startTimeMillis)
    }
    val initialEndText = remember(session.id, session.endTimeMillis) {
        formatClockForEdit(session.endTimeMillis)
    }
    val initialPlannedMinutes = remember(session.id, session.plannedDurationSec) {
        (session.plannedDurationSec / 60).coerceAtLeast(1).toString()
    }

    var title by remember(session.id) { mutableStateOf(session.title) }
    var type by remember(session.id) { mutableStateOf(session.type) }
    var startText by remember(session.id) { mutableStateOf(initialStartText) }
    var endText by remember(session.id) { mutableStateOf(initialEndText) }
    var plannedMinutesText by remember(session.id) { mutableStateOf(initialPlannedMinutes) }
    var description by remember(session.id) { mutableStateOf(session.description) }
    val tags = remember(session.id) { mutableStateListOf<String>().apply { addAll(session.tags) } }

    var titleEditedByUser by remember(session.id) { mutableStateOf(false) }
    var autofillAppliedKey by remember(session.id) { mutableStateOf<String?>(null) }
    var manuallyPickedColor by remember(session.id) { mutableStateOf(false) }

    val initialKey = remember(session.id, session.title) { TitleColorHelper.normalizeTitleKey(session.title) }
    val usedColors = remember(titleColors) { titleColors.map { it.colorArgb }.toSet() }
    var selectedColorArgb by remember(session.id) {
        mutableLongStateOf(
            titleColorMap[initialKey]
                ?: TitleColorHelper.pickColorForNewTitle(session.title, usedColors)
        )
    }

    val currentKey = TitleColorHelper.normalizeTitleKey(title)
    LaunchedEffect(currentKey, titleColorMap, manuallyPickedColor) {
        if (!manuallyPickedColor && currentKey.isNotEmpty() && type == IntervalType.WORK) {
            val mapped = titleColorMap[currentKey]
            selectedColorArgb = mapped ?: TitleColorHelper.pickColorForNewTitle(title, usedColors)
        }
    }

    val suppressAutofill = (!titleEditedByUser && currentKey == initialKey) ||
        autofillAppliedKey == currentKey

    val timeChanged = startText.trim() != initialStartText || endText.trim() != initialEndText
    val parsedRange = remember(timeChanged, session.startTimeMillis, startText, endText) {
        if (!timeChanged) {
            ParsedTimeRangeResult.Valid(
                startMillis = session.startTimeMillis,
                endMillis = session.endTimeMillis,
                durationSeconds = session.actualDurationSec.coerceAtLeast(1),
            )
        } else {
            parseSessionTimePairOnSameDay(
                baseDateMillis = session.startTimeMillis,
                startText = startText,
                endText = endText,
            )
        }
    }

    val maxPlannedMin = if (type == IntervalType.WORK) 180 else 90
    val parsedPlannedMin = plannedMinutesText.trim().toIntOrNull()?.takeIf { it in 1..maxPlannedMin }

    val defaultBreakTitle = stringResource(R.string.default_break_title)
    val defaultWorkTitle = stringResource(R.string.default_work_title)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_history_session_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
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
                        excludedHistoryId = session.id,
                        suppressAutofillPrompt = suppressAutofill,
                        onApplyAutofill = { match ->
                            title = match.title
                            plannedMinutesText = match.workMinutes.toString()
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
                        excludedHistoryId = session.id,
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
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it },
                        label = { Text(stringResource(R.string.session_start_time_label)) },
                        singleLine = true,
                        isError = parsedRange is ParsedTimeRangeResult.InvalidFormat && !parsedRange.isEndField ||
                            parsedRange is ParsedTimeRangeResult.EndBeforeOrEqualStart,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_session_start_input"),
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it },
                        label = { Text(stringResource(R.string.session_end_time_label)) },
                        singleLine = true,
                        isError = parsedRange is ParsedTimeRangeResult.InvalidFormat && parsedRange.isEndField ||
                            parsedRange is ParsedTimeRangeResult.EndBeforeOrEqualStart,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_session_end_input"),
                    )
                }

                OutlinedTextField(
                    value = plannedMinutesText,
                    onValueChange = { raw -> plannedMinutesText = raw.filter { it.isDigit() } },
                    label = { Text(stringResource(R.string.session_planned_minutes_label)) },
                    singleLine = true,
                    isError = parsedPlannedMin == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_session_planned_input"),
                )

                when (parsedRange) {
                    is ParsedTimeRangeResult.Valid -> {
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
            }
        },
        confirmButton = {
            FilledTonalButton(
                enabled = parsedRange is ParsedTimeRangeResult.Valid && parsedPlannedMin != null,
                onClick = {
                    val valid = parsedRange as? ParsedTimeRangeResult.Valid ?: return@FilledTonalButton
                    val plannedMin = parsedPlannedMin ?: return@FilledTonalButton
                    val plannedSec = plannedMin * 60
                    val plannedEndMillis = valid.startMillis + plannedSec * 1000L
                    val fallbackTitle = if (type == IntervalType.WORK) defaultWorkTitle else defaultBreakTitle
                    val cleanedTitle = title.trim().ifEmpty { fallbackTitle }
                    val finalDescription = if (type == IntervalType.WORK) description.trim() else ""
                    val finalTags = if (type == IntervalType.WORK) tags.toList() else emptyList()
                    onSave(
                        session.copy(
                            title = cleanedTitle,
                            type = type,
                            status = SessionStatus.COMPLETED,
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
