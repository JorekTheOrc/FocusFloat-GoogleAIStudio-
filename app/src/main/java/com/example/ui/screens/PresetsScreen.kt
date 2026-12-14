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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryEntity
import com.example.data.local.TitleColorEntity
import com.example.data.model.TitleColorHelper
import com.example.ui.PresetCatalogItem
import com.example.ui.components.TitleColorPickerSection
import com.example.ui.components.TitleFieldWithSuggestionsAndAutofill
import com.example.ui.components.resolveSessionDisplayColor
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.WorkIndigo

@Composable
fun PresetsScreen(
    catalogItems: List<PresetCatalogItem>,
    presets: List<PresetEntity>,
    history: List<SessionHistoryEntity>,
    tagHistory: List<TagHistoryEntity>,
    titleColors: List<TitleColorEntity>,
    titleColorMap: Map<String, Long>,
    onStartItem: (PresetCatalogItem) -> Unit,
    onSavePreset: (PresetEntity, Long?) -> Unit,
    onTogglePin: (PresetCatalogItem) -> Unit,
    onDeletePreset: (Long) -> Unit,
    onRenameTagEverywhere: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingItem by remember { mutableStateOf<PresetCatalogItem?>(null) }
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

                if (catalogItems.isEmpty()) {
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
                        items(catalogItems, key = { it.key }) { item ->
                            val titleColor = resolveSessionDisplayColor(
                                title = item.title,
                                isWork = true,
                                titleColorMap = titleColorMap,
                            )
                            PresetManagementCard(
                                item = item,
                                titleColor = titleColor,
                                onStart = { onStartItem(item) },
                                onTogglePin = { onTogglePin(item) },
                                onEdit = { editingItem = item },
                                onDelete = item.presetId?.let { id -> { onDeletePreset(id) } },
                            )
                        }
                    }
                }
            }
        }
    }

    if (isCreating || editingItem != null) {
        val defaultBreakTitle = stringResource(R.string.default_break_title)
        val initialEntity = editingItem?.toPresetEntity(defaultCreatedAtMillis = System.currentTimeMillis())
            ?: PresetEntity(
                title = "",
                workMinutes = 25,
                breakMinutes = 5,
                breakTitle = defaultBreakTitle,
            )
        PresetEditorDialog(
            initial = initialEntity,
            isEditing = editingItem != null,
            presets = presets,
            history = history,
            tagHistory = tagHistory,
            titleColors = titleColors,
            titleColorMap = titleColorMap,
            onRenameTagEverywhere = onRenameTagEverywhere,
            onDismiss = {
                isCreating = false
                editingItem = null
            },
            onSave = { saved, chosenColorArgb ->
                onSavePreset(saved, chosenColorArgb)
                isCreating = false
                editingItem = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetManagementCard(
    item: PresetCatalogItem,
    titleColor: Color,
    onStart: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val total = (item.workMinutes + item.breakMinutes).coerceAtLeast(1)
    val workFraction = (item.workMinutes.toFloat() / total).coerceIn(0.15f, 0.90f)
    val borderColor = titleColor.copy(alpha = if (item.isPinned) 0.65f else 0.45f)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(width = 1.dp, color = borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("preset_card_${item.key}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (item.isRecent || item.isPinned) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(bottom = 5.dp),
                        ) {
                            if (item.isRecent) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = BreakEmerald.copy(alpha = 0.16f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = null,
                                            tint = BreakEmerald,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = stringResource(R.string.quick_preset_recent),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BreakEmerald,
                                        )
                                    }
                                }
                            }
                            if (item.isPinned) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = WorkIndigo.copy(alpha = 0.16f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PushPin,
                                            contentDescription = null,
                                            tint = WorkIndigo,
                                            modifier = Modifier.size(11.dp),
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = stringResource(R.string.quick_preset_pinned),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WorkIndigo,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(titleColor),
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "${stringResource(R.string.phase_break)}: ${item.breakTitle}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row {
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.testTag("pin_preset_${item.key}"),
                    ) {
                        Icon(
                            imageVector = if (item.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (item.isPinned) {
                                stringResource(R.string.unpin_preset)
                            } else {
                                stringResource(R.string.pin_preset)
                            },
                            tint = if (item.isPinned) WorkIndigo else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_preset_${item.key}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.edit_preset),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_preset_${item.key}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            if (item.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (item.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item.tags.forEach { tag ->
                        TagChipBadge(text = tag, accent = titleColor)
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
                        .background(titleColor),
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
                        color = titleColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "${stringResource(R.string.phase_work)} ${stringResource(R.string.minutes_short, item.workMinutes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = titleColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = BreakEmerald.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "${stringResource(R.string.phase_break)} ${stringResource(R.string.minutes_short, item.breakMinutes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BreakEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                Button(
                    onClick = onStart,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = titleColor),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("start_preset_${item.key}"),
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
    presets: List<PresetEntity>,
    history: List<SessionHistoryEntity>,
    tagHistory: List<TagHistoryEntity>,
    titleColors: List<TitleColorEntity>,
    titleColorMap: Map<String, Long>,
    onRenameTagEverywhere: (String, String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (PresetEntity, Long?) -> Unit,
) {
    var title by remember { mutableStateOf(initial.title) }
    var workMinutes by remember { mutableIntStateOf(initial.workMinutes) }
    var breakMinutes by remember { mutableIntStateOf(initial.breakMinutes) }
    var breakTitle by remember { mutableStateOf(initial.breakTitle) }
    var description by remember { mutableStateOf(initial.description) }
    val tags = remember { mutableStateListOf<String>().apply { addAll(initial.tags) } }
    val defaultBreakTitle = stringResource(R.string.default_break_title)

    var titleEditedByUser by remember { mutableStateOf(false) }
    var autofillAppliedKey by remember { mutableStateOf<String?>(null) }
    var manuallyPickedColor by remember { mutableStateOf(false) }

    val excludedPresetId = initial.id.takeIf { it > 0L }
    val initialKey = remember(initial.title) { TitleColorHelper.normalizeTitleKey(initial.title) }
    val usedColors = remember(titleColors) { titleColors.map { it.colorArgb }.toSet() }
    var selectedColorArgb by remember {
        mutableLongStateOf(
            titleColorMap[initialKey]
                ?: TitleColorHelper.pickColorForNewTitle(initial.title, usedColors)
        )
    }

    val currentKey = TitleColorHelper.normalizeTitleKey(title)
    LaunchedEffect(currentKey, titleColorMap, manuallyPickedColor) {
        if (!manuallyPickedColor && currentKey.isNotEmpty()) {
            val mapped = titleColorMap[currentKey]
            selectedColorArgb = mapped ?: TitleColorHelper.pickColorForNewTitle(title, usedColors)
        }
    }

    val suppressAutofill = (!titleEditedByUser && isEditing && currentKey == initialKey) ||
        autofillAppliedKey == currentKey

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
                TitleFieldWithSuggestionsAndAutofill(
                    title = title,
                    onTitleChange = { updated ->
                        title = updated
                        titleEditedByUser = true
                        autofillAppliedKey = null
                    },
                    label = stringResource(R.string.preset_name_label),
                    presets = presets,
                    history = history,
                    titleColorMap = titleColorMap,
                    excludedPresetId = excludedPresetId,
                    suppressAutofillPrompt = suppressAutofill,
                    onApplyAutofill = { match ->
                        title = match.title
                        workMinutes = match.workMinutes
                        match.breakMinutes?.let { breakMinutes = it }
                        match.breakTitle?.let { breakTitle = it }
                        description = match.description
                        tags.clear()
                        tags.addAll(match.tags)
                        match.colorArgb?.let {
                            selectedColorArgb = it
                            manuallyPickedColor = false
                        }
                        autofillAppliedKey = TitleColorHelper.normalizeTitleKey(match.title)
                    },
                    fieldTestTag = "preset_name_input",
                )

                TitleColorPickerSection(
                    title = title,
                    selectedColorArgb = selectedColorArgb,
                    manuallyPickedColor = manuallyPickedColor,
                    titleColors = titleColors,
                    presets = presets,
                    history = history,
                    excludedPresetId = excludedPresetId,
                    onSelectColor = { chosen ->
                        selectedColorArgb = chosen
                        manuallyPickedColor = true
                    },
                )

                DurationStepperRow(
                    label = stringResource(R.string.preset_work_min_label),
                    minutes = workMinutes,
                    min = 1,
                    max = 180,
                    accent = Color(selectedColorArgb),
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
                        ),
                        selectedColorArgb,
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
