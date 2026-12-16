package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "daily_goal_items")
data class DailyGoalItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val normalizedTitle: String,
    val displayTitle: String,
    val targetMinutes: Int,
    val presetId: Long? = null,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)
