package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.example.data.local.ScheduledSessionEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryEntity
import com.example.data.local.TitleColorEntity
import com.example.data.model.IntervalType
import com.example.data.model.ScheduleRepeatType
import com.example.data.model.SessionPurpose
import com.example.data.model.SessionTimingMode
import com.example.data.model.TitleColorHelper
import com.example.service.CalendarScheduleHelper
import com.example.ui.PresetCatalogItem
import com.example.ui.components.ClearFieldTrailingIcon
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.DurationHmField
import com.example.ui.components.FullTextPreviewHost
import com.example.ui.components.SessionPurposeBadge
import com.example.ui.components.SessionPurposeSelector
import com.example.ui.components.TimeOfDayField
import com.example.ui.components.TitleColorPickerSection
import com.example.ui.components.TitleFieldWithSuggestionsAndAutofill
import com.example.ui.components.formatDurationHm
import com.example.ui.components.longPressTextPreview
import com.example.ui.components.parseDurationMinutes
import com.example.ui.components.resolveSessionDisplayColor
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val WEEKDAY_SHORT_LABELS = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@Composable
fun CalendarScreen(
    scheduledSessions: List<ScheduledSessionEntity>,
    presets: List<PresetEntity> = emptyList(),
    catalogItems: List<PresetCatalogItem> = emptyList(),
    history: List<SessionHistoryEntity>,
    tagHistory: List<TagHistoryEntity>,
    titleColors: List<TitleColorEntity>,
    titleColorMap: Map<String, Long>,
    onSaveScheduledSession: (ScheduledSessionEntity, Long?) -> Unit,
    onToggleScheduledEnabled: (Long, Boolean) -> Unit,
    onDeleteScheduledSession: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val todayKey = remember { CalendarScheduleHelper.dateKeyFor() }
    var selectedDateKey by remember { mutableStateOf(todayKey) }
    var isMonthExpanded by remember { mutableStateOf(false) }
    var displayedMonthCal by remember {
        mutableStateOf(monthStartCalendarForKey(todayKey))
    }

    var editingSession by remember { mutableStateOf<ScheduledSessionEntity?>(null) }
    var isCreating by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ScheduledSessionEntity?>(null) }

    val dayEvents = remember(scheduledSessions, selectedDateKey) {
        scheduledSessions
            .filter { CalendarScheduleHelper.occursOnDate(it, selectedDateKey) }
            .sortedWith(compareBy<ScheduledSessionEntity> { it.startMinuteOfDay }.thenBy { it.id })
    }

    FullTextPreviewHost {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { isCreating = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.calendar_add_event)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_calendar_event_fab"),
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .align(Alignment.TopCenter)
                        .testTag("calendar_lazy_list"),
                ) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.calendar_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = {
                                    val freshToday = CalendarScheduleHelper.dateKeyFor()
                                    selectedDateKey = freshToday
                                    displayedMonthCal = monthStartCalendarForKey(freshToday)
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("calendar_today_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.calendar_today_btn),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }

                    item {
                        CalendarMonthCard(
                            monthStartCal = displayedMonthCal,
                            selectedDateKey = selectedDateKey,
                            todayKey = todayKey,
                            isExpanded = isMonthExpanded,
                            scheduledSessions = scheduledSessions,
                            titleColorMap = titleColorMap,
                            onToggleExpanded = {
                                if (!isMonthExpanded) {
                                    displayedMonthCal = monthStartCalendarForKey(selectedDateKey)
                                }
                                isMonthExpanded = !isMonthExpanded
                            },
                            onPreviousPeriod = {
                                if (isMonthExpanded) {
                                    displayedMonthCal = (displayedMonthCal.clone() as Calendar).apply {
                                        add(Calendar.MONTH, -1)
                                    }
                                } else {
                                    val shifted = shiftDateKeyByDays(selectedDateKey, -7)
                                    selectedDateKey = shifted
                                    displayedMonthCal = monthStartCalendarForKey(shifted)
                                }
                            },
                            onNextPeriod = {
                                if (isMonthExpanded) {
                                    displayedMonthCal = (displayedMonthCal.clone() as Calendar).apply {
                                        add(Calendar.MONTH, 1)
                                    }
                                } else {
                                    val shifted = shiftDateKeyByDays(selectedDateKey, 7)
                                    selectedDateKey = shifted
                                    displayedMonthCal = monthStartCalendarForKey(shifted)
                                }
                            },
                            onSelectDate = { dateKey ->
                                selectedDateKey = dateKey
                                displayedMonthCal = monthStartCalendarForKey(dateKey)
                            },
                        )
                    }

                    item {
                        val headerDate = remember(selectedDateKey) { formatDisplayDate(selectedDateKey) }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.calendar_day_schedule_header, headerDate),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (dayEvents.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = stringResource(R.string.calendar_events_count, dayEvents.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (dayEvents.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("calendar_empty_day_card"),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp, horizontal = 16.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                                        modifier = Modifier.size(32.dp),
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.calendar_empty_day),
                                        style = MaterialTheme.typography.titleSmall,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(R.string.calendar_empty_day_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        items(dayEvents, key = { it.id }) { event ->
                            ScheduledEventCard(
                                event = event,
                                accentColor = resolveSessionDisplayColor(
                                    title = event.title,
                                    isWork = true,
                                    titleColorMap = titleColorMap,
                                ),
                                onToggleEnabled = { enabled ->
                                    onToggleScheduledEnabled(event.id, enabled)
                                },
                                onEdit = { editingSession = event },
                                onDelete = { pendingDelete = event },
                            )
                        }
                    }
                }
            }
        }
    }

    val effectivePresets = remember(presets, catalogItems) {
        if (presets.isNotEmpty()) presets else catalogItems.map { it.toPresetEntity() }
    }

    if (isCreating) {
        CalendarEventEditorDialog(
            initialSession = null,
            defaultDateKey = selectedDateKey,
            presets = effectivePresets,
            history = history,
            tagHistory = tagHistory,
            titleColors = titleColors,
            titleColorMap = titleColorMap,
            onDismiss = { isCreating = false },
            onSave = { entity, colorArgb ->
                onSaveScheduledSession(entity, colorArgb)
                selectedDateKey = entity.dateKey
                isCreating = false
            },
        )
    }

    editingSession?.let { target ->
        CalendarEventEditorDialog(
            initialSession = target,
            defaultDateKey = target.dateKey,
            presets = effectivePresets,
            history = history,
            tagHistory = tagHistory,
            titleColors = titleColors,
            titleColorMap = titleColorMap,
            onDismiss = { editingSession = null },
            onSave = { entity, colorArgb ->
                onSaveScheduledSession(entity, colorArgb)
                selectedDateKey = entity.dateKey
                editingSession = null
            },
        )
    }

    pendingDelete?.let { target ->
        val windowStr = "${CalendarScheduleHelper.formatTimeOfDay(target.startMinuteOfDay)} – ${CalendarScheduleHelper.formatTimeOfDay(target.endMinuteOfDay)}"
        DeleteConfirmDialog(
            title = stringResource(R.string.calendar_delete_confirm_title),
            message = stringResource(R.string.calendar_delete_confirm_msg, target.title, windowStr),
            confirmLabel = stringResource(R.string.delete),
            confirmTag = "confirm_delete_calendar_event",
            dismissTag = "cancel_delete_calendar_event",
            onConfirm = {
                onDeleteScheduledSession(target.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

private fun calendarFromDateKey(dateKey: String): Calendar {
    val parts = dateKey.split("-")
    return Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (parts.size == 3) {
            val year = parts[0].toIntOrNull()
            val month = parts[1].toIntOrNull()
            val day = parts[2].toIntOrNull()
            if (year != null && month != null && day != null) {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
                set(Calendar.DAY_OF_MONTH, day.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
        }
    }
}

private fun monthStartCalendarForKey(dateKey: String): Calendar =
    calendarFromDateKey(dateKey).apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

private fun shiftDateKeyByDays(dateKey: String, deltaDays: Int): String {
    val cal = calendarFromDateKey(dateKey)
    cal.add(Calendar.DAY_OF_YEAR, deltaDays)
    return CalendarScheduleHelper.dateKeyFor(cal.timeInMillis)
}

private fun weekDatesForKey(dateKey: String): List<String> {
    val cal = calendarFromDateKey(dateKey)
    val mondayOffset = CalendarScheduleHelper.mondayIndexFromCalendarDay(cal.get(Calendar.DAY_OF_WEEK))
    cal.add(Calendar.DAY_OF_YEAR, -mondayOffset)
    return List(7) { idx ->
        val dayCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, idx) }
        CalendarScheduleHelper.dateKeyFor(dayCal.timeInMillis)
    }
}

@Composable
private fun CalendarMonthCard(
    monthStartCal: Calendar,
    selectedDateKey: String,
    todayKey: String,
    isExpanded: Boolean,
    scheduledSessions: List<ScheduledSessionEntity>,
    titleColorMap: Map<String, Long>,
    onToggleExpanded: () -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onSelectDate: (String) -> Unit,
) {
    val headerCalMillis = if (isExpanded) {
        monthStartCal.timeInMillis
    } else {
        remember(selectedDateKey) { calendarFromDateKey(selectedDateKey).timeInMillis }
    }
    val monthTitle = remember(headerCalMillis) {
        SimpleDateFormat("LLLL yyyy", Locale.getDefault())
            .format(Date(headerCalMillis))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }

    val visibleRows = remember(monthStartCal.timeInMillis, selectedDateKey, isExpanded) {
        if (isExpanded) {
            val firstDayOffset = CalendarScheduleHelper.mondayIndexFromCalendarDay(
                monthStartCal.get(Calendar.DAY_OF_WEEK)
            )
            val maxDay = monthStartCal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val cells = mutableListOf<String?>()
            repeat(firstDayOffset) { cells.add(null) }
            for (day in 1..maxDay) {
                val cellCal = (monthStartCal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, day)
                }
                cells.add(CalendarScheduleHelper.dateKeyFor(cellCal.timeInMillis))
            }
            while (cells.size % 7 != 0) {
                cells.add(null)
            }
            cells.chunked(7)
        } else {
            listOf(weekDatesForKey(selectedDateKey))
        }
    }

    val eventCountsByDate = remember(scheduledSessions, visibleRows) {
        val allDates = visibleRows.flatten().filterNotNull()
        allDates.associateWith { dateKey ->
            scheduledSessions.filter {
                it.isEnabled && CalendarScheduleHelper.occursOnDate(it, dateKey)
            }
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_collapsible_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onPreviousPeriod,
                    modifier = Modifier.testTag(
                        if (isExpanded) "calendar_prev_month_button" else "calendar_prev_week_button"
                    ),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(
                            if (isExpanded) R.string.calendar_prev_month else R.string.calendar_prev_week
                        ),
                    )
                }
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    onClick = onToggleExpanded,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("calendar_toggle_expand_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (isExpanded) R.string.calendar_view_week else R.string.calendar_view_month
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = if (isExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = stringResource(
                                if (isExpanded) R.string.calendar_collapse_week_cd else R.string.calendar_expand_month_cd
                            ),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onNextPeriod,
                    modifier = Modifier.testTag(
                        if (isExpanded) "calendar_next_month_button" else "calendar_next_week_button"
                    ),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(
                            if (isExpanded) R.string.calendar_next_month else R.string.calendar_next_week
                        ),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                WEEKDAY_SHORT_LABELS.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            visibleRows.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    week.forEach { dateKey ->
                        if (dateKey == null) {
                            Spacer(modifier = Modifier.weight(1f).height(48.dp))
                        } else {
                            val dayNum = dateKey.takeLast(2).toIntOrNull() ?: 1
                            val isSelected = dateKey == selectedDateKey
                            val isToday = dateKey == todayKey
                            val eventsForDay = eventCountsByDate[dateKey].orEmpty()
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Surface(
                                    onClick = { onSelectDate(dateKey) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                                        isToday -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                        else -> Color.Transparent
                                    },
                                    border = if (isToday && !isSelected) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("calendar_day_$dateKey"),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = "$dayNum",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.height(5.dp),
                                        ) {
                                            eventsForDay.take(3).forEach { ev ->
                                                val dotColor = resolveSessionDisplayColor(
                                                    title = ev.title,
                                                    isWork = true,
                                                    titleColorMap = titleColorMap,
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor),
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
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduledEventCard(
    event: ScheduledSessionEntity,
    accentColor: Color,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val startStr = CalendarScheduleHelper.formatTimeOfDay(event.startMinuteOfDay)
    val endStr = CalendarScheduleHelper.formatTimeOfDay(event.endMinuteOfDay)
    val rangeStr = "$startStr – $endStr"
    val modeLabel = if (event.timingMode == SessionTimingMode.STOPWATCH) {
        stringResource(R.string.mode_stopwatch)
    } else {
        stringResource(R.string.mode_timer)
    }
    val repeatLabel = when (event.repeatType) {
        ScheduleRepeatType.ONCE -> stringResource(R.string.repeat_once)
        ScheduleRepeatType.DAILY -> stringResource(R.string.repeat_daily)
        ScheduleRepeatType.WEEKDAYS -> formatWeekdaysMask(event.weekdaysMask)
    }
    val previewBody = buildString {
        append(rangeStr)
        append(" • ")
        append(modeLabel)
        append(" • ")
        append(repeatLabel)
        if (event.description.isNotBlank()) {
            append("\n\n")
            append(event.description)
        }
        if (event.tags.isNotEmpty()) {
            append("\n\n")
            append(event.tags.joinToString(", ") { "#$it" })
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (event.isEnabled) accentColor.copy(alpha = 0.42f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (event.isEnabled) 1f else 0.68f)
            .testTag("calendar_event_card_${event.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accentColor.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = rangeStr,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .longPressTextPreview(
                            title = event.title,
                            body = previewBody,
                            accentColor = accentColor,
                        ),
                )
                Switch(
                    checked = event.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("calendar_toggle_${event.id}"),
                )
            }

            if (event.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = event.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .longPressTextPreview(
                            title = event.title,
                            body = event.description,
                            accentColor = accentColor,
                        ),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    SessionPurposeBadge(purpose = event.purpose, compact = true)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (event.timingMode == SessionTimingMode.STOPWATCH && event.stopwatchAlertMinutes > 0) {
                                    "$modeLabel • ${formatMinutesShort(event.stopwatchAlertMinutes)}"
                                } else {
                                    "$modeLabel • ${formatMinutesShort(event.windowDurationMinutes)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = repeatLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (event.autoStartWithOverlay) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentColor.copy(alpha = 0.12f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = stringResource(R.string.notif_toggle_overlay),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("calendar_edit_${event.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.calendar_edit_event),
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("calendar_delete_${event.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CalendarEventEditorDialog(
    initialSession: ScheduledSessionEntity?,
    defaultDateKey: String,
    presets: List<PresetEntity>,
    history: List<SessionHistoryEntity>,
    tagHistory: List<TagHistoryEntity>,
    titleColors: List<TitleColorEntity>,
    titleColorMap: Map<String, Long>,
    onDismiss: () -> Unit,
    onSave: (ScheduledSessionEntity, Long?) -> Unit,
) {
    val defaultTitle = stringResource(R.string.default_work_title)
    var title by remember { mutableStateOf(initialSession?.title ?: "") }
    var description by remember { mutableStateOf(initialSession?.description ?: "") }
    val selectedTags = remember {
        mutableStateListOf<String>().apply {
            addAll(initialSession?.tags.orEmpty())
        }
    }
    var purpose by remember { mutableStateOf<SessionPurpose?>(initialSession?.purpose ?: SessionPurpose.PRODUCTIVE) }
    var timingMode by remember { mutableStateOf(initialSession?.timingMode ?: SessionTimingMode.TIMER) }
    var dateText by remember { mutableStateOf(initialSession?.dateKey ?: defaultDateKey) }
    var startTimeText by remember {
        mutableStateOf(
            CalendarScheduleHelper.formatTimeOfDay(initialSession?.startMinuteOfDay ?: (9 * 60))
        )
    }
    var endTimeText by remember {
        mutableStateOf(
            CalendarScheduleHelper.formatTimeOfDay(initialSession?.endMinuteOfDay ?: (9 * 60 + 25))
        )
    }
    var stopwatchAlertMinutes by remember {
        mutableIntStateOf(initialSession?.stopwatchAlertMinutes ?: 30)
    }
    var repeatType by remember {
        mutableStateOf(initialSession?.repeatType ?: ScheduleRepeatType.ONCE)
    }
    var weekdaysMask by remember {
        mutableIntStateOf(
            initialSession?.weekdaysMask?.takeIf { it > 0 }
                ?: (1 shl 0) or (1 shl 1) or (1 shl 2) or (1 shl 3) or (1 shl 4)
        )
    }
    var autoStartWithOverlay by remember {
        mutableStateOf(initialSession?.autoStartWithOverlay ?: true)
    }
    val usedColors = remember(titleColors) { titleColors.map { it.colorArgb }.toSet() }
    val initialKey = remember(initialSession) {
        TitleColorHelper.normalizeTitleKey(initialSession?.title.orEmpty())
    }
    var selectedColorArgb by remember {
        mutableStateOf(
            initialSession?.let { titleColorMap[initialKey] }
                ?: TitleColorHelper.pickColorForNewTitle(defaultTitle, usedColors)
        )
    }
    var manuallyPickedColor by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showStopwatchTargetDialog by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val errDate = stringResource(R.string.calendar_date_format_error)
    val errTimeFormat = stringResource(R.string.session_time_format_error)
    val errTimeOrder = stringResource(R.string.session_time_order_error)
    val errWeekdays = stringResource(R.string.calendar_weekdays_error)

    FullTextPreviewHost {
        AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (initialSession == null) R.string.calendar_add_event else R.string.calendar_edit_event
                )
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                TitleFieldWithSuggestionsAndAutofill(
                    title = title,
                    onTitleChange = {
                        title = it
                        validationError = null
                    },
                    label = stringResource(R.string.work_title_label),
                    presets = presets,
                    history = history,
                    titleColorMap = titleColorMap,
                    onApplyAutofill = { match ->
                        title = match.title
                        purpose = match.purpose
                        description = match.description
                        selectedTags.clear()
                        selectedTags.addAll(match.tags)
                        match.colorArgb?.let {
                            selectedColorArgb = it
                            manuallyPickedColor = false
                        }
                    },
                    fieldTestTag = "calendar_title_input",
                )

                TitleColorPickerSection(
                    title = title.ifBlank { defaultTitle },
                    selectedColorArgb = selectedColorArgb,
                    manuallyPickedColor = manuallyPickedColor,
                    titleColors = titleColors,
                    presets = presets,
                    history = history,
                    onSelectColor = {
                        selectedColorArgb = it
                        manuallyPickedColor = true
                    },
                )

                SessionPurposeSelector(
                    selectedPurpose = purpose,
                    onSelect = { purpose = it },
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FilterChip(
                        selected = timingMode == SessionTimingMode.TIMER,
                        onClick = { timingMode = SessionTimingMode.TIMER },
                        label = { Text(stringResource(R.string.mode_timer)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calendar_mode_timer"),
                    )
                    FilterChip(
                        selected = timingMode == SessionTimingMode.STOPWATCH,
                        onClick = { timingMode = SessionTimingMode.STOPWATCH },
                        label = { Text(stringResource(R.string.mode_stopwatch)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calendar_mode_stopwatch"),
                    )
                }

                OutlinedTextField(
                    value = dateText,
                    onValueChange = {
                        dateText = it
                        validationError = null
                    },
                    label = { Text(stringResource(R.string.calendar_date_label)) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = stringResource(R.string.history_date_label),
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_date_input"),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TimeOfDayField(
                        value = startTimeText,
                        onValueChange = {
                            startTimeText = it
                            validationError = null
                        },
                        label = stringResource(R.string.calendar_start_time_label),
                        dialTitle = stringResource(R.string.dial_pick_start_time_title),
                        fieldTestTag = "calendar_start_time_input",
                        dialButtonTestTag = "calendar_start_time_dial_button",
                        clearTestTag = "calendar_start_time_clear",
                        defaultHour = 9,
                        defaultMinute = 0,
                        modifier = Modifier.weight(1f),
                    )
                    TimeOfDayField(
                        value = endTimeText,
                        onValueChange = {
                            endTimeText = it
                            validationError = null
                        },
                        label = stringResource(R.string.calendar_end_time_label),
                        dialTitle = stringResource(R.string.dial_pick_end_time_title),
                        fieldTestTag = "calendar_end_time_input",
                        dialButtonTestTag = "calendar_end_time_dial_button",
                        clearTestTag = "calendar_end_time_clear",
                        defaultHour = 10,
                        defaultMinute = 0,
                        modifier = Modifier.weight(1f),
                    )
                }

                val parsedStart = CalendarScheduleHelper.parseTimeOfDay(startTimeText)
                val parsedEnd = CalendarScheduleHelper.parseTimeOfDay(endTimeText)
                if (parsedStart != null && parsedEnd != null && parsedEnd > parsedStart) {
                    Text(
                        text = stringResource(
                            R.string.calendar_window_duration,
                            formatMinutesShort(parsedEnd - parsedStart),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                if (timingMode == SessionTimingMode.STOPWATCH) {
                    OutlinedButton(
                        onClick = { showStopwatchTargetDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("calendar_stopwatch_target_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (stopwatchAlertMinutes > 0) {
                                stringResource(R.string.stopwatch_target_chip, formatMinutesShort(stopwatchAlertMinutes))
                            } else {
                                stringResource(R.string.stopwatch_no_target)
                            }
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.calendar_repeat_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        ScheduleRepeatType.ONCE to R.string.repeat_once,
                        ScheduleRepeatType.DAILY to R.string.repeat_daily,
                        ScheduleRepeatType.WEEKDAYS to R.string.repeat_weekdays,
                    ).forEach { (type, labelRes) ->
                        FilterChip(
                            selected = repeatType == type,
                            onClick = {
                                repeatType = type
                                validationError = null
                            },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.testTag("calendar_repeat_${type.name.lowercase()}"),
                        )
                    }
                }

                if (repeatType == ScheduleRepeatType.WEEKDAYS) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        WEEKDAY_SHORT_LABELS.forEachIndexed { idx, dayLabel ->
                            val bit = 1 shl idx
                            val checked = (weekdaysMask and bit) != 0
                            FilterChip(
                                selected = checked,
                                onClick = {
                                    weekdaysMask = weekdaysMask xor bit
                                    validationError = null
                                },
                                label = { Text(dayLabel) },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.session_description_label)) },
                    maxLines = 2,
                    trailingIcon = { ClearFieldTrailingIcon(text = description, onClear = { description = "" }) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.calendar_auto_overlay_label),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = autoStartWithOverlay,
                        onCheckedChange = { autoStartWithOverlay = it },
                        modifier = Modifier.testTag("calendar_auto_overlay_switch"),
                    )
                }

                validationError?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val calDate = CalendarScheduleHelper.parseDateKey(dateText)
                    val startMin = CalendarScheduleHelper.parseTimeOfDay(startTimeText)
                    val endMin = CalendarScheduleHelper.parseTimeOfDay(endTimeText)
                    when {
                        calDate == null -> validationError = errDate
                        startMin == null || endMin == null -> validationError = errTimeFormat
                        endMin <= startMin -> validationError = errTimeOrder
                        repeatType == ScheduleRepeatType.WEEKDAYS && weekdaysMask == 0 -> validationError = errWeekdays
                        else -> {
                            val finalTitle = title.trim().ifEmpty { defaultTitle }
                            val entity = ScheduledSessionEntity(
                                id = initialSession?.id ?: 0L,
                                title = finalTitle,
                                description = description.trim(),
                                tags = selectedTags.toList(),
                                purpose = purpose ?: SessionPurpose.PRODUCTIVE,
                                timingMode = timingMode,
                                dateKey = CalendarScheduleHelper.dateKeyFor(calDate.timeInMillis),
                                startMinuteOfDay = startMin,
                                endMinuteOfDay = endMin,
                                stopwatchAlertMinutes = stopwatchAlertMinutes,
                                breakMinutes = initialSession?.breakMinutes ?: 5,
                                breakEnabled = initialSession?.breakEnabled ?: false,
                                repeatType = repeatType,
                                weekdaysMask = weekdaysMask,
                                autoStartWithOverlay = autoStartWithOverlay,
                                isEnabled = initialSession?.isEnabled ?: true,
                                lastTriggeredDateKey = null,
                                createdAt = initialSession?.createdAt ?: System.currentTimeMillis(),
                            )
                            onSave(entity, selectedColorArgb)
                        }
                    }
                },
                modifier = Modifier.testTag("save_calendar_event_button"),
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

    if (showDatePicker) {
        val initialMillis = CalendarScheduleHelper.parseDateKey(dateText)?.timeInMillis ?: System.currentTimeMillis()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateText = CalendarScheduleHelper.dateKeyFor(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.apply))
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

    if (showStopwatchTargetDialog) {
        StopwatchTargetAlertDialog(
            currentMinutes = stopwatchAlertMinutes,
            onDismiss = { showStopwatchTargetDialog = false },
            onSave = { mins ->
                stopwatchAlertMinutes = mins
                showStopwatchTargetDialog = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StopwatchTargetAlertDialog(
    currentMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var noTarget by remember { mutableStateOf(currentMinutes == 0) }
    var durationText by remember {
        mutableStateOf(if (currentMinutes > 0) formatDurationHm(currentMinutes) else formatDurationHm(30))
    }
    val parsedMinutes = parseDurationMinutes(durationText)?.takeIf { it in 1..720 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.stopwatch_target_dialog_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.stopwatch_target_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FilterChip(
                    selected = noTarget,
                    onClick = { noTarget = !noTarget },
                    label = { Text(stringResource(R.string.stopwatch_no_target)) },
                    modifier = Modifier.testTag("stopwatch_no_target_chip"),
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(15, 30, 45, 60, 90, 120).forEach { presetMin ->
                        val active = !noTarget && parsedMinutes == presetMin
                        FilterChip(
                            selected = active,
                            onClick = {
                                noTarget = false
                                durationText = formatDurationHm(presetMin)
                            },
                            label = { Text(formatMinutesShort(presetMin)) },
                            modifier = Modifier.testTag("stopwatch_preset_$presetMin"),
                        )
                    }
                }

                DurationHmField(
                    value = durationText,
                    onValueChange = {
                        noTarget = false
                        durationText = it
                    },
                    label = stringResource(R.string.stopwatch_target_dialog_title),
                    dialTitle = stringResource(R.string.dial_pick_duration_title),
                    minMinutes = 1,
                    maxMinutes = 720,
                    enabled = !noTarget,
                    isError = !noTarget && parsedMinutes == null,
                    fieldTestTag = "stopwatch_duration_hm_input",
                    dialButtonTestTag = "stopwatch_duration_dial_button",
                    clearTestTag = "stopwatch_duration_clear",
                )
            }
        },
        confirmButton = {
            Button(
                enabled = noTarget || parsedMinutes != null,
                onClick = {
                    val result = if (noTarget) {
                        0
                    } else {
                        (parsedMinutes ?: 0).coerceIn(0, 720)
                    }
                    onSave(result)
                },
                modifier = Modifier.testTag("save_stopwatch_target_button"),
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

private fun formatDisplayDate(dateKey: String): String {
    val cal = CalendarScheduleHelper.parseDateKey(dateKey) ?: return dateKey
    return SimpleDateFormat("d MMMM", Locale.getDefault()).format(cal.time)
}

private fun formatMinutesShort(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return when {
        h > 0 && m > 0 -> "${h}ч ${m}м"
        h > 0 -> "${h}ч"
        else -> "${m}м"
    }
}

private fun formatWeekdaysMask(mask: Int): String {
    if (mask == CalendarScheduleHelper.ALL_WEEKDAYS_MASK) return "Пн–Вс"
    return WEEKDAY_SHORT_LABELS.filterIndexed { idx, _ -> (mask and (1 shl idx)) != 0 }
        .joinToString(", ")
        .ifEmpty { "—" }
}
