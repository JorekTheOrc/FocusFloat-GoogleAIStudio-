package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.SessionPauseInterval
import com.example.data.model.SessionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionHistoryDao {
    @Query("SELECT * FROM session_history WHERE deletedAtMillis IS NULL ORDER BY startTimeMillis DESC")
    fun observeAll(): Flow<List<SessionHistoryEntity>>

    @Query("SELECT * FROM session_history WHERE deletedAtMillis IS NULL AND startTimeMillis >= :sinceMillis ORDER BY startTimeMillis DESC")
    fun observeSince(sinceMillis: Long): Flow<List<SessionHistoryEntity>>

    @Query("SELECT * FROM session_history WHERE deletedAtMillis IS NOT NULL ORDER BY deletedAtMillis DESC")
    fun observeTrash(): Flow<List<SessionHistoryEntity>>

    @Query("SELECT * FROM session_history WHERE deletedAtMillis IS NULL")
    suspend fun getAllOnce(): List<SessionHistoryEntity>

    @Query("SELECT * FROM session_history")
    suspend fun getAllIncludingTrashOnce(): List<SessionHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: SessionHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<SessionHistoryEntity>)

    @Update
    suspend fun update(session: SessionHistoryEntity)

    @Query("UPDATE session_history SET deletedAtMillis = :deletedAtMillis WHERE id = :id")
    suspend fun softDeleteById(id: Long, deletedAtMillis: Long)

    @Query("UPDATE session_history SET deletedAtMillis = :deletedAtMillis WHERE id IN (:ids)")
    suspend fun softDeleteByIds(ids: List<Long>, deletedAtMillis: Long)

    @Query("UPDATE session_history SET deletedAtMillis = :deletedAtMillis WHERE deletedAtMillis IS NULL")
    suspend fun softDeleteAll(deletedAtMillis: Long)

    @Query("UPDATE session_history SET deletedAtMillis = NULL WHERE id = :id")
    suspend fun restoreById(id: Long)

    @Query("DELETE FROM session_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM session_history WHERE deletedAtMillis IS NOT NULL")
    suspend fun emptyTrash()

    @Query("SELECT * FROM session_history WHERE status = 'IN_PROGRESS' AND deletedAtMillis IS NULL")
    suspend fun getInProgressOnce(): List<SessionHistoryEntity>

    @Query("UPDATE session_history SET status = :status WHERE id = :id")
    suspend fun updateStatusById(id: Long, status: SessionStatus)

    @Query(
        "UPDATE session_history SET " +
            "actualDurationSec = :actualDurationSec, " +
            "endTimeMillis = :endTimeMillis, " +
            "plannedDurationSec = :plannedDurationSec, " +
            "plannedEndTimeMillis = :plannedEndTimeMillis, " +
            "pauseIntervals = :pauseIntervals, " +
            "status = :status " +
            "WHERE id = :id"
    )
    suspend fun updateLiveCheckpoint(
        id: Long,
        actualDurationSec: Int,
        endTimeMillis: Long,
        plannedDurationSec: Int,
        plannedEndTimeMillis: Long,
        pauseIntervals: List<SessionPauseInterval>,
        status: SessionStatus,
    )

    @Query("DELETE FROM session_history")
    suspend fun deleteAll()
}
