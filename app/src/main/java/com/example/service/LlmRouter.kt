package com.example.service

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.example.data.DebugLogManager
import android.util.Log
import com.example.BuildConfig

object LlmRouter {
    private const val TAG = "LlmRouter"

    private val _activeEngineStatus = MutableStateFlow("Active Engine: Groq ⚡")
    val activeEngineStatus: StateFlow<String> = _activeEngineStatus.asStateFlow()

    private fun updateEngineStatusUi(status: String) {
        _activeEngineStatus.value = status
    }

    fun getKeys(context: Context, engine: String): List<String> {
        val prefs = context.getSharedPreferences("PrahariKeys", Context.MODE_PRIVATE)
        return prefs.getStringSet("${engine}_KEYS", emptySet())?.toList() ?: emptyList()
    }

    fun addKey(context: Context, engine: String, newKey: String) {
        if (newKey.isBlank()) return
        val prefs = context.getSharedPreferences("PrahariKeys", Context.MODE_PRIVATE)
        val currentKeys = prefs.getStringSet("${engine}_KEYS", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
        currentKeys.add(newKey)
        prefs.edit().putStringSet("${engine}_KEYS", currentKeys).apply()
    }

    fun removeKey(context: Context, engine: String, keyToRemove: String) {
        val prefs = context.getSharedPreferences("PrahariKeys", Context.MODE_PRIVATE)
        val currentKeys = prefs.getStringSet("${engine}_KEYS", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
        currentKeys.remove(keyToRemove)
        prefs.edit().putStringSet("${engine}_KEYS", currentKeys).apply()
    }

    fun incrementAndGetUsage(context: Context, engine: String, apiKey: String): Int {
        val prefs = context.getSharedPreferences("PrahariAnalytics", Context.MODE_PRIVATE)
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
        
        val editor = prefs.edit()

        if (prefs.getString("TRACKING_DATE", "") != today) {
            editor.clear().putString("TRACKING_DATE", today).apply()
        }
        
        // 1. Increment Global Engine Counter
        val globalKey = "${engine}_TOTAL_USAGE"
        val globalCount = prefs.getInt(globalKey, 0) + 1
        editor.putInt(globalKey, globalCount)

        // 2. Increment Specific Key Counter
        val maskedKey = if (apiKey.length > 4) apiKey.takeLast(4) else apiKey
        val specificKey = "${engine}_USAGE_$maskedKey"
        val specificCount = prefs.getInt(specificKey, 0) + 1
        editor.putInt(specificKey, specificCount)
        
        editor.apply()
        
        return specificCount // Return specific count for the Key Card UI
    }
    
    fun getUsageForKey(context: Context, engine: String, apiKey: String): Int {
        val prefs = context.getSharedPreferences("PrahariAnalytics", Context.MODE_PRIVATE)
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
        if (prefs.getString("TRACKING_DATE", "") != today) {
            return 0
        }
        val maskedKey = if (apiKey.length > 4) apiKey.takeLast(4) else apiKey
        return prefs.getInt("${engine}_USAGE_$maskedKey", 0)
    }

    suspend fun getAiResponse(
        context: Context,
        systemPrompt: String,
        userMessage: String
    ): String {
        val prefs = context.getSharedPreferences("prahari_prefs", Context.MODE_PRIVATE)
        val enginePref = prefs.getString("LLM_ENGINE_PREFERENCE", "AUTO") ?: "AUTO"
        
        val groqKeys = getKeys(context, "GROQ")
        val geminiKeys = getKeys(context, "GEMINI")
        
        // 🔍 NEW: Collect the exact error messages from the APIs
        val debugTrace = StringBuilder()
        
        try {
            // 1. Try Groq if Auto or explicitly Groq
            if (enginePref == "AUTO" || enginePref == "GROQ") {
                for ((index, key) in groqKeys.withIndex()) {
                    try {
                        val response = GroqApiClient.generateResponse(context, systemPrompt, userMessage, key)
                        val count = incrementAndGetUsage(context, "GROQ", key)
                        updateEngineStatusUi("Groq ⚡ (Key ${index + 1}) | Today: $count")
                        return response
                    } catch (e: Exception) {
                        val errorMsg = "Groq Key ${index + 1} Failed: ${e.message}"
                        debugTrace.append("❌ ").append(errorMsg).append("\n")
                        com.example.data.DebugLogManager.log(context, errorMsg)
                    }
                }
            }

            // 2. Try Gemini if Auto or explicitly Gemini
            if (enginePref == "AUTO" || enginePref == "GEMINI") {
                for ((index, key) in geminiKeys.withIndex()) {
                    try {
                        val response = GeminiApiClient.generateResponse(context, systemPrompt, userMessage, key)
                        val count = incrementAndGetUsage(context, "GEMINI", key)
                        updateEngineStatusUi("Gemini ✨ (Key ${index + 1}) | Today: $count")
                        return response
                    } catch (e: Exception) {
                        val errorMsg = "Gemini Key ${index + 1} Failed: ${e.message}"
                        debugTrace.append("❌ ").append(errorMsg).append("\n")
                        com.example.data.DebugLogManager.log(context, errorMsg)
                    }
                }
            }
            
            updateEngineStatusUi("Status: OFFLINE ❌")
            
            // 🔍 NEW: Return the exact reasons WHY it failed directly!
            return "❌ Prahari AI Routing Failed.\n\n🔍 LIVE DEBUG TRACE:\n$debugTrace\nCheck if your keys are valid, or if you have internet access."
            
        } catch (e: Throwable) {
            updateEngineStatusUi("Status: OFFLINE ❌")
            return "❌ Prahari System Crash:\nError: ${e.javaClass.simpleName}\nDetails: ${e.message}"
        }
    }
}
