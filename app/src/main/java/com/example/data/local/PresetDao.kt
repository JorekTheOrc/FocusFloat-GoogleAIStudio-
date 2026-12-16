package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets WHERE deletedAtMillis IS NULL ORDER BY isPinned DESC, isDefault DESC, createdAt ASC")
    fun observeAll(): Flow<List<PresetEntity>>

    @Query("SELECT * FROM presets WHERE deletedAtMillis IS NOT NULL ORDER BY deletedAtMillis DESC")
    fun observeTrash(): Flow<List<PresetEntity>>

    @Query("SELECT * FROM presets WHERE deletedAtMillis IS NULL")
    suspend fun getAllOnce(): List<PresetEntity>

    @Query("SELECT * FROM presets")
    suspend fun getAllIncludingTrashOnce(): List<PresetEntity>

    @Query("SELECT COUNT(*) FROM presets")
    suspend fun getCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(preset: PresetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(presets: List<PresetEntity>)

    @Update
    suspend fun update(preset: PresetEntity)

    @Query("UPDATE presets SET deletedAtMillis = :deletedAtMillis WHERE id = :id")
    suspend fun softDeleteById(id: Long, deletedAtMillis: Long)

    @Query("UPDATE presets SET deletedAtMillis = :deletedAtMillis WHERE id IN (:ids)")
    suspend fun softDeleteByIds(ids: List<Long>, deletedAtMillis: Long)

    @Query("UPDATE presets SET deletedAtMillis = NULL WHERE id = :id")
    suspend fun restoreById(id: Long)

    @Query("DELETE FROM presets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM presets WHERE deletedAtMillis IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM presets")
    suspend fun deleteAll()
}
