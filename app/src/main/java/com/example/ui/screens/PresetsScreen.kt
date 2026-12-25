package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryEntity
import com.example.data.local.TitleColorEntity
import com.example.data.model.SessionPurpose
import com.example.data.model.TitleColorHelper
import com.example.ui.PresetCatalogItem
import com.example.ui.components.ClearFieldTrailingIcon
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.FullTextPreviewHost
import com.example.ui.components.PresetsTrashModalDialog
import com.example.ui.components.SelectionActionBar
import com.example.ui.components.SessionPurposeBadge
import com.example.ui.components.SessionPurposeSelector
import com.example.ui.components.TitleColorPickerSection
import com.example.ui.components.TitleFieldWithSuggestionsAndAutofill
import com.example.ui.components.TrashHeaderButton
import com.example.ui.components.longPressTextPreview
import com.example.ui.components.resolveSessionDisplayColor
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.WorkIndigo

@Composable
fun PresetsScreen(
    catalogItems: List<PresetCatalogItem>,
    presets: List<PresetEntity>,
    trashedPresets: List<PresetEntity> = emptyList(),
    history: List<SessionHistoryEntity>,
    tagHistory: List<TagHistoryEntity>,
    titleColors: List<TitleColorEntity>,
    titleColorMap: Map<String, Long>,
    onStartItem: (PresetCatalogItem) -> Unit,
    onSavePreset: (PresetEntity, Long?) -> Unit,
    onTogglePin: (PresetCatalogItem) -> Unit,
    onDeletePreset: (Long) -> Unit,
    onDeletePresets: (Set<Long>) -> Unit = {},
    onRestorePreset: (Long) -> Unit = {},
    onPermanentlyDeletePreset: (Long) -> Unit = {},
    onEmptyPresetTrash: () -> Unit = {},
    onRenameTagEverywhere: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingItem by remember { mutableStateOf<PresetCatalogItem?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<PresetCatalogItem?>(null) }
    var showTrashDialog by remember { mutableStateOf(false) }
    var isCreating by remember { mutableStateOf(false) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedPresetIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    val deletablePresetIds = remember(catalogItems) {
        catalogItems.mapNotNull { it.presetId }.toSet()
    }
    LaunchedEffect(deletablePresetIds, isSelectionMode) {
        val pruned = selectedPresetIds.intersect(deletablePresetIds)
        if (pruned != selectedPresetIds) {
            selectedPresetIds = pruned
        }
        if (isSelectionMode && deletablePresetIds.isEmpty()) {
            isSelectionMode = false
        }
    }

    BackHandler(enabled = isSelectionMode) {
        isSelectionMode = false
        selectedPresetIds = emptySet()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (!isSelectionMode) {
                ExtendedFloatingActionButton(
                    onClick = { isCreating = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.add_preset)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_preset_fab"),
                )
            }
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
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                if (isSelectionMode) {
                    val allSelected = deletablePresetIds.isNotEmpty() &&
                        selectedPresetIds.containsAll(deletablePresetIds)
                    SelectionActionBar(
                        selectedCount = selectedPresetIds.size,
                        allSelected = allSelected,
                        onToggleSelectAll = {
                            selectedPresetIds = if (allSelected) emptySet() else deletablePresetIds
                        },
                        onCancel = {
                            isSelectionMode = false
                            selectedPresetIds = emptySet()
                        },
                        onDeleteSelected = {
                            if (selectedPresetIds.isNotEmpty()) {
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
                            text = stringResource(R.string.presets_title),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TrashHeaderButton(
                            count = trashedPresets.size,
                            onClick = { showTrashDialog = true },
                            testTag = "presets_trash_button",
                        )
                    }
                    Text(
                        text = stringResource(R.string.presets_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (catalogItems.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.presets_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.presets_empty_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(catalogItems, key = { it.key }) { item ->
                            val titleColor = resolveSessionDisplayColor(
                                title = item.title,
                                isWork = true,
                                titleColorMap = titleColorMap,
                            )
                            val presetId = item.presetId
                            val isSelected = presetId != null && presetId in selectedPresetIds
                            PresetManagementCard(
                                item = item,
                                titleColor = titleColor,
                                isSelectionMode = isSelectionMode,
                                isSelected = isSelected,
                                onToggleSelect = {
                                    if (presetId != null) {
                                        selectedPresetIds = if (presetId in selectedPresetIds) {
                                            selectedPresetIds - presetId
                                        } else {
                                            selectedPresetIds + presetId
                                        }
                                    }
                                },
                                onEnterSelection = {
                                    if (presetId != null) {
                                        isSelectionMode = true
                                        selectedPresetIds = selectedPresetIds + presetId
                                    }
                                },
                                onStart = { onStartItem(item) },
                                onTogglePin = { onTogglePin(item) },
                                onEdit = { editingItem = item },
                                onDelete = item.presetId?.let { { pendingDeleteItem = item } },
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
                workMinutes = 15,
                breakMinutes = 5,
                breakEnabled = false,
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

    pendingDeleteItem?.let { target ->
        val presetId = target.presetId
        if (presetId != null) {
            DeleteConfirmDialog(
                title = stringResource(R.string.delete_preset_confirm_title),
                message = stringResource(R.string.delete_preset_confirm_msg, target.title),
                confirmLabel = stringResource(R.string.move_to_trash_action),
                confirmTag = "confirm_delete_preset_button",
                dismissTag = "cancel_delete_preset_button",
                onConfirm = {
                    onDeletePreset(presetId)
                    pendingDeleteItem = null
                },
                onDismiss = { pendingDeleteItem = null },
            )
        }
    }

    if (showBatchDeleteConfirm && selectedPresetIds.isNotEmpty()) {
        DeleteConfirmDialog(
            title = stringResource(R.string.delete_selected_presets_confirm_title, selectedPresetIds.size),
            message = stringResource(R.string.delete_selected_presets_confirm_msg, selectedPresetIds.size),
            confirmLabel = stringResource(R.string.move_to_trash_action),
            confirmTag = "confirm_batch_delete_presets_button",
            dismissTag = "cancel_batch_delete_presets_button",
            onConfirm = {
                val toDelete = selectedPresetIds
                showBatchDeleteConfirm = false
                isSelectionMode = false
                selectedPresetIds = emptySet()
                onDeletePresets(toDelete)
            },
            onDismiss = { showBatchDeleteConfirm = false },
        )
    }

    if (showTrashDialog) {
        PresetsTrashModalDialog(
            trashedPresets = trashedPresets,
            titleColorMap = titleColorMap,
            onRestorePreset = onRestorePreset,
            onPermanentlyDeletePreset = onPermanentlyDeletePreset,
            onEmptyTrash = onEmptyPresetTrash,
            onDismiss = { showTrashDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun PresetManagementCard(
    item: PresetCatalogItem,
    titleColor: Color,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onEnterSelection: () -> Unit,
    onStart: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val haptic = LocalHapticFeedback.current
    val isSelectable = item.presetId != null
    val total = (item.workMinutes + if (item.breakEnabled) item.breakMinutes else 0).coerceAtLeast(1)
    val workFraction = if (item.breakEnabled) {
        (item.workMinutes.toFloat() / total).coerceIn(0.15f, 0.90f)
    } else {
        1f
    }
    val borderColor = when {
        isSelectionMode && isSelected -> MaterialTheme.colorScheme.primary
        item.isPinned -> titleColor.copy(alpha = 0.65f)
        else -> titleColor.copy(alpha = 0.45f)
    }
    val containerColor = when {
        isSelectionMode && isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }

    val cardGestureModifier = if (isSelectable) {
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) {
                        onToggleSelect()
                    }
                },
                onLongClick = {
                    if (!isSelectionMode) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onEnterSelection()
                    }
                },
            )
    } else {
        Modifier
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
        ),
        border = BorderStroke(
            width = if (isSelectionMode && isSelected) 2.dp else 1.dp,
            color = borderColor,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isSelectionMode && !isSelectable) Modifier.alpha(0.55f) else Modifier)
            .then(cardGestureModifier)
            .testTag("preset_card_${item.key}"),
    ) {
        Column(modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(bottom = 5.dp),
                    ) {
                        SessionPurposeBadge(
                            purpose = item.purpose,
                            compact = true,
                            enableLongPressPreview = !isSelectionMode,
                            onClick = if (isSelectionMode && isSelectable) onToggleSelect else null,
                        )
                        if (item.isRecent) {
                            val recentLabel = stringResource(R.string.quick_preset_recent)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BreakEmerald.copy(alpha = 0.16f),
                                modifier = Modifier.longPressTextPreview(
                                    title = recentLabel,
                                    body = "${item.title} — $recentLabel",
                                    accentColor = BreakEmerald,
                                    enabled = !isSelectionMode,
                                    onClick = if (isSelectionMode && isSelectable) onToggleSelect else null,
                                ),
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
                                        text = recentLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BreakEmerald,
                                    )
                                }
                            }
                        }
                        if (item.isPinned) {
                            val pinnedLabel = stringResource(R.string.quick_preset_pinned)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = WorkIndigo.copy(alpha = 0.16f),
                                modifier = Modifier.longPressTextPreview(
                                    title = pinnedLabel,
                                    body = "${item.title} — $pinnedLabel",
                                    accentColor = WorkIndigo,
                                    enabled = !isSelectionMode,
                                    onClick = if (isSelectionMode && isSelectable) onToggleSelect else null,
                                ),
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
                                        text = pinnedLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WorkIndigo,
                                    )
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
                    if (item.breakEnabled) {
                        val breakText = "${stringResource(R.string.phase_break)}: ${item.breakTitle}"
                        Text(
                            text = breakText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.longPressTextPreview(
                                title = item.title,
                                body = breakText,
                                accentColor = BreakEmerald,
                                enabled = !isSelectionMode,
                                onClick = if (isSelectionMode && isSelectable) onToggleSelect else null,
                            ),
                        )
                    }
                    if (isSelectionMode && !isSelectable) {
                        Text(
                            text = stringResource(R.string.preset_recent_not_deletable_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }

                if (isSelectionMode) {
                    if (isSelectable) {
                        val selectCd = stringResource(R.string.cd_selection_checkbox, item.title)
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { onToggleSelect() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { contentDescription = selectCd }
                                .testTag("preset_select_checkbox_${item.key}"),
                        )
                    }
                } else {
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
            }

            if (item.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.longPressTextPreview(
                        title = item.title,
                        body = item.description,
                        accentColor = titleColor,
                        enabled = !isSelectionMode,
                        onClick = if (isSelectionMode && isSelectable) onToggleSelect else null,
                    ),
                )
            }

            if (item.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    item.tags.forEach { tag ->
                        TagChipBadge(
                            text = tag,
                            accent = titleColor,
                            enableLongPressPreview = !isSelectionMode,
                            onClick = if (isSelectionMode && isSelectable) onToggleSelect else null,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .weight(workFraction)
                        .fillMaxHeight()
                        .background(titleColor),
                )
                if (item.breakEnabled) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f - workFraction)
                            .fillMaxHeight()
                            .background(BreakEmerald),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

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
                    if (item.breakEnabled) {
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
                    } else {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = stringResource(R.string.no_break_short),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                if (!isSelectionMode) {
                    Button(
                        onClick = onStart,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = titleColor),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("start_preset_${item.key}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.preset_start_now),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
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
    var purpose by remember { mutableStateOf<SessionPurpose?>(if (isEditing) initial.purpose else null) }
    var workMinutes by remember { mutableIntStateOf(initial.workMinutes) }
    var breakMinutes by remember { mutableIntStateOf(initial.breakMinutes) }
    var breakEnabled by remember { mutableStateOf(initial.breakEnabled) }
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

    FullTextPreviewHost {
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
                        purpose = match.purpose
                        workMinutes = match.workMinutes
                        match.breakEnabled?.let { breakEnabled = it }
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

                SessionPurposeSelector(
                    selectedPurpose = purpose,
                    onSelect = { purpose = it },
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.session_break_enabled_label),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    Switch(
                        checked = breakEnabled,
                        onCheckedChange = { breakEnabled = it },
                        modifier = Modifier.testTag("preset_break_enabled_switch"),
                    )
                }

                AnimatedVisibility(visible = breakEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            trailingIcon = {
                                ClearFieldTrailingIcon(
                                    text = breakTitle,
                                    onClear = { breakTitle = "" },
                                    testTag = "preset_break_title_clear",
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.session_description_label)) },
                    minLines = 2,
                    maxLines = 3,
                    trailingIcon = {
                        ClearFieldTrailingIcon(
                            text = description,
                            onClear = { description = "" },
                            testTag = "preset_description_clear",
                        )
                    },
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
                enabled = title.trim().isNotEmpty() && purpose != null,
                onClick = {
                    val chosenPurpose = purpose ?: return@FilledTonalButton
                    onSave(
                        initial.copy(
                            title = title.trim(),
                            workMinutes = workMinutes.coerceIn(1, 180),
                            breakMinutes = breakMinutes.coerceIn(1, 90),
                            breakEnabled = breakEnabled,
                            breakTitle = breakTitle.trim().ifEmpty { defaultBreakTitle },
                            description = description.trim(),
                            tags = tags.toList(),
                            purpose = chosenPurpose,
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
}
