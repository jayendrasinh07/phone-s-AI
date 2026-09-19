package com.example.data

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object KavachLogStream {
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val _logFlow = MutableSharedFlow<String>(
        replay = 50,
        extraBufferCapacity = 50,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val logFlow: SharedFlow<String> = _logFlow.asSharedFlow()

    fun emit(message: String) {
        val timestamp = timeFormat.format(Date())
        val formattedMsg = "[$timestamp] $message"
        _logFlow.tryEmit(formattedMsg)
        if (message.contains("[PRAHARI]", ignoreCase = true)) {
            PrahariLogStream.emit(message)
        } else {
            NovaLogStream.emit(message)
        }
    }
}
