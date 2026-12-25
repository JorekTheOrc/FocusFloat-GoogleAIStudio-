package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.IntervalType
import com.example.data.model.SessionPauseInterval
import com.example.data.model.SessionPurpose
import com.example.data.model.SessionStatus

@Immutable
@Entity(tableName = "session_history")
data class SessionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val tags: List<String> = emptyList(),
    val type: IntervalType,
    val purpose: SessionPurpose = SessionPurpose.PRODUCTIVE,
    val plannedDurationSec: Int,
    val actualDurationSec: Int,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val status: SessionStatus,
    val plannedEndTimeMillis: Long = 0L,
    val deletedAtMillis: Long? = null,
    val pauseIntervals: List<SessionPauseInterval> = emptyList(),
) {
    fun resolvedPlannedEndTimeMillis(): Long {
        return if (plannedEndTimeMillis > 0L) {
            plannedEndTimeMillis
        } else {
            startTimeMillis + plannedDurationSec.coerceAtLeast(0) * 1000L
        }
    }
}
