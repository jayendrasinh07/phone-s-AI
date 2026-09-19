package com.example.util

import android.content.Context
import com.example.data.ChatMessage
import org.json.JSONArray
import org.json.JSONObject

object ChatStorageManager {
    private const val PREFS_NAME = "NovaChatPrefs"
    private const val KEY_HISTORY = "chat_history"

    fun saveChats(context: Context, messages: List<ChatMessage>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonArray = JSONArray()
        
        // Keep only the last 50 messages to prevent bloat
        messages.takeLast(50).forEach { msg ->
            val obj = JSONObject()
            obj.put("text", msg.text)
            obj.put("isUser", msg.isUser)
            obj.put("source", msg.source ?: "")
            jsonArray.put(obj)
        }
        prefs.edit().putString(KEY_HISTORY, jsonArray.toString()).apply()
    }

    fun loadChats(context: Context): List<ChatMessage> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonString = prefs.getString(KEY_HISTORY, "[]")
        val result = mutableListOf<ChatMessage>()
        try {
            val jsonArray = JSONArray(jsonString ?: "[]")
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val sourceStr = obj.optString("source", "")
                result.add(
                    ChatMessage(
                        text = obj.getString("text"),
                        isUser = obj.getBoolean("isUser"),
                        source = if (sourceStr.isNotEmpty()) sourceStr else null
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }

    fun clearChats(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().remove(KEY_HISTORY).apply()
    }
}
