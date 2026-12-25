package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TitleColorEntity
import com.example.data.model.SessionPurpose
import com.example.data.model.TitleAutofillTemplate
import com.example.data.model.TitleColorHelper
import com.example.data.model.TypicalActivityProfile
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WorkIndigo
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

@Composable
fun ClearFieldTrailingIcon(
    text: String,
    onClear: () -> Unit,
    testTag: String? = null,
) {
    if (text.isNotEmpty()) {
        IconButton(
            onClick = onClear,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_clear_field),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun SessionPurposeSelector(
    selectedPurpose: SessionPurpose?,
    onSelect: (SessionPurpose) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.purpose_section_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (selectedPurpose == null) {
                Text(
                    text = stringResource(R.string.purpose_selection_required),
                    style = MaterialTheme.typography.labelSmall,
                    color = AlertCoral,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            PurposeChoiceCard(
                title = stringResource(R.string.purpose_productive),
                subtitle = stringResource(R.string.purpose_productive_hint),
                fullDescription = stringResource(R.string.purpose_productive_full_desc),
                icon = Icons.Rounded.Bolt,
                accent = WorkIndigo,
                selected = selectedPurpose == SessionPurpose.PRODUCTIVE,
                unansweredWarning = selectedPurpose == null,
                onClick = { onSelect(SessionPurpose.PRODUCTIVE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("purpose_choice_productive"),
            )
            PurposeChoiceCard(
                title = stringResource(R.string.purpose_restful),
                subtitle = stringResource(R.string.purpose_restful_hint),
                fullDescription = stringResource(R.string.purpose_restful_full_desc),
                icon = Icons.Rounded.SelfImprovement,
                accent = BreakEmerald,
                selected = selectedPurpose == SessionPurpose.RESTFUL,
                unansweredWarning = selectedPurpose == null,
                onClick = { onSelect(SessionPurpose.RESTFUL) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("purpose_choice_restful"),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PurposeChoiceCard(
    title: String,
    subtitle: String,
    fullDescription: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    selected: Boolean,
    unansweredWarning: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val triggerPreview = rememberFullTextPreviewTrigger()
    val bgColor = when {
        selected -> accent.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when {
        selected -> accent
        unansweredWarning -> AlertCoral.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { triggerPreview(title, fullDescription, accent) },
            )
            .minimumInteractiveComponentSize(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SessionPurposeBadge(
    purpose: SessionPurpose,
    compact: Boolean = false,
    enableLongPressPreview: Boolean = true,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val isProductive = purpose == SessionPurpose.PRODUCTIVE
    val color = if (isProductive) WorkIndigo else BreakEmerald
    val icon = if (isProductive) Icons.Rounded.Bolt else Icons.Rounded.SelfImprovement
    val label = stringResource(if (isProductive) R.string.purpose_productive else R.string.purpose_restful)
    val fullDescription = stringResource(
        if (isProductive) R.string.purpose_productive_full_desc else R.string.purpose_restful_full_desc
    )
    val interactionModifier = when {
        enableLongPressPreview -> {
            val triggerPreview = rememberFullTextPreviewTrigger()
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .combinedClickable(
                    onClick = { onClick?.invoke() },
                    onLongClick = { triggerPreview(label, fullDescription, color) },
                )
        }
        onClick != null -> Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
        else -> Modifier
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.15f),
        modifier = modifier.then(interactionModifier),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                horizontal = if (compact) 5.dp else 7.dp,
                vertical = if (compact) 2.dp else 3.dp,
            ),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(if (compact) 11.dp else 13.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
            )
        }
    }
}

fun resolveSessionDisplayColor(
    title: String,
    isWork: Boolean,
    titleColorMap: Map<String, Long>,
): Color {
    if (!isWork) return BreakEmerald
    val key = TitleColorHelper.normalizeTitleKey(title)
    val argb = titleColorMap[key]
    return if (argb != null) Color(argb) else WorkIndigo
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TitleFieldWithSuggestionsAndAutofill(
    title: String,
    onTitleChange: (String) -> Unit,
    label: String,
    presets: List<PresetEntity>,
    history: List<SessionHistoryEntity>,
    titleColorMap: Map<String, Long>,
    excludedPresetId: Long? = null,
    excludedHistoryId: Long? = null,
    suppressAutofillPrompt: Boolean = false,
    onApplyAutofill: (TitleAutofillTemplate) -> Unit,
    fieldTestTag: String = "title_input_field",
    modifier: Modifier = Modifier,
) {
    val suggestions = remember(title, presets, history) {
        TitleColorHelper.buildTitleSuggestions(
            presets = presets,
            history = history,
            query = title,
            limit = 8,
        ).filterNot { it.equals(TitleColorHelper.cleanDisplayTitle(title), ignoreCase = true) }
    }

    val exactMatch = remember(title, presets, history, titleColorMap, excludedPresetId, excludedHistoryId) {
        TitleColorHelper.findExactTitleMatch(
            rawTitle = title,
            presets = presets,
            history = history,
            titleColors = titleColorMap,
            excludedPresetId = excludedPresetId,
            excludedHistoryId = excludedHistoryId,
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            label = { Text(label) },
            singleLine = true,
            trailingIcon = {
                ClearFieldTrailingIcon(
                    text = title,
                    onClear = { onTitleChange("") },
                    testTag = "${fieldTestTag}_clear",
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(fieldTestTag),
        )

        if (suggestions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.title_suggestions_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(suggestions, key = { it }) { suggested ->
                        val chipColor = resolveSessionDisplayColor(suggested, isWork = true, titleColorMap = titleColorMap)
                        val triggerPreview = rememberFullTextPreviewTrigger()
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.38f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = { onTitleChange(suggested) },
                                    onLongClick = { triggerPreview(suggested, suggested, chipColor) },
                                )
                                .minimumInteractiveComponentSize()
                                .testTag("title_suggestion_$suggested"),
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
                                        .background(chipColor),
                                )
                                Text(
                                    text = suggested,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 160.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = exactMatch != null && !suppressAutofillPrompt) {
            exactMatch?.let { match ->
                val accent = Color(match.colorArgb ?: TitleColorHelper.PALETTE.first())
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("title_autofill_banner"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.title_autofill_found, match.title, match.workMinutes),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { onApplyAutofill(match) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("title_autofill_button"),
                        ) {
                            Text(stringResource(R.string.title_autofill_action))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TitleColorPickerSection(
    title: String,
    selectedColorArgb: Long,
    manuallyPickedColor: Boolean,
    titleColors: List<TitleColorEntity>,
    presets: List<PresetEntity>,
    history: List<SessionHistoryEntity>,
    excludedPresetId: Long? = null,
    excludedHistoryId: Long? = null,
    onSelectColor: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var rerollCounter by remember { mutableIntStateOf(0) }

    val conflict = remember(
        title,
        selectedColorArgb,
        titleColors,
        presets,
        history,
        excludedPresetId,
        excludedHistoryId,
        rerollCounter,
    ) {
        TitleColorHelper.evaluateColorConflict(
            rawTitle = title,
            candidateColorArgb = selectedColorArgb,
            titleColors = titleColors,
            presets = presets,
            history = history,
            excludedPresetId = excludedPresetId,
            excludedHistoryId = excludedHistoryId,
            random = Random(System.nanoTime() + rerollCounter),
        )
    }

    val showConflictCard = conflict.hasNotice(
        selectedColorArgb = selectedColorArgb,
        manuallyEditedColor = manuallyPickedColor,
    )
    val selectColorCd = stringResource(R.string.cd_select_color)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.title_color_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(selectedColorArgb))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape),
            )
        }

        Text(
            text = stringResource(R.string.title_color_shared_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            TitleColorHelper.PALETTE.forEachIndexed { index, argb ->
                val isSelected = argb == selectedColorArgb
                val swatchColor = Color(argb)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { onSelectColor(argb) }
                        .semantics { contentDescription = "$selectColorCd ${index + 1}" }
                        .testTag("color_swatch_${argb.toString(16)}"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                },
                                shape = CircleShape,
                            ),
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showConflictCard) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AlertCoral.copy(alpha = 0.13f),
                border = BorderStroke(1.dp, AlertCoral.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("color_conflict_notice"),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = AlertCoral,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            conflict.usedByOtherTitle?.let { holder ->
                                Text(
                                    text = stringResource(R.string.title_color_conflict_used, holder),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (conflict.sharedTitleExists && manuallyPickedColor && selectedColorArgb != conflict.currentAssignedColorForTitle) {
                                Text(
                                    text = stringResource(
                                        R.string.title_color_conflict_shared,
                                        TitleColorHelper.cleanDisplayTitle(title),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.title_color_pick_three),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            conflict.freeColorSuggestions.forEachIndexed { idx, freeArgb ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable { onSelectColor(freeArgb) }
                                        .semantics { contentDescription = "$selectColorCd free ${idx + 1}" }
                                        .testTag("free_color_suggestion_$idx"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color(freeArgb))
                                            .border(
                                                1.5.dp,
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                                CircleShape,
                                            ),
                                    )
                                }
                            }
                            IconButton(
                                onClick = { rerollCounter++ },
                                modifier = Modifier.testTag("reroll_free_colors_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh_free_colors),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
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
fun ActivityScheduleTimeDialog(
    profile: TypicalActivityProfile,
    defaultSnoozeMinutes: Int,
    onDismiss: () -> Unit,
    onSaveTime: (hour: Int, minute: Int) -> Unit,
    onSnooze: ((minutes: Int) -> Unit)? = null,
    onClearSchedule: (() -> Unit)? = null,
) {
    val defaultCal = remember(profile.normalizedTitle) { Calendar.getInstance() }
    var hour by remember(profile.normalizedTitle) {
        mutableIntStateOf(profile.suggestedHour ?: defaultCal.get(Calendar.HOUR_OF_DAY))
    }
    var minute by remember(profile.normalizedTitle) {
        mutableIntStateOf(
            if (profile.suggestedHour != null) profile.suggestedMinute
            else ((defaultCal.get(Calendar.MINUTE) / 5) * 5) % 60
        )
    }
    var customSnoozeMinutes by remember(defaultSnoozeMinutes) {
        mutableIntStateOf(defaultSnoozeMinutes.coerceIn(5, 240))
    }

    FullTextPreviewHost {
        val scheduleTitle = stringResource(R.string.activity_schedule_dialog_title, profile.displayTitle)
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.longPressTextPreview(
                        title = profile.displayTitle,
                        body = scheduleTitle,
                        accentColor = WorkIndigo,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = WorkIndigo,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = scheduleTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.activity_schedule_time_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledTonalIconButton(
                            onClick = { hour = (hour + 1) % 24 },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                        }
                        Text(
                            text = String.format(Locale.US, "%02d", hour),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                        FilledTonalIconButton(
                            onClick = { hour = (hour + 23) % 24 },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = null)
                        }
                    }

                    Text(
                        text = ":",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledTonalIconButton(
                            onClick = { minute = (minute + 5) % 60 },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                        }
                        Text(
                            text = String.format(Locale.US, "%02d", minute),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                        FilledTonalIconButton(
                            onClick = { minute = (minute + 55) % 60 },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = null)
                        }
                    }
                }

                if (onSnooze != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.activity_snooze_custom_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(15, 30, 60, 120).forEach { presetMin ->
                                    FilterChip(
                                        selected = customSnoozeMinutes == presetMin,
                                        onClick = { customSnoozeMinutes = presetMin },
                                        label = { Text(stringResource(R.string.minutes_short, presetMin)) },
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    onSnooze(customSnoozeMinutes)
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("activity_custom_snooze_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Snooze,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.activity_snooze_for, customSnoozeMinutes))
                            }
                        }
                    }
                }

                if (onClearSchedule != null && profile.isUserConfiguredTime) {
                    TextButton(
                        onClick = {
                            onClearSchedule()
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = AlertCoral),
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(stringResource(R.string.activity_clear_schedule))
                    }
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = {
                    onSaveTime(hour, minute)
                    onDismiss()
                },
                modifier = Modifier.testTag("save_activity_schedule_button"),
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
