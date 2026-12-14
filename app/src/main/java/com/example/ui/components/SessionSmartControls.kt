package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TitleColorEntity
import com.example.data.model.TitleAutofillTemplate
import com.example.data.model.TitleColorHelper
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.WorkIndigo
import kotlin.random.Random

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
                        SuggestionChip(
                            onClick = { onTitleChange(suggested) },
                            icon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(chipColor),
                                )
                            },
                            label = {
                                Text(
                                    text = suggested,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 160.dp),
                                )
                            },
                            modifier = Modifier.testTag("title_suggestion_$suggested"),
                        )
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
