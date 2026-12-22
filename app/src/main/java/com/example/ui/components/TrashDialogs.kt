package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.model.IntervalType
import com.example.data.model.SessionPurpose
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.IdleAmber
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeaderIconActionButton(
    icon: ImageVector,
    descriptionTitle: String,
    descriptionBody: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.40f),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
) {
    val triggerPreview = rememberFullTextPreviewTrigger()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = {
                    triggerPreview(descriptionTitle, descriptionBody, tint)
                },
            )
            .semantics { contentDescription = descriptionTitle }
            .testTag(testTag),
    ) {
        Surface(
            shape = RoundedCornerShape(11.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (badgeCount > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 9.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun TrashHeaderButton(
    count: Int,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val title = if (count > 0) {
        stringResource(R.string.trash_button_count, count)
    } else {
        stringResource(R.string.trash_button_label)
    }
    val desc = stringResource(R.string.header_action_trash_desc)
    val active = count > 0
    HeaderIconActionButton(
        icon = Icons.Rounded.DeleteOutline,
        descriptionTitle = title,
        descriptionBody = desc,
        onClick = onClick,
        testTag = testTag,
        badgeCount = count,
        tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        borderColor = if (active) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.40f)
        },
        modifier = modifier,
    )
}

@Composable
fun DeleteConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    confirmTag: String,
    dismissTag: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = { Text(text = title) },
        text = { Text(text = message) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag(confirmTag),
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag(dismissTag),
            ) {
                Text(text = stringResource(R.string.cancel))
            }
        },
    )
}

@Immutable
data class TrashCardUiModel(
    val id: Long,
    val title: String,
    val metricText: String,
    val accentColor: Color,
    val purpose: SessionPurpose?,
    val subtitleText: String,
    val tags: List<String>,
    val description: String,
    val deletedAtMillis: Long?,
    val fullPreviewBody: String,
    val cardTestTag: String,
    val restoreButtonTestTag: String,
    val deleteForeverButtonTestTag: String,
)

@Composable
fun HistoryTrashModalDialog(
    trashedSessions: List<SessionHistoryEntity>,
    titleColorMap: Map<String, Long>,
    onRestoreSession: (Long) -> Unit,
    onPermanentlyDeleteSession: (Long) -> Unit,
    onEmptyTrash: () -> Unit,
    onDismiss: () -> Unit,
) {
    val items = trashedSessions.map { session ->
        val isWork = session.type == IntervalType.WORK
        val accentColor = when (session.type) {
            IntervalType.WORK -> resolveSessionDisplayColor(
                title = session.title,
                isWork = true,
                titleColorMap = titleColorMap,
            )
            IntervalType.BREAK -> BreakEmerald
            IntervalType.IDLE -> IdleAmber
        }
        val rangeText = formatSessionRangeShort(session.startTimeMillis, session.endTimeMillis)
        val previewBody = buildString {
            append(rangeText)
            if (session.description.isNotBlank()) {
                append("\n\n")
                append(session.description)
            }
            if (session.tags.isNotEmpty()) {
                append("\n\n")
                append(session.tags.joinToString(", ") { "#$it" })
            }
        }
        TrashCardUiModel(
            id = session.id,
            title = session.title,
            metricText = formatTrashDuration(session.actualDurationSec),
            accentColor = accentColor,
            purpose = if (isWork) session.purpose else null,
            subtitleText = rangeText,
            tags = session.tags,
            description = session.description,
            deletedAtMillis = session.deletedAtMillis,
            fullPreviewBody = previewBody,
            cardTestTag = "trashed_session_card_${session.id}",
            restoreButtonTestTag = "restore_trashed_session_${session.id}",
            deleteForeverButtonTestTag = "delete_forever_session_${session.id}",
        )
    }

    UnifiedTrashModalDialog(
        title = stringResource(R.string.trash_sessions_title),
        emptyMessage = stringResource(R.string.trash_sessions_empty),
        emptyConfirmMessage = stringResource(R.string.trash_empty_sessions_confirm_msg, items.size),
        items = items,
        dialogTestTag = "history_trash_dialog",
        emptyButtonTestTag = "empty_history_trash_button",
        closeButtonTestTag = "close_history_trash_button",
        confirmPermanentDeleteTag = "confirm_permanent_delete_session",
        cancelPermanentDeleteTag = "cancel_permanent_delete_session",
        confirmEmptyTrashTag = "confirm_empty_history_trash",
        cancelEmptyTrashTag = "cancel_empty_history_trash",
        onRestoreItem = onRestoreSession,
        onPermanentlyDeleteItem = onPermanentlyDeleteSession,
        onEmptyTrash = onEmptyTrash,
        onDismiss = onDismiss,
    )
}

@Composable
fun PresetsTrashModalDialog(
    trashedPresets: List<PresetEntity>,
    titleColorMap: Map<String, Long>,
    onRestorePreset: (Long) -> Unit,
    onPermanentlyDeletePreset: (Long) -> Unit,
    onEmptyTrash: () -> Unit,
    onDismiss: () -> Unit,
) {
    val noBreakShort = stringResource(R.string.no_break_short)
    val breakBadgeText = stringResource(R.string.phase_break)
    val items = trashedPresets.map { preset ->
        val accentColor = resolveSessionDisplayColor(
            title = preset.title,
            isWork = true,
            titleColorMap = titleColorMap,
        )
        val timingSummary = if (preset.breakEnabled) {
            "${preset.workMinutes}m / ${preset.breakMinutes}m"
        } else {
            "${preset.workMinutes}m"
        }
        val subtitleSummary = if (preset.breakEnabled) {
            "$breakBadgeText: ${preset.breakMinutes}m (${preset.breakTitle})"
        } else {
            noBreakShort
        }
        val previewBody = buildString {
            append(timingSummary)
            append(" • ")
            append(subtitleSummary)
            if (preset.description.isNotBlank()) {
                append("\n\n")
                append(preset.description)
            }
            if (preset.tags.isNotEmpty()) {
                append("\n\n")
                append(preset.tags.joinToString(", ") { "#$it" })
            }
        }
        TrashCardUiModel(
            id = preset.id,
            title = preset.title,
            metricText = timingSummary,
            accentColor = accentColor,
            purpose = preset.purpose,
            subtitleText = subtitleSummary,
            tags = preset.tags,
            description = preset.description,
            deletedAtMillis = preset.deletedAtMillis,
            fullPreviewBody = previewBody,
            cardTestTag = "trashed_preset_card_${preset.id}",
            restoreButtonTestTag = "restore_trashed_preset_${preset.id}",
            deleteForeverButtonTestTag = "delete_forever_preset_${preset.id}",
        )
    }

    UnifiedTrashModalDialog(
        title = stringResource(R.string.trash_presets_title),
        emptyMessage = stringResource(R.string.trash_presets_empty),
        emptyConfirmMessage = stringResource(R.string.trash_empty_presets_confirm_msg, items.size),
        items = items,
        dialogTestTag = "presets_trash_dialog",
        emptyButtonTestTag = "empty_presets_trash_button",
        closeButtonTestTag = "close_presets_trash_button",
        confirmPermanentDeleteTag = "confirm_permanent_delete_preset",
        cancelPermanentDeleteTag = "cancel_permanent_delete_preset",
        confirmEmptyTrashTag = "confirm_empty_presets_trash",
        cancelEmptyTrashTag = "cancel_empty_presets_trash",
        onRestoreItem = onRestorePreset,
        onPermanentlyDeleteItem = onPermanentlyDeletePreset,
        onEmptyTrash = onEmptyTrash,
        onDismiss = onDismiss,
    )
}

@Composable
private fun UnifiedTrashModalDialog(
    title: String,
    emptyMessage: String,
    emptyConfirmMessage: String,
    items: List<TrashCardUiModel>,
    dialogTestTag: String,
    emptyButtonTestTag: String,
    closeButtonTestTag: String,
    confirmPermanentDeleteTag: String,
    cancelPermanentDeleteTag: String,
    confirmEmptyTrashTag: String,
    cancelEmptyTrashTag: String,
    onRestoreItem: (Long) -> Unit,
    onPermanentlyDeleteItem: (Long) -> Unit,
    onEmptyTrash: () -> Unit,
    onDismiss: () -> Unit,
) {
    var pendingPermanentDelete by remember { mutableStateOf<TrashCardUiModel?>(null) }
    var showEmptyConfirm by remember { mutableStateOf(false) }

    FullTextPreviewHost {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 24.dp)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .heightIn(max = 640.dp)
                    .testTag(dialogTestTag),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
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
                            Icon(
                                imageVector = Icons.Rounded.RestoreFromTrash,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (items.isNotEmpty()) {
                                    "$title (${items.size})"
                                } else {
                                    title
                                },
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (items.isNotEmpty()) {
                            TextButton(
                                onClick = { showEmptyConfirm = true },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                modifier = Modifier.testTag(emptyButtonTestTag),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.trash_empty_all))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))

                    if (items.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp, horizontal = 12.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.size(40.dp),
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = emptyMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                        ) {
                            items(items, key = { it.id }) { item ->
                                UnifiedTrashItemCard(
                                    item = item,
                                    onRestore = { onRestoreItem(item.id) },
                                    onRequestDeleteForever = { pendingPermanentDelete = item },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag(closeButtonTestTag),
                        ) {
                            Text(stringResource(R.string.close))
                        }
                    }
                }
            }
        }
    }

    pendingPermanentDelete?.let { target ->
        DeleteConfirmDialog(
            title = stringResource(R.string.trash_delete_forever_confirm_title),
            message = stringResource(R.string.trash_delete_forever_confirm_msg, target.title),
            confirmLabel = stringResource(R.string.trash_delete_forever),
            confirmTag = confirmPermanentDeleteTag,
            dismissTag = cancelPermanentDeleteTag,
            onConfirm = {
                onPermanentlyDeleteItem(target.id)
                pendingPermanentDelete = null
            },
            onDismiss = { pendingPermanentDelete = null },
        )
    }

    if (showEmptyConfirm) {
        DeleteConfirmDialog(
            title = stringResource(R.string.trash_empty_confirm_title),
            message = emptyConfirmMessage,
            confirmLabel = stringResource(R.string.trash_empty_all),
            confirmTag = confirmEmptyTrashTag,
            dismissTag = cancelEmptyTrashTag,
            onConfirm = {
                onEmptyTrash()
                showEmptyConfirm = false
            },
            onDismiss = { showEmptyConfirm = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnifiedTrashItemCard(
    item: TrashCardUiModel,
    onRestore: () -> Unit,
    onRequestDeleteForever: () -> Unit,
) {
    val deletedText = remember(item.deletedAtMillis) {
        formatDeletedTimestamp(item.deletedAtMillis)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, item.accentColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(item.cardTestTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .longPressTextPreview(
                            title = item.title,
                            body = item.fullPreviewBody,
                            accentColor = item.accentColor,
                        ),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = item.accentColor.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = item.metricText,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = item.accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (item.purpose != null) {
                    SessionPurposeBadge(purpose = item.purpose)
                }
                if (item.subtitleText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    ) {
                        Text(
                            text = item.subtitleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .longPressTextPreview(
                                    title = item.title,
                                    body = item.subtitleText,
                                    accentColor = item.accentColor,
                                ),
                        )
                    }
                }
                item.tags.forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = item.accentColor.copy(alpha = 0.10f),
                    ) {
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = item.accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .longPressTextPreview(
                                    title = item.title,
                                    body = "#$tag",
                                    accentColor = item.accentColor,
                                ),
                        )
                    }
                }
            }

            if (item.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.longPressTextPreview(
                        title = item.title,
                        body = item.description,
                        accentColor = item.accentColor,
                    ),
                )
            }

            if (deletedText.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.trash_deleted_at, deletedText),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilledTonalButton(
                    onClick = onRestore,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(item.restoreButtonTestTag),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestoreFromTrash,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.trash_restore),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onRequestDeleteForever,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(item.deleteForeverButtonTestTag),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.trash_delete_forever),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun formatSessionRangeShort(startMillis: Long, endMillis: Long): String {
    val dateFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
    val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    return "${dateFmt.format(Date(startMillis))} • ${timeFmt.format(Date(startMillis))} – ${timeFmt.format(Date(endMillis))}"
}

private fun formatDeletedTimestamp(deletedAtMillis: Long?): String {
    if (deletedAtMillis == null || deletedAtMillis <= 0L) return ""
    val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    return fmt.format(Date(deletedAtMillis))
}

private fun formatTrashDuration(totalSeconds: Int): String {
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
