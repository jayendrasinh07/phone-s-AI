package com.example.data

import android.content.Context
import com.example.data.db.AppDatabase
import com.example.data.db.NovaMemoryEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class IngestionPayload(
    val context: Context,
    val rawText: String,
    val sourceApp: String,
    val isCoreMemory: Boolean = false,
    val category: String? = null,
    val importance: Int? = null
)

object NovaIngestionEngine {

    private val ingestionQueue = Channel<IngestionPayload>(Channel.UNLIMITED)
    private val scope = CoroutineScope(Dispatchers.IO)

    init {
        scope.launch {
            for (payload in ingestionQueue) {
                try {
                    processPayload(payload)
                } catch (e: Exception) {
                    DebugLogManager.log(payload.context, "[NOVA-CORE] Queue item processing failed: ${e.message}")
                    KavachLogStream.emit("[NOVA] Queue Error: ${e.message}")
                }
                // CRITICAL: 1 second CPU breather delay to prevent heat spikes during message floods
                delay(1000)
            }
        }
    }

    fun ingestMessage(context: Context, rawText: String, sourceApp: String) {
        if (rawText.isBlank()) return
        ingestionQueue.trySend(
            IngestionPayload(
                context = context.applicationContext,
                rawText = rawText,
                sourceApp = sourceApp,
                isCoreMemory = false
            )
        )
    }

    suspend fun processAndStoreMemory(context: Context, rawText: String, sourceApp: String) {
        ingestMessage(context, rawText, sourceApp)
    }

    fun injectCoreMemory(context: Context, text: String) {
        if (text.isBlank()) return
        ingestionQueue.trySend(
            IngestionPayload(
                context = context.applicationContext,
                rawText = text,
                sourceApp = "USER_DIRECT",
                isCoreMemory = true,
                category = "CORE_IDENTITY",
                importance = 5
            )
        )
    }

    suspend fun injectCoreMemory(text: String, context: Context) {
        injectCoreMemory(context, text)
    }

    private suspend fun processPayload(payload: IngestionPayload) {
        val rawText = payload.rawText
        if (rawText.isBlank()) return
        val context = payload.context

        val (category, importance) = if (payload.isCoreMemory) {
            (payload.category ?: "CORE_IDENTITY") to (payload.importance ?: 5)
        } else {
            val lowerText = rawText.lowercase()
            when {
                containsAny(lowerText, "debited", "credited", "balance", "a/c") -> {
                    "FINANCE" to 4
                }
                containsAny(lowerText, "order", "delivery", "zomato", "swiggy") -> {
                    "HABIT" to 2
                }
                containsAny(lowerText, "meeting", "scheduled", "tomorrow at") -> {
                    "SCHEDULE" to 5
                }
                else -> {
                    "GENERAL_CHAT" to 3
                }
            }
        }

        NovaVectorEngine.init(context)
        val embedding = NovaVectorEngine.getEmbedding(rawText) ?: LocalEmbeddingEngine.generateEmbedding(rawText, context)
        val embeddingDataString = embedding?.joinToString(",")

        try {
            val db = AppDatabase.getDatabase(context)

            val memory = NovaMemoryEntity(
                sourceApp = payload.sourceApp,
                memoryCategory = category,
                rawContent = rawText,
                semanticTags = "{}",
                timestamp = System.currentTimeMillis(),
                importanceScore = importance,
                embeddingVector = embedding,
                embeddingData = embeddingDataString
            )
            db.novaMemoryDao().insert(memory)
            DebugLogManager.log(context, "[NOVA-CORE] Memory saved silently -> Category: $category, Vector: ${embedding?.size ?: 0}D")
            KavachLogStream.emit("[NOVA] Saved: $category (Vector: ${embedding?.size ?: 0}D)")
        } catch (e: Exception) {
            DebugLogManager.log(context, "[NOVA-CORE] Error saving memory: ${e.message}")
            KavachLogStream.emit("[NOVA] Error: ${e.message}")
        }
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { text.contains(it) }
    }
}
