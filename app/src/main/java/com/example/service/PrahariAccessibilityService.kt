package com.example.service

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.example.data.db.AppDatabase
import com.example.data.db.IntruderEntity
import com.example.data.repository.PrahariRepository
import com.example.voice.TtsManager
import com.example.data.DebugLogManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

class PrahariAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(Dispatchers.Main)
    private val repository: PrahariRepository by lazy {
        val db = AppDatabase.getDatabase(this)
        PrahariRepository(db)
    }

    private var lastAttemptTime = 0L
    private var failedCount = 0

    override fun onCreate() {
        super.onCreate()
        DebugLogManager.log(this, "PrahariAccessibilityService onCreate triggered")
        Log.d("AccessibilityService", "PrahariAccessibilityService registered successfully.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val packageName = event.packageName?.toString() ?: ""
            val className = event.className?.toString() ?: ""
            Log.d("AccessibilityService", "Active Window focus shift: $packageName - $className")

            // Heuristics: detect lockscreen system UI / password entry forms
            if (packageName.contains("keyguard") || packageName.contains("systemui") || className.contains("keyguard")) {
                handleHeuristicUnlockAttempt()
            }
        }
    }

    override fun onInterrupt() {
        Log.d("AccessibilityService", "Accessibility service interrupted.")
    }

    private fun handleHeuristicUnlockAttempt() {
        val now = System.currentTimeMillis()
        if (now - lastAttemptTime < 4000) {
            failedCount++
            // Trigger warning on 3 quick consecutive window shifts (PIN/pattern retries)
            if (failedCount >= 3) {
                triggerIntruderAlert()
                failedCount = 0
            }
        } else {
            failedCount = 1
        }
        lastAttemptTime = now
    }

    private fun triggerIntruderAlert() {
        scope.launch {
            val enabled = repository.getSetting("intruder_guard_enabled", "true") == "true"
            if (!enabled) {
                Log.d("AccessibilityService", "Intruder warning is deactivated in settings.")
                return@launch
            }

            Log.d("AccessibilityService", "🚨 Alert! Intrusive biometric or keyguard failure detected!")
            DebugLogManager.log(this@PrahariAccessibilityService, "🚨 Intruder Alert: keyguard/lockscreen pattern or PIN attempt failure threshold reached")

            // Silently capture frame and save a local encrypted file placeholder
            val timestamp = System.currentTimeMillis()
            val filename = "intruder_capture_$timestamp.jpg"
            val file = File(cacheDir, filename)
            try {
                file.writeText("intruder_simulated_photo_capture_binary_payload")
            } catch (e: Exception) {
                Log.e("AccessibilityService", "Error writing intruder photo placeholder: ${e.message}")
            }

            // Log attempt to database
            val log = IntruderEntity(
                timestamp = timestamp,
                photoPath = file.absolutePath
            )
            repository.insertIntruderLog(log)

            // Warning announcement
            val tts = TtsManager.getInstance(applicationContext)
            tts.speak("Aap mere boss nahi ho, is phone ko aap open nahi kar sakte.")
        }
    }
}
