package com.example.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PrahariLogStream {
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val _logs = MutableStateFlow<List<String>>(
        listOf(
            "[${timeFormat.format(Date())}] [PRAHARI] Guardian Service online.",
            "[${timeFormat.format(Date())}] [PRAHARI] Privacy Shield active (SMS & Lockscreen).",
            "[${timeFormat.format(Date())}] [PRAHARI] Intruder detection listening..."
        )
    )
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    fun emit(message: String) {
        val timestamp = timeFormat.format(Date())
        val formattedMsg = if (message.startsWith("[")) message else "[$timestamp] $message"
        val current = _logs.value.toMutableList()
        current.add(formattedMsg)
        if (current.size > 200) {
            current.removeAt(0)
        }
        _logs.value = current
    }

    fun addLog(message: String) {
        emit(message)
    }

    fun clear() {
        _logs.value = emptyList()
    }
}
