package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityScheduleDao {
    @Query("SELECT * FROM activity_schedules ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ActivityScheduleEntity>>

    @Query("SELECT * FROM activity_schedules")
    suspend fun getAllOnce(): List<ActivityScheduleEntity>

    @Query("SELECT * FROM activity_schedules WHERE normalizedTitle = :normalizedTitle LIMIT 1")
    suspend fun getByNormalizedTitle(normalizedTitle: String): ActivityScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ActivityScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ActivityScheduleEntity>)

    @Query("DELETE FROM activity_schedules WHERE normalizedTitle = :normalizedTitle")
    suspend fun deleteByNormalizedTitle(normalizedTitle: String)

    @Query("DELETE FROM activity_schedules")
    suspend fun deleteAll()
}
