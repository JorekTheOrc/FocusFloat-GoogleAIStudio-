package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PresetEntity
import com.example.data.local.TagHistoryEntity
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.WorkIndigo

@Composable
fun PresetsScreen(
    presets: List<PresetEntity>,
    tagHistory: List<TagHistoryEntity>,
    onStartPreset: (PresetEntity) -> Unit,
    onSavePreset: (PresetEntity) -> Unit,
    onTogglePin: (PresetEntity) -> Unit,
    onDeletePreset: (Long) -> Unit,
    onRenameTagEverywhere: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingPreset by remember { mutableStateOf<PresetEntity?>(null) }
    var isCreating by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { isCreating = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.add_preset)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_preset_fab"),
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val columns = if (maxWidth >= 600.dp) 2 else 1
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 920.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.presets_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = stringResource(R.string.presets_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))

                if (presets.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.presets_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.presets_empty_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(presets, key = { it.id }) { preset ->
                            PresetManagementCard(
                                preset = preset,
                                onStart = { onStartPreset(preset) },
                                onTogglePin = { onTogglePin(preset) },
                                onEdit = { editingPreset = preset },
                                onDelete = { onDeletePreset(preset.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (isCreating || editingPreset != null) {
        val defaultBreakTitle = stringResource(R.string.default_break_title)
        PresetEditorDialog(
            initial = editingPreset ?: PresetEntity(
                title = "",
                workMinutes = 25,
                breakMinutes = 5,
                breakTitle = defaultBreakTitle,
            ),
            isEditing = editingPreset != null,
            tagHistory = tagHistory,
            onRenameTagEverywhere = onRenameTagEverywhere,
            onDismiss = {
                isCreating = false
                editingPreset = null
            },
            onSave = { saved ->
                onSavePreset(saved)
                isCreating = false
                editingPreset = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetManagementCard(
    preset: PresetEntity,
    onStart: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val total = (preset.workMinutes + preset.breakMinutes).coerceAtLeast(1)
    val workFraction = (preset.workMinutes.toFloat() / total).coerceIn(0.15f, 0.90f)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (preset.isPinned) WorkIndigo.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("preset_card_${preset.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = preset.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (preset.isPinned) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = WorkIndigo.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = stringResource(R.string.quick_preset_pinned),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WorkIndigo,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "${stringResource(R.string.phase_break)}: ${preset.breakTitle}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row {
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.testTag("pin_preset_${preset.id}"),
                    ) {
                        Icon(
                            imageVector = if (preset.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (preset.isPinned) {
                                stringResource(R.string.unpin_preset)
                            } else {
                                stringResource(R.string.pin_preset)
                            },
                            tint = if (preset.isPinned) WorkIndigo else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_preset_${preset.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.edit_preset),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_preset_${preset.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (preset.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = preset.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (preset.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    preset.tags.forEach { tag ->
                        TagChipBadge(text = tag, accent = WorkIndigo)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .weight(workFraction)
                        .fillMaxHeight()
                        .background(WorkIndigo),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .weight(1f - workFraction)
                        .fillMaxHeight()
                        .background(BreakEmerald),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = WorkIndigo.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "${stringResource(R.string.phase_work)} ${stringResource(R.string.minutes_short, preset.workMinutes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WorkIndigo,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = BreakEmerald.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "${stringResource(R.string.phase_break)} ${stringResource(R.string.minutes_short, preset.breakMinutes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BreakEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                Button(
                    onClick = onStart,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WorkIndigo),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("start_preset_${preset.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.preset_start_now))
                }
            }
        }
    }
}

@Composable
private fun PresetEditorDialog(
    initial: PresetEntity,
    isEditing: Boolean,
    tagHistory: List<TagHistoryEntity>,
    onRenameTagEverywhere: (String, String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (PresetEntity) -> Unit,
) {
    var title by remember { mutableStateOf(initial.title) }
    var workMinutes by remember { mutableIntStateOf(initial.workMinutes) }
    var breakMinutes by remember { mutableIntStateOf(initial.breakMinutes) }
    var breakTitle by remember { mutableStateOf(initial.breakTitle) }
    var description by remember { mutableStateOf(initial.description) }
    val tags = remember { mutableStateListOf<String>().apply { addAll(initial.tags) } }
    val defaultBreakTitle = stringResource(R.string.default_break_title)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isEditing) stringResource(R.string.edit_preset)
                else stringResource(R.string.add_preset),
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.preset_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_name_input"),
                )
                DurationStepperRow(
                    label = stringResource(R.string.preset_work_min_label),
                    minutes = workMinutes,
                    min = 1,
                    max = 180,
                    accent = WorkIndigo,
                    onMinutesChange = { workMinutes = it },
                )
                DurationStepperRow(
                    label = stringResource(R.string.preset_break_min_label),
                    minutes = breakMinutes,
                    min = 1,
                    max = 90,
                    accent = BreakEmerald,
                    onMinutesChange = { breakMinutes = it },
                )
                OutlinedTextField(
                    value = breakTitle,
                    onValueChange = { breakTitle = it },
                    label = { Text(stringResource(R.string.preset_break_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.session_description_label)) },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                MultiWordTagEditor(
                    tags = tags,
                    tagHistory = tagHistory,
                    onRenameTagEverywhere = onRenameTagEverywhere,
                )
            }
        },
        confirmButton = {
            FilledTonalButton(
                enabled = title.trim().isNotEmpty(),
                onClick = {
                    onSave(
                        initial.copy(
                            title = title.trim(),
                            workMinutes = workMinutes.coerceIn(1, 180),
                            breakMinutes = breakMinutes.coerceIn(1, 90),
                            breakTitle = breakTitle.trim().ifEmpty { defaultBreakTitle },
                            description = description.trim(),
                            tags = tags.toList(),
                            isDefault = false,
                        )
                    )
                },
                modifier = Modifier.testTag("save_preset_button"),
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
