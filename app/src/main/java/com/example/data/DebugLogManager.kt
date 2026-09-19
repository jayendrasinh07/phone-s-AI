package com.example.data

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object DebugLogManager {
    private const val FILE_NAME = "prahari_debug_logs.txt"
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())

    @Synchronized
    fun log(context: Context, message: String) {
        try {
            val timestamp = dateFormat.format(Date())
            val logMessage = "[$timestamp] $message"
            Log.d("PrahariDebug", logMessage)
            
            val file = File(context.filesDir, FILE_NAME)
            var lines = if (file.exists()) file.readLines() else emptyList()
            if (lines.size > 200) {
                lines = lines.takeLast(100)
            }
            
            val newLines = lines + logMessage
            file.writeText(newLines.joinToString("\n"))
            PrahariLogStream.emit(logMessage)
        } catch (e: Exception) {
            Log.e("DebugLogManager", "Failed to write log: ${e.message}")
        }
    }

    fun getLogs(context: Context): List<String> {
        return try {
            val file = File(context.filesDir, FILE_NAME)
            if (file.exists()) {
                file.readLines().reversed() // Newest log first
            } else {
                listOf("No debug logs captured yet.")
            }
        } catch (e: Exception) {
            listOf("Error reading logs: ${e.message}")
        }
    }

    fun clearLogs(context: Context) {
        try {
            val file = File(context.filesDir, FILE_NAME)
            if (file.exists()) {
                file.delete()
            }
        } catch (e: Exception) {
            Log.e("DebugLogManager", "Failed to clear logs: ${e.message}")
        }
    }
}
