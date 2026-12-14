package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SessionHistoryEntity
import com.example.data.model.IntervalType
import com.example.data.model.SessionStatus
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WorkIndigo
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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
    val todayCompletedWorkCount: Int,
    val weekWorkSeconds: Int,
    val weekCompletedWorkCount: Int,
    val bars: List<DayFocusBar>,
)

fun computeDailyWeeklyFocusSummary(
    sessions: List<SessionHistoryEntity>,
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
    var todayCompleted = 0
    var weekWorkSec = 0
    var weekCompleted = 0
    val dayBuckets = IntArray(7)

    sessions.forEach { session ->
        if (session.type != IntervalType.WORK) return@forEach
        if (session.startTimeMillis >= todayStart) {
            todayWorkSec += session.actualDurationSec
            if (session.status == SessionStatus.COMPLETED) todayCompleted++
        }
        if (session.startTimeMillis >= weekStart) {
            weekWorkSec += session.actualDurationSec
            if (session.status == SessionStatus.COMPLETED) weekCompleted++
            val bucketIndex = ((session.startTimeMillis - weekStart) / dayMs).toInt()
            if (bucketIndex in 0..6) {
                dayBuckets[bucketIndex] += session.actualDurationSec
            }
        }
    }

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
        todayCompletedWorkCount = todayCompleted,
        weekWorkSeconds = weekWorkSec,
        weekCompletedWorkCount = weekCompleted,
        bars = bars,
    )
}

@Composable
fun HistoryScreen(
    sessions: List<SessionHistoryEntity>,
    onDeleteSession: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onRenameTagEverywhere: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var timeFilter by remember { mutableStateOf(TimeFilter.TODAY) }
    var typeFilter by remember { mutableStateOf(TypeFilter.ALL) }
    var selectedTagFilter by remember { mutableStateOf<String?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }
    var renamingTag by remember { mutableStateOf<String?>(null) }

    val availableTags = remember(sessions) {
        sessions.flatMap { it.tags }.distinct().sorted()
    }

    val overviewSummary = remember(sessions) {
        computeDailyWeeklyFocusSummary(sessions)
    }

    val filtered = remember(sessions, timeFilter, typeFilter, selectedTagFilter) {
        val cutoffMillis = when (timeFilter) {
            TimeFilter.TODAY -> startOfTodayMillis()
            TimeFilter.WEEK -> System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
            TimeFilter.ALL -> 0L
        }
        sessions.filter { session ->
            val matchesTime = session.startTimeMillis >= cutoffMillis
            val matchesType = when (typeFilter) {
                TypeFilter.ALL -> true
                TypeFilter.WORK -> session.type == IntervalType.WORK
                TypeFilter.BREAK -> session.type == IntervalType.BREAK
            }
            val matchesTag = selectedTagFilter == null || session.tags.any {
                it.equals(selectedTagFilter, ignoreCase = true)
            }
            matchesTime && matchesType && matchesTag
        }
    }

    val totalWorkSeconds = remember(filtered) {
        filtered.filter { it.type == IntervalType.WORK }.sumOf { it.actualDurationSec }
    }
    val completedCount = remember(filtered) {
        filtered.count { it.status == SessionStatus.COMPLETED }
    }
    val completionRate = remember(filtered, completedCount) {
        if (filtered.isEmpty()) 0 else ((completedCount.toFloat() / filtered.size) * 100f).toInt()
    }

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

            // Filter Chips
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

            if (availableTags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selectedTagFilter != null) {
                        item {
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
                item(key = "daily_weekly_overview") {
                    DailyWeeklyFocusCard(summary = overviewSummary)
                }

                item(key = "filtered_metrics") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 10.dp),
                        ) {
                            SummaryMetric(
                                value = formatDurationCompact(totalWorkSeconds),
                                label = stringResource(R.string.metric_focus_time),
                                accent = WorkIndigo,
                            )
                            SummaryMetric(
                                value = completedCount.toString(),
                                label = stringResource(R.string.metric_completed),
                                accent = BreakEmerald,
                            )
                            SummaryMetric(
                                value = "$completionRate%",
                                label = stringResource(R.string.metric_completion_rate),
                                accent = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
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
                        SessionHistoryRow(
                            session = session,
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
}

@Composable
private fun DailyWeeklyFocusCard(summary: DailyWeeklyFocusSummary) {
    val maxSeconds = remember(summary.bars) {
        (summary.bars.maxOfOrNull { it.focusSeconds } ?: 0).coerceAtLeast(1)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, WorkIndigo.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_weekly_focus_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(R.string.history_overview_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WorkIndigo.copy(alpha = 0.12f),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = stringResource(R.string.history_today_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = WorkIndigo,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatDurationCompact(summary.todayWorkSeconds),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.history_sessions_count, summary.todayCompletedWorkCount),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BreakEmerald.copy(alpha = 0.12f),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = stringResource(R.string.history_week_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = BreakEmerald,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatDurationCompact(summary.weekWorkSeconds),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.history_sessions_count, summary.weekCompletedWorkCount),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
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
                                .height((30f * fraction).dp)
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
        }
    }
}

@Composable
private fun SummaryMetric(
    value: String,
    label: String,
    accent: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = accent,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionHistoryRow(
    session: SessionHistoryEntity,
    onTagClick: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val isWork = session.type == IntervalType.WORK
    val isCompleted = session.status == SessionStatus.COMPLETED
    val typeColor = if (isWork) WorkIndigo else BreakEmerald
    val statusColor = if (isCompleted) BreakEmerald else AlertCoral

    val dateTimeText = remember(session.startTimeMillis) {
        val formatter = SimpleDateFormat("dd MMM • HH:mm:ss", Locale.getDefault())
        formatter.format(Date(session.startTimeMillis))
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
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
                    .background(typeColor),
            )
            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = typeColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = if (isWork) stringResource(R.string.phase_work) else stringResource(R.string.phase_break),
                            style = MaterialTheme.typography.labelMedium,
                            color = typeColor,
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
                                accent = typeColor,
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
                            text = if (isCompleted) stringResource(R.string.status_completed) else stringResource(R.string.status_interrupted),
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_history_${session.id}"),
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

private fun startOfTodayMillis(): Long {
    return Calendar.getInstance().apply {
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
