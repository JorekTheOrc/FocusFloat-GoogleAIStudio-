package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "title_colors")
data class TitleColorEntity(
    @PrimaryKey val normalizedTitle: String,
    val title: String,
    val colorArgb: Long,
    val updatedAt: Long = System.currentTimeMillis(),
)
