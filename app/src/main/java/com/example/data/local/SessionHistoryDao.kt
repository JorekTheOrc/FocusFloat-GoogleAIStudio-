package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionHistoryDao {
    @Query("SELECT * FROM session_history ORDER BY startTimeMillis DESC")
    fun observeAll(): Flow<List<SessionHistoryEntity>>

    @Query("SELECT * FROM session_history WHERE startTimeMillis >= :sinceMillis ORDER BY startTimeMillis DESC")
    fun observeSince(sinceMillis: Long): Flow<List<SessionHistoryEntity>>

    @Query("SELECT * FROM session_history")
    suspend fun getAllOnce(): List<SessionHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: SessionHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<SessionHistoryEntity>)

    @Update
    suspend fun update(session: SessionHistoryEntity)

    @Query("DELETE FROM session_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM session_history")
    suspend fun deleteAll()
}
