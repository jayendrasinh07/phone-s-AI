package com.example.data

import com.example.data.db.NovaMemoryDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NovaMemoryRetriever {

    suspend fun getRelevantContext(userMessage: String, dao: NovaMemoryDao): String = withContext(Dispatchers.IO) {
        if (userMessage.isBlank()) return@withContext ""

        val lowerMsg = userMessage.lowercase()

        val targetCategory = when {
            containsAny(lowerMsg, "order", "food", "delivery", "zomato", "swiggy") -> "HABIT"
            containsAny(lowerMsg, "money", "balance", "spent", "bank", "debited", "credited", "account", "a/c", "pay") -> "FINANCE"
            containsAny(lowerMsg, "meeting", "schedule", "scheduled", "time", "tomorrow") -> "SCHEDULE"
            containsAny(lowerMsg, "what did we talk about", "talk", "chat", "remember", "previous", "history") -> "GENERAL_CHAT"
            else -> null
        }

        val allMemories = dao.getLast50MemoriesList()
        val queryEmbedding = LocalEmbeddingEngine.generateEmbedding(userMessage)

        val filtered = if (targetCategory != null) {
            allMemories.filter { it.memoryCategory.equals(targetCategory, ignoreCase = true) && it.importanceScore > 2 }
        } else {
            allMemories.filter { it.importanceScore > 2 }
        }

        val topMemories = if (queryEmbedding != null) {
            filtered.sortedByDescending { memory ->
                val vec = memory.embeddingVector
                if (vec != null) {
                    LocalEmbeddingEngine.cosineSimilarity(queryEmbedding, vec)
                } else 0f
            }.take(3)
        } else {
            filtered.take(3)
        }
        if (topMemories.isEmpty()) return@withContext ""

        val dateFormat = SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault())
        return@withContext topMemories.joinToString("\n") { memory ->
            val formattedTime = dateFormat.format(Date(memory.timestamp))
            "- At $formattedTime: ${memory.rawContent}"
        }
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { text.contains(it) }
    }

    suspend fun searchSimilarMemories(
        dao: NovaMemoryDao,
        queryVector: FloatArray?,
        limit: Int = 5
    ): List<com.example.data.db.NovaMemoryEntity> = withContext(Dispatchers.IO) {
        val allMemories = dao.getLast50MemoriesList()
        if (allMemories.isEmpty()) return@withContext emptyList()

        if (queryVector == null) {
            return@withContext allMemories.take(limit)
        }

        return@withContext allMemories
            .map { memory ->
                val vec = memory.embeddingVector
                val similarity = if (vec != null) {
                    LocalEmbeddingEngine.cosineSimilarity(queryVector, vec)
                } else 0f
                Pair(memory, similarity)
            }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }
}
