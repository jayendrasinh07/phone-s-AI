package com.example.data

import android.content.Context
import com.example.data.db.NovaMemoryDao
import com.example.service.PrahariAIEngine
import com.example.util.DeviceActionExecutor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONObject

/**
 * NovaRagCoordinator: Master Coordination Class for Hybrid Retrieval-Augmented Generation (RAG).
 * Combines 100% local offline Vector Search (TFLite + Room Vault DB) with Groq API (Llama 3.3) generation.
 */
class NovaRagCoordinator(
    private val memoryDao: NovaMemoryDao,
    private val context: Context,
    private val embeddingEngine: LocalEmbeddingEngine = LocalEmbeddingEngine,
    private val memoryRetriever: NovaMemoryRetriever = NovaMemoryRetriever,
    private val aiEngine: PrahariAIEngine = PrahariAIEngine
) {
    /**
     * Executes the hybrid RAG pipeline:
     * 1. Embed user query locally using LocalEmbeddingEngine (TFLite)
     * 2. Search top 3-4 similar subconscious memories from local Room DB
     * 3. Construct structured context string
     * 4. Dispatch query + context to Groq API via PrahariAIEngine
     * 5. Intercept Command Bridge JSON output for hardware/system control
     */
    suspend fun askNova(userQuery: String): Flow<ChatMessage> {
        if (userQuery.isBlank()) {
            return flow { emit(ChatMessage(text = "Query cannot be empty.", isUser = false, source = "⚡")) }
        }

        return flow {
            try {
                NovaVectorEngine.init(context)

                // Step 0 (Local Brain Interceptor): Process local queries/hardware commands to bypass Groq API
                val localResponse = NovaLocalBrain.processLocally(userQuery, context)
                if (localResponse != null) {
                    PrahariLogStream.addLog("NOVA [Local Brain]: Intercepted local response, bypassing Groq API")
                    val trimmed = localResponse.trim()
                    if (trimmed.startsWith("{") && trimmed.contains("\"command\"")) {
                        try {
                            val json = JSONObject(trimmed)
                            val command = json.optString("command", "")
                            if (command.isNotBlank()) {
                                PrahariLogStream.addLog("NOVA [Local Brain Command]: Executing command '$command'")
                                val result = DeviceActionExecutor.executeCommand(json, context)
                                emit(ChatMessage(text = result, isUser = false, source = "⚡"))
                            } else {
                                emit(ChatMessage(text = localResponse, isUser = false, source = "⚡"))
                            }
                        } catch (e: Exception) {
                            emit(ChatMessage(text = localResponse, isUser = false, source = "⚡"))
                        }
                    } else {
                        emit(ChatMessage(text = localResponse, isUser = false, source = "⚡"))
                    }
                    return@flow
                }

                // Step 1: ALWAYS SEARCH LOCAL VAULT FIRST (Top-K Multi-Context Injection)
                NovaVectorEngine.init(context)
                val localMemories = try { memoryDao.getAllMemories() } catch (dbEx: Exception) { 
                    try { memoryDao.getLast50MemoriesList() } catch (ex: Exception) { emptyList() }
                }
                val queryEmbedding = NovaVectorEngine.getEmbedding(userQuery) ?: embeddingEngine.generateEmbedding(userQuery, context)
                
                var retrievedContext = ""

                if (queryEmbedding != null && localMemories.isNotEmpty()) {
                    val scoredMemories = mutableListOf<Pair<com.example.data.db.NovaMemoryEntity, Float>>()
                    for (memory in localMemories) {
                        val memoryVector = memory.effectiveEmbedding 
                            ?: memory.embeddingData?.split(",")?.mapNotNull { it.trim().toFloatOrNull() }?.toFloatArray()
                            ?: memory.embeddingVector

                        if (memoryVector != null && memoryVector.size == queryEmbedding.size) {
                            val score = NovaVectorEngine.cosineSimilarity(queryEmbedding, memoryVector)
                            if (score > 0.4f) { // Threshold check
                                scoredMemories.add(Pair(memory, score))
                            }
                        }
                    }

                    // Sort by highest score first and take Top 3 (Top-K)
                    val topMemories = scoredMemories.sortedByDescending { it.second }.take(3)

                    if (topMemories.isNotEmpty()) {
                        val contextBuilder = StringBuilder("\n\n[User's Subconscious Vault Top Memories Context]:\n")
                        for ((index, match) in topMemories.withIndex()) {
                            val percentage = (match.second * 100).toInt()
                            contextBuilder.append("${index + 1}. [${percentage}% Match] ${match.first.content}\n")
                        }
                        retrievedContext = contextBuilder.toString()
                    }
                }

                val contextString = if (retrievedContext.isNotBlank()) {
                    retrievedContext
                } else {
                    "No relevant subconscious memories found in local vault."
                }

                PrahariLogStream.addLog("NOVA: Hybrid RAG dispatching query to Groq API with context length ${contextString.length}...")

                // UI Breathing Room
                delay(500)

                // Step 2: SEND TO GROQ API WITH THE INJECTED CONTEXT
                val responseText = aiEngine.generateRagResponse(context, userQuery, contextString)

                PrahariLogStream.addLog("NOVA: Hybrid RAG response received successfully.")

                // Step 3 (Command Bridge Interceptor): Intercept hardware & app control JSON commands
                val trimmed = responseText.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                val finalOutput = if (trimmed.startsWith("{") && trimmed.contains("\"command\"")) {
                    try {
                        val json = JSONObject(trimmed)
                        val command = json.optString("command", "")
                        if (command.isNotBlank()) {
                            PrahariLogStream.addLog("NOVA [Command Bridge]: Executing command '$command'")
                            DeviceActionExecutor.executeCommand(json, context)
                        } else {
                            responseText
                        }
                    } catch (e: Exception) {
                        PrahariLogStream.addLog("NOVA [Command Bridge]: JSON parse failed, outputting text")
                        responseText
                    }
                } else {
                    responseText
                }

                emit(ChatMessage(text = finalOutput, isUser = false, source = "🌐 Groq + Multi-Vault"))
            } catch (e: Exception) {
                val errorMessage = e.message ?: ""
                PrahariLogStream.addLog("CRITICAL FATAL: ${e.javaClass.simpleName} - $errorMessage")
                
                // 1. Intercept Network/Offline Errors specifically
                if (errorMessage.contains("Unable to resolve host") || 
                    e is java.net.UnknownHostException || 
                    errorMessage.contains("api.groq.com") ||
                    errorMessage.contains("Error contacting Groq API") ||
                    errorMessage.contains("ConnectException") ||
                    errorMessage.contains("SocketTimeoutException")) {
                    
                    try {
                        // WAKE UP THE VECTOR ENGINE (Fallback if not already run)
                        NovaVectorEngine.init(context) 
                        
                        val localMemories = try { memoryDao.getAllMemories() } catch (dbEx: Exception) { 
                            try { memoryDao.getLast50MemoriesList() } catch (ex: Exception) { emptyList() }
                        }
                        val queryEmbedding = NovaVectorEngine.getEmbedding(userQuery) ?: embeddingEngine.generateEmbedding(userQuery, context)
                        
                        if (queryEmbedding != null && localMemories.isNotEmpty()) {
                            val scoredMemories = mutableListOf<Pair<com.example.data.db.NovaMemoryEntity, Float>>()
                            for (memory in localMemories) {
                                val memoryVector = memory.effectiveEmbedding 
                                    ?: memory.embeddingData?.split(",")?.mapNotNull { it.trim().toFloatOrNull() }?.toFloatArray()
                                    ?: memory.embeddingVector
                                
                                if (memoryVector != null && memoryVector.size == queryEmbedding.size) {
                                    val score = NovaVectorEngine.cosineSimilarity(queryEmbedding, memoryVector)
                                    if (score > 0.4f) {
                                        scoredMemories.add(Pair(memory, score))
                                    }
                                }
                            }

                            val topMemories = scoredMemories.sortedByDescending { it.second }.take(3)
                            
                            if (topMemories.isNotEmpty()) {
                                if (topMemories.size == 1) {
                                    val formattedMemory = naturalizeOfflineMemory(topMemories.first().first.content)
                                    val responseText = "Boss, offline vault se mujhe yeh yaad aaya:\n\"$formattedMemory\""
                                    emit(ChatMessage(text = responseText, isUser = false, source = "🧠 Vault"))
                                } else {
                                    val sb = StringBuilder("Boss, offline vault se top matching memories mili hain:\n")
                                    for ((index, match) in topMemories.withIndex()) {
                                        val percentage = (match.second * 100).toInt()
                                        val formatted = naturalizeOfflineMemory(match.first.content)
                                        sb.append("${index + 1}. [${percentage}% Match] \"$formatted\"\n")
                                    }
                                    emit(ChatMessage(text = sb.toString().trim(), isUser = false, source = "🧠 Vault (Top-${topMemories.size})"))
                                }
                                return@flow
                            } else {
                                emit(ChatMessage(text = "Offline Mode: Vault mein is sawal ka koi solid data nahi mila.", isUser = false, source = "☁️ Vault"))
                                return@flow
                            }
                        } else {
                            emit(ChatMessage(text = "Offline Mode: Vault empty hai ya Engine initialize nahi hua.", isUser = false, source = "☁️ Vault"))
                            return@flow
                        }
                    } catch (localEx: Exception) {
                        emit(ChatMessage(text = "Offline Search Failed: ${localEx.message}", isUser = false, source = "⚠️ Error"))
                        return@flow
                    }
                }
                
                // 2. If it's a DIFFERENT error (not a network issue), emit it normally
                emit(ChatMessage(text = "⚠️ Error: $errorMessage", isUser = false, source = "Cloud"))
            }
        }
    }

    private fun naturalizeOfflineMemory(rawText: String): String {
        var text = rawText
        text = text.replace(Regex("(?i)\\bmeri\\b"), "aapki")
        text = text.replace(Regex("(?i)\\bmera\\b"), "aapka")
        text = text.replace(Regex("(?i)\\bmere\\b"), "aapke")
        text = text.replace(Regex("(?i)\\bmujhe\\b"), "aapko")
        text = text.replace(Regex("(?i)\\bmain\\b"), "aap")
        text = text.replace(Regex("(?i)\\bhum\\b"), "aap log")
        
        return text.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}
