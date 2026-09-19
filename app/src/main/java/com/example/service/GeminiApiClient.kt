package com.example.service

import android.content.Context
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import com.example.BuildConfig

object GeminiApiClient {
    suspend fun generateResponse(
        context: Context,
        systemInstructionText: String,
        userPrompt: String,
        apiKey: String
    ): String {
        val rawKey = apiKey
        
        if (rawKey.isBlank() || rawKey == "null" || rawKey == "MY_GEMINI_API_KEY") {
            throw Exception("Gemini API Key is missing or invalid.")
        }

        val generativeModel = GenerativeModel(
            modelName = "gemini-flash-latest",
            apiKey = rawKey,
            systemInstruction = content { text(systemInstructionText) }
        )

        val response = generativeModel.generateContent(userPrompt)
        return response.text ?: throw Exception("Empty response from Gemini")
    }
}
