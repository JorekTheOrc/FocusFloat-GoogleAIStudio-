package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DailyGoalItemEntity
import com.example.data.model.DailyFocusGoalHelper
import com.example.data.model.DailyFocusGoalProgress
import com.example.data.model.DailyGoalTaskCandidate
import com.example.data.model.DailyGoalTaskProgress
import com.example.data.model.TitleColorHelper
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WorkIndigo

@Composable
fun DailyFocusGoalCard(
    progress: DailyFocusGoalProgress,
    titleColorMap: Map<String, Long> = emptyMap(),
    onConfigureClick: () -> Unit,
    onTaskClick: (DailyGoalTaskProgress) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isLive = progress.activeWorkSeconds > 0
    val accentColor by animateColorAsState(
        targetValue = if (progress.isGoalReached) BreakEmerald else WorkIndigo,
        animationSpec = tween(250),
        label = "dailyGoalAccent",
    )
    val animatedFraction by animateFloatAsState(
        targetValue = progress.progressFraction,
        animationSpec = tween(280),
        label = "dailyGoalFraction",
    )

    val containerColor = if (progress.isGoalReached) {
        BreakEmerald.copy(alpha = 0.11f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
    }
    val borderColor = if (progress.isGoalReached) {
        BreakEmerald.copy(alpha = 0.50f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }

    val totalText = formatGoalDuration(
        totalSeconds = progress.totalFocusSeconds,
        showSeconds = isLive,
    )
    val targetText = formatGoalDuration(
        totalSeconds = progress.targetSeconds,
        showSeconds = false,
    )
    val statusText = when {
        progress.isGoalReached && progress.bonusSeconds >= 60 -> {
            val bonusText = formatGoalDuration(progress.bonusSeconds, showSeconds = false)
            "${stringResource(R.string.daily_goal_reached_badge)} • ${stringResource(R.string.daily_goal_bonus, bonusText)}"
        }
        progress.isGoalReached -> stringResource(R.string.daily_goal_reached_badge)
        else -> stringResource(
            R.string.daily_goal_remaining,
            formatGoalDuration(progress.remainingSeconds, showSeconds = false),
        )
    }

    val dailyGoalTitle = stringResource(R.string.daily_goal_title)
    val a11yDescription = "$dailyGoalTitle: $totalText / $targetText (${progress.percentComplete}%)"
    val cardPreviewBody = buildString {
        append(statusText)
        append("\n")
        append("$totalText / $targetText (${progress.percentComplete}%)")
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .longPressTextPreview(
                title = dailyGoalTitle,
                body = cardPreviewBody,
                accentColor = accentColor,
                onClick = onConfigureClick,
            )
            .minimumInteractiveComponentSize()
            .semantics { contentDescription = a11yDescription }
            .testTag("daily_focus_goal_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.16f),
                        modifier = Modifier.size(28.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (progress.isGoalReached) Icons.Rounded.CheckCircle else Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.daily_goal_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (progress.isMultiTaskPlan && progress.totalTaskCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = accentColor.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.daily_goal_tasks_ratio,
                                            progress.completedTaskCount,
                                            progress.totalTaskCount,
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentColor,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                            if (isLive) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = WorkIndigo.copy(alpha = 0.15f),
                                ) {
                                    Text(
                                        text = stringResource(R.string.daily_goal_live_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WorkIndigo,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (progress.isGoalReached) BreakEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (progress.isGoalReached) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "$totalText / $targetText",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.16f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "${progress.percentComplete}%",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                            )
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = accentColor.copy(alpha = 0.8f),
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }
            }

            // Smooth progress track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                if (animatedFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedFraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                }
            }

            // Compact multi-task chips when configured
            if (progress.isMultiTaskPlan && progress.tasks.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_goal_tasks_row"),
                ) {
                    items(progress.tasks, key = { "${it.id}_${it.normalizedTitle}" }) { task ->
                        val chipColor = titleColorMap[task.normalizedTitle]?.let { Color(it) }
                            ?: if (task.isCompleted) BreakEmerald else WorkIndigo
                        DailyGoalTaskChip(
                            task = task,
                            accentColor = chipColor,
                            onClick = { onTaskClick(task) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DailyGoalTaskChip(
    task: DailyGoalTaskProgress,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val earnedMinutes = (task.earnedSeconds / 60).coerceAtLeast(0)
    val triggerPreview = rememberFullTextPreviewTrigger()
    val bgColor = when {
        task.isCompleted -> BreakEmerald.copy(alpha = 0.14f)
        task.isLiveActive -> accentColor.copy(alpha = 0.15f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when {
        task.isCompleted -> BreakEmerald.copy(alpha = 0.55f)
        task.isLiveActive -> accentColor.copy(alpha = 0.70f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    triggerPreview(
                        task.displayTitle,
                        "${task.displayTitle}\n$earnedMinutes / ${task.targetMinutes}m",
                        accentColor,
                    )
                },
            )
            .minimumInteractiveComponentSize()
            .testTag("daily_goal_task_chip_${task.normalizedTitle}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        ) {
            if (task.isCompleted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = BreakEmerald,
                    modifier = Modifier.size(13.dp),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
            }

            Text(
                text = task.displayTitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (task.isLiveActive) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 120.dp),
            )

            Text(
                text = "$earnedMinutes/${task.targetMinutes}m",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = if (task.isCompleted) BreakEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Immutable
private data class DraftGoalTask(
    val localKey: String,
    val normalizedTitle: String,
    val displayTitle: String,
    val minutesText: String,
    val presetId: Long? = null,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun DailyFocusGoalConfigDialog(
    currentTargetMinutes: Int,
    currentTotalSeconds: Int? = null,
    currentGoalItems: List<DailyGoalItemEntity> = emptyList(),
    productiveCandidates: List<DailyGoalTaskCandidate> = emptyList(),
    titleColorMap: Map<String, Long> = emptyMap(),
    onDismiss: () -> Unit,
    onSaveMinutes: (Int) -> Unit,
    onSavePlan: (List<DailyGoalItemEntity>) -> Unit = {},
) {
    val draftTasks = remember(currentGoalItems) {
        mutableStateListOf<DraftGoalTask>().apply {
            currentGoalItems.forEachIndexed { index, item ->
                add(
                    DraftGoalTask(
                        localKey = "${item.normalizedTitle}_$index",
                        normalizedTitle = item.normalizedTitle,
                        displayTitle = item.displayTitle,
                        minutesText = formatDurationHm(item.targetMinutes),
                        presetId = item.presetId,
                    )
                )
            }
        }
    }

    var customTitle by remember { mutableStateOf("") }
    var customDurationText by remember { mutableStateOf(formatDurationHm(30)) }

    var scalarDurationText by remember(currentTargetMinutes) {
        mutableStateOf(formatDurationHm(currentTargetMinutes))
    }

    val totalScalarMinutes = parseDurationMinutes(scalarDurationText) ?: 0
    val isScalarValid = totalScalarMinutes in DailyFocusGoalHelper.MIN_GOAL_MINUTES..DailyFocusGoalHelper.MAX_GOAL_MINUTES

    val hasTasks = draftTasks.isNotEmpty()
    val parsedTaskMinutesList = draftTasks.map { parseDurationMinutes(it.minutesText) }
    val allTasksValid = parsedTaskMinutesList.all {
        it != null && it in 1..DailyFocusGoalHelper.MAX_GOAL_MINUTES
    }
    val planTotalMinutes = parsedTaskMinutesList.sumOf { (it ?: 0).coerceAtLeast(0) }
    val isSaveEnabled = if (hasTasks) allTasksValid else isScalarValid

    val activeTaskKeys = draftTasks.map { it.normalizedTitle }.toSet()

    fun addOrSelectTask(displayTitle: String, targetMin: Int, presetId: Long? = null) {
        val cleaned = TitleColorHelper.cleanDisplayTitle(displayTitle)
        val normalized = TitleColorHelper.normalizeTitleKey(cleaned)
        if (normalized.isEmpty()) return
        val safeMin = targetMin.coerceIn(1, DailyFocusGoalHelper.MAX_GOAL_MINUTES)
        val existingIdx = draftTasks.indexOfFirst { it.normalizedTitle == normalized }
        if (existingIdx >= 0) {
            draftTasks.removeAt(existingIdx)
        } else {
            draftTasks.add(
                DraftGoalTask(
                    localKey = "${normalized}_${System.nanoTime()}",
                    normalizedTitle = normalized,
                    displayTitle = cleaned,
                    minutesText = formatDurationHm(safeMin),
                    presetId = presetId,
                )
            )
        }
    }

    FullTextPreviewHost {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.daily_goal_dialog_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = stringResource(R.string.daily_goal_start_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // 1. Active planned tasks list (empty until user explicitly taps to add)
                if (draftTasks.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        draftTasks.forEachIndexed { idx, draft ->
                            val taskMinutes = parseDurationMinutes(draft.minutesText)
                            val taskMinInvalid = taskMinutes == null || taskMinutes !in 1..DailyFocusGoalHelper.MAX_GOAL_MINUTES
                            val dotColor = titleColorMap[draft.normalizedTitle]?.let { Color(it) } ?: WorkIndigo

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (taskMinInvalid) AlertCoral else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("goal_plan_item_${draft.normalizedTitle}"),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(dotColor),
                                        )
                                        Text(
                                            text = draft.displayTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .longPressTextPreview(
                                                    title = draft.displayTitle,
                                                    body = "${draft.displayTitle} • ${draft.minutesText}",
                                                    accentColor = dotColor,
                                                ),
                                        )
                                        IconButton(
                                            onClick = { draftTasks.removeAt(idx) },
                                            modifier = Modifier.testTag("goal_plan_remove_${draft.normalizedTitle}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_remove_goal_task),
                                                tint = AlertCoral,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    DurationHmField(
                                        value = draft.minutesText,
                                        onValueChange = { updated ->
                                            draftTasks[idx] = draft.copy(minutesText = updated)
                                        },
                                        label = stringResource(R.string.daily_goal_task_min_label),
                                        dialTitle = draft.displayTitle,
                                        minMinutes = 1,
                                        maxMinutes = DailyFocusGoalHelper.MAX_GOAL_MINUTES,
                                        isError = taskMinInvalid,
                                        fieldTestTag = "goal_plan_min_input_${draft.normalizedTitle}",
                                        dialButtonTestTag = "goal_plan_dial_${draft.normalizedTitle}",
                                    )
                                }
                            }
                        }

                        if (!allTasksValid) {
                            Text(
                                text = stringResource(R.string.daily_goal_task_validation_error),
                                style = MaterialTheme.typography.bodySmall,
                                color = AlertCoral,
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val totalDurationText = formatGoalDuration(planTotalMinutes * 60, showSeconds = false)
                                Text(
                                    text = stringResource(R.string.daily_goal_plan_total_label, totalDurationText, draftTasks.size),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WorkIndigo,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { draftTasks.clear() },
                                    colors = ButtonDefaults.textButtonColors(contentColor = AlertCoral),
                                    modifier = Modifier.testTag("clear_goal_plan_button"),
                                ) {
                                    Text(stringResource(R.string.daily_goal_clear_plan_btn))
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daily_goal_empty_state"),
                    ) {
                        Text(
                            text = stringResource(R.string.daily_goal_clear_all_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                HorizontalDivider()

                // 2. Quick-pick from useful presets & history
                Text(
                    text = stringResource(R.string.daily_goal_add_from_useful),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                if (productiveCandidates.isEmpty()) {
                    Text(
                        text = stringResource(R.string.daily_goal_no_useful_candidates),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        productiveCandidates.forEach { candidate ->
                            val isSelected = candidate.normalizedTitle in activeTaskKeys
                            val dotColor = candidate.colorArgb?.let { Color(it) } ?: WorkIndigo
                            val triggerPreview = rememberFullTextPreviewTrigger()
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) {
                                    dotColor.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) dotColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.38f),
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .combinedClickable(
                                        onClick = {
                                            addOrSelectTask(
                                                displayTitle = candidate.displayTitle,
                                                targetMin = candidate.suggestedMinutes,
                                                presetId = candidate.presetId,
                                            )
                                        },
                                        onLongClick = {
                                            triggerPreview(
                                                candidate.displayTitle,
                                                "${candidate.displayTitle} • ${candidate.suggestedMinutes}m",
                                                dotColor,
                                            )
                                        },
                                    )
                                    .minimumInteractiveComponentSize()
                                    .testTag("goal_candidate_${candidate.normalizedTitle}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = dotColor,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(dotColor),
                                        )
                                    }
                                    Text(
                                        text = "${candidate.displayTitle} • ${candidate.suggestedMinutes}m",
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
                }

                // 3. Add a custom useful task manually
                val customParsedMin = parseDurationMinutes(customDurationText)
                val canAddCustom = TitleColorHelper.cleanDisplayTitle(customTitle).isNotEmpty() &&
                    customParsedMin != null &&
                    customParsedMin in 1..DailyFocusGoalHelper.MAX_GOAL_MINUTES

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text(stringResource(R.string.daily_goal_custom_task_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goal_custom_task_title_input"),
                    )
                    DurationHmField(
                        value = customDurationText,
                        onValueChange = { customDurationText = it },
                        label = stringResource(R.string.daily_goal_task_min_label),
                        dialTitle = stringResource(R.string.daily_goal_custom_task_label),
                        minMinutes = 1,
                        maxMinutes = DailyFocusGoalHelper.MAX_GOAL_MINUTES,
                        isError = customDurationText.isNotBlank() &&
                            (customParsedMin == null || customParsedMin !in 1..DailyFocusGoalHelper.MAX_GOAL_MINUTES),
                        fieldTestTag = "goal_custom_task_minutes_input",
                        dialButtonTestTag = "goal_custom_task_dial_button",
                        clearTestTag = "goal_custom_task_minutes_clear",
                    )
                    FilledTonalButton(
                        enabled = canAddCustom,
                        onClick = {
                            val mins = customParsedMin ?: return@FilledTonalButton
                            val key = TitleColorHelper.normalizeTitleKey(customTitle)
                            val existingIdx = draftTasks.indexOfFirst { it.normalizedTitle == key }
                            if (existingIdx >= 0) {
                                draftTasks[existingIdx] = draftTasks[existingIdx].copy(minutesText = formatDurationHm(mins))
                            } else {
                                addOrSelectTask(displayTitle = customTitle, targetMin = mins)
                            }
                            customTitle = ""
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goal_add_custom_task_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.session_tag_add))
                    }
                }

                // 4. Scalar daily goal fallback when list is empty
                if (draftTasks.isEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = stringResource(R.string.daily_goal_fallback_section),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DailyFocusGoalHelper.PRESET_MINUTES.forEach { presetMin ->
                            FilterChip(
                                selected = isScalarValid && totalScalarMinutes == presetMin,
                                onClick = {
                                    scalarDurationText = formatDurationHm(presetMin)
                                },
                                label = {
                                    Text(formatGoalDuration(presetMin * 60, showSeconds = false))
                                },
                                modifier = Modifier.testTag("goal_preset_$presetMin"),
                            )
                        }
                    }

                    DurationHmField(
                        value = scalarDurationText,
                        onValueChange = { scalarDurationText = it },
                        label = stringResource(R.string.daily_goal_title),
                        dialTitle = stringResource(R.string.daily_goal_title),
                        minMinutes = DailyFocusGoalHelper.MIN_GOAL_MINUTES,
                        maxMinutes = DailyFocusGoalHelper.MAX_GOAL_MINUTES,
                        isError = !isScalarValid,
                        fieldTestTag = "goal_duration_hm_input",
                        dialButtonTestTag = "goal_duration_dial_button",
                        clearTestTag = "clear_goal_duration_button",
                    )

                    if (!isScalarValid) {
                        Text(
                            text = stringResource(R.string.daily_goal_validation_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = AlertCoral,
                        )
                    } else if (currentTotalSeconds != null) {
                        val previewTargetSec = totalScalarMinutes.coerceIn(
                            DailyFocusGoalHelper.MIN_GOAL_MINUTES,
                            DailyFocusGoalHelper.MAX_GOAL_MINUTES,
                        ) * 60
                        val targetPreview = formatGoalDuration(totalScalarMinutes * 60, showSeconds = false)
                        val previewPercent = if (previewTargetSec <= 0) 0 else ((currentTotalSeconds * 100L) / previewTargetSec).toInt()
                        val todayPreview = formatGoalDuration(currentTotalSeconds, showSeconds = false)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.daily_goal_selected_preview,
                                    targetPreview,
                                    todayPreview,
                                    previewPercent,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val builtPlan = draftTasks.mapIndexedNotNull { index, draft ->
                        val parsed = parseDurationMinutes(draft.minutesText)
                            ?.coerceIn(1, DailyFocusGoalHelper.MAX_GOAL_MINUTES)
                            ?: return@mapIndexedNotNull null
                        DailyGoalItemEntity(
                            normalizedTitle = draft.normalizedTitle,
                            displayTitle = draft.displayTitle,
                            targetMinutes = parsed,
                            presetId = draft.presetId,
                            sortOrder = index,
                        )
                    }
                    onSavePlan(builtPlan)
                    if (builtPlan.isEmpty() && isScalarValid) {
                        onSaveMinutes(totalScalarMinutes)
                    }
                    onDismiss()
                },
                enabled = isSaveEnabled,
                modifier = Modifier.testTag("save_daily_goal_button"),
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
}

@Composable
fun formatGoalDuration(
    totalSeconds: Int,
    showSeconds: Boolean = false,
): String {
    val safeSec = totalSeconds.coerceAtLeast(0)
    val hours = safeSec / 3600
    val minutes = (safeSec % 3600) / 60
    val seconds = safeSec % 60
    return if (showSeconds) {
        if (hours > 0) {
            stringResource(R.string.daily_goal_duration_hms, hours, minutes, seconds)
        } else {
            stringResource(R.string.daily_goal_duration_ms, minutes, seconds)
        }
    } else {
        when {
            hours > 0 && minutes > 0 -> stringResource(R.string.daily_goal_duration_hm, hours, minutes)
            hours > 0 -> stringResource(R.string.daily_goal_duration_h, hours)
            else -> stringResource(R.string.daily_goal_duration_m, minutes)
        }
    }
}

@Composable
fun DailyGoalCandidateCarousel(
    candidates: List<DailyGoalTaskCandidate>,
    selectedGoalItems: List<DailyGoalItemEntity>,
    titleColorMap: Map<String, Long>,
    onToggleCandidate: (DailyGoalTaskCandidate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedKeys = remember(selectedGoalItems) {
        selectedGoalItems.map { it.normalizedTitle.ifBlank { TitleColorHelper.normalizeTitleKey(it.displayTitle) } }.toSet()
    }
    var rawIndex by rememberSaveable { mutableIntStateOf(0) }
    var slideDirection by remember { mutableIntStateOf(1) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_goal_candidate_carousel"),
    ) {
        if (candidates.isEmpty()) {
            Text(
                text = stringResource(R.string.goal_carousel_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            )
        } else {
            val size = candidates.size
            val safeIndex = ((rawIndex % size) + size) % size
            val prevCd = stringResource(R.string.cd_goal_carousel_prev)
            val nextCd = stringResource(R.string.cd_goal_carousel_next)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
            ) {
                IconButton(
                    onClick = {
                        slideDirection = -1
                        rawIndex = (safeIndex - 1 + size) % size
                    },
                    enabled = size > 1,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("goal_carousel_prev")
                        .semantics { contentDescription = prevCd },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = if (size > 1) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(24.dp),
                    )
                }

                AnimatedContent(
                    targetState = safeIndex,
                    transitionSpec = {
                        val offsetFactor = if (slideDirection >= 0) 1 else -1
                        (slideInHorizontally(tween(180)) { width -> offsetFactor * width / 4 } + fadeIn(tween(180)))
                            .togetherWith(
                                slideOutHorizontally(tween(180)) { width -> -offsetFactor * width / 4 } + fadeOut(tween(140))
                            )
                    },
                    label = "goalCarouselCandidate",
                    modifier = Modifier.weight(1f),
                ) { index ->
                    val candidate = candidates[index.coerceIn(0, candidates.lastIndex)]
                    val isAdded = candidate.normalizedTitle in selectedKeys
                    val dotColor = Color(
                        candidate.colorArgb
                            ?: titleColorMap[candidate.normalizedTitle]
                            ?: TitleColorHelper.pickColorForNewTitle(candidate.displayTitle, emptySet()),
                    )
                    val accent = if (isAdded) BreakEmerald else WorkIndigo
                    val durationText = formatGoalDuration(candidate.suggestedMinutes * 60, showSeconds = false)
                    val statusHint = if (isAdded) {
                        stringResource(R.string.goal_carousel_added_hint)
                    } else {
                        stringResource(R.string.goal_carousel_tap_to_add)
                    }

                    Surface(
                        onClick = { onToggleCandidate(candidate) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isAdded) {
                            BreakEmerald.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
                        },
                        border = BorderStroke(
                            width = if (isAdded) 1.dp else 0.7.dp,
                            color = if (isAdded) BreakEmerald.copy(alpha = 0.52f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("goal_carousel_item"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = candidate.displayTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Text(
                                        text = durationText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                Text(
                                    text = "$statusHint • ${index + 1}/$size",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isAdded) BreakEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = if (isAdded) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                                contentDescription = statusHint,
                                tint = accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                IconButton(
                    onClick = {
                        slideDirection = 1
                        rawIndex = (safeIndex + 1) % size
                    },
                    enabled = size > 1,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("goal_carousel_next")
                        .semantics { contentDescription = nextCd },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = if (size > 1) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

