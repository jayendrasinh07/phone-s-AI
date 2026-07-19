package com.example.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.overlay.LockScreenOverlayManager
import com.example.voice.TtsManager
import com.example.data.DebugLogManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class GuardianForegroundService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var overlayManager: LockScreenOverlayManager? = null
    private var floatingRobotManager: com.example.overlay.FloatingRobotOverlayManager? = null

    override fun onCreate() {
        super.onCreate()
        DebugLogManager.log(this, "GuardianForegroundService onCreate started")
        Log.d("GuardianService", "Service onCreate triggered.")
        createNotificationChannel()

        try {
            // Start foreground with service type for Android 14 compatibility
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID, 
                    buildForegroundNotification(),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                )
                DebugLogManager.log(this, "startForeground with CAMERA type success")
            } else {
                startForeground(NOTIFICATION_ID, buildForegroundNotification())
                DebugLogManager.log(this, "startForeground basic success")
            }
        } catch (e: Exception) {
            DebugLogManager.log(this, "startForeground failed: ${e.message}")
            Log.e("GuardianService", "Failed to startForeground with camera type: ${e.message}", e)
            try {
                // Highly robust fallback for Android 14+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(
                        NOTIFICATION_ID,
                        buildForegroundNotification(),
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                    )
                    DebugLogManager.log(this, "startForeground fallback with CAMERA type success")
                } else {
                    startForeground(NOTIFICATION_ID, buildForegroundNotification())
                    DebugLogManager.log(this, "startForeground fallback basic success")
                }
            } catch (ex: Exception) {
                DebugLogManager.log(this, "Critical failure starting foreground service: ${ex.message}")
                Log.e("GuardianService", "Critical failure starting foreground service: ${ex.message}", ex)
            }
        }

        // Collect and adjust lock-screen guard armed status dynamically
        serviceScope.launch {
            isGuardArmed.collect { armed ->
                try {
                    if (armed) {
                        if (overlayManager == null) {
                            overlayManager = LockScreenOverlayManager(this@GuardianForegroundService)
                            overlayManager?.startMonitoring()
                            DebugLogManager.log(this@GuardianForegroundService, "LockScreenOverlayManager armed and started")
                        }
                    } else {
                        overlayManager?.let {
                            it.stopMonitoring()
                            overlayManager = null
                            DebugLogManager.log(this@GuardianForegroundService, "LockScreenOverlayManager disarmed and stopped")
                        }
                    }
                } catch (e: Exception) {
                    DebugLogManager.log(this@GuardianForegroundService, "Failed to adjust overlay monitoring: ${e.message}")
                }
            }
        }

        // Collect and adjust floating robot enabled status dynamically
        serviceScope.launch {
            isRobotEnabled.collect { enabled ->
                try {
                    if (enabled) {
                        if (floatingRobotManager == null) {
                            floatingRobotManager = com.example.overlay.FloatingRobotOverlayManager(this@GuardianForegroundService)
                            floatingRobotManager?.start()
                            DebugLogManager.log(this@GuardianForegroundService, "FloatingRobotOverlayManager enabled and started")
                        }
                    } else {
                        floatingRobotManager?.let {
                            it.stop()
                            floatingRobotManager = null
                            DebugLogManager.log(this@GuardianForegroundService, "FloatingRobotOverlayManager disabled and stopped")
                        }
                    }
                } catch (e: Exception) {
                    DebugLogManager.log(this@GuardianForegroundService, "Failed to adjust floating robot overlay: ${e.message}")
                }
            }
        }

        // Voice announcement on activation
        try {
            val tts = TtsManager.getInstance(this)
            tts.speak("Prahari suraksha suru ho gayi hai.") // Hinglish: Prahari security has been started.
            DebugLogManager.log(this, "TTS started announcement successfully")
        } catch (e: Exception) {
            DebugLogManager.log(this, "TTS failed: ${e.message}")
        }

        _serviceRunning.value = true
        DebugLogManager.log(this, "GuardianForegroundService onCreate completed, service is running")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("GuardianService", "Service onStartCommand triggered. Action: ${intent?.action}")
        if (intent?.action == ACTION_PREVIEW_OVERLAY) {
            Log.d("GuardianService", "Manual preview trigger received.")
            overlayManager?.showOverlayManual()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        DebugLogManager.log(this, "GuardianForegroundService onDestroy triggered")
        Log.d("GuardianService", "Service onDestroy triggered.")
        overlayManager?.let {
            it.stopMonitoring()
            overlayManager = null
        }
        floatingRobotManager?.let {
            it.stop()
            floatingRobotManager = null
        }
        serviceScope.cancel()
        _serviceRunning.value = false
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Prahari Guardian Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors device security, private notification blurring, and intruder logs."
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Prahari Guard is active 🛡️")
            .setContentText("Protecting your screen, notifications, and device")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "prahari_guardian_channel"
        const val NOTIFICATION_ID = 8848
        const val ACTION_PREVIEW_OVERLAY = "com.example.action.PREVIEW_OVERLAY"

        private val _serviceRunning = MutableStateFlow(false)
        val serviceRunning: StateFlow<Boolean> = _serviceRunning

        private val _isGuardArmed = MutableStateFlow(true)
        val isGuardArmed: StateFlow<Boolean> = _isGuardArmed

        private val _isRobotEnabled = MutableStateFlow(true)
        val isRobotEnabled: StateFlow<Boolean> = _isRobotEnabled

        fun setGuardArmed(context: Context, armed: Boolean) {
            _isGuardArmed.value = armed
            updateServiceState(context)
        }

        fun setRobotEnabled(context: Context, enabled: Boolean) {
            _isRobotEnabled.value = enabled
            updateServiceState(context)
        }

        private fun updateServiceState(context: Context) {
            val shouldRun = _isGuardArmed.value || _isRobotEnabled.value
            val intent = Intent(context, GuardianForegroundService::class.java)
            if (shouldRun) {
                if (!_serviceRunning.value) {
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            context.startForegroundService(intent)
                        } else {
                            context.startService(intent)
                        }
                    } catch (e: Exception) {
                        Log.e("GuardianService", "Failed to start service state updates: ${e.message}")
                    }
                }
            } else {
                if (_serviceRunning.value) {
                    try {
                        context.stopService(intent)
                    } catch (e: Exception) {
                        Log.e("GuardianService", "Failed to stop service: ${e.message}")
                    }
                }
            }
        }
    }
}
