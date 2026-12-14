package com.example.ui.navigation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.FocusViewModel
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MainTimerScreen
import com.example.ui.screens.PresetsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.openOverlayPermissionSettings

enum class FocusDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    TIMER("timer", R.string.nav_timer, Icons.Rounded.Timer, Icons.Outlined.Timer, "nav_timer"),
    PRESETS("presets", R.string.nav_presets, Icons.Rounded.Layers, Icons.Outlined.Layers, "nav_presets"),
    HISTORY("history", R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings"),
}

@Composable
fun FocusFloatApp(viewModel: FocusViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val presetCatalog by viewModel.presetCatalog.collectAsStateWithLifecycle()
    val quickPresets by viewModel.quickPresets.collectAsStateWithLifecycle()
    val tagHistory by viewModel.tagHistory.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val titleColors by viewModel.titleColors.collectAsStateWithLifecycle()
    val titleColorMap by viewModel.titleColorMap.collectAsStateWithLifecycle()
    val isSoundPlaying by viewModel.isSoundPlaying.collectAsStateWithLifecycle()

    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasNotificationPermission by remember { mutableStateOf(checkNotificationGranted(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasOverlayPermission = Settings.canDrawOverlays(context)
        hasNotificationPermission = checkNotificationGranted(context)
        if (hasNotificationPermission) {
            viewModel.refreshNotificationIfActive(context)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            viewModel.refreshNotificationIfActive(context)
        }
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !checkNotificationGranted(context)) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun navigateTo(destination: FocusDestination) {
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        FocusDestination.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        FocusDestination.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = FocusDestination.TIMER.route,
                    ) {
                        composable(FocusDestination.TIMER.route) {
                            MainTimerScreen(
                                timerState = timerState,
                                settings = settings,
                                quickPresets = quickPresets,
                                presets = presets,
                                history = history,
                                tagHistory = tagHistory,
                                titleColors = titleColors,
                                titleColorMap = titleColorMap,
                                hasOverlayPermission = hasOverlayPermission,
                                hasNotificationPermission = hasNotificationPermission,
                                onTogglePlayPause = {
                                    requestNotificationPermissionIfNeeded()
                                    viewModel.togglePlayPause(context)
                                },
                                onStartNextPhase = { viewModel.startNextPhase(context) },
                                onStopAndReset = { viewModel.stopAndReset(context) },
                                onSkipPhase = { viewModel.skipPhase() },
                                onAdjustMinutes = { delta -> viewModel.adjustTimerMinutes(delta) },
                                onSwitchPhase = { viewModel.switchPhase(it) },
                                onToggleOverlay = {
                                    requestNotificationPermissionIfNeeded()
                                    viewModel.toggleOverlay(context)
                                },
                                onRequestOverlayPermission = { openOverlayPermissionSettings(context) },
                                onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() },
                                onStopSound = { viewModel.stopSound(context) },
                                onSaveSessionSetup = { wMin, bMin, wTitle, bTitle, desc, tags, colorArgb ->
                                    viewModel.saveSessionSetup(wMin, bMin, wTitle, bTitle, desc, tags, colorArgb)
                                },
                                onRenameTagEverywhere = { oldTag, newTag ->
                                    viewModel.renameTagEverywhere(oldTag, newTag)
                                },
                                onApplyQuickPreset = { item, startImmediately ->
                                    if (startImmediately) requestNotificationPermissionIfNeeded()
                                    viewModel.applyQuickPreset(context, item, startImmediately)
                                },
                                onToggleQuickPresetPinned = { item ->
                                    viewModel.toggleQuickPresetPinned(item)
                                },
                            )
                        }

                        composable(FocusDestination.PRESETS.route) {
                            PresetsScreen(
                                catalogItems = presetCatalog,
                                presets = presets,
                                history = history,
                                tagHistory = tagHistory,
                                titleColors = titleColors,
                                titleColorMap = titleColorMap,
                                onStartItem = { item ->
                                    requestNotificationPermissionIfNeeded()
                                    viewModel.applyCatalogPreset(context, item, startImmediately = true)
                                    navigateTo(FocusDestination.TIMER)
                                },
                                onSavePreset = { preset, colorArgb ->
                                    viewModel.savePreset(preset, colorArgb)
                                },
                                onTogglePin = { viewModel.toggleCatalogPresetPinned(it) },
                                onDeletePreset = { viewModel.deletePreset(it) },
                                onRenameTagEverywhere = { oldTag, newTag ->
                                    viewModel.renameTagEverywhere(oldTag, newTag)
                                },
                            )
                        }

                        composable(FocusDestination.HISTORY.route) {
                            HistoryScreen(
                                sessions = history,
                                presets = presets,
                                tagHistory = tagHistory,
                                titleColors = titleColors,
                                titleColorMap = titleColorMap,
                                nonWorkSinceMillis = if (timerState.nonWorkSinceMillis > 0L) {
                                    timerState.nonWorkSinceMillis
                                } else {
                                    settings.lastNonWorkSinceMillis
                                },
                                onUpdateSession = { session, colorArgb ->
                                    viewModel.updateHistoryItem(session, colorArgb)
                                },
                                onDeleteSession = { viewModel.deleteHistoryItem(it) },
                                onClearHistory = { viewModel.clearHistory() },
                                onRenameTagEverywhere = { oldTag, newTag ->
                                    viewModel.renameTagEverywhere(oldTag, newTag)
                                },
                            )
                        }

                        composable(FocusDestination.SETTINGS.route) {
                            SettingsScreen(
                                settings = settings,
                                isSoundPlaying = isSoundPlaying,
                                onOverlayAlphaChange = { viewModel.setOverlayAlpha(it) },
                                onOverlayScaleChange = { viewModel.setOverlayScale(it) },
                                onAutoShowOverlayChange = { viewModel.setAutoShowOverlay(it) },
                                onAutoStartBreakChange = { viewModel.setAutoStartBreakAfterWork(it) },
                                onAutoStartWorkChange = { viewModel.setAutoStartWorkAfterBreak(it) },
                                onSoundSourceChange = { viewModel.setSoundSourceType(it) },
                                onCustomSoundSelected = { uri, name -> viewModel.setCustomSound(uri, name) },
                                onToggleTestSound = { viewModel.toggleTestCrescendoSound() },
                                onExportBackup = { viewModel.exportBackupToJson() },
                                onImportBackup = { payload, mode -> viewModel.importBackupFromPayload(payload, mode) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun checkNotificationGranted(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}
