package com.example.voice

import android.content.Context
import android.util.Log
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.db.AppDatabase
import com.example.data.repository.PrahariRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Calendar
import java.util.concurrent.TimeUnit

object BedtimeAlertManager {
    private val _isBedtimeTriggered = MutableStateFlow(false)
    val isBedtimeTriggered: StateFlow<Boolean> = _isBedtimeTriggered

    private val _triggeredPhrase = MutableStateFlow("Boss, sone ka time ho gaya hai. Kal ke liye energy bacha ke rakho.")
    val triggeredPhrase: StateFlow<String> = _triggeredPhrase

    fun triggerAlert(phrase: String) {
        _isBedtimeTriggered.value = true
        _triggeredPhrase.value = phrase
    }

    fun dismissAlert() {
        _isBedtimeTriggered.value = false
    }
}

object BedtimeScheduler {
    const val WORK_NAME = "PrahariBedtimeWork"

    suspend fun scheduleBedtime(context: Context, reschedule: Boolean = false) {
        try {
            val db = AppDatabase.getDatabase(context)
            val repository = PrahariRepository(db)
            
            // Get custom hour and minute (default 23:00 / 11:00 PM)
            val timeString = repository.getSetting("bedtime_time", "23:00")
            val parts = timeString.split(":")
            val hour = parts.getOrNull(0)?.toIntOrNull() ?: 23
            val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0

            val calendar = Calendar.getInstance()
            val now = Calendar.getInstance()
            calendar.set(Calendar.HOUR_OF_DAY, hour)
            calendar.set(Calendar.MINUTE, minute)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)

            if (calendar.before(now)) {
                // If the time already passed today, schedule for tomorrow
                calendar.add(Calendar.DAY_OF_YEAR, 1)
            }

            val delay = calendar.timeInMillis - now.timeInMillis
            Log.d("BedtimeScheduler", "Scheduling bedtime alarm in ${delay / 1000 / 60} minutes at $timeString")

            val workRequest = OneTimeWorkRequestBuilder<BedtimeWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .addTag("bedtime_work")
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                if (reschedule) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                workRequest
            )
        } catch (e: Exception) {
            Log.e("BedtimeScheduler", "Error scheduling bedtime: ${e.message}", e)
        }
    }

    fun cancelBedtime(context: Context) {
        try {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
            Log.d("BedtimeScheduler", "Cancelled bedtime alarm.")
        } catch (e: Exception) {
            Log.e("BedtimeScheduler", "Error cancelling bedtime: ${e.message}")
        }
    }
}
