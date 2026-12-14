package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TagHistoryDao {
    @Query("SELECT * FROM tag_history ORDER BY lastUsedMillis DESC, useCount DESC")
    fun observeAll(): Flow<List<TagHistoryEntity>>

    @Query("SELECT * FROM tag_history WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): TagHistoryEntity?

    @Query("SELECT * FROM tag_history")
    suspend fun getAllOnce(): List<TagHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tag: TagHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tags: List<TagHistoryEntity>)

    @Query("DELETE FROM tag_history WHERE name = :name")
    suspend fun deleteByName(name: String)

    @Query("DELETE FROM tag_history")
    suspend fun deleteAll()
}
