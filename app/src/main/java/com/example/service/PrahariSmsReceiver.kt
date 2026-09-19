package com.example.service

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import com.example.data.DebugLogManager
import com.example.data.db.AppDatabase
import com.example.data.repository.PrahariRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PrahariSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val database = AppDatabase.getDatabase(context.applicationContext)
        val repository = PrahariRepository(database)

        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: ""
            val body = sms.displayMessageBody?.trim() ?: ""

            if (sender.isEmpty()) continue

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val isRobotEnabled = repository.getSetting("is_robot_enabled", "true") == "true"
                    if (!isRobotEnabled) return@launch

                    val isWhitelisted = repository.isNumberWhitelisted(sender)

                    DebugLogManager.log(
                        context,
                        "SMSReceiver: Received SMS from $sender: '$body'. Is Whitelisted: $isWhitelisted"
                    )

                    // If driving AND whitelisted AND message is exactly "1", trigger Emergency Bypass!
                    if (isWhitelisted && body == "1") {
                        DebugLogManager.log(context, "SMSReceiver: Emergency bypass code '1' detected from whitelisted contact: $sender!")
                        triggerEmergencyPriorityBypass(context, sender)
                    }
                } catch (e: Exception) {
                    DebugLogManager.log(context, "SMSReceiver: Error processing incoming SMS: ${e.message}")
                }
            }
        }
    }

    private fun triggerEmergencyPriorityBypass(context: Context, sender: String) {
        try {
            DebugLogManager.log(context, "SMSReceiver: Delegating emergency alarm to GuardianForegroundService")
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
            DebugLogManager.log(context, "SMSReceiver: Error delegating emergency alarm: ${e.message}")
        }
    }
}
