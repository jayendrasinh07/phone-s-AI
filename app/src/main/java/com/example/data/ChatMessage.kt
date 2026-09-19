package com.example.data

data class ChatMessage(
    val text: String,
    val isUser: Boolean,
    val source: String? = null // Null for user, "⚡ Vault" or "☁️ Groq" for AI
)
