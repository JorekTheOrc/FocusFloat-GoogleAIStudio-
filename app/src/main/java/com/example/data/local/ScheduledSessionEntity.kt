package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.ScheduleRepeatType
import com.example.data.model.SessionPurpose
import com.example.data.model.SessionTimingMode

@Immutable
@Entity(tableName = "scheduled_sessions")
data class ScheduledSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val tags: List<String> = emptyList(),
    val purpose: SessionPurpose = SessionPurpose.PRODUCTIVE,
    val timingMode: SessionTimingMode = SessionTimingMode.TIMER,
    val dateKey: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val stopwatchAlertMinutes: Int = 30,
    val breakMinutes: Int = 5,
    val breakEnabled: Boolean = false,
    val repeatType: ScheduleRepeatType = ScheduleRepeatType.ONCE,
    val weekdaysMask: Int = 0,
    val autoStartWithOverlay: Boolean = true,
    val isEnabled: Boolean = true,
    val lastTriggeredDateKey: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val windowDurationMinutes: Int
        get() = (endMinuteOfDay - startMinuteOfDay).coerceAtLeast(1)
}
