package com.example.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NovaLogStream {
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val _logs = MutableStateFlow<List<String>>(
        listOf(
            "[${timeFormat.format(Date())}] [NOVA] Ingestion Engine online.",
            "[${timeFormat.format(Date())}] [NOVA] Neural memory index loaded.",
            "[${timeFormat.format(Date())}] [NOVA] Live telemetry stream connected."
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
