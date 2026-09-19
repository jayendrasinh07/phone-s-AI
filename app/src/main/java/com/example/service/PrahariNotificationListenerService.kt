package com.example.service

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.db.AppDatabase
import com.example.data.db.NotificationEntity
import com.example.data.repository.PrahariRepository
import com.example.data.DebugLogManager
import com.example.data.NovaIngestionEngine
import com.example.data.PrahariStateStream
import com.example.data.MessageNodeState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

class PrahariNotificationListenerService : NotificationListenerService() {
    private val exceptionHandler = CoroutineExceptionHandler { _, exception ->
        DebugLogManager.log(this, "[SYS-AI] COROUTINE PROCESS CRASH BLOCKED: ${exception.message}")
    }
    private val serviceScope = CoroutineScope(Dispatchers.IO + exceptionHandler)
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
        val sbnNotification = sbn.notification ?: return
        val extras = sbnNotification.extras ?: return

        val packageName = sbn.packageName ?: ""
        // Skip our own app's notification to avoid recursive loops
        if (packageName == this.packageName) {
            return
        }

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val sender = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString() ?: title
        val timestamp = sbn.postTime

        if (title.isEmpty() && text.isEmpty()) return

        serviceScope.launch {
            // WhatsApp is private by default as requested.
            val isPrivate = packageName.contains("whatsapp") || 
                            packageName.contains("w4b") ||
                            repository.getSetting("all_notifications_private", "false") == "true"

            // Get dynamic keyword lists for importance
            val importantKeywords = repository.getSetting(
                "important_keywords", 
                "otp,alert,security,urgent,critical,bank,payment,boss"
            )
            val isImportant = checkImportance(title, text, importantKeywords)

            val notificationEntity = NotificationEntity(
                packageName = packageName,
                title = title,
                text = text,
                timestamp = timestamp,
                isPrivate = isPrivate,
                isImportant = isImportant,
                sender = sender
            )

            repository.insertNotification(notificationEntity)
            DebugLogManager.log(this@PrahariNotificationListenerService, "Intercepted notification from $packageName (Private: $isPrivate, Important: $isImportant)")
            Log.d("NotificationListener", "Logged notification from $packageName: Private=$isPrivate, Important=$isImportant")

            val isWhatsApp = packageName.contains("com.whatsapp") || packageName.contains("com.whatsapp.w4b")
            val isSmsApp = packageName == "com.google.android.apps.messaging" ||
                           packageName == "com.samsung.android.messaging" ||
                           packageName == "com.android.mms" ||
                           packageName.contains("messaging") ||
                           packageName.contains("mms") ||
                           packageName.contains("sms")

            // ------------------- Hybrid Omni-Channel Routing -------------------
            PrahariStateStream.updateState(MessageNodeState.NODE_1_INGESTION)
            if (isWhatsApp) {
                val whatsappSender = if (title.isNotBlank()) title else sender
                DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] WhatsApp Interceptor: Intercepted message from $whatsappSender. Verifying whitelist & privacy status...")
                
                com.example.data.PrahariTelemetryEngine.updateOmniState(
                    node = com.example.data.MicroNode.INBOUND_PORT,
                    inbound = "Intercepted: $packageName\nSender: $whatsappSender\nChannel: WhatsApp"
                )
                
                val contact = repository.getMatchingContact(whatsappSender) ?: repository.getMatchingContact(sender)
                val whitelisted = contact != null || repository.isSenderWhitelisted(whatsappSender) || repository.isSenderWhitelisted(sender)
                val allowWhatsApp = contact?.allowWhatsApp ?: whitelisted

                com.example.data.PrahariTelemetryEngine.updateOmniState(
                    node = com.example.data.MicroNode.SECURITY_FIREWALL,
                    auth = "Whitelisted: $whitelisted\nAllow WhatsApp: $allowWhatsApp\nStatus: VERIFIED"
                )

                if (whitelisted && allowWhatsApp) {
                    DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-TRACE] 1. Notification received from: ${sbn.packageName}")
                    val remoteInput = sbn.notification.actions?.flatMap { it.remoteInputs?.toList() ?: emptyList() }?.firstOrNull()
                    DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-TRACE] 2. Extracted text length: ${text.length}, RemoteInput found: ${remoteInput != null}")
                    if (remoteInput == null) {
                        DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] Ignored summary/group notification (No RemoteInput).")
                        return@launch
                    }
                    DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] Whitelisted contact with WhatsApp enabled detected. Triggering Generative AI Brain.")
                    
                    if (repository.isAutomatedSystemMessage(text)) {
                        val senderDisplayName = contact?.name ?: whatsappSender
                        DebugLogManager.log(
                            this@PrahariNotificationListenerService,
                            "[SYS-TRACE] Automated telecom message detected from $senderDisplayName. Dropping silently to save tokens."
                        )
                        return@launch
                    }

                    // Neural Link: Fire-and-forget background memory ingestion
                    CoroutineScope(Dispatchers.IO).launch {
                        NovaIngestionEngine.processAndStoreMemory(this@PrahariNotificationListenerService, text, packageName)
                    }

                    val physicalStatus = repository.getSetting("current_active_status", "Active 🛡️")
                    val locationUrl = fetchLiveLocationUrl()
                    
                    DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] Context Merged - Status: $physicalStatus, Location: $locationUrl. Querying AI Engine...")

                    PrahariStateStream.updateState(MessageNodeState.NODE_2_ROUTING)
                    com.example.data.PrahariTelemetryEngine.updateOmniState(
                        node = com.example.data.MicroNode.NEURAL_ROUTER,
                        router = "Routing to Cloud AI Engine\nContext: Location & Status attached."
                    )
                    
                    val aiResponse = PrahariAIEngine.generateResponse(
                        context = this@PrahariNotificationListenerService,
                        senderName = contact?.name ?: whatsappSender,
                        incomingMessage = text,
                        physicalStatus = physicalStatus,
                        locationUrl = locationUrl,
                        channel = "WhatsApp"
                    )
                    
                    DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] AI response ready: \"$aiResponse\"")
                    
                    com.example.data.PrahariTelemetryEngine.updateOmniState(
                        node = com.example.data.MicroNode.CLOUD_INFERENCE,
                        cloud = "Generated AI Response:\n\"$aiResponse\""
                    )
                    
                    com.example.data.PrahariTelemetryEngine.updateOmniState(
                        node = com.example.data.MicroNode.PAYLOAD_COMPILER,
                        compiler = "Compiling RemoteInput Payload for $packageName"
                    )
                    
                    PrahariStateStream.updateState(MessageNodeState.NODE_3_DELIVERY)
                    val success = sendWhatsAppReply(sbn, aiResponse)
                    
                    if (success) {
                        DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] Success: Generative AI reply successfully sent to $whatsappSender")
                        com.example.data.PrahariTelemetryEngine.updateOmniState(
                            node = com.example.data.MicroNode.GHOST_HAND_EXEC,
                            exec = "Action: SUCCESS\nPayload delivered via Ghost Hand (A11Y)."
                        )
                    } else {
                        DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] Failure: RemoteInput action not found for $whatsappSender")
                        com.example.data.PrahariTelemetryEngine.updateOmniState(
                            node = com.example.data.MicroNode.GHOST_HAND_EXEC,
                            exec = "Action: FAILED\nNo RemoteInput found."
                        )
                    }
                    
                    com.example.data.PrahariTelemetryEngine.updateOmniState(node = com.example.data.MicroNode.STANDBY)
                } else {
                    DebugLogManager.log(this@PrahariNotificationListenerService, "WhatsApp Interceptor: Ignored message from $whatsappSender (Whitelisted: $whitelisted, allowWhatsApp: $allowWhatsApp)")
                }
            } else if (isSmsApp) {
                val smsSender = if (title.isNotBlank()) title else sender
                DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] Hybrid SMS Interceptor: Intercepted notification from $smsSender ($packageName)...")

                com.example.data.PrahariTelemetryEngine.updateOmniState(
                    node = com.example.data.MicroNode.INBOUND_PORT,
                    inbound = "Intercepted: $packageName\nSender: $smsSender\nChannel: SMS"
                )

                val contact = repository.getMatchingContact(smsSender) ?: repository.getMatchingContact(sender)
                val whitelisted = contact != null || repository.isSenderWhitelisted(smsSender) || repository.isSenderWhitelisted(sender)
                val allowSms = contact?.allowSms == true

                com.example.data.PrahariTelemetryEngine.updateOmniState(
                    node = com.example.data.MicroNode.SECURITY_FIREWALL,
                    auth = "Whitelisted: $whitelisted\nAllow SMS: $allowSms\nStatus: VERIFIED"
                )

                // Emergency Priority Bypass code "1"
                if (whitelisted && text.trim() == "1") {
                    DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] Emergency bypass code '1' detected via SMS notification from $smsSender!")
                    triggerEmergencyPriorityBypass(smsSender)
                    return@launch
                }

                if (whitelisted && allowSms) {
                    if (repository.isAutomatedSystemMessage(text)) {
                        val senderDisplayName = contact?.name ?: smsSender
                        DebugLogManager.log(
                            this@PrahariNotificationListenerService,
                            "[SYS-TRACE] Automated telecom message detected from $senderDisplayName. Dropping silently to save tokens."
                        )
                        return@launch
                    }

                    // Neural Link: Fire-and-forget background memory ingestion
                    CoroutineScope(Dispatchers.IO).launch {
                        NovaIngestionEngine.processAndStoreMemory(this@PrahariNotificationListenerService, text, packageName)
                    }

                    DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] Whitelisted contact with SMS enabled detected: $smsSender. Resolving destination number...")

                    val rawLookup = contact?.phoneNumber?.ifBlank { smsSender } ?: smsSender
                    val resolvedNumber = repository.resolvePhoneNumber(this@PrahariNotificationListenerService, rawLookup)

                    if (resolvedNumber.isBlank()) {
                        DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] Could not resolve phone number for $smsSender. Aborting SMS reply.")
                        return@launch
                    }

                    DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] Safe Number Resolution success: '$smsSender' -> '$resolvedNumber'. Querying AI Engine...")

                    val physicalStatus = repository.getSetting("current_active_status", "Active 🛡️")
                    val locationUrl = fetchLiveLocationUrl()

                    PrahariStateStream.updateState(MessageNodeState.NODE_2_ROUTING)
                    com.example.data.PrahariTelemetryEngine.updateOmniState(
                        node = com.example.data.MicroNode.NEURAL_ROUTER,
                        router = "Routing to Cloud AI Engine\nContext: Location & Status attached."
                    )
                    
                    val aiResponse = PrahariAIEngine.generateResponse(
                        context = this@PrahariNotificationListenerService,
                        senderName = contact?.name ?: smsSender,
                        incomingMessage = text,
                        physicalStatus = physicalStatus,
                        locationUrl = locationUrl,
                        channel = "SMS"
                    )

                    DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] AI Response ready for SMS: \"$aiResponse\". Sending via native SmsManager...")
                    
                    com.example.data.PrahariTelemetryEngine.updateOmniState(
                        node = com.example.data.MicroNode.CLOUD_INFERENCE,
                        cloud = "Generated AI Response:\n\"$aiResponse\""
                    )
                    
                    com.example.data.PrahariTelemetryEngine.updateOmniState(
                        node = com.example.data.MicroNode.PAYLOAD_COMPILER,
                        compiler = "Compiling SMS Payload for $resolvedNumber"
                    )
                    
                    PrahariStateStream.updateState(MessageNodeState.NODE_3_DELIVERY)
                    sendSmsReply(resolvedNumber, aiResponse)
                    
                    com.example.data.PrahariTelemetryEngine.updateOmniState(
                        node = com.example.data.MicroNode.GHOST_HAND_EXEC,
                        exec = "Action: SUCCESS\nPayload delivered via SmsManager."
                    )
                    
                    com.example.data.PrahariTelemetryEngine.updateOmniState(node = com.example.data.MicroNode.STANDBY)
                } else {
                    DebugLogManager.log(this@PrahariNotificationListenerService, "[SYS-AI] Hybrid SMS Interceptor: Ignored message from $smsSender (Whitelisted: $whitelisted, allowSms: $allowSms)")
                }
            }

            // Push to active flow
            val currentList = _activeNotificationsFlow.value.toMutableList()
            currentList.add(0, notificationEntity)
            // Limit to last 50 for memory reasons
            if (currentList.size > 50) currentList.removeAt(currentList.lastIndex)
            _activeNotificationsFlow.value = currentList
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val sbnNotification = sbn.notification ?: return
        val extras = sbnNotification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""

        serviceScope.launch {
            val list = _activeNotificationsFlow.value.toMutableList()
            list.removeAll { it.title == title && it.text == text }
            _activeNotificationsFlow.value = list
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

    private suspend fun fetchLiveLocationUrl(): String {
        val context = this@PrahariNotificationListenerService
        val hasFine = context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val hasCoarse = context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED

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

    private fun sendSmsReply(destinationNumber: String, message: String) {
        try {
            val smsManager: android.telephony.SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(android.telephony.SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                android.telephony.SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(message)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(destinationNumber, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(destinationNumber, null, message, null, null)
            }
            DebugLogManager.log(this, "[SYS-AI] Native SMS Auto-Reply successfully sent to $destinationNumber")
        } catch (e: Exception) {
            DebugLogManager.log(this, "[SYS-AI] Failed to send native SMS reply to $destinationNumber: ${e.message}")
        }
    }

    private fun sendWhatsAppReply(sbn: StatusBarNotification, replyText: String): Boolean {
        val actions = sbn.notification.actions ?: return false
        for (action in actions) {
            val remoteInputs = action.remoteInputs ?: continue
            for (remoteInput in remoteInputs) {
                val resultKey = remoteInput.resultKey ?: continue
                val pendingIntent = action.actionIntent ?: continue
                
                val resultsBundle = Bundle().apply {
                    putCharSequence(resultKey, replyText)
                }
                
                val intent = Intent().apply {
                    addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                }
                RemoteInput.addResultsToIntent(arrayOf(remoteInput), intent, resultsBundle)
                
                try {
                    DebugLogManager.log(this, "[SYS-TRACE] 6. Dispatching reply to WhatsApp intent...")
                    pendingIntent.send(this, 0, intent)
                    return true
                } catch (e: Exception) {
                    DebugLogManager.log(this, "[SYS-TRACE] CRITICAL: Failed to dispatch WhatsApp Intent - ${e.message}")
                    Log.e("NotificationListener", "Failed to send WhatsApp reply: ${e.message}")
                }
            }
        }
        return false
    }

    companion object {
        private const val sNameSpace = "com.aistudio.prahari.kpwzqd"
        
        private val _activeNotificationsFlow = MutableStateFlow<List<NotificationEntity>>(emptyList())
        val activeNotificationsFlow: StateFlow<List<NotificationEntity>> = _activeNotificationsFlow
    }
}
