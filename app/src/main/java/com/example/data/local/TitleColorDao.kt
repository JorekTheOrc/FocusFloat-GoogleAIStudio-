package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TitleColorDao {
    @Query("SELECT * FROM title_colors ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<TitleColorEntity>>

    @Query("SELECT * FROM title_colors")
    suspend fun getAllOnce(): List<TitleColorEntity>

    @Query("SELECT * FROM title_colors WHERE normalizedTitle = :normalizedTitle LIMIT 1")
    suspend fun getByNormalizedTitle(normalizedTitle: String): TitleColorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TitleColorEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<TitleColorEntity>)

    @Query("DELETE FROM title_colors")
    suspend fun deleteAll()
}
