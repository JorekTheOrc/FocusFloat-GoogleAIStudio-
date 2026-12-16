package com.example.service

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.FocusFloatApplication
import com.example.MainActivity
import com.example.R
import com.example.data.model.TitleColorHelper
import com.example.data.model.TypicalActivityHelper
import com.example.data.model.TypicalActivityProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object TypicalActivityReminderScheduler {
    private const val ALARM_REQUEST_CODE = 5102

    fun syncNextReminder(
        context: Context,
        profiles: List<TypicalActivityProfile>,
        trackingEnabled: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = buildShowReminderPendingIntent(context, title = "", workMinutes = 15, normalizedTitle = "")

        if (!trackingEnabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val next = TypicalActivityHelper.computeNextNotificationTriggerMillis(profiles, nowMillis)
        if (next == null) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val (profile, triggerMillis) = next
        val scheduledIntent = buildShowReminderPendingIntent(
            context = context,
            title = profile.displayTitle,
            workMinutes = profile.typicalWorkMinutes,
            normalizedTitle = profile.normalizedTitle,
        )
        alarmManager.cancel(scheduledIntent)
        val safeTrigger = triggerMillis.coerceAtLeast(nowMillis + 5_000L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, scheduledIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, safeTrigger, scheduledIntent)
        }
    }

    private fun buildShowReminderPendingIntent(
        context: Context,
        title: String,
        workMinutes: Int,
        normalizedTitle: String,
    ): PendingIntent {
        val intent = Intent(context, TypicalActivityReminderReceiver::class.java).apply {
            action = TypicalActivityReminderReceiver.ACTION_SHOW_REMINDER
            putExtra(TypicalActivityReminderReceiver.EXTRA_TITLE, title)
            putExtra(TypicalActivityReminderReceiver.EXTRA_NORMALIZED_TITLE, normalizedTitle)
            putExtra(TypicalActivityReminderReceiver.EXTRA_WORK_MINUTES, workMinutes)
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class TypicalActivityReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? FocusFloatApplication ?: return
        val action = intent.action ?: return
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val normalizedTitle = intent.getStringExtra(EXTRA_NORMALIZED_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: TitleColorHelper.normalizeTitleKey(title)
        val workMinutes = intent.getIntExtra(EXTRA_WORK_MINUTES, 15).coerceIn(1, 180)
        val notificationManager = context.getSystemService(NotificationManager::class.java)

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            try {
                val repo = app.container.focusRepository
                val settingsRepo = app.container.settingsRepository
                val settings = settingsRepo.settings.first()
                val history = repo.history.first()
                val schedules = repo.activitySchedules?.first().orEmpty()
                val colorMap = repo.titleColors.first().associate { it.normalizedTitle to it.colorArgb }

                when (action) {
                    ACTION_SHOW_REMINDER -> {
                        if (!settings.trackTypicalActivities || title.isBlank()) return@launch
                        val profiles = TypicalActivityHelper.analyzeTypicalActivities(
                            history = history,
                            schedules = schedules,
                            titleColorMap = colorMap,
                        )
                        val profile = profiles.firstOrNull { it.normalizedTitle == normalizedTitle }
                        val todayKey = TypicalActivityHelper.dateKeyFor()
                        if (profile != null &&
                            !profile.doneToday &&
                            profile.dismissedDateKey != todayKey
                        ) {
                            repo.markActivityNotifiedToday(
                                normalizedTitle = profile.normalizedTitle,
                                displayTitle = profile.displayTitle,
                                dateKey = todayKey,
                                defaultWorkMinutes = profile.typicalWorkMinutes,
                            )
                            postReminderNotification(
                                context = context,
                                notificationManager = notificationManager,
                                title = profile.displayTitle,
                                normalizedTitle = profile.normalizedTitle,
                                workMinutes = profile.typicalWorkMinutes,
                                snoozeMinutes = settings.activitySnoozeMinutes,
                            )
                        }
                        val refreshedSchedules = repo.activitySchedules?.first().orEmpty()
                        val refreshedProfiles = TypicalActivityHelper.analyzeTypicalActivities(
                            history = history,
                            schedules = refreshedSchedules,
                            titleColorMap = colorMap,
                        )
                        TypicalActivityReminderScheduler.syncNextReminder(
                            context = context,
                            profiles = refreshedProfiles,
                            trackingEnabled = settings.trackTypicalActivities,
                        )
                    }

                    ACTION_START_ACTIVITY -> {
                        notificationManager?.cancel(REMINDER_NOTIFICATION_ID)
                        val presetMatch = repo.presets.first().firstOrNull {
                            TitleColorHelper.normalizeTitleKey(it.title) == normalizedTitle
                        }
                        val latestHistory = history.firstOrNull {
                            TitleColorHelper.normalizeTitleKey(it.title) == normalizedTitle
                        }
                        app.container.timerEngine.applySessionSetup(
                            workTitle = title.ifBlank { settings.workTitle },
                            workMinutes = workMinutes,
                            breakMinutes = presetMatch?.breakMinutes ?: settings.breakDurationMinutes,
                            breakEnabled = presetMatch?.breakEnabled ?: false,
                            breakTitle = presetMatch?.breakTitle ?: settings.breakTitle,
                            description = latestHistory?.description ?: presetMatch?.description.orEmpty(),
                            tags = latestHistory?.tags ?: presetMatch?.tags.orEmpty(),
                            preserveExistingNotesIfEmpty = false,
                            startImmediately = false,
                        )
                        val showOverlay = settings.autoShowOverlay && Settings.canDrawOverlays(context)
                        TimerForegroundService.sendAction(
                            context = context,
                            action = TimerForegroundService.ACTION_START_TIMER,
                            showOverlay = showOverlay,
                        )
                    }

                    ACTION_SNOOZE_ACTIVITY -> {
                        notificationManager?.cancel(REMINDER_NOTIFICATION_ID)
                        val snoozeMins = intent.getIntExtra(
                            EXTRA_SNOOZE_MINUTES,
                            settings.activitySnoozeMinutes,
                        ).coerceIn(5, 240)
                        val until = System.currentTimeMillis() + snoozeMins * 60_000L
                        if (normalizedTitle.isNotBlank()) {
                            repo.snoozeActivity(
                                normalizedTitle = normalizedTitle,
                                displayTitle = title.ifBlank { settings.workTitle },
                                untilMillis = until,
                                defaultWorkMinutes = workMinutes,
                            )
                        }
                        val refreshedSchedules = repo.activitySchedules?.first().orEmpty()
                        val refreshedProfiles = TypicalActivityHelper.analyzeTypicalActivities(
                            history = history,
                            schedules = refreshedSchedules,
                            titleColorMap = colorMap,
                        )
                        TypicalActivityReminderScheduler.syncNextReminder(
                            context = context,
                            profiles = refreshedProfiles,
                            trackingEnabled = settings.trackTypicalActivities,
                        )
                    }

                    ACTION_DISMISS_TODAY -> {
                        notificationManager?.cancel(REMINDER_NOTIFICATION_ID)
                        if (normalizedTitle.isNotBlank()) {
                            repo.dismissActivityForToday(
                                normalizedTitle = normalizedTitle,
                                displayTitle = title.ifBlank { settings.workTitle },
                                dateKey = TypicalActivityHelper.dateKeyFor(),
                                defaultWorkMinutes = workMinutes,
                            )
                        }
                        val refreshedSchedules = repo.activitySchedules?.first().orEmpty()
                        val refreshedProfiles = TypicalActivityHelper.analyzeTypicalActivities(
                            history = history,
                            schedules = refreshedSchedules,
                            titleColorMap = colorMap,
                        )
                        TypicalActivityReminderScheduler.syncNextReminder(
                            context = context,
                            profiles = refreshedProfiles,
                            trackingEnabled = settings.trackTypicalActivities,
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postReminderNotification(
        context: Context,
        notificationManager: NotificationManager?,
        title: String,
        normalizedTitle: String,
        workMinutes: Int,
        snoozeMinutes: Int,
    ) {
        if (notificationManager == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_activity_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notif_channel_activity_desc)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openAppPending = PendingIntent.getActivity(
            context,
            5101,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val startPending = actionPendingIntent(
            context = context,
            requestCode = 5103,
            action = ACTION_START_ACTIVITY,
            title = title,
            normalizedTitle = normalizedTitle,
            workMinutes = workMinutes,
            snoozeMinutes = snoozeMinutes,
        )
        val snoozePending = actionPendingIntent(
            context = context,
            requestCode = 5104,
            action = ACTION_SNOOZE_ACTIVITY,
            title = title,
            normalizedTitle = normalizedTitle,
            workMinutes = workMinutes,
            snoozeMinutes = snoozeMinutes,
        )
        val dismissPending = actionPendingIntent(
            context = context,
            requestCode = 5105,
            action = ACTION_DISMISS_TODAY,
            title = title,
            normalizedTitle = normalizedTitle,
            workMinutes = workMinutes,
            snoozeMinutes = snoozeMinutes,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(context.getString(R.string.activity_notif_title, title))
            .setContentText(context.getString(R.string.activity_notif_body, workMinutes))
            .setContentIntent(openAppPending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(
                android.R.drawable.ic_media_play,
                context.getString(R.string.activity_action_start),
                startPending,
            )
            .addAction(
                android.R.drawable.ic_popup_sync,
                context.getString(R.string.activity_action_snooze_short, snoozeMinutes),
                snoozePending,
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                context.getString(R.string.activity_action_dismiss_today),
                dismissPending,
            )
            .build()

        notificationManager.notify(REMINDER_NOTIFICATION_ID, notification)
    }

    private fun actionPendingIntent(
        context: Context,
        requestCode: Int,
        action: String,
        title: String,
        normalizedTitle: String,
        workMinutes: Int,
        snoozeMinutes: Int,
    ): PendingIntent {
        val intent = Intent(context, TypicalActivityReminderReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_NORMALIZED_TITLE, normalizedTitle)
            putExtra(EXTRA_WORK_MINUTES, workMinutes)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "focus_float_activity_reminders"
        const val REMINDER_NOTIFICATION_ID = 4088

        const val ACTION_SHOW_REMINDER = "com.example.action.SHOW_ACTIVITY_REMINDER"
        const val ACTION_START_ACTIVITY = "com.example.action.START_TYPICAL_ACTIVITY"
        const val ACTION_SNOOZE_ACTIVITY = "com.example.action.SNOOZE_TYPICAL_ACTIVITY"
        const val ACTION_DISMISS_TODAY = "com.example.action.DISMISS_TYPICAL_ACTIVITY_TODAY"

        const val EXTRA_TITLE = "extra_activity_title"
        const val EXTRA_NORMALIZED_TITLE = "extra_activity_normalized"
        const val EXTRA_WORK_MINUTES = "extra_activity_work_minutes"
        const val EXTRA_SNOOZE_MINUTES = "extra_activity_snooze_minutes"
    }
}
