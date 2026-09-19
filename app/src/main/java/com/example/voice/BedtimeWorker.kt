package com.example.voice

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.MainActivity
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
        
        // Set calming mode active in repository so theme changes
        repository.saveSetting("calming_mode_active", "true")
        
        // Synchronously update shared preferences for quick UI access
        val sharedPrefs = applicationContext.getSharedPreferences("prahari_prefs", Context.MODE_PRIVATE)
        sharedPrefs.edit().putBoolean("calming_mode_active", true).apply()
        
        // Speak the custom bedtime reminder script
        ttsManager.speak(phrase)
        
        // Trigger the visual bedtime reminder overlay
        BedtimeAlertManager.triggerAlert(phrase)
        
        // Trigger a gentle system notification reminder
        triggerSystemNotification(phrase)
        
        // Auto-reschedule for the next day
        try {
            BedtimeScheduler.scheduleBedtime(applicationContext, reschedule = true)
        } catch (e: Exception) {
            Log.e("BedtimeWorker", "Failed to auto-reschedule bedtime worker: ${e.message}")
        }
        
        return Result.success()
    }

    private fun triggerSystemNotification(message: String) {
        try {
            val context = applicationContext
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = "prahari_bedtime_channel"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    channelId,
                    "Prahari Bedtime & Sleep Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Provides sleep-friendly gentle reminders and triggers Calming Mode."
                    enableLights(true)
                    lightColor = android.graphics.Color.YELLOW
                    enableVibration(true)
                }
                notificationManager.createNotificationChannel(channel)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_lock_power_off)
                .setContentTitle("Sone ka Samay Ho Gaya Hai 🌙")
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            notificationManager.notify(7727, notification)
            Log.d("BedtimeWorker", "System notification sent successfully.")
        } catch (e: Exception) {
            Log.e("BedtimeWorker", "Error triggering system notification: ${e.message}", e)
        }
    }
}
