package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.DailyGoalItemEntity
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryEntity
import com.example.data.local.TitleColorEntity
import com.example.data.model.DailyFocusGoalHelper
import com.example.data.model.DailyGoalTaskCandidate
import com.example.data.model.SessionPurpose
import com.example.data.model.SessionTimingMode
import com.example.data.model.TitleColorHelper
import com.example.data.model.TypicalActivityProfile
import com.example.data.model.TypicalActivitySuggestion
import com.example.data.model.TypicalActivitySuggestionKind
import com.example.data.repository.AppSettings
import com.example.service.TimerForegroundService
import com.example.service.TimerPhase
import com.example.service.TimerRunStatus
import com.example.service.TimerState
import com.example.ui.QuickPresetItem
import com.example.ui.QuickPresetSource
import com.example.ui.components.ActivityScheduleTimeDialog
import com.example.ui.components.ClearFieldTrailingIcon
import com.example.ui.components.DailyFocusGoalCard
import com.example.ui.components.DailyFocusGoalConfigDialog
import com.example.ui.components.DurationHmField
import com.example.ui.components.FullTextPreviewHost
import com.example.ui.components.SessionPurposeBadge
import com.example.ui.components.SessionPurposeSelector
import com.example.ui.components.TitleColorPickerSection
import com.example.ui.components.TitleFieldWithSuggestionsAndAutofill
import com.example.ui.components.formatDurationHm
import com.example.ui.components.formatGoalDuration
import com.example.ui.components.longPressTextPreview
import com.example.ui.components.parseDurationMinutes
import com.example.ui.components.rememberFullTextPreviewTrigger
import com.example.ui.components.resolveSessionDisplayColor
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BreakEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WorkIndigo
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainTimerScreen(
    timerState: TimerState,
    settings: AppSettings,
    quickPresets: List<QuickPresetItem>,
    presets: List<PresetEntity>,
    history: List<SessionHistoryEntity>,
    tagHistory: List<TagHistoryEntity>,
    titleColors: List<TitleColorEntity>,
    titleColorMap: Map<String, Long>,
    dailyGoalItems: List<DailyGoalItemEntity> = emptyList(),
    typicalActivityProfiles: List<TypicalActivityProfile> = emptyList(),
    activeTypicalSuggestion: TypicalActivitySuggestion? = null,
    hasOverlayPermission: Boolean,
    hasNotificationPermission: Boolean,
    onTogglePlayPause: () -> Unit,
    onStartNextPhase: () -> Unit,
    onStopAndReset: () -> Unit,
    onSkipPhase: () -> Unit,
    onAdjustMinutes: (Int) -> Unit,
    onSwitchPhase: (TimerPhase) -> Unit,
    onSetTimingMode: (SessionTimingMode) -> Unit = {},
    onSetStopwatchAlertMinutes: (Int) -> Unit = {},
    onToggleOverlay: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onStopSound: () -> Unit,
    onSaveSessionSetup: (Int, Int, Boolean, String, String, String, List<String>, SessionPurpose, Long?) -> Unit,
    onRenameTagEverywhere: (String, String) -> Unit,
    onApplyQuickPreset: (QuickPresetItem, Boolean) -> Unit,
    onToggleQuickPresetPinned: (QuickPresetItem) -> Unit,
    onStartTypicalSuggestion: (TypicalActivityProfile) -> Unit = {},
    onSaveActivitySchedule: (TypicalActivityProfile, Int, Int) -> Unit = { _, _, _ -> },
    onSnoozeTypicalActivity: (TypicalActivityProfile, Int) -> Unit = { _, _ -> },
    onDismissTypicalActivityToday: (TypicalActivityProfile) -> Unit = {},
    onClearActivitySchedule: (String) -> Unit = {},
    onDailyFocusGoalMinutesChange: (Int) -> Unit = {},
    onSaveDailyGoalPlan: (List<DailyGoalItemEntity>) -> Unit = {},
    onLoadGoalTask: (String, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    var showSessionEditor by remember { mutableStateOf(false) }
    var showDailyGoalDialog by remember { mutableStateOf(false) }
    var showStopwatchTargetDialog by remember { mutableStateOf(false) }
    var schedulingProfile by remember { mutableStateOf<TypicalActivityProfile?>(null) }

    val dailyGoalProgress = remember(history, timerState, settings.dailyFocusGoalMinutes, dailyGoalItems) {
        DailyFocusGoalHelper.computeTodayProgress(
            history = history,
            timerState = timerState,
            targetMinutes = settings.dailyFocusGoalMinutes,
            goalItems = dailyGoalItems,
        )
    }
    val productiveCandidates = remember(presets, history, titleColorMap) {
        DailyFocusGoalHelper.buildProductiveGoalCandidates(
            presets = presets,
            history = history,
            titleColorMap = titleColorMap,
        )
    }
    val bannerItems = remember(activeTypicalSuggestion, typicalActivityProfiles, productiveCandidates, titleColorMap) {
        buildUnifiedBannerActivityItems(
            activeSuggestion = activeTypicalSuggestion,
            typicalProfiles = typicalActivityProfiles,
            goalCandidates = productiveCandidates,
            titleColorMap = titleColorMap,
        )
    }
    val selectedGoalKeys = remember(dailyGoalItems) {
        dailyGoalItems
            .map { it.normalizedTitle.ifBlank { TitleColorHelper.normalizeTitleKey(it.displayTitle) } }
            .toSet()
    }

    val isWork = timerState.isStopwatch || timerState.phase == TimerPhase.WORK
    val phaseAccentColor by animateColorAsState(
        targetValue = if (isWork) WorkIndigo else BreakEmerald,
        animationSpec = tween(180),
        label = "phaseAccent",
    )
    val accentColor = phaseAccentColor
    val sessionPillColor = resolveSessionDisplayColor(
        title = timerState.activeTitle,
        isWork = isWork,
        titleColorMap = titleColorMap,
    )
    val bgColor = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val glow = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.14f),
                        bgColor,
                    ),
                    center = Offset(size.width / 2f, size.height * 0.28f),
                    radius = size.maxDimension * 0.65f,
                )
                onDrawBehind {
                    drawRect(brush = glow)
                }
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 620.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            // Compact Top Bar: App identity + completed counter
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                if (timerState.completedWorkCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = stringResource(R.string.sessions_today_badge, timerState.completedWorkCount),
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Notification permission helper banner
            AnimatedVisibility(visible = !hasNotificationPermission) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, AlertCoral.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = AlertCoral,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.notification_perm_needed),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(onClick = onRequestNotificationPermission) {
                            Text(stringResource(R.string.notification_perm_cta))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Sound Alert Active Banner
            AnimatedVisibility(visible = timerState.isSoundPlaying) {
                Surface(
                    color = AlertCoral.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, AlertCoral),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = AlertCoral,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.sound_alert_active),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Button(
                            onClick = onStopSound,
                            colors = ButtonDefaults.buttonColors(containerColor = AlertCoral),
                            modifier = Modifier.testTag("stop_sound_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_stop_sound))
                        }
                    }
                }
            }

            // Awaiting manual confirmation banner
            AnimatedVisibility(visible = timerState.status == TimerRunStatus.AWAITING_NEXT) {
                val nextIsBreak = timerState.nextPhase == TimerPhase.BREAK
                val nextColor = if (nextIsBreak) BreakEmerald else WorkIndigo
                Surface(
                    color = nextColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, nextColor),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = nextColor,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (nextIsBreak) {
                                    stringResource(R.string.status_awaiting_break)
                                } else {
                                    stringResource(R.string.status_awaiting_work)
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onStartNextPhase,
                            colors = ButtonDefaults.buttonColors(containerColor = nextColor),
                            modifier = Modifier.testTag("confirm_next_phase_button"),
                        ) {
                            Text(
                                text = if (nextIsBreak) {
                                    stringResource(R.string.action_start_break)
                                } else {
                                    stringResource(R.string.action_start_work)
                                },
                            )
                        }
                    }
                }
            }

            // Unified Regular Activity & Task Switcher Banner (with inline < / > arrows and Daily Goal toggle)
            AnimatedVisibility(visible = bannerItems.isNotEmpty() && !timerState.isSoundPlaying) {
                TypicalActivityBannerCard(
                    items = bannerItems,
                    selectedGoalKeys = selectedGoalKeys,
                    defaultSnoozeMinutes = settings.activitySnoozeMinutes,
                    onStart = { item -> onStartTypicalSuggestion(item.profile) },
                    onConfigureTime = { item -> schedulingProfile = item.profile },
                    onSnooze = { item -> onSnoozeTypicalActivity(item.profile, settings.activitySnoozeMinutes) },
                    onDismissToday = { item -> onDismissTypicalActivityToday(item.profile) },
                    onToggleGoalCandidate = { candidate ->
                        val existing = dailyGoalItems.firstOrNull {
                            it.normalizedTitle.ifBlank { TitleColorHelper.normalizeTitleKey(it.displayTitle) } == candidate.normalizedTitle
                        }
                        val nextPlan = if (existing != null) {
                            dailyGoalItems.filterNot { it.id == existing.id && it.normalizedTitle == existing.normalizedTitle }
                        } else {
                            dailyGoalItems + DailyGoalItemEntity(
                                normalizedTitle = candidate.normalizedTitle,
                                displayTitle = candidate.displayTitle,
                                targetMinutes = candidate.suggestedMinutes,
                                presetId = candidate.presetId,
                                sortOrder = dailyGoalItems.size,
                                createdAt = System.currentTimeMillis(),
                            )
                        }
                        onSaveDailyGoalPlan(nextPlan)
                    },
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            // Compact Daily Focus Goal Tracker Card
            DailyFocusGoalCard(
                progress = dailyGoalProgress,
                titleColorMap = titleColorMap,
                onConfigureClick = { showDailyGoalDialog = true },
                onTaskClick = { task -> onLoadGoalTask(task.displayTitle, task.targetMinutes) },
                modifier = Modifier.padding(bottom = 10.dp),
            )

            // Timer / Stopwatch Mode Switcher
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.padding(bottom = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(3.dp),
                ) {
                    PhaseTab(
                        label = stringResource(R.string.mode_timer),
                        selected = !timerState.isStopwatch,
                        accent = accentColor,
                        onClick = { onSetTimingMode(SessionTimingMode.TIMER) },
                        modifier = Modifier.testTag("mode_timer_chip"),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    PhaseTab(
                        label = stringResource(R.string.mode_stopwatch),
                        selected = timerState.isStopwatch,
                        accent = accentColor,
                        onClick = { onSetTimingMode(SessionTimingMode.STOPWATCH) },
                        modifier = Modifier.testTag("mode_stopwatch_chip"),
                    )
                }
            }

            // Enlarged Cached Hero Dial: Session Context Card at top, Work/Break or Stopwatch target below, then digits
            TimerDialWithPhaseTabs(
                timerState = timerState,
                workMinutes = settings.workDurationMinutes,
                breakMinutes = settings.breakDurationMinutes,
                breakEnabled = settings.breakEnabled,
                description = settings.sessionDescription,
                tags = settings.sessionTags,
                accentColor = accentColor,
                sessionPillColor = sessionPillColor,
                onSwitchPhase = onSwitchPhase,
                onEditSessionClick = { showSessionEditor = true },
                onEditStopwatchTargetClick = { showStopwatchTargetDialog = true },
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Unified Control Row: Reset | Floating Window | Play/Pause | Skip | +5m
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                FilledTonalIconButton(
                    onClick = onStopAndReset,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("reset_button"),
                ) {
                    Icon(
                        imageVector = if (timerState.status == TimerRunStatus.IDLE) Icons.Rounded.Refresh else Icons.Rounded.Stop,
                        contentDescription = stringResource(R.string.action_reset),
                    )
                }

                // Floating Window Toggle integrated cleanly in the control row
                val overlayTint = when {
                    !hasOverlayPermission -> AlertCoral
                    timerState.isOverlayVisible -> accentColor
                    timerState.isOverlayAutoHiddenStandby -> accentColor.copy(alpha = 0.85f)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val overlayContainer = when {
                    !hasOverlayPermission -> AlertCoral.copy(alpha = 0.16f)
                    timerState.isOverlayVisible -> accentColor.copy(alpha = 0.20f)
                    timerState.isOverlayAutoHiddenStandby -> accentColor.copy(alpha = 0.11f)
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                }
                FilledTonalIconButton(
                    onClick = {
                        if (hasOverlayPermission) onToggleOverlay() else onRequestOverlayPermission()
                    },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = overlayContainer,
                        contentColor = overlayTint,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("overlay_toggle_chip"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureInPictureAlt,
                        contentDescription = when {
                            !hasOverlayPermission -> stringResource(R.string.overlay_permission_cta)
                            timerState.isOverlayVisible -> stringResource(R.string.floating_window_active)
                            else -> stringResource(R.string.floating_window_toggle)
                        },
                    )
                }

                Button(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (timerState.status == TimerRunStatus.RUNNING) {
                            Icons.Rounded.Pause
                        } else {
                            Icons.Rounded.PlayArrow
                        },
                        contentDescription = if (timerState.status == TimerRunStatus.RUNNING) {
                            stringResource(R.string.action_pause)
                        } else {
                            stringResource(R.string.action_start)
                        },
                        modifier = Modifier.size(30.dp),
                    )
                }

                FilledTonalIconButton(
                    onClick = onSkipPhase,
                    enabled = !timerState.isStopwatch,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("skip_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.action_skip),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            QuickTimeAdjustRow(
                timerStatus = timerState.status,
                isStopwatch = timerState.isStopwatch,
                elapsedActiveSec = timerState.elapsedActiveSec,
                stopwatchAlertMinutes = timerState.stopwatchAlertMinutes,
                accentColor = accentColor,
                onAdjustMinutes = onAdjustMinutes,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Quick-Start Presets Strip: Recent Sessions + Manually Pinned Presets (long-press to Pin/Unpin)
            if (quickPresets.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.quick_presets_header),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(quickPresets, key = { it.key }) { item ->
                        QuickPresetCard(
                            item = item,
                            titleColor = resolveSessionDisplayColor(
                                title = item.title,
                                isWork = true,
                                titleColorMap = titleColorMap,
                            ),
                            onStart = { onApplyQuickPreset(item, true) },
                            onLoadOnly = { onApplyQuickPreset(item, false) },
                            onTogglePin = { onToggleQuickPresetPinned(item) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showSessionEditor) {
        UnifiedSessionEditorDialog(
            initialWorkMinutes = settings.workDurationMinutes,
            initialBreakMinutes = settings.breakDurationMinutes,
            initialBreakEnabled = settings.breakEnabled,
            initialWorkTitle = settings.workTitle,
            initialBreakTitle = settings.breakTitle,
            initialDescription = settings.sessionDescription,
            initialTags = settings.sessionTags,
            initialWorkPurpose = settings.workPurpose,
            presets = presets,
            history = history,
            tagHistory = tagHistory,
            titleColors = titleColors,
            titleColorMap = titleColorMap,
            onRenameTagEverywhere = onRenameTagEverywhere,
            onDismiss = { showSessionEditor = false },
            onSave = { wMin, bMin, bEnabled, wTitle, bTitle, desc, tags, purpose, colorArgb ->
                onSaveSessionSetup(wMin, bMin, bEnabled, wTitle, bTitle, desc, tags, purpose, colorArgb)
                showSessionEditor = false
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
            onSnooze = { snoozeMin ->
                onSnoozeTypicalActivity(profile, snoozeMin)
            },
            onClearSchedule = {
                onClearActivitySchedule(profile.normalizedTitle)
            },
        )
    }

    if (showDailyGoalDialog) {
        DailyFocusGoalConfigDialog(
            currentTargetMinutes = settings.dailyFocusGoalMinutes,
            currentTotalSeconds = dailyGoalProgress.totalFocusSeconds,
            currentGoalItems = dailyGoalItems,
            productiveCandidates = productiveCandidates,
            titleColorMap = titleColorMap,
            onDismiss = { showDailyGoalDialog = false },
            onSaveMinutes = { minutes ->
                onDailyFocusGoalMinutesChange(minutes)
            },
            onSavePlan = { planItems ->
                onSaveDailyGoalPlan(planItems)
            },
        )
    }

    if (showStopwatchTargetDialog) {
        StopwatchTargetAlertDialog(
            currentMinutes = timerState.stopwatchAlertMinutes,
            onDismiss = { showStopwatchTargetDialog = false },
            onSave = { minutes ->
                onSetStopwatchAlertMinutes(minutes)
                showStopwatchTargetDialog = false
            },
        )
    }
}

private data class BannerActivityItem(
    val profile: TypicalActivityProfile,
    val suggestionKind: TypicalActivitySuggestionKind?,
    val isActiveSuggestion: Boolean,
    val goalCandidate: DailyGoalTaskCandidate?,
)

private fun buildUnifiedBannerActivityItems(
    activeSuggestion: TypicalActivitySuggestion?,
    typicalProfiles: List<TypicalActivityProfile>,
    goalCandidates: List<DailyGoalTaskCandidate>,
    titleColorMap: Map<String, Long>,
): List<BannerActivityItem> {
    val result = mutableListOf<BannerActivityItem>()
    val seenKeys = mutableSetOf<String>()
    val candidateByKey = goalCandidates.associateBy { it.normalizedTitle }

    fun candidateFor(profile: TypicalActivityProfile): DailyGoalTaskCandidate? {
        candidateByKey[profile.normalizedTitle]?.let { return it }
        return if (profile.purpose == SessionPurpose.PRODUCTIVE) {
            DailyGoalTaskCandidate(
                normalizedTitle = profile.normalizedTitle,
                displayTitle = profile.displayTitle,
                suggestedMinutes = profile.typicalWorkMinutes.coerceIn(1, 180),
                presetId = null,
                colorArgb = profile.colorArgb ?: titleColorMap[profile.normalizedTitle],
                fromPreset = false,
            )
        } else {
            null
        }
    }

    if (activeSuggestion != null) {
        val key = activeSuggestion.profile.normalizedTitle
        if (seenKeys.add(key)) {
            result.add(
                BannerActivityItem(
                    profile = activeSuggestion.profile,
                    suggestionKind = activeSuggestion.kind,
                    isActiveSuggestion = true,
                    goalCandidate = candidateFor(activeSuggestion.profile),
                )
            )
        }
    }

    typicalProfiles.forEach { profile ->
        if (seenKeys.add(profile.normalizedTitle)) {
            result.add(
                BannerActivityItem(
                    profile = profile,
                    suggestionKind = null,
                    isActiveSuggestion = false,
                    goalCandidate = candidateFor(profile),
                )
            )
        }
    }

    goalCandidates.forEach { candidate ->
        if (seenKeys.add(candidate.normalizedTitle)) {
            val profile = TypicalActivityProfile(
                normalizedTitle = candidate.normalizedTitle,
                displayTitle = candidate.displayTitle,
                sessionCount = 0,
                typicalWorkMinutes = candidate.suggestedMinutes.coerceIn(1, 180),
                typicalDescription = "",
                typicalTags = emptyList(),
                colorArgb = candidate.colorArgb ?: titleColorMap[candidate.normalizedTitle],
                suggestedHour = null,
                suggestedMinute = 0,
                isUserConfiguredTime = false,
                snoozedUntilMillis = 0L,
                dismissedDateKey = null,
                lastNotifiedDateKey = null,
                doneToday = false,
                purpose = SessionPurpose.PRODUCTIVE,
            )
            result.add(
                BannerActivityItem(
                    profile = profile,
                    suggestionKind = null,
                    isActiveSuggestion = false,
                    goalCandidate = candidate,
                )
            )
        }
    }

    return result
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypicalActivityBannerCard(
    items: List<BannerActivityItem>,
    selectedGoalKeys: Set<String>,
    defaultSnoozeMinutes: Int,
    onStart: (BannerActivityItem) -> Unit,
    onConfigureTime: (BannerActivityItem) -> Unit,
    onSnooze: (BannerActivityItem) -> Unit,
    onDismissToday: (BannerActivityItem) -> Unit,
    onToggleGoalCandidate: (DailyGoalTaskCandidate) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    var rawIndex by rememberSaveable { mutableIntStateOf(0) }
    var slideDirection by remember { mutableIntStateOf(1) }
    val size = items.size
    val safeIndex = ((rawIndex % size) + size) % size
    val current = items[safeIndex]
    val profile = current.profile
    val accent = profile.colorArgb?.let { Color(it) } ?: WorkIndigo
    val timeText = profile.formattedPreferredTime()
    val prevCd = stringResource(R.string.cd_goal_carousel_prev)
    val nextCd = stringResource(R.string.cd_goal_carousel_next)
    val canCycle = size > 1
    val goalCandidate = current.goalCandidate
    val isInGoal = goalCandidate != null && goalCandidate.normalizedTitle in selectedGoalKeys
    val goalActionHint = if (isInGoal) {
        stringResource(R.string.goal_carousel_added_hint)
    } else {
        stringResource(R.string.goal_carousel_tap_to_add)
    }

    val titleText = when (current.suggestionKind) {
        TypicalActivitySuggestionKind.TIME_WINDOW_DUE ->
            stringResource(R.string.activity_banner_due_title, profile.displayTitle)
        TypicalActivitySuggestionKind.FLEXIBLE_SUGGESTION ->
            stringResource(R.string.activity_banner_flexible_title, profile.displayTitle)
        null ->
            stringResource(R.string.activity_banner_flexible_title, profile.displayTitle)
    }
    val baseSubtitle = when (current.suggestionKind) {
        TypicalActivitySuggestionKind.TIME_WINDOW_DUE -> {
            if (timeText != null) {
                stringResource(R.string.activity_banner_due_time, profile.typicalWorkMinutes, timeText)
            } else {
                stringResource(R.string.activity_banner_flexible_desc, profile.typicalWorkMinutes)
            }
        }
        TypicalActivitySuggestionKind.FLEXIBLE_SUGGESTION, null -> {
            stringResource(R.string.activity_banner_flexible_desc, profile.typicalWorkMinutes)
        }
    }
    val counterSuffix = if (size > 1) " • ${safeIndex + 1}/$size" else ""
    val subtitle = "$baseSubtitle$counterSuffix"

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.48f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("typical_activity_banner"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = {
                        slideDirection = -1
                        rawIndex = (safeIndex - 1 + size) % size
                    },
                    enabled = canCycle,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("typical_activity_prev")
                        .semantics { contentDescription = prevCd },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = if (canCycle) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
                        modifier = Modifier.size(22.dp),
                    )
                }

                AnimatedContent(
                    targetState = safeIndex,
                    transitionSpec = {
                        val offsetFactor = if (slideDirection >= 0) 1 else -1
                        (slideInHorizontally(tween(170)) { width -> offsetFactor * width / 5 } + fadeIn(tween(170)))
                            .togetherWith(
                                slideOutHorizontally(tween(150)) { width -> -offsetFactor * width / 5 } + fadeOut(tween(130))
                            )
                    },
                    label = "typicalActivityBannerItem",
                    modifier = Modifier.weight(1f),
                ) { index ->
                    val item = items[index.coerceIn(0, items.lastIndex)]
                    val itemProfile = item.profile
                    val itemAccent = itemProfile.colorArgb?.let { Color(it) } ?: WorkIndigo
                    val itemTitle = if (item.suggestionKind == TypicalActivitySuggestionKind.TIME_WINDOW_DUE) {
                        stringResource(R.string.activity_banner_due_title, itemProfile.displayTitle)
                    } else {
                        stringResource(R.string.activity_banner_flexible_title, itemProfile.displayTitle)
                    }
                    val itemTime = itemProfile.formattedPreferredTime()
                    val itemBaseSub = if (item.suggestionKind == TypicalActivitySuggestionKind.TIME_WINDOW_DUE && itemTime != null) {
                        stringResource(R.string.activity_banner_due_time, itemProfile.typicalWorkMinutes, itemTime)
                    } else {
                        stringResource(R.string.activity_banner_flexible_desc, itemProfile.typicalWorkMinutes)
                    }
                    val itemCounter = if (size > 1) " • ${index + 1}/$size" else ""

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .longPressTextPreview(
                                title = itemProfile.displayTitle,
                                body = "$itemBaseSub$itemCounter",
                                accentColor = itemAccent,
                            ),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(itemAccent),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = itemTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$itemBaseSub$itemCounter",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                IconButton(
                    onClick = {
                        slideDirection = 1
                        rawIndex = (safeIndex + 1) % size
                    },
                    enabled = canCycle,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("typical_activity_next")
                        .semantics { contentDescription = nextCd },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = if (canCycle) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 2.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Button(
                        onClick = { onStart(current) },
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("typical_activity_start_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = stringResource(R.string.activity_action_start),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }

                    FilledTonalButton(
                        onClick = { onConfigureTime(current) },
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("typical_activity_schedule_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = timeText ?: stringResource(R.string.activity_action_set_time),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }

                    if (current.isActiveSuggestion) {
                        OutlinedButton(
                            onClick = { onSnooze(current) },
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("typical_activity_snooze_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Snooze,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = stringResource(R.string.activity_action_snooze_short, defaultSnoozeMinutes),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (goalCandidate != null) {
                        IconButton(
                            onClick = { onToggleGoalCandidate(goalCandidate) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("typical_activity_goal_toggle"),
                        ) {
                            Icon(
                                imageVector = if (isInGoal) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.AddCircleOutline
                                },
                                contentDescription = goalActionHint,
                                tint = if (isInGoal) BreakEmerald else accent,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                    if (current.isActiveSuggestion) {
                        IconButton(
                            onClick = { onDismissToday(current) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("typical_activity_dismiss_today"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.activity_action_dismiss_today),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialSessionContextBlock(
    activeTitle: String,
    description: String,
    tags: List<String>,
    accentColor: Color,
    maxContentWidth: androidx.compose.ui.unit.Dp,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleTags = tags.take(3)
    val overflowCount = (tags.size - visibleTags.size).coerceAtLeast(0)
    val noDescLabel = stringResource(R.string.session_context_no_desc)
    val tagsSummary = if (tags.isNotEmpty()) {
        stringResource(R.string.session_tags_label, tags.joinToString(", ") { "#$it" })
    } else {
        ""
    }
    val fullContextBody = remember(activeTitle, description, tagsSummary, noDescLabel) {
        buildString {
            append(description.trim().ifEmpty { noDescLabel })
            if (tagsSummary.isNotEmpty()) {
                append("\n\n")
                append(tagsSummary)
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .widthIn(max = maxContentWidth)
            .clip(RoundedCornerShape(18.dp))
            .longPressTextPreview(
                title = activeTitle,
                body = fullContextBody,
                accentColor = accentColor,
                onClick = onEditClick,
            )
            .minimumInteractiveComponentSize()
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("session_context_card"),
    ) {
        // Weightless, borderless title capsule sized to the narrower upper chord of the dial
        Surface(
            shape = CircleShape,
            color = accentColor.copy(alpha = 0.11f),
            modifier = Modifier.widthIn(max = maxContentWidth * 0.88f),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = activeTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.session_edit_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        if (description.isNotBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = description.trim(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.86f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = maxContentWidth * 0.92f),
            )
        }

        if (visibleTags.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                visibleTags.forEach { tag ->
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.08f),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                if (overflowCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                    ) {
                        Text(
                            text = "+$overflowCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerDialWithPhaseTabs(
    timerState: TimerState,
    workMinutes: Int,
    breakMinutes: Int,
    breakEnabled: Boolean,
    description: String,
    tags: List<String>,
    accentColor: Color,
    sessionPillColor: Color,
    onSwitchPhase: (TimerPhase) -> Unit,
    onEditSessionClick: () -> Unit,
    onEditStopwatchTargetClick: () -> Unit = {},
) {
    val isWork = timerState.isStopwatch || timerState.phase == TimerPhase.WORK
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val dialSurface = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f)
    val progress = timerState.progress
    val hasMetaLines = description.isNotBlank() || tags.isNotEmpty()

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth(),
    ) {
        val dialSize = maxWidth.coerceIn(312.dp, 360.dp)
        val innerContentMaxWidth = (dialSize * 0.72f).coerceAtLeast(216.dp)

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(dialSize),
        ) {
            // Cached ticks, track & progress arc: avoids reallocating ticks/Brushes per frame on Vivo V20 SE
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val strokePx = 10.dp.toPx()
                        val inset = strokePx / 2f + 8.dp.toPx()
                        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                        val topLeft = Offset(inset, inset)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val tickOuter = size.minDimension / 2f - 1.5.dp.toPx()
                        val tickInner = tickOuter - 4.dp.toPx()
                        val majorTickInner = tickInner - 2.5.dp.toPx()

                        val tickStarts = FloatArray(120)
                        val tickEnds = FloatArray(120)
                        for (i in 0 until 60) {
                            val angleRad = Math.toRadians((i * 6 - 90).toDouble())
                            val cosA = cos(angleRad).toFloat()
                            val sinA = sin(angleRad).toFloat()
                            val startR = if (i % 5 == 0) majorTickInner else tickInner
                            tickStarts[i * 2] = center.x + startR * cosA
                            tickStarts[i * 2 + 1] = center.y + startR * sinA
                            tickEnds[i * 2] = center.x + tickOuter * cosA
                            tickEnds[i * 2 + 1] = center.y + tickOuter * sinA
                        }

                        val progressBrush = Brush.sweepGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.65f),
                                accentColor,
                                accentColor,
                            ),
                            center = center,
                        )
                        val majorColor = trackColor.copy(alpha = 0.85f)
                        val minorColor = trackColor.copy(alpha = 0.42f)
                        val majorWidth = 1.6.dp.toPx()
                        val minorWidth = 1.dp.toPx()
                        val strokeStyle = Stroke(width = strokePx, cap = StrokeCap.Round)

                        onDrawBehind {
                            drawCircle(
                                color = dialSurface,
                                radius = (arcSize.minDimension - strokePx) / 2f,
                                center = center,
                            )
                            for (i in 0 until 60) {
                                val isMajor = i % 5 == 0
                                drawLine(
                                    color = if (isMajor) majorColor else minorColor,
                                    start = Offset(tickStarts[i * 2], tickStarts[i * 2 + 1]),
                                    end = Offset(tickEnds[i * 2], tickEnds[i * 2 + 1]),
                                    strokeWidth = if (isMajor) majorWidth else minorWidth,
                                    cap = StrokeCap.Round,
                                )
                            }
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = strokeStyle,
                            )
                            if (progress > 0f) {
                                drawArc(
                                    brush = progressBrush,
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = strokeStyle,
                                )
                            }
                        }
                    },
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.widthIn(max = innerContentMaxWidth),
            ) {
                // 1. Weightless Session Capsule + Optional Note & Tags above Work/Break tabs
                DialSessionContextBlock(
                    activeTitle = timerState.activeTitle,
                    description = description,
                    tags = tags,
                    accentColor = sessionPillColor,
                    maxContentWidth = innerContentMaxWidth * 0.88f,
                    onEditClick = onEditSessionClick,
                )

                Spacer(modifier = Modifier.height(if (hasMetaLines) 6.dp else 8.dp))

                // 2. Work / Break Switcher OR Stopwatch Target Alert Pill
                if (timerState.isStopwatch) {
                    val hasTarget = timerState.stopwatchAlertMinutes > 0
                    val targetColor = when {
                        timerState.stopwatchAlertFired -> AlertCoral
                        hasTarget -> accentColor
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val targetText = when {
                        timerState.stopwatchAlertFired && hasTarget -> stringResource(
                            R.string.stopwatch_target_reached_badge,
                            formatGoalDuration(timerState.stopwatchAlertMinutes * 60, showSeconds = false),
                        )
                        hasTarget -> stringResource(
                            R.string.stopwatch_target_chip,
                            formatGoalDuration(timerState.stopwatchAlertMinutes * 60, showSeconds = false),
                        )
                        else -> stringResource(R.string.stopwatch_no_target)
                    }
                    Surface(
                        onClick = onEditStopwatchTargetClick,
                        shape = RoundedCornerShape(50),
                        color = targetColor.copy(alpha = if (hasTarget) 0.14f else 0.08f),
                        border = BorderStroke(0.8.dp, targetColor.copy(alpha = 0.42f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("stopwatch_target_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = targetColor,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = targetText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = targetColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.stopwatch_target_dialog_title),
                                tint = targetColor.copy(alpha = 0.78f),
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(2.dp),
                        ) {
                            PhaseTab(
                                label = if (breakEnabled) {
                                    "${stringResource(R.string.phase_work)} ${stringResource(R.string.minutes_compact, workMinutes)}"
                                } else {
                                    "${stringResource(R.string.phase_work)} ${stringResource(R.string.minutes_compact, workMinutes)} • ${stringResource(R.string.no_break_short)}"
                                },
                                selected = isWork,
                                accent = WorkIndigo,
                                onClick = { onSwitchPhase(TimerPhase.WORK) },
                                modifier = Modifier.testTag("phase_work_tab"),
                            )
                            if (breakEnabled) {
                                Spacer(modifier = Modifier.width(2.dp))
                                PhaseTab(
                                    label = "${stringResource(R.string.phase_break)} ${stringResource(R.string.minutes_compact, breakMinutes)}",
                                    selected = !isWork,
                                    accent = BreakEmerald,
                                    onClick = { onSwitchPhase(TimerPhase.BREAK) },
                                    modifier = Modifier.testTag("phase_break_tab"),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (hasMetaLines) 6.dp else 8.dp))

                // 3. Countdown / Elapsed Digits
                val formattedTime = TimerForegroundService.formatTime(timerState.displaySeconds)
                Text(
                    text = formattedTime,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = when {
                        formattedTime.length >= 7 -> 34.sp
                        description.isNotBlank() && tags.isNotEmpty() -> 40.sp
                        else -> 43.sp
                    },
                    letterSpacing = (-1.2).sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("timer_countdown_text"),
                )

                Spacer(modifier = Modifier.height(2.dp))

                // 4. Phase Status
                Text(
                    text = when (timerState.status) {
                        TimerRunStatus.IDLE -> stringResource(R.string.status_idle)
                        TimerRunStatus.RUNNING -> when {
                            timerState.isStopwatch && timerState.stopwatchAlertFired && timerState.stopwatchAlertMinutes > 0 ->
                                stringResource(
                                    R.string.stopwatch_target_reached_badge,
                                    formatGoalDuration(timerState.stopwatchAlertMinutes * 60, showSeconds = false),
                                )
                            timerState.isStopwatch -> stringResource(R.string.stopwatch_running_hint)
                            isWork -> stringResource(R.string.status_running)
                            else -> stringResource(R.string.status_running_break)
                        }
                        TimerRunStatus.PAUSED -> stringResource(R.string.status_paused)
                        TimerRunStatus.AWAITING_NEXT -> stringResource(R.string.overlay_tap_next)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (timerState.isStopwatch && timerState.stopwatchAlertFired) AlertCoral else accentColor,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TagChipBadge(
    text: String,
    accent: Color,
    onClick: (() -> Unit)? = null,
    enableLongPressPreview: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val interactionModifier = when {
        enableLongPressPreview -> {
            val triggerPreview = rememberFullTextPreviewTrigger()
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    onClick = { onClick?.invoke() },
                    onLongClick = { triggerPreview("# $text", text, accent) },
                )
        }
        onClick != null -> Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
        else -> Modifier
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier.then(interactionModifier),
    ) {
        Text(
            text = "# $text",
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun MultiWordTagEditor(
    tags: MutableList<String>,
    tagHistory: List<TagHistoryEntity>,
    onRenameTagEverywhere: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var tagInput by remember { mutableStateOf("") }
    var editingTag by remember { mutableStateOf<String?>(null) }

    fun addTag(raw: String) {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isNotEmpty() && tags.none { it.equals(cleaned, ignoreCase = true) }) {
            tags.add(cleaned)
        }
        tagInput = ""
    }

    val filteredSuggestions = remember(tagInput, tagHistory, tags.toList()) {
        val query = tagInput.trim().lowercase()
        tagHistory
            .map { it.name }
            .filter { candidate ->
                val notAlreadyAdded = tags.none { it.equals(candidate, ignoreCase = true) }
                val matchesQuery = query.isEmpty() || candidate.lowercase().contains(query)
                notAlreadyAdded && matchesQuery
            }
            .take(8)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = tagInput,
            onValueChange = { tagInput = it },
            label = { Text(stringResource(R.string.session_tag_input_label)) },
            singleLine = true,
            trailingIcon = {
                ClearFieldTrailingIcon(
                    text = tagInput,
                    onClear = { tagInput = "" },
                    testTag = "tag_input_field_clear",
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { addTag(tagInput) }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tag_input_field"),
        )
        FilledTonalButton(
            enabled = tagInput.isNotBlank(),
            onClick = { addTag(tagInput) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("add_tag_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.session_tag_add))
        }

        if (filteredSuggestions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.tag_suggestions_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    filteredSuggestions.forEach { suggestion ->
                        val triggerPreview = rememberFullTextPreviewTrigger()
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = { addTag(suggestion) },
                                    onLongClick = { triggerPreview("# $suggestion", suggestion, null) },
                                )
                                .minimumInteractiveComponentSize()
                                .testTag("tag_suggestion_$suggestion"),
                        ) {
                            Text(
                                text = "+ $suggestion",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }

        if (tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                tags.forEachIndexed { index, tag ->
                    InputChip(
                        selected = true,
                        onClick = { editingTag = tag },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.rename_tag_title),
                                modifier = Modifier.size(14.dp),
                            )
                        },
                        label = { Text(tag, style = MaterialTheme.typography.labelMedium) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.delete),
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { tags.removeAt(index) },
                            )
                        },
                    )
                }
            }
        }
    }

    editingTag?.let { oldName ->
        RenameTagDialog(
            currentName = oldName,
            onDismiss = { editingTag = null },
            onConfirm = { newName ->
                val cleaned = newName.trim().replace(Regex("\\s+"), " ")
                if (cleaned.isNotEmpty() && cleaned != oldName) {
                    val idx = tags.indexOfFirst { it.equals(oldName, ignoreCase = true) }
                    if (idx >= 0) {
                        tags[idx] = cleaned
                    }
                    onRenameTagEverywhere(oldName, cleaned)
                }
                editingTag = null
            },
        )
    }
}

@Composable
fun RenameTagDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var editedName by remember(currentName) { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_tag_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.rename_tag_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it },
                    label = { Text(stringResource(R.string.rename_tag_label)) },
                    singleLine = true,
                    trailingIcon = {
                        ClearFieldTrailingIcon(
                            text = editedName,
                            onClear = { editedName = "" },
                            testTag = "rename_tag_input_clear",
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_tag_input"),
                )
            }
        },
        confirmButton = {
            FilledTonalButton(
                enabled = editedName.trim().isNotEmpty() && editedName.trim() != currentName,
                onClick = { onConfirm(editedName) },
                modifier = Modifier.testTag("confirm_rename_tag_button"),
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

@Composable
private fun UnifiedSessionEditorDialog(
    initialWorkMinutes: Int,
    initialBreakMinutes: Int,
    initialBreakEnabled: Boolean,
    initialWorkTitle: String,
    initialBreakTitle: String,
    initialDescription: String,
    initialTags: List<String>,
    initialWorkPurpose: SessionPurpose,
    presets: List<PresetEntity>,
    history: List<SessionHistoryEntity>,
    tagHistory: List<TagHistoryEntity>,
    titleColors: List<TitleColorEntity>,
    titleColorMap: Map<String, Long>,
    onRenameTagEverywhere: (String, String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Boolean, String, String, String, List<String>, SessionPurpose, Long?) -> Unit,
) {
    var workMinutes by remember { mutableIntStateOf(initialWorkMinutes) }
    var breakMinutes by remember { mutableIntStateOf(initialBreakMinutes) }
    var breakEnabled by remember { mutableStateOf(initialBreakEnabled) }
    var workTitle by remember { mutableStateOf(initialWorkTitle) }
    var breakTitle by remember { mutableStateOf(initialBreakTitle) }
    var description by remember { mutableStateOf(initialDescription) }
    val tags = remember { mutableStateListOf<String>().apply { addAll(initialTags) } }
    var workPurpose by remember { mutableStateOf<SessionPurpose?>(initialWorkPurpose) }

    var titleEditedByUser by remember { mutableStateOf(false) }
    var switchedToNewTitle by remember { mutableStateOf(false) }
    var autofillAppliedKey by remember { mutableStateOf<String?>(null) }
    var manuallyPickedColor by remember { mutableStateOf(false) }

    val initialKey = remember(initialWorkTitle) { TitleColorHelper.normalizeTitleKey(initialWorkTitle) }
    val usedColors = remember(titleColors) { titleColors.map { it.colorArgb }.toSet() }
    var selectedColorArgb by remember {
        mutableLongStateOf(
            titleColorMap[initialKey]
                ?: TitleColorHelper.pickColorForNewTitle(initialWorkTitle, usedColors)
        )
    }

    val currentKey = TitleColorHelper.normalizeTitleKey(workTitle)
    LaunchedEffect(currentKey, titleColorMap, manuallyPickedColor) {
        if (!manuallyPickedColor && currentKey.isNotEmpty()) {
            val mapped = titleColorMap[currentKey]
            selectedColorArgb = mapped ?: TitleColorHelper.pickColorForNewTitle(workTitle, usedColors)
        }
    }

    val suppressAutofill = (!titleEditedByUser && currentKey == initialKey) ||
        autofillAppliedKey == currentKey

    FullTextPreviewHost {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.session_edit_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                TitleFieldWithSuggestionsAndAutofill(
                    title = workTitle,
                    onTitleChange = { updated ->
                        val oldKey = TitleColorHelper.normalizeTitleKey(workTitle)
                        val newKey = TitleColorHelper.normalizeTitleKey(updated)
                        workTitle = updated
                        titleEditedByUser = true
                        autofillAppliedKey = null
                        if (!switchedToNewTitle && newKey != initialKey && newKey != oldKey) {
                            switchedToNewTitle = true
                            workPurpose = null
                        }
                    },
                    label = stringResource(R.string.work_title_label),
                    presets = presets,
                    history = history,
                    titleColorMap = titleColorMap,
                    suppressAutofillPrompt = suppressAutofill,
                    onApplyAutofill = { match ->
                        workTitle = match.title
                        workPurpose = match.purpose
                        workMinutes = match.workMinutes
                        match.breakMinutes?.let { breakMinutes = it }
                        match.breakEnabled?.let { breakEnabled = it }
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
                    fieldTestTag = "session_work_title_input",
                )

                SessionPurposeSelector(
                    selectedPurpose = workPurpose,
                    onSelect = { workPurpose = it },
                )

                TitleColorPickerSection(
                    title = workTitle,
                    selectedColorArgb = selectedColorArgb,
                    manuallyPickedColor = manuallyPickedColor,
                    titleColors = titleColors,
                    presets = presets,
                    history = history,
                    onSelectColor = { chosen ->
                        selectedColorArgb = chosen
                        manuallyPickedColor = true
                    },
                )

                DurationStepperRow(
                    label = stringResource(R.string.work_duration_label),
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
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = breakEnabled,
                        onCheckedChange = { breakEnabled = it },
                        modifier = Modifier.testTag("session_break_enabled_switch"),
                    )
                }

                AnimatedVisibility(visible = breakEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = breakTitle,
                            onValueChange = { breakTitle = it },
                            label = { Text(stringResource(R.string.break_title_label)) },
                            singleLine = true,
                            trailingIcon = {
                                ClearFieldTrailingIcon(
                                    text = breakTitle,
                                    onClear = { breakTitle = "" },
                                    testTag = "session_break_title_clear",
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        DurationStepperRow(
                            label = stringResource(R.string.break_duration_label),
                            minutes = breakMinutes,
                            min = 1,
                            max = 90,
                            accent = BreakEmerald,
                            onMinutesChange = { breakMinutes = it },
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.session_description_label)) },
                    placeholder = { Text(stringResource(R.string.session_description_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    trailingIcon = {
                        ClearFieldTrailingIcon(
                            text = description,
                            onClear = { description = "" },
                            testTag = "session_description_input_clear",
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("session_description_input"),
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
                enabled = workPurpose != null,
                onClick = {
                    val chosenPurpose = workPurpose ?: return@FilledTonalButton
                    onSave(
                        workMinutes,
                        breakMinutes,
                        breakEnabled,
                        workTitle,
                        breakTitle,
                        description,
                        tags.toList(),
                        chosenPurpose,
                        selectedColorArgb,
                    )
                },
                modifier = Modifier.testTag("save_session_setup_button"),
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
private fun QuickTimeAdjustRow(
    timerStatus: TimerRunStatus,
    isStopwatch: Boolean = false,
    elapsedActiveSec: Int = 0,
    stopwatchAlertMinutes: Int = 30,
    accentColor: Color,
    onAdjustMinutes: (Int) -> Unit,
) {
    val options = listOf(
        -5 to R.string.cd_adjust_minus_5,
        -1 to R.string.cd_adjust_minus_1,
        1 to R.string.cd_adjust_plus_1,
        5 to R.string.cd_adjust_plus_5,
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp),
    ) {
        if (isStopwatch) {
            val hintText = if (timerStatus == TimerRunStatus.RUNNING || timerStatus == TimerRunStatus.PAUSED) {
                stringResource(R.string.stopwatch_adjust_elapsed_hint)
            } else {
                stringResource(R.string.stopwatch_adjust_target_hint)
            }
            Text(
                text = hintText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("stopwatch_adjust_hint"),
            )
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_time_adjust_row"),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(6.dp),
            ) {
                options.forEach { (delta, cdRes) ->
                    val enabled = when {
                        isStopwatch && timerStatus != TimerRunStatus.IDLE && delta < 0 -> elapsedActiveSec > 0
                        isStopwatch && timerStatus == TimerRunStatus.IDLE && delta < 0 -> stopwatchAlertMinutes > 0
                        timerStatus == TimerRunStatus.AWAITING_NEXT && delta < 0 -> false
                        else -> true
                    }
                    val absMinLabel = stringResource(R.string.minutes_compact, kotlin.math.abs(delta))
                    val text = if (delta > 0) "+$absMinLabel" else "-$absMinLabel"
                    val cd = stringResource(cdRes)
                    val isPositive = delta > 0
                    val containerColor = when {
                        !enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f)
                        isPositive -> accentColor.copy(alpha = 0.16f)
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val contentColor = when {
                        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        isPositive -> accentColor
                        else -> MaterialTheme.colorScheme.onSurface
                    }

                    Surface(
                        onClick = { onAdjustMinutes(delta) },
                        enabled = enabled,
                        shape = RoundedCornerShape(12.dp),
                        color = containerColor,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("adjust_time_$delta")
                            .semantics { contentDescription = cd },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = text,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = contentColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhaseTab(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) accent else Color.Transparent,
        animationSpec = tween(160),
        label = "tabBg",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickPresetCard(
    item: QuickPresetItem,
    titleColor: Color,
    onStart: () -> Unit,
    onLoadOnly: () -> Unit,
    onTogglePin: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isRecent = item.source == QuickPresetSource.RECENT
    val badgeColor = if (isRecent) BreakEmerald else WorkIndigo
    val triggerPreview = rememberFullTextPreviewTrigger()
    val noDescLabel = stringResource(R.string.session_context_no_desc)
    val timingText = if (item.breakEnabled) {
        "${item.workMinutes}m / ${item.breakMinutes}m (${item.breakTitle})"
    } else {
        "${item.workMinutes}m • ${stringResource(R.string.no_break_short)}"
    }
    val fullDetailsBody = buildString {
        append(timingText)
        append("\n\n")
        append(item.description.trim().ifEmpty { noDescLabel })
        if (item.tags.isNotEmpty()) {
            append("\n\n")
            append(item.tags.joinToString(", ") { "#$it" })
        }
    }

    Box {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            border = BorderStroke(
                width = 1.dp,
                color = titleColor.copy(alpha = if (item.isPinned) 0.62f else 0.42f),
            ),
            modifier = Modifier
                .width(162.dp)
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                    onClick = onStart,
                    onLongClick = { menuExpanded = true },
                )
                .testTag("quick_preset_${item.key}"),
        ) {
            Column(modifier = Modifier.padding(9.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.14f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Icon(
                                imageVector = if (isRecent) Icons.Rounded.History else Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier.size(11.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (isRecent) stringResource(R.string.quick_preset_recent)
                                else stringResource(R.string.quick_preset_pinned),
                                style = MaterialTheme.typography.labelMedium,
                                color = badgeColor,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (item.purpose == SessionPurpose.RESTFUL) {
                            SessionPurposeBadge(purpose = SessionPurpose.RESTFUL, compact = true)
                        }
                        if (item.isPinned && isRecent) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = stringResource(R.string.quick_preset_pinned),
                                tint = WorkIndigo,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(titleColor),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (item.description.isNotBlank()) {
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = WorkIndigo.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = stringResource(R.string.minutes_short, item.workMinutes),
                            style = MaterialTheme.typography.labelSmall,
                            color = WorkIndigo,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (item.breakEnabled) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = BreakEmerald.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = stringResource(R.string.minutes_short, item.breakMinutes),
                                style = MaterialTheme.typography.labelSmall,
                                color = BreakEmerald,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = stringResource(R.string.no_break_short),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                if (item.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item.tags.take(2).forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = "# $tag",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .widthIn(max = 72.dp)
                                        .padding(horizontal = 5.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (item.tags.size > 2) {
                            Text(
                                text = "+${item.tags.size - 2}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.preset_quick_actions_preview)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = titleColor,
                    )
                },
                onClick = {
                    menuExpanded = false
                    triggerPreview(item.title, fullDetailsBody, titleColor)
                },
                modifier = Modifier.testTag("quick_preset_preview_${item.key}"),
            )
            DropdownMenuItem(
                text = {
                    Text(
                        if (item.isPinned) stringResource(R.string.unpin_preset)
                        else stringResource(R.string.pin_preset),
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = if (item.isPinned) AlertCoral else WorkIndigo,
                    )
                },
                onClick = {
                    menuExpanded = false
                    onTogglePin()
                },
                modifier = Modifier.testTag("quick_preset_toggle_pin_${item.key}"),
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.load_preset_only)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                    )
                },
                onClick = {
                    menuExpanded = false
                    onLoadOnly()
                },
                modifier = Modifier.testTag("quick_preset_load_only_${item.key}"),
            )
        }
    }
}

@Composable
fun DurationStepperRow(
    label: String,
    minutes: Int,
    min: Int,
    max: Int,
    accent: Color,
    onMinutesChange: (Int) -> Unit,
    fieldTestTag: String = "duration_hm_input",
    dialButtonTestTag: String = "duration_hm_dial_button",
) {
    var textValue by remember { mutableStateOf(formatDurationHm(minutes)) }
    LaunchedEffect(minutes) {
        if (parseDurationMinutes(textValue) != minutes) {
            textValue = formatDurationHm(minutes)
        }
    }

    val parsed = parseDurationMinutes(textValue)
    val isError = parsed == null || parsed !in min..max

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        DurationHmField(
            value = textValue,
            onValueChange = { raw ->
                textValue = raw
                val p = parseDurationMinutes(raw)
                if (p != null && p in min..max) {
                    onMinutesChange(p)
                }
            },
            label = label,
            dialTitle = label,
            minMinutes = min,
            maxMinutes = max,
            isError = isError,
            fieldTestTag = fieldTestTag,
            dialButtonTestTag = dialButtonTestTag,
            onDone = {
                val resolved = (parseDurationMinutes(textValue) ?: minutes).coerceIn(min, max)
                textValue = formatDurationHm(resolved)
                onMinutesChange(resolved)
            },
            modifier = Modifier.onFocusChanged { focusState ->
                if (!focusState.isFocused) {
                    val resolved = (parseDurationMinutes(textValue) ?: minutes).coerceIn(min, max)
                    textValue = formatDurationHm(resolved)
                    onMinutesChange(resolved)
                }
            },
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            listOf(-15, -5, 5, 15).forEach { delta ->
                val enabled = if (delta < 0) minutes > min else minutes < max
                FilledTonalButton(
                    enabled = enabled,
                    onClick = {
                        val next = (minutes + delta).coerceIn(min, max)
                        textValue = formatDurationHm(next)
                        onMinutesChange(next)
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (delta > 0) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (delta > 0) accent else MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = if (delta > 0) "+${delta}m" else "${delta}m",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}
