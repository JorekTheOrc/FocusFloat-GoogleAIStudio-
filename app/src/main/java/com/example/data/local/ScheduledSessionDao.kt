package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduledSessionDao {
    @Query("SELECT * FROM scheduled_sessions ORDER BY dateKey ASC, startMinuteOfDay ASC, id ASC")
    fun observeAll(): Flow<List<ScheduledSessionEntity>>

    @Query("SELECT * FROM scheduled_sessions ORDER BY dateKey ASC, startMinuteOfDay ASC, id ASC")
    suspend fun getAllOnce(): List<ScheduledSessionEntity>

    @Query("SELECT * FROM scheduled_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScheduledSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ScheduledSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ScheduledSessionEntity>)

    @Update
    suspend fun update(item: ScheduledSessionEntity)

    @Query("UPDATE scheduled_sessions SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE scheduled_sessions SET lastTriggeredDateKey = :dateKey WHERE id = :id")
    suspend fun markTriggered(id: Long, dateKey: String)

    @Query("DELETE FROM scheduled_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM scheduled_sessions")
    suspend fun deleteAll()
}
