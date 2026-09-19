package com.example.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface NovaMemoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(memory: NovaMemoryEntity): Long

    @Query("SELECT * FROM nova_memory_vault ORDER BY timestamp DESC LIMIT 50")
    fun getRecentMemories(): Flow<List<NovaMemoryEntity>>

    @Query("SELECT * FROM nova_memory_vault ORDER BY timestamp DESC LIMIT 50")
    suspend fun getLast50MemoriesList(): List<NovaMemoryEntity>

    @Query("SELECT * FROM nova_memory_vault ORDER BY timestamp DESC")
    suspend fun getAllMemories(): List<NovaMemoryEntity>

    @Query("SELECT * FROM nova_memory_vault WHERE memoryCategory = :category ORDER BY timestamp DESC")
    fun getMemoriesByCategory(category: String): Flow<List<NovaMemoryEntity>>

    @Query("DELETE FROM nova_memory_vault WHERE timestamp < :thresholdTimestamp AND importanceScore < 3 AND memoryCategory != 'CORE_IDENTITY'")
    suspend fun deleteOldUnimportantMemories(thresholdTimestamp: Long)

    @Query("DELETE FROM nova_memory_vault WHERE id = :memoryId")
    suspend fun deleteMemoryById(memoryId: Long)
}
