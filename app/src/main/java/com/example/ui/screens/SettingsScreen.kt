package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.R
import com.example.data.backup.BackupCodec
import com.example.data.backup.BackupPayload
import com.example.data.backup.ImportMode
import com.example.data.model.SoundSourceType
import com.example.data.repository.AppSettings
import com.example.service.FloatingTimerOverlayCard
import com.example.service.TimerPhase
import com.example.service.TimerRunStatus
import com.example.service.TimerState
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WorkIndigo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    isSoundPlaying: Boolean,
    onOverlayAlphaChange: (Float) -> Unit,
    onOverlayScaleChange: (Float) -> Unit,
    onAutoShowOverlayChange: (Boolean) -> Unit,
    onAutoStartBreakChange: (Boolean) -> Unit,
    onAutoStartWorkChange: (Boolean) -> Unit,
    onSoundSourceChange: (SoundSourceType) -> Unit,
    onCustomSoundSelected: (String?, String?) -> Unit,
    onToggleTestSound: () -> Unit,
    onExportBackup: suspend () -> String,
    onImportBackup: suspend (BackupPayload, ImportMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasOverlayPerm by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasNotificationPerm by remember { mutableStateOf(checkNotificationPermission(context)) }
    var isIgnoringBattery by remember { mutableStateOf(checkBatteryIgnored(context)) }

    var pendingImportPayload by remember { mutableStateOf<BackupPayload?>(null) }
    var backupStatusMessage by remember { mutableStateOf<String?>(null) }
    var backupStatusError by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasOverlayPerm = Settings.canDrawOverlays(context)
        hasNotificationPerm = checkNotificationPermission(context)
        isIgnoringBattery = checkBatteryIgnored(context)
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPerm = granted
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val fileName = resolveDisplayName(context, uri)
            onCustomSoundSelected(uri.toString(), fileName)
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onExportBackup()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot open output stream")
                    }
                }.onSuccess {
                    backupStatusError = false
                    backupStatusMessage = context.getString(R.string.backup_export_success)
                }.onFailure { err ->
                    backupStatusError = true
                    backupStatusMessage = context.getString(R.string.backup_error_generic, err.message ?: "IO")
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText()
                        } ?: error("Cannot read file")
                    }
                    BackupCodec.decode(json)
                }.onSuccess { payload ->
                    pendingImportPayload = payload
                }.onFailure { err ->
                    backupStatusError = true
                    backupStatusMessage = context.getString(R.string.backup_error_generic, err.message ?: "Invalid JSON")
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 700.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
            )

            // 1. Floating Window: Opacity + Size + Preview
            SettingsSectionCard(title = stringResource(R.string.settings_section_overlay)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_overlay_alpha),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.settings_overlay_alpha_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = WorkIndigo.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "${(settings.overlayAlpha * 100).roundToInt()}%",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            color = WorkIndigo,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                Slider(
                    value = settings.overlayAlpha,
                    onValueChange = onOverlayAlphaChange,
                    valueRange = 0.10f..1.00f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overlay_alpha_slider"),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_overlay_scale),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.settings_overlay_scale_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BreakEmerald.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "${(settings.overlayScale * 100).roundToInt()}%",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            color = BreakEmerald,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                Slider(
                    value = settings.overlayScale,
                    onValueChange = onOverlayScaleChange,
                    valueRange = 0.70f..1.45f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overlay_scale_slider"),
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(vertical = 12.dp),
                ) {
                    Box(modifier = Modifier.alpha(settings.overlayAlpha)) {
                        FloatingTimerOverlayCard(
                            state = TimerState(
                                phase = TimerPhase.WORK,
                                status = TimerRunStatus.RUNNING,
                                workTitle = settings.workTitle,
                                remainingSec = 24 * 60 + 59,
                                totalPhaseSec = 25 * 60,
                            ),
                            scale = settings.overlayScale,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                SettingsSwitchRow(
                    title = stringResource(R.string.settings_overlay_auto_show),
                    subtitle = stringResource(R.string.settings_overlay_auto_show_desc),
                    checked = settings.autoShowOverlay,
                    onCheckedChange = onAutoShowOverlayChange,
                    testTag = "auto_show_overlay_switch",
                )
            }

            // 2. Auto Transitions
            SettingsSectionCard(title = stringResource(R.string.settings_section_transitions)) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_auto_break),
                    subtitle = stringResource(R.string.settings_auto_break_desc),
                    checked = settings.autoStartBreakAfterWork,
                    onCheckedChange = onAutoStartBreakChange,
                    testTag = "auto_break_switch",
                )
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_auto_work),
                    subtitle = stringResource(R.string.settings_auto_work_desc),
                    checked = settings.autoStartWorkAfterBreak,
                    onCheckedChange = onAutoStartWorkChange,
                    testTag = "auto_work_switch",
                )
            }

            // 3. Crescendo Sound Alert
            SettingsSectionCard(title = stringResource(R.string.settings_section_sound)) {
                Text(
                    text = stringResource(R.string.settings_sound_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                SoundOptionRow(
                    title = stringResource(R.string.sound_source_alarm),
                    selected = settings.soundSourceType == SoundSourceType.SYSTEM_ALARM,
                    onClick = { onSoundSourceChange(SoundSourceType.SYSTEM_ALARM) },
                )
                SoundOptionRow(
                    title = stringResource(R.string.sound_source_notification),
                    selected = settings.soundSourceType == SoundSourceType.SYSTEM_NOTIFICATION,
                    onClick = { onSoundSourceChange(SoundSourceType.SYSTEM_NOTIFICATION) },
                )
                SoundOptionRow(
                    title = stringResource(R.string.sound_source_custom),
                    selected = settings.soundSourceType == SoundSourceType.CUSTOM_URI,
                    onClick = {
                        if (settings.customSoundUri != null) {
                            onSoundSourceChange(SoundSourceType.CUSTOM_URI)
                        } else {
                            audioPickerLauncher.launch(arrayOf("audio/*"))
                        }
                    },
                )

                Text(
                    text = settings.customSoundName?.let {
                        stringResource(R.string.settings_selected_file, it)
                    } ?: stringResource(R.string.settings_no_file),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_audio_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.settings_pick_audio),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Button(
                        onClick = onToggleTestSound,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSoundPlaying) AlertCoral else WorkIndigo,
                        ),
                        modifier = Modifier.testTag("test_sound_button"),
                    ) {
                        Icon(
                            imageVector = if (isSoundPlaying) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (isSoundPlaying) stringResource(R.string.settings_stop_test_sound)
                            else stringResource(R.string.settings_test_sound),
                        )
                    }
                }
            }

            // 4. Backup & Restore (JSON Export / Import)
            SettingsSectionCard(title = stringResource(R.string.settings_section_backup)) {
                Text(
                    text = stringResource(R.string.settings_backup_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FilledTonalButton(
                        onClick = {
                            val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            exportBackupLauncher.launch("focusfloat-backup-$dateStamp.json")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("backup_export_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.backup_export_btn))
                    }

                    OutlinedButton(
                        onClick = {
                            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("backup_import_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.backup_import_btn))
                    }
                }

                backupStatusMessage?.let { message ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (backupStatusError) AlertCoral.copy(alpha = 0.14f) else BreakEmerald.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (backupStatusError) AlertCoral else BreakEmerald,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            // 5. Permissions & Battery Optimization
            SettingsSectionCard(title = stringResource(R.string.settings_section_permissions)) {
                PermissionRow(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    title = stringResource(R.string.perm_overlay_title),
                    subtitle = stringResource(R.string.perm_overlay_desc),
                    granted = hasOverlayPerm,
                    onClick = { openOverlayPermissionSettings(context) },
                    testTag = "perm_overlay_button",
                )
                PermissionRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = stringResource(R.string.perm_notifications_title),
                    subtitle = stringResource(R.string.perm_notifications_desc),
                    granted = hasNotificationPerm,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    testTag = "perm_notifications_button",
                )
                PermissionRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = stringResource(R.string.perm_battery_title),
                    subtitle = stringResource(R.string.perm_battery_desc),
                    granted = isIgnoringBattery,
                    onClick = { openBatteryOptimizationSettings(context) },
                    testTag = "perm_battery_button",
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    pendingImportPayload?.let { payload ->
        AlertDialog(
            onDismissRequest = { pendingImportPayload = null },
            title = { Text(stringResource(R.string.backup_import_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(
                            R.string.backup_import_summary,
                            payload.presets.size,
                            payload.history.size,
                            payload.tagHistory.size,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(R.string.backup_import_choice_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val selected = payload
                            pendingImportPayload = null
                            scope.launch {
                                runCatching {
                                    onImportBackup(selected, ImportMode.REPLACE)
                                }.onSuccess {
                                    backupStatusError = false
                                    backupStatusMessage = context.getString(R.string.backup_import_success)
                                }.onFailure { err ->
                                    backupStatusError = true
                                    backupStatusMessage = context.getString(R.string.backup_error_generic, err.message ?: "Import")
                                }
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCoral),
                        modifier = Modifier.testTag("import_replace_button"),
                    ) {
                        Text(stringResource(R.string.backup_import_replace))
                    }
                    Button(
                        onClick = {
                            val selected = payload
                            pendingImportPayload = null
                            scope.launch {
                                runCatching {
                                    onImportBackup(selected, ImportMode.MERGE)
                                }.onSuccess {
                                    backupStatusError = false
                                    backupStatusMessage = context.getString(R.string.backup_import_success)
                                }.onFailure { err ->
                                    backupStatusError = true
                                    backupStatusMessage = context.getString(R.string.backup_error_generic, err.message ?: "Import")
                                }
                            }
                        },
                        modifier = Modifier.testTag("import_merge_button"),
                    ) {
                        Text(stringResource(R.string.backup_import_merge))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportPayload = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun SoundOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) BreakEmerald else AlertCoral,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (granted) {
            Surface(
                shape = RoundedCornerShape(50),
                color = BreakEmerald.copy(alpha = 0.16f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = BreakEmerald,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.perm_granted),
                        style = MaterialTheme.typography.labelLarge,
                        color = BreakEmerald,
                    )
                }
            }
        } else {
            FilledTonalButton(
                onClick = onClick,
                modifier = Modifier.testTag(testTag),
            ) {
                Text(stringResource(R.string.perm_required))
            }
        }
    }
}

fun openOverlayPermissionSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}"),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun openBatteryOptimizationSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${context.packageName}"),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }
}

private fun checkNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

private fun checkBatteryIgnored(context: Context): Boolean {
    val powerManager = context.getSystemService(PowerManager::class.java)
    return powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
}

private fun resolveDisplayName(context: Context, uri: Uri): String {
    var displayName: String? = null
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    displayName = cursor.getString(index)
                }
            }
        }
    }
    return displayName ?: uri.lastPathSegment ?: "audio"
}
