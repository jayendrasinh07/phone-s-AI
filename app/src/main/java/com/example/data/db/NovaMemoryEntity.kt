package com.example.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "nova_memory_vault")
data class NovaMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceApp: String,
    val memoryCategory: String,
    val rawContent: String,
    val semanticTags: String,
    val timestamp: Long,
    val importanceScore: Int,
    val embeddingVector: FloatArray? = null,
    @ColumnInfo(name = "embedding_data") val embeddingData: String? = null
) {
    val content: String get() = rawContent

    val effectiveEmbedding: FloatArray?
        get() {
            if (embeddingVector != null && embeddingVector.isNotEmpty()) return embeddingVector
            if (!embeddingData.isNullOrBlank()) {
                return try {
                    embeddingData.split(",").mapNotNull { it.trim().toFloatOrNull() }.toFloatArray()
                } catch (e: Exception) {
                    null
                }
            }
            return null
        }
}

