package com.example.service

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import com.example.BuildConfig
import com.example.data.DebugLogManager

object GroqApiClient {
    suspend fun generateResponse(
        context: Context,
        systemInstructionText: String,
        userPrompt: String,
        apiKey: String,
        // 🛑 FIX: Switched to the verified active model from the Groq API live query
        modelName: String = "openai/gpt-oss-20b"
    ): String = withContext(Dispatchers.IO) {
        val rawKey = apiKey
        
        if (rawKey.isBlank() || rawKey == "null" || rawKey == "MY_GROQ_API_KEY") {
            throw Exception("Groq API Key is missing or invalid.")
        }

        var connection: HttpURLConnection? = null
        try {
            val url = URL("https://api.groq.com/openai/v1/chat/completions")
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Authorization", "Bearer $rawKey")
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.doOutput = true
            connection.doInput = true

            val requestBody = JSONObject().apply {
                put("model", modelName)
                val messagesArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "system")
                        put("content", systemInstructionText)
                    })
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", "[LATEST MESSAGE TO ANSWER]: $userPrompt")
                    })
                }
                put("messages", messagesArray)
                put("temperature", 0.7)
                put("max_tokens", 800)
            }

            val writer = OutputStreamWriter(connection.outputStream, "UTF-8")
            writer.use {
                it.write(requestBody.toString())
                it.flush()
            }

            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK) {
                val reader = BufferedReader(InputStreamReader(connection.inputStream, "UTF-8"))
                val responseStr = reader.use { it.readText() }
                val responseJson = JSONObject(responseStr)
                val choices = responseJson.getJSONArray("choices")
                if (choices.length() > 0) {
                    val message = choices.getJSONObject(0).getJSONObject("message")
                    return@withContext message.getString("content").trim()
                } else {
                    throw Exception("Empty choices array from Groq")
                }
            } else {
                val errorReader = BufferedReader(InputStreamReader(connection.errorStream ?: connection.inputStream, "UTF-8"))
                val errorResponse = errorReader.use { it.readText() }
                throw Exception("HTTP $responseCode: $errorResponse")
            }
        } finally {
            connection?.disconnect()
        }
    }
}
