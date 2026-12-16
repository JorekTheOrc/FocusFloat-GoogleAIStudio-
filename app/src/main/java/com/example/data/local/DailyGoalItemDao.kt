package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyGoalItemDao {
    @Query("SELECT * FROM daily_goal_items ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<DailyGoalItemEntity>>

    @Query("SELECT * FROM daily_goal_items ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllOnce(): List<DailyGoalItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<DailyGoalItemEntity>)

    @Query("DELETE FROM daily_goal_items")
    suspend fun deleteAll()
}
