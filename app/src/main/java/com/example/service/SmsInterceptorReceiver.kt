package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.example.data.DebugLogManager
import com.example.data.db.AppDatabase
import com.example.data.repository.PrahariRepository
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class SmsInterceptorReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        DebugLogManager.log(appContext, "[SYS-TRACE] SmsInterceptorReceiver triggered (Deprecated Receiver; SMS processing handled via Hybrid Notification Listener).")
        return
    }

    private fun sendSmsReply(context: Context, destinationNumber: String, message: String) {
        try {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(message)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(destinationNumber, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(destinationNumber, null, message, null, null)
            }
            DebugLogManager.log(context, "[SYS-AI] Native SMS Auto-Reply successfully sent to $destinationNumber")
        } catch (e: Exception) {
            DebugLogManager.log(context, "[SYS-AI] Failed to send native SMS reply to $destinationNumber: ${e.message}")
        }
    }

    private suspend fun fetchLiveLocationUrl(context: Context): String {
        val hasFine = ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            return "not available (Location permissions missing)"
        }

        return suspendCancellableCoroutine { continuation ->
            try {
                val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
                val cts = CancellationTokenSource()
                fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { location ->
                        if (location != null) {
                            continuation.resume("https://maps.google.com/?q=${location.latitude},${location.longitude}")
                        } else {
                            continuation.resume("not available (GPS signal weak or location disabled)")
                        }
                    }
                    .addOnFailureListener { e ->
                        continuation.resume("not available (${e.message})")
                    }
            } catch (e: Exception) {
                continuation.resume("not available (${e.message})")
            }
        }
    }

    private fun triggerEmergencyPriorityBypass(context: Context, sender: String) {
        try {
            val intent = Intent(context, GuardianForegroundService::class.java).apply {
                action = GuardianForegroundService.ACTION_TRIGGER_EMERGENCY_ALARM
                putExtra(GuardianForegroundService.EXTRA_SENDER_INFO, sender)
                putExtra("sender_number", sender)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (e: Exception) {
            DebugLogManager.log(context, "SMSInterceptor: Error delegating emergency alarm: ${e.message}")
        }
    }
}
