package com.example.service

import android.Manifest
import android.annotation.SuppressLint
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
import com.example.data.local.ScheduledSessionEntity
import com.example.data.model.ScheduleRepeatType
import com.example.data.model.SessionTimingMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ScheduledTriggerCandidate(
    val session: ScheduledSessionEntity,
    val triggerDateKey: String,
    val triggerAtMillis: Long,
)

object CalendarScheduleHelper {
    private const val DATE_PATTERN = "yyyy-MM-dd"
    const val ALL_WEEKDAYS_MASK = 0b1111111

    fun dateKeyFor(millis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return dateKeyFromCalendar(cal)
    }

    private fun dateKeyFromCalendar(cal: Calendar): String {
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun parseDateKey(dateKey: String): Calendar? {
        val trimmed = dateKey.trim()
        if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(trimmed)) return null
        val fmt = SimpleDateFormat(DATE_PATTERN, Locale.US).apply { isLenient = false }
        val parsed = runCatching { fmt.parse(trimmed) }.getOrNull() ?: return null
        return Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun formatTimeOfDay(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 23 * 60 + 59)
        val h = clamped / 60
        val m = clamped % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun parseTimeOfDay(raw: String): Int? {
        val trimmed = raw.trim()
        val match = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(trimmed) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun mondayIndexFromCalendarDay(calendarDayOfWeek: Int): Int {
        return when (calendarDayOfWeek) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
    }

    fun bitMaskForCalendarDay(calendarDayOfWeek: Int): Int {
        return 1 shl mondayIndexFromCalendarDay(calendarDayOfWeek)
    }

    fun occursOnDate(session: ScheduledSessionEntity, targetDateKey: String): Boolean {
        val targetCal = parseDateKey(targetDateKey) ?: return false
        return when (session.repeatType) {
            ScheduleRepeatType.ONCE -> session.dateKey == targetDateKey
            ScheduleRepeatType.DAILY -> targetDateKey >= session.dateKey
            ScheduleRepeatType.WEEKDAYS -> {
                if (targetDateKey < session.dateKey) return false
                val bit = bitMaskForCalendarDay(targetCal.get(Calendar.DAY_OF_WEEK))
                (session.weekdaysMask and bit) != 0
            }
        }
    }

    fun computeNextTrigger(
        sessions: List<ScheduledSessionEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): ScheduledTriggerCandidate? {
        val enabled = sessions.filter { it.isEnabled }
        if (enabled.isEmpty()) return null

        val todayStart = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        var best: ScheduledTriggerCandidate? = null

        for (session in enabled) {
            val anchorCal = parseDateKey(session.dateKey) ?: continue
            when (session.repeatType) {
                ScheduleRepeatType.ONCE -> {
                    if (session.lastTriggeredDateKey == session.dateKey) continue
                    val triggerMillis = computeTriggerMillis(anchorCal, session.startMinuteOfDay)
                    if (triggerMillis + 59_000L >= nowMillis) {
                        val safeMillis = maxOf(triggerMillis, nowMillis + 1_000L)
                        val candidate = ScheduledTriggerCandidate(
                            session = session,
                            triggerDateKey = session.dateKey,
                            triggerAtMillis = if (triggerMillis >= nowMillis) triggerMillis else safeMillis,
                        )
                        if (best == null || candidate.triggerAtMillis < best.triggerAtMillis) {
                            best = candidate
                        }
                    }
                }
                ScheduleRepeatType.DAILY, ScheduleRepeatType.WEEKDAYS -> {
                    val scanStartCal = if (todayStart.timeInMillis >= anchorCal.timeInMillis) {
                        todayStart.clone() as Calendar
                    } else {
                        anchorCal.clone() as Calendar
                    }
                    for (offset in 0..370) {
                        val dayCal = (scanStartCal.clone() as Calendar).apply {
                            add(Calendar.DAY_OF_YEAR, offset)
                        }
                        val dayKey = dateKeyFromCalendar(dayCal)
                        if (session.lastTriggeredDateKey == dayKey) continue
                        val occursToday = when (session.repeatType) {
                            ScheduleRepeatType.DAILY -> dayKey >= session.dateKey
                            ScheduleRepeatType.WEEKDAYS -> {
                                dayKey >= session.dateKey &&
                                    (session.weekdaysMask and bitMaskForCalendarDay(dayCal.get(Calendar.DAY_OF_WEEK))) != 0
                            }
                            ScheduleRepeatType.ONCE -> dayKey == session.dateKey
                        }
                        if (!occursToday) continue
                        val triggerMillis = computeTriggerMillis(dayCal, session.startMinuteOfDay)
                        if (triggerMillis + 59_000L >= nowMillis) {
                            val candidate = ScheduledTriggerCandidate(
                                session = session,
                                triggerDateKey = dayKey,
                                triggerAtMillis = if (triggerMillis >= nowMillis) triggerMillis else nowMillis + 1_000L,
                            )
                            if (best == null || candidate.triggerAtMillis < best.triggerAtMillis) {
                                best = candidate
                            }
                            break
                        }
                    }
                }
            }
        }
        return best
    }

    private fun computeTriggerMillis(dayStartCal: Calendar, startMinuteOfDay: Int): Long {
        val cal = (dayStartCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, (startMinuteOfDay / 60).coerceIn(0, 23))
            set(Calendar.MINUTE, (startMinuteOfDay % 60).coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}

object ScheduledSessionScheduler {
    private const val ALARM_REQUEST_CODE = 6201

    @SuppressLint("MissingPermission")
    fun syncNextAlarm(
        context: Context,
        sessions: List<ScheduledSessionEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val cancelIntent = buildPendingIntent(context, sessionId = -1L, dateKey = "")
        alarmManager.cancel(cancelIntent)

        val candidate = CalendarScheduleHelper.computeNextTrigger(sessions, nowMillis) ?: return
        val scheduledIntent = buildPendingIntent(
            context = context,
            sessionId = candidate.session.id,
            dateKey = candidate.triggerDateKey,
        )
        val triggerAt = candidate.triggerAtMillis.coerceAtLeast(nowMillis + 1_000L)

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, scheduledIntent)
                } else {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, scheduledIntent)
                }
            }.onFailure {
                setInexactFallback(alarmManager, triggerAt, scheduledIntent)
            }
        } else {
            setInexactFallback(alarmManager, triggerAt, scheduledIntent)
        }
    }

    private fun setInexactFallback(
        alarmManager: AlarmManager,
        triggerAt: Long,
        pendingIntent: PendingIntent,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    private fun buildPendingIntent(
        context: Context,
        sessionId: Long,
        dateKey: String,
    ): PendingIntent {
        val intent = Intent(context, ScheduledSessionReceiver::class.java).apply {
            action = ScheduledSessionReceiver.ACTION_TRIGGER_SCHEDULED_SESSION
            putExtra(ScheduledSessionReceiver.EXTRA_SESSION_ID, sessionId)
            putExtra(ScheduledSessionReceiver.EXTRA_DATE_KEY, dateKey)
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class ScheduledSessionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TRIGGER_SCHEDULED_SESSION) return
        val app = context.applicationContext as? FocusFloatApplication ?: return
        val sessionId = intent.getLongExtra(EXTRA_SESSION_ID, -1L)
        val dateKey = intent.getStringExtra(EXTRA_DATE_KEY).orEmpty()
        if (sessionId <= 0L || dateKey.isBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            try {
                val repo = app.container.focusRepository
                val settings = app.container.settingsRepository.settings.first()
                val session = repo.getScheduledSessionById(sessionId)

                if (session != null && session.isEnabled && session.lastTriggeredDateKey != dateKey) {
                    repo.markScheduledSessionTriggered(session.id, dateKey)
                    val workMinutes = session.windowDurationMinutes.coerceIn(1, 180)
                    app.container.timerEngine.startScheduledSession(
                        title = session.title,
                        description = session.description,
                        tags = session.tags,
                        purpose = session.purpose,
                        timingMode = session.timingMode,
                        workMinutes = workMinutes,
                        stopwatchAlertMinutes = session.stopwatchAlertMinutes,
                        breakMinutes = session.breakMinutes,
                        breakEnabled = session.breakEnabled,
                    )

                    val showOverlay = session.autoStartWithOverlay &&
                        settings.autoShowOverlay &&
                        Settings.canDrawOverlays(context)
                    runCatching {
                        TimerForegroundService.sendAction(
                            context = context,
                            action = if (showOverlay) {
                                TimerForegroundService.ACTION_SHOW_OVERLAY
                            } else {
                                TimerForegroundService.ACTION_REFRESH_NOTIFICATION
                            },
                            showOverlay = showOverlay,
                        )
                    }

                    postScheduledLaunchNotification(context, session)
                }

                val remainingSchedules = repo.getScheduledSessionsOnce()
                ScheduledSessionScheduler.syncNextAlarm(context, remainingSchedules)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postScheduledLaunchNotification(
        context: Context,
        session: ScheduledSessionEntity,
    ) {
        val notificationManager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                TimerForegroundService.ALERT_CHANNEL_ID,
                context.getString(R.string.notif_channel_activity_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notif_channel_activity_desc)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openAppPending = PendingIntent.getActivity(
            context,
            6202,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val windowRange = "${CalendarScheduleHelper.formatTimeOfDay(session.startMinuteOfDay)} – ${CalendarScheduleHelper.formatTimeOfDay(session.endMinuteOfDay)}"
        val body = if (session.timingMode == SessionTimingMode.STOPWATCH) {
            context.getString(
                R.string.calendar_notif_started_stopwatch,
                CalendarScheduleHelper.formatTimeOfDay(session.endMinuteOfDay),
            )
        } else {
            context.getString(R.string.calendar_notif_started_timer, windowRange)
        }

        val notification = NotificationCompat.Builder(context, TimerForegroundService.ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(context.getString(R.string.calendar_notif_started_title, session.title))
            .setContentText(body)
            .setContentIntent(openAppPending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        runCatching {
            notificationManager.notify(TimerForegroundService.SCHEDULED_START_NOTIF_ID, notification)
        }
    }

    companion object {
        const val ACTION_TRIGGER_SCHEDULED_SESSION = "com.example.action.TRIGGER_SCHEDULED_SESSION"
        const val EXTRA_SESSION_ID = "extra_scheduled_session_id"
        const val EXTRA_DATE_KEY = "extra_scheduled_date_key"
    }
}
