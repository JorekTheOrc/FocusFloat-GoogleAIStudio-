package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "tag_history")
data class TagHistoryEntity(
    @PrimaryKey val name: String,
    val useCount: Int = 1,
    val lastUsedMillis: Long = System.currentTimeMillis(),
)
