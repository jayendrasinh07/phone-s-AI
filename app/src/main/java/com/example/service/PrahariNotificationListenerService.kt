package com.example.service

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.data.db.AppDatabase
import com.example.data.db.NotificationEntity
import com.example.data.repository.PrahariRepository
import com.example.data.DebugLogManager
import com.example.data.PrahariStateStream
import com.example.data.MessageNodeState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

class PrahariNotificationListenerService : NotificationListenerService() {
    private val exceptionHandler = CoroutineExceptionHandler { _, exception ->
        DebugLogManager.log(this, "[SYS-AI] Notification processing failed: ${exception.javaClass.simpleName}")
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val repository: PrahariRepository by lazy {
        val db = AppDatabase.getDatabase(this)
        PrahariRepository(db)
    }

    override fun onCreate() {
        super.onCreate()
        DebugLogManager.log(this, "NotificationListenerService onCreate")
        Log.d("NotificationListener", "PrahariNotificationListenerService created successfully.")
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
        DebugLogManager.log(this, "NotificationListenerService onDestroy")
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        DebugLogManager.log(this, "NotificationListenerService CONNECTED to system successfully!")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        DebugLogManager.log(this, "NotificationListenerService DISCONNECTED from system!")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return
        val source = sbn.packageName
        if (source == packageName || sbn.user != android.os.Process.myUserHandle()) return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val senderLabel = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString() ?: title
        if (title.isBlank() && text.isBlank()) return

        // Treat app-supplied notification metadata as untrusted. Do not persist, log, ingest or reply
        // if any content available to this pipeline appears sensitive.
        val style = runCatching {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        }.getOrNull()
        val latest = style?.messages?.lastOrNull()
        val pendingBody = latest?.text?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES).orEmpty()
        if (!PrahariReplySafety.safeToProcess(title, text, senderLabel, pendingBody, bigText,
                *lines.map { it.toString() }.toTypedArray())) return

        serviceScope.launch {
            val channel = when (source) {
                "com.whatsapp", "com.whatsapp.w4b" -> "WhatsApp"
                "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms" -> "SMS"
                else -> null
            }
            val isPrivate = channel == "WhatsApp" ||
                repository.getSetting("all_notifications_private", "false") == "true"
            val important = repository.getSetting("important_keywords", "otp,alert,security,urgent,critical,bank,payment,boss")
            val saved = NotificationEntity(
                packageName = source, title = title, text = text, timestamp = sbn.postTime,
                isPrivate = isPrivate, isImportant = checkImportance(title, text, important), sender = senderLabel
            )
            repository.insertNotification(saved)
            _activeNotificationsFlow.update { (listOf(saved) + it).take(50) }

            // Only accept a fresh, direct message with sender evidence supplied by the known app.
            // A display name, JID/opaque key, missing person, or group is not sufficient.
            if (channel == null || notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 ||
                style == null || style.isGroupConversation || latest == null || pendingBody.isBlank()) return@launch
            val address = PrahariReplySafety.phoneFromPersonUri(latest.person?.uri) ?: return@launch
            if (style.messages.any { message ->
                    message.person?.let { PrahariReplySafety.phoneFromPersonUri(it.uri) != address } == true
                }) return@launch
            val now = System.currentTimeMillis()
            if (!PrahariReplySafety.isFresh(latest.timestamp, now) ||
                repository.isAutomatedSystemMessage(pendingBody)) return@launch
            val contact = repository.getMatchingContact(address) ?: return@launch
            if (channel == "SMS" && !contact.allowSms || channel == "WhatsApp" && !contact.allowWhatsApp) return@launch

            val replyAction = if (channel == "WhatsApp") findWhatsAppReplyAction(sbn) ?: return@launch else null
            // Claim before AI, location, alarms or delivery. Never resubmit on a notification update.
            val fingerprint = PrahariReplySafety.eventKey(source, address, latest.timestamp, pendingBody)
            if (!claimReply(fingerprint, now)) return@launch

            if (channel == "SMS" && pendingBody.trim() == "1") {
                triggerEmergencyPriorityBypass(address)
                return@launch
            }

            PrahariStateStream.updateState(MessageNodeState.NODE_2_ROUTING)
            try {
                val locationRequest = PrahariReplySafety.asksForLocation(pendingBody)
                val reply = if (locationRequest) {
                    if (!PrahariReplySafety.shouldReadLocation(contact.canSeeLocation, pendingBody)) {
                        "Abhi mujhe live location share karne ki permission nahi hai."
                    } else {
                        // Do not send precise coordinates to an LLM, logs, or conversation memory.
                        val pin = withTimeoutOrNull(8_000L) { fetchLiveLocationUrl() }
                        if (pin == null) "Abhi live location available nahi hai." else "Live location: $pin"
                    }
                } else {
                    PrahariAIEngine.generateResponse(
                        context = this@PrahariNotificationListenerService,
                        senderName = contact.name,
                        incomingMessage = pendingBody,
                        verifiedAddress = address,
                        channel = channel
                    )
                }
                if (reply.isBlank()) return@launch

                // A policy edit while the AI/GPS was running must take effect before delivery.
                val current = repository.getMatchingContact(address) ?: return@launch
                if (channel == "SMS" && !current.allowSms || channel == "WhatsApp" && !current.allowWhatsApp) return@launch
                if (locationRequest && contact.canSeeLocation && !current.canSeeLocation) return@launch
                PrahariStateStream.updateState(MessageNodeState.NODE_3_DELIVERY)
                if (replyAction != null) sendWhatsAppReply(replyAction, reply) else sendSmsReply(address, reply)
            } finally {
                PrahariStateStream.updateState(MessageNodeState.NODE_1_INGESTION)
            }
        }
    }

    private fun claimReply(key: String, now: Long): Boolean = synchronized(replyClaimsLock) {
        val prefs = getSharedPreferences("prahari_reply_claims", MODE_PRIVATE)
        val cutoff = now - 24 * 60 * 60_000L
        if (prefs.getLong(key, 0) >= cutoff) return@synchronized false
        val entries = prefs.all.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }
        val current = entries.filter { it.second >= cutoff }
        // At the cap, skip automation rather than evicting still-live deduplication keys.
        if (current.size >= 2_048) return@synchronized false
        val edit = prefs.edit()
        entries.filter { it.second < cutoff }.forEach { edit.remove(it.first) }
        edit.putLong(key, now).commit()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val sbnNotification = sbn.notification ?: return
        val extras = sbnNotification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""

        serviceScope.launch {
            _activeNotificationsFlow.update { entries ->
                entries.filterNot { it.packageName == sbn.packageName && it.title == title && it.text == text }
            }
        }
    }

    private fun checkImportance(title: String, text: String, keywords: String): Boolean {
        val list = keywords.split(",").map { it.trim().lowercase() }
        val combined = "$title $text".lowercase()
        return list.any { it.isNotEmpty() && combined.contains(it) }
    }

    private fun triggerEmergencyPriorityBypass(sender: String) {
        try {
            val intent = Intent(this, GuardianForegroundService::class.java).apply {
                action = GuardianForegroundService.ACTION_TRIGGER_EMERGENCY_ALARM
                putExtra(GuardianForegroundService.EXTRA_SENDER_INFO, sender)
                putExtra("sender_number", sender)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        } catch (e: Exception) {
            DebugLogManager.log(this, "NotificationListenerService: Error triggering alarm: ${e.message}")
        }
    }

    private suspend fun fetchLiveLocationUrl(): String? {
        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) return null
        return suspendCancellableCoroutine { continuation ->
            val cancellation = CancellationTokenSource()
            continuation.invokeOnCancellation { cancellation.cancel() }
            try {
                LocationServices.getFusedLocationProviderClient(this)
                    .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellation.token)
                    .addOnCompleteListener { task ->
                        if (!continuation.isActive) return@addOnCompleteListener
                        val fix = if (task.isSuccessful) task.result else null
                        continuation.resume(fix?.let { "https://maps.google.com/?q=${it.latitude},${it.longitude}" })
                    }
            } catch (_: SecurityException) {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    private fun sendSmsReply(destination: String, message: String) {
        try {
            val sms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(android.telephony.SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                android.telephony.SmsManager.getDefault()
            }
            val parts = sms.divideMessage(message)
            if (parts.size > 1) sms.sendMultipartTextMessage(destination, null, parts, null, null)
            else sms.sendTextMessage(destination, null, message, null, null)
        } catch (_: Exception) {
            DebugLogManager.log(this, "SMS auto-reply dispatch failed.")
        }
    }

    private fun findWhatsAppReplyAction(sbn: StatusBarNotification): Notification.Action? =
        sbn.notification.actions.orEmpty().filter { action ->
            action.actionIntent?.creatorPackage == sbn.packageName &&
                action.remoteInputs.orEmpty().count { it.allowFreeFormInput } == 1 &&
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.P ||
                    action.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY)
        }.singleOrNull()

    private fun sendWhatsAppReply(action: Notification.Action, reply: String) {
        val input = action.remoteInputs.orEmpty().singleOrNull { it.allowFreeFormInput } ?: return
        val results = Bundle().apply { putCharSequence(input.resultKey, reply) }
        val intent = Intent().apply { addFlags(Intent.FLAG_RECEIVER_FOREGROUND) }
        RemoteInput.addResultsToIntent(arrayOf(input), intent, results)
        try {
            action.actionIntent?.send(this, 0, intent)
        } catch (_: Exception) {
            DebugLogManager.log(this, "WhatsApp auto-reply dispatch failed.")
        }
    }

    companion object {
        private val replyClaimsLock = Any()
        
        private val _activeNotificationsFlow = MutableStateFlow<List<NotificationEntity>>(emptyList())
        val activeNotificationsFlow: StateFlow<List<NotificationEntity>> = _activeNotificationsFlow
    }
}
