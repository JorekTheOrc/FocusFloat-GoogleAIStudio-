package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "activity_schedules")
data class ActivityScheduleEntity(
    @PrimaryKey val normalizedTitle: String,
    val displayTitle: String,
    val preferredHour: Int? = null,
    val preferredMinute: Int = 0,
    val snoozedUntilMillis: Long = 0L,
    val dismissedDateKey: String? = null,
    val lastNotifiedDateKey: String? = null,
    val defaultWorkMinutes: Int = 15,
    val updatedAt: Long = System.currentTimeMillis(),
)
