package com.example.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telephony.SmsManager
import com.example.data.DebugLogManager
import com.example.data.db.AppDatabase
import com.example.data.repository.PrahariRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PrahariCallScreeningService : CallScreeningService() {
    private val serviceScope = CoroutineScope(Dispatchers.Main)
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        DebugLogManager.log(applicationContext, "PrahariCallScreeningService: onCreate triggered")
    }

    override fun onBind(intent: Intent?): IBinder? {
        DebugLogManager.log(applicationContext, "PrahariCallScreeningService: onBind triggered with intent: $intent")
        return super.onBind(intent)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        DebugLogManager.log(applicationContext, "PrahariCallScreeningService: onUnbind triggered")
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        DebugLogManager.log(applicationContext, "PrahariCallScreeningService: onDestroy triggered")
        releaseWakeLock()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock == null) {
                val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
                wakeLock = powerManager?.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "Prahari::CallScreeningWakeLock"
                )?.apply {
                    acquire(5000L) // 5 seconds max timeout
                }
                DebugLogManager.log(applicationContext, "PrahariCallScreeningService: WakeLock acquired for async processing")
            }
        } catch (e: Exception) {
            DebugLogManager.log(applicationContext, "PrahariCallScreeningService: Failed to acquire WakeLock: ${e.message}")
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
                DebugLogManager.log(applicationContext, "PrahariCallScreeningService: WakeLock released")
            }
            wakeLock = null
        } catch (e: Exception) {
            DebugLogManager.log(applicationContext, "PrahariCallScreeningService: Failed to release WakeLock: ${e.message}")
        }
    }

    override fun onScreenCall(callDetails: Call.Details) {
        DebugLogManager.log(applicationContext, "PrahariCallScreeningService: onScreenCall triggered")
        
        // Only screen incoming calls
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondWithNoFiltering(callDetails)
            return
        }

        val handleUri: Uri? = callDetails.handle
        val rawPhoneNumber = handleUri?.schemeSpecificPart ?: ""
        if (rawPhoneNumber.isEmpty()) {
            DebugLogManager.log(applicationContext, "PrahariCallScreeningService: Caller number is empty, passing through")
            respondWithNoFiltering(callDetails)
            return
        }

        // Acquire WakeLock to prevent system suspend during Room DB check and SMS sending
        acquireWakeLock()

        val database = AppDatabase.getDatabase(applicationContext)
        val repository = PrahariRepository(database)

        serviceScope.launch {
            try {
                // Read configuration states
                val isRobotEnabled = repository.getSetting("is_robot_enabled", "true") == "true"
                val isUserDriving = repository.getSetting("is_user_driving", "false") == "true"
                val isWhitelisted = repository.isNumberWhitelisted(rawPhoneNumber)

                DebugLogManager.log(
                    applicationContext,
                    "PrahariCallScreeningService: Processing Call - Caller=$rawPhoneNumber, isRobot=$isRobotEnabled, isDriving=$isUserDriving, isWhitelisted=$isWhitelisted"
                )

                if (isRobotEnabled && isUserDriving && isWhitelisted) {
                    // 🛑 REJECT LOGIC REMOVED! Call will now ring normally.
                    val response = CallResponse.Builder()
                        .setDisallowCall(false) // Changed to false: Allow call to ring
                        .setRejectCall(false)   // Changed to false: Do not hang up
                        .setSkipCallLog(false)
                        .setSkipNotification(false)
                        .build()

                    respondToCall(callDetails, response)
                    DebugLogManager.log(applicationContext, "PrahariCallScreeningService: Call allowed to ring for whitelisted contact $rawPhoneNumber (Boss is driving). Sending SMS.")

                    // 📩 Send Auto-Response SMS in the background
                    sendAutoResponseSms(rawPhoneNumber)
                } else {
                    DebugLogManager.log(applicationContext, "PrahariCallScreeningService: Passing call through (Criteria not met)")
                    respondWithNoFiltering(callDetails)
                }
            } catch (e: Exception) {
                DebugLogManager.log(applicationContext, "PrahariCallScreeningService: Error screening call: ${e.message}")
                respondWithNoFiltering(callDetails)
            } finally {
                releaseWakeLock()
            }
        }
    }

    private fun respondWithNoFiltering(callDetails: Call.Details) {
        val response = CallResponse.Builder()
            .setDisallowCall(false)
            .setRejectCall(false)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()
        respondToCall(callDetails, response)
    }

    private fun sendAutoResponseSms(phoneNumber: String) {
        try {
            val message = "Boss is driving right now. If it's an emergency, reply with 1."
            
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                applicationContext.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }

            smsManager.sendTextMessage(phoneNumber, null, message, null, null)
            DebugLogManager.log(applicationContext, "PrahariCallScreeningService: SMS auto-reply successfully sent to $phoneNumber")
        } catch (e: Exception) {
            DebugLogManager.log(applicationContext, "PrahariCallScreeningService: Failed to send auto-reply SMS: ${e.message}")
        }
    }
}
