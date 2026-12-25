package com.example.ui.screens

import android.Manifest
import android.app.AlarmManager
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.example.data.local.DailyGoalItemEntity
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.model.DailyFocusGoalHelper
import com.example.data.model.SoundSourceType
import com.example.data.model.TypicalActivityProfile
import com.example.data.repository.AppSettings
import com.example.service.FloatingTimerOverlayCard
import com.example.service.ScreenActivityMonitor
import com.example.service.TimerPhase
import com.example.service.TimerRunStatus
import com.example.service.TimerState
import com.example.ui.components.ActivityScheduleTimeDialog
import com.example.ui.components.DailyFocusGoalConfigDialog
import com.example.ui.components.DateFormatCache
import com.example.ui.components.formatGoalDuration
import com.example.ui.components.longPressTextPreview
import com.example.ui.components.resolveSessionDisplayColor
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WorkIndigo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

internal enum class SettingsSectionKey(val testTag: String, val labelRes: Int) {
    GOAL("settings_jump_goal", R.string.settings_jump_goal),
    OVERLAY("settings_jump_overlay", R.string.settings_jump_overlay),
    TRANSITIONS("settings_jump_transitions", R.string.settings_jump_transitions),
    SOUND("settings_jump_sound", R.string.settings_jump_sound),
    ACTIVITIES("settings_jump_activities", R.string.settings_jump_activities),
    BACKUP("settings_jump_backup", R.string.settings_jump_backup),
    PERMISSIONS("settings_jump_permissions", R.string.settings_jump_permissions),
}

internal fun resolveActiveSettingsSection(
    scrollValue: Int,
    maxScrollValue: Int,
    sectionOffsets: Map<SettingsSectionKey, Int>,
    thresholdPx: Int,
): SettingsSectionKey {
    val entries = SettingsSectionKey.entries
    if (maxScrollValue > 0 && scrollValue >= maxScrollValue - 4) {
        return entries.lastOrNull { it in sectionOffsets } ?: entries.last()
    }
    val cutoff = scrollValue + thresholdPx
    var active = entries.first()
    for (section in entries) {
        val offset = sectionOffsets[section] ?: continue
        if (offset <= cutoff) {
            active = section
        }
    }
    return active
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    isSoundPlaying: Boolean,
    titleColorMap: Map<String, Long> = emptyMap(),
    typicalActivityProfiles: List<TypicalActivityProfile> = emptyList(),
    dailyGoalItems: List<DailyGoalItemEntity> = emptyList(),
    presets: List<PresetEntity> = emptyList(),
    history: List<SessionHistoryEntity> = emptyList(),
    onOverlayAlphaChange: (Float) -> Unit,
    onOverlayScaleChange: (Float) -> Unit,
    onAutoShowOverlayChange: (Boolean) -> Unit,
    onOverlayAutoHide5SecChange: (Boolean) -> Unit = {},
    onAutoStartBreakChange: (Boolean) -> Unit,
    onAutoStartWorkChange: (Boolean) -> Unit,
    onSoundSourceChange: (SoundSourceType) -> Unit,
    onCustomSoundSelected: (String?, String?) -> Unit,
    onToggleTestSound: () -> Unit,
    onTrackTypicalActivitiesChange: (Boolean) -> Unit = {},
    onActivitySnoozeMinutesChange: (Int) -> Unit = {},
    onSaveActivitySchedule: (TypicalActivityProfile, Int, Int) -> Unit = { _, _, _ -> },
    onClearActivitySchedule: (String) -> Unit = {},
    onDailyFocusGoalMinutesChange: (Int) -> Unit = {},
    onSaveDailyGoalPlan: (List<DailyGoalItemEntity>) -> Unit = {},
    onExportBackup: suspend () -> String,
    onImportBackup: suspend (BackupPayload, ImportMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val navRowState = rememberLazyListState()
    val sectionOffsets = remember { mutableStateMapOf<SettingsSectionKey, Int>() }
    var activeJumpSection by remember { mutableStateOf(SettingsSectionKey.GOAL) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var showDailyGoalDialog by remember { mutableStateOf(false) }
    var schedulingProfile by remember { mutableStateOf<TypicalActivityProfile?>(null) }

    val scrollThresholdPx = remember(density) { with(density) { 48.dp.roundToPx() } }
    val scrollMarginPx = remember(density) { with(density) { 12.dp.roundToPx() } }
    val observedSection by remember(scrollThresholdPx) {
        derivedStateOf {
            resolveActiveSettingsSection(
                scrollValue = scrollState.value,
                maxScrollValue = scrollState.maxValue,
                sectionOffsets = sectionOffsets,
                thresholdPx = scrollThresholdPx,
            )
        }
    }

    LaunchedEffect(observedSection, isProgrammaticScroll) {
        if (!isProgrammaticScroll) {
            activeJumpSection = observedSection
        }
    }

    LaunchedEffect(activeJumpSection) {
        val targetIndex = SettingsSectionKey.entries.indexOf(activeJumpSection)
        if (targetIndex >= 0) {
            val isFullyVisible = navRowState.layoutInfo.visibleItemsInfo.any { info ->
                info.index == targetIndex &&
                    info.offset >= navRowState.layoutInfo.viewportStartOffset &&
                    (info.offset + info.size) <= navRowState.layoutInfo.viewportEndOffset
            }
            if (!isFullyVisible) {
                navRowState.animateScrollToItem(targetIndex)
            }
        }
    }
    val productiveCandidates = remember(presets, history, titleColorMap) {
        DailyFocusGoalHelper.buildProductiveGoalCandidates(
            presets = presets,
            history = history,
            titleColorMap = titleColorMap,
        )
    }

    var hasOverlayPerm by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasNotificationPerm by remember { mutableStateOf(checkNotificationPermission(context)) }
    var isIgnoringBattery by remember { mutableStateOf(checkBatteryIgnored(context)) }
    var hasExactAlarmPerm by remember { mutableStateOf(checkExactAlarmPermission(context)) }
    var hasAccessibilityPerm by remember {
        mutableStateOf(ScreenActivityMonitor.isAccessibilityServiceEnabled(context))
    }
    val liveAccessibilityConnected by ScreenActivityMonitor.accessibilityConnected.collectAsState()
    val hasAccessibilityEnabled = hasAccessibilityPerm || liveAccessibilityConnected
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }

    var pendingImportPayload by remember { mutableStateOf<BackupPayload?>(null) }
    var backupStatusMessage by remember { mutableStateOf<String?>(null) }
    var backupStatusError by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasOverlayPerm = Settings.canDrawOverlays(context)
        hasNotificationPerm = checkNotificationPermission(context)
        isIgnoringBattery = checkBatteryIgnored(context)
        hasExactAlarmPerm = checkExactAlarmPermission(context)
        hasAccessibilityPerm = ScreenActivityMonitor.isAccessibilityServiceEnabled(context)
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
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
                .align(Alignment.TopCenter),
        ) {
            val isScrolled by remember { derivedStateOf { scrollState.value > 0 } }
            val barColor by animateColorAsState(
                targetValue = if (isScrolled) {
                    MaterialTheme.colorScheme.surfaceContainerLow
                } else {
                    MaterialTheme.colorScheme.background
                },
                animationSpec = tween(180),
                label = "settingsNavBarBg",
            )

            Surface(
                color = barColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LazyRow(
                        state = navRowState,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_quick_nav_bar"),
                    ) {
                        items(SettingsSectionKey.entries, key = { it.name }) { section ->
                            FilterChip(
                                selected = activeJumpSection == section,
                                onClick = {
                                    activeJumpSection = section
                                    val offset = sectionOffsets[section]
                                    if (offset != null || section == SettingsSectionKey.entries.first()) {
                                        scope.launch {
                                            isProgrammaticScroll = true
                                            try {
                                                val targetY = if (section == SettingsSectionKey.entries.first()) {
                                                    0
                                                } else {
                                                    ((offset ?: 0) - scrollMarginPx).coerceAtLeast(0)
                                                }
                                                scrollState.animateScrollTo(targetY)
                                            } finally {
                                                isProgrammaticScroll = false
                                            }
                                        }
                                    }
                                },
                                label = { Text(stringResource(section.labelRes)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag(section.testTag),
                            )
                        }
                    }
                    if (isScrolled) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        )
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )

            // 0. Daily Focus Goal
            SettingsSectionCard(
                title = stringResource(R.string.settings_section_daily_goal),
                modifier = Modifier.onGloballyPositioned { coords ->
                    val y = coords.positionInParent().y.roundToInt()
                    if (sectionOffsets[SettingsSectionKey.GOAL] != y) sectionOffsets[SettingsSectionKey.GOAL] = y
                },
            ) {
                val effectiveGoalMinutes = if (dailyGoalItems.isNotEmpty()) {
                    dailyGoalItems.sumOf { it.targetMinutes.coerceAtLeast(1) }
                } else {
                    settings.dailyFocusGoalMinutes
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (dailyGoalItems.isNotEmpty()) {
                            stringResource(
                                R.string.settings_daily_goal_plan_summary,
                                dailyGoalItems.size,
                                formatGoalDuration(effectiveGoalMinutes * 60, showSeconds = false),
                            )
                        } else {
                            stringResource(R.string.settings_daily_goal_desc)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = WorkIndigo.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = formatGoalDuration(effectiveGoalMinutes * 60, showSeconds = false),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            color = WorkIndigo,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                if (dailyGoalItems.isEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        DailyFocusGoalHelper.PRESET_MINUTES.forEach { presetMin ->
                            FilterChip(
                                selected = settings.dailyFocusGoalMinutes == presetMin,
                                onClick = { onDailyFocusGoalMinutesChange(presetMin) },
                                label = {
                                    Text(formatGoalDuration(presetMin * 60, showSeconds = false))
                                },
                                modifier = Modifier.testTag("settings_goal_chip_$presetMin"),
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showDailyGoalDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("settings_custom_goal_button"),
                ) {
                    Text(
                        stringResource(
                            if (dailyGoalItems.isNotEmpty()) R.string.settings_daily_goal_edit_plan_btn
                            else R.string.settings_daily_goal_edit_plan_btn,
                        )
                    )
                }
            }

            // 1. Floating Window: Opacity + Size + Preview
            SettingsSectionCard(
                title = stringResource(R.string.settings_section_overlay),
                modifier = Modifier.onGloballyPositioned { coords ->
                    val y = coords.positionInParent().y.roundToInt()
                    if (sectionOffsets[SettingsSectionKey.OVERLAY] != y) sectionOffsets[SettingsSectionKey.OVERLAY] = y
                },
            ) {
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
                    val previewAccentColor = resolveSessionDisplayColor(
                        title = settings.workTitle,
                        isWork = true,
                        titleColorMap = titleColorMap,
                    )
                    Box(modifier = Modifier.alpha(settings.overlayAlpha)) {
                        FloatingTimerOverlayCard(
                            state = TimerState(
                                phase = TimerPhase.WORK,
                                status = TimerRunStatus.RUNNING,
                                workTitle = settings.workTitle,
                                remainingSec = (settings.workDurationMinutes * 60 - 1).coerceAtLeast(60),
                                totalPhaseSec = settings.workDurationMinutes * 60,
                            ),
                            scale = settings.overlayScale,
                            autoHide5Sec = settings.overlayAutoHide5Sec,
                            sessionAccentColor = previewAccentColor,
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

                SettingsSwitchRow(
                    title = stringResource(R.string.settings_overlay_auto_hide_5sec),
                    subtitle = stringResource(R.string.settings_overlay_auto_hide_5sec_desc),
                    checked = settings.overlayAutoHide5Sec,
                    onCheckedChange = onOverlayAutoHide5SecChange,
                    testTag = "auto_hide_5sec_switch",
                )

                if (settings.overlayAutoHide5Sec) {
                    OverlayWakeStatusCard(
                        hasAccessibilityEnabled = hasAccessibilityEnabled,
                        onEnableClick = { showAccessibilityDisclosure = true },
                    )
                }
            }

            // 2. Auto Transitions
            SettingsSectionCard(
                title = stringResource(R.string.settings_section_transitions),
                modifier = Modifier.onGloballyPositioned { coords ->
                    val y = coords.positionInParent().y.roundToInt()
                    if (sectionOffsets[SettingsSectionKey.TRANSITIONS] != y) sectionOffsets[SettingsSectionKey.TRANSITIONS] = y
                },
            ) {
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
            SettingsSectionCard(
                title = stringResource(R.string.settings_section_sound),
                modifier = Modifier.onGloballyPositioned { coords ->
                    val y = coords.positionInParent().y.roundToInt()
                    if (sectionOffsets[SettingsSectionKey.SOUND] != y) sectionOffsets[SettingsSectionKey.SOUND] = y
                },
            ) {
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

                val selectedFileText = settings.customSoundName?.let {
                    stringResource(R.string.settings_selected_file, it)
                } ?: stringResource(R.string.settings_no_file)
                Text(
                    text = selectedFileText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.longPressTextPreview(
                        title = stringResource(R.string.sound_source_custom),
                        body = selectedFileText,
                        accentColor = WorkIndigo,
                    ),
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

            // 4. Typical Activities Tracking & Reminders
            SettingsSectionCard(
                title = stringResource(R.string.settings_section_activities),
                modifier = Modifier.onGloballyPositioned { coords ->
                    val y = coords.positionInParent().y.roundToInt()
                    if (sectionOffsets[SettingsSectionKey.ACTIVITIES] != y) sectionOffsets[SettingsSectionKey.ACTIVITIES] = y
                },
            ) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_track_activities),
                    subtitle = stringResource(R.string.settings_track_activities_desc),
                    checked = settings.trackTypicalActivities,
                    onCheckedChange = onTrackTypicalActivitiesChange,
                    testTag = "track_typical_activities_switch",
                )

                Text(
                    text = stringResource(R.string.settings_activity_snooze_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(15, 30, 45, 60).forEach { mins ->
                        FilterChip(
                            selected = settings.activitySnoozeMinutes == mins,
                            onClick = { onActivitySnoozeMinutesChange(mins) },
                            label = { Text(stringResource(R.string.minutes_short, mins)) },
                            modifier = Modifier.testTag("settings_snooze_chip_$mins"),
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                Text(
                    text = stringResource(R.string.settings_activity_list_header),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                if (typicalActivityProfiles.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_activity_no_detected),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        typicalActivityProfiles.forEach { profile ->
                            val accent = profile.colorArgb?.let { Color(it) } ?: WorkIndigo
                            val timeStr = profile.formattedPreferredTime()
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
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
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(accent),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        val subtitle = when {
                                            timeStr != null && profile.isUserConfiguredTime ->
                                                stringResource(R.string.settings_activity_time_set, timeStr)
                                            timeStr != null ->
                                                stringResource(R.string.settings_activity_time_auto, timeStr)
                                            else ->
                                                stringResource(R.string.settings_activity_time_unset, profile.sessionCount)
                                        }
                                        Column(
                                            modifier = Modifier.longPressTextPreview(
                                                title = profile.displayTitle,
                                                body = "$subtitle • ${profile.typicalWorkMinutes} min",
                                                accentColor = accent,
                                            ),
                                        ) {
                                            Text(
                                                text = profile.displayTitle,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { schedulingProfile = profile },
                                            modifier = Modifier.testTag("settings_schedule_activity_${profile.normalizedTitle}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = stringResource(R.string.activity_action_set_time),
                                                tint = accent,
                                            )
                                        }
                                        if (profile.isUserConfiguredTime) {
                                            IconButton(
                                                onClick = { onClearActivitySchedule(profile.normalizedTitle) },
                                                modifier = Modifier.testTag("settings_clear_activity_${profile.normalizedTitle}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = stringResource(R.string.activity_clear_schedule),
                                                    tint = AlertCoral,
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

            // 5. Backup & Restore (JSON Export / Import)
            SettingsSectionCard(
                title = stringResource(R.string.settings_section_backup),
                modifier = Modifier.onGloballyPositioned { coords ->
                    val y = coords.positionInParent().y.roundToInt()
                    if (sectionOffsets[SettingsSectionKey.BACKUP] != y) sectionOffsets[SettingsSectionKey.BACKUP] = y
                },
            ) {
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
                            val dateStamp = DateFormatCache.format("yyyy-MM-dd", System.currentTimeMillis(), Locale.US)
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

            // 6. Permissions & Battery Optimization
            SettingsSectionCard(
                title = stringResource(R.string.settings_section_permissions),
                modifier = Modifier.onGloballyPositioned { coords ->
                    val y = coords.positionInParent().y.roundToInt()
                    if (sectionOffsets[SettingsSectionKey.PERMISSIONS] != y) sectionOffsets[SettingsSectionKey.PERMISSIONS] = y
                },
            ) {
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
                PermissionRow(
                    icon = Icons.Rounded.Schedule,
                    title = stringResource(R.string.perm_exact_alarm_title),
                    subtitle = stringResource(R.string.perm_exact_alarm_desc),
                    granted = hasExactAlarmPerm,
                    onClick = { openExactAlarmSettings(context) },
                    testTag = "perm_exact_alarm_button",
                )
                PermissionRow(
                    icon = Icons.Rounded.TouchApp,
                    title = stringResource(R.string.perm_accessibility_title),
                    subtitle = stringResource(R.string.perm_accessibility_desc),
                    granted = hasAccessibilityEnabled,
                    onClick = { showAccessibilityDisclosure = true },
                    testTag = "perm_accessibility_button",
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            }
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
    schedulingProfile?.let { profile ->
        ActivityScheduleTimeDialog(
            profile = profile,
            defaultSnoozeMinutes = settings.activitySnoozeMinutes,
            onDismiss = { schedulingProfile = null },
            onSaveTime = { hour, minute ->
                onSaveActivitySchedule(profile, hour, minute)
            },
            onSnooze = null,
            onClearSchedule = {
                onClearActivitySchedule(profile.normalizedTitle)
            },
        )
    }
    if (showDailyGoalDialog) {
        DailyFocusGoalConfigDialog(
            currentTargetMinutes = settings.dailyFocusGoalMinutes,
            currentTotalSeconds = null,
            currentGoalItems = dailyGoalItems,
            productiveCandidates = productiveCandidates,
            titleColorMap = titleColorMap,
            onDismiss = { showDailyGoalDialog = false },
            onSaveMinutes = onDailyFocusGoalMinutesChange,
            onSavePlan = onSaveDailyGoalPlan,
        )
    }
    if (showAccessibilityDisclosure) {
        AccessibilityDisclosureDialog(
            onConfirm = {
                showAccessibilityDisclosure = false
                openAccessibilitySettings(context)
            },
            onDismiss = { showAccessibilityDisclosure = false },
        )
    }
}

@Composable
internal fun OverlayWakeStatusCard(
    hasAccessibilityEnabled: Boolean,
    onEnableClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (hasAccessibilityEnabled) {
            BreakEmerald.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (hasAccessibilityEnabled) {
                BreakEmerald.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            },
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("overlay_wake_status_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (hasAccessibilityEnabled) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.TouchApp
                    },
                    contentDescription = null,
                    tint = if (hasAccessibilityEnabled) {
                        BreakEmerald
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(
                        if (hasAccessibilityEnabled) {
                            R.string.settings_overlay_wake_active
                        } else {
                            R.string.settings_overlay_wake_fallback
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasAccessibilityEnabled) {
                        BreakEmerald
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (!hasAccessibilityEnabled) {
                TextButton(
                    onClick = onEnableClick,
                    modifier = Modifier
                        .align(Alignment.End)
                        .minimumInteractiveComponentSize()
                        .testTag("overlay_wake_enable_btn"),
                ) {
                    Text(stringResource(R.string.settings_overlay_wake_setup_cta))
                }
            }
        }
    }
}

@Composable
internal fun AccessibilityDisclosureDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_accessibility_disclosure_title)) },
        text = {
            Text(
                text = stringResource(R.string.settings_accessibility_disclosure_body),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("accessibility_disclosure_confirm_btn"),
            ) {
                Text(stringResource(R.string.settings_accessibility_disclosure_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("accessibility_disclosure_cancel_btn"),
            ) {
                Text(stringResource(R.string.cancel))
            }
        },
        modifier = Modifier.testTag("accessibility_disclosure_dialog"),
    )
}

@Composable
private fun SettingsSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.40f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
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
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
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
internal fun PermissionRow(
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
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag),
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

private fun checkExactAlarmPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager?.canScheduleExactAlarms() == true
    } else {
        true
    }
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val intent = Intent(
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

private fun openAccessibilitySettings(context: Context) {
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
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
