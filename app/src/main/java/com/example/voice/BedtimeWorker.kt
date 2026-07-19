package com.example.voice

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.db.AppDatabase
import com.example.data.repository.PrahariRepository

class BedtimeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Log.d("BedtimeWorker", "Bedtime worker triggered!")
        val ttsManager = TtsManager.getInstance(applicationContext)
        
        val db = AppDatabase.getDatabase(applicationContext)
        val repository = PrahariRepository(db)
        
        // Retrieve bedtime settings or default
        val alertEnabled = repository.getSetting("bedtime_enabled", "true") == "true"
        if (!alertEnabled) {
            Log.d("BedtimeWorker", "Bedtime alerts are disabled in settings.")
            return Result.success()
        }

        val phrase = repository.getSetting(
            "bedtime_phrase", 
            "Boss, sone ka time ho gaya hai. Kal ke liye energy bacha ke rakho."
        )
        
        ttsManager.speak(phrase)
        
        // Trigger the visual bedtime reminder overlay
        BedtimeAlertManager.triggerAlert(phrase)
        
        // Auto-reschedule for the next day
        try {
            BedtimeScheduler.scheduleBedtime(applicationContext, reschedule = true)
        } catch (e: Exception) {
            Log.e("BedtimeWorker", "Failed to auto-reschedule bedtime worker: ${e.message}")
        }
        
        return Result.success()
    }
}
