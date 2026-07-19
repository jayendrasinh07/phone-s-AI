package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.db.AppDatabase
import com.example.data.db.NotificationEntity
import com.example.data.repository.PrahariRepository
import com.example.data.DebugLogManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PrahariNotificationListenerService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(Dispatchers.IO)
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

    companion object {
        private const val sNameSpace = "com.aistudio.prahari.kpwzqd"
        
        private val _activeNotificationsFlow = MutableStateFlow<List<NotificationEntity>>(emptyList())
        val activeNotificationsFlow: StateFlow<List<NotificationEntity>> = _activeNotificationsFlow
    }
}
