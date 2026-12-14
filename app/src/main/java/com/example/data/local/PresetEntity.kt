package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val workMinutes: Int,
    val breakMinutes: Int,
    val breakTitle: String = "Перерыв",
    val description: String = "",
    val tags: List<String> = emptyList(),
    val isDefault: Boolean = false,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)
