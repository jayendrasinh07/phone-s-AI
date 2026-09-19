package com.example.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.voice.TtsManager
import com.example.data.DebugLogManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import android.telephony.TelephonyManager
import android.telecom.TelecomManager
import android.content.BroadcastReceiver
import android.provider.Settings

class GuardianForegroundService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var floatingRobotManager: com.example.overlay.FloatingRobotOverlayManager? = null
    private var activityRecognitionManager: com.example.service.PrahariActivityRecognitionManager? = null

    private val prahariRepository: com.example.data.repository.PrahariRepository by lazy {
        val db = com.example.data.db.AppDatabase.getDatabase(this)
        com.example.data.repository.PrahariRepository(db)
    }

    // Plan B Call Interceptor Variables
    private var telephonyCallback: Any? = null
    private var phoneStateListener: Any? = null
    private var phoneStateReceiver: BroadcastReceiver? = null

    // Emergency Alarm Player
    private var mediaPlayer: android.media.MediaPlayer? = null

    override fun onCreate() {
        super.onCreate()
        DebugLogManager.log(this, "GuardianForegroundService onCreate started")
        Log.d("GuardianService", "Service onCreate triggered.")
        createNotificationChannel()

        try {
            // Start foreground with proper service type for Android 14+ compatibility
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val serviceType = android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE

                startForeground(
                    NOTIFICATION_ID, 
                    buildForegroundNotification(),
                    serviceType
                )
                DebugLogManager.log(this, "startForeground with type $serviceType success")
            } else {
                startForeground(NOTIFICATION_ID, buildForegroundNotification())
                DebugLogManager.log(this, "startForeground basic success")
            }
        } catch (e: Exception) {
            DebugLogManager.log(this, "startForeground primary attempt failed: ${e.message}")
            Log.e("GuardianService", "Failed to startForeground primarily: ${e.message}", e)
            try {
                // Highly robust fallback using only SPECIAL_USE for Android 14+ since it does not require camera permission
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(
                        NOTIFICATION_ID,
                        buildForegroundNotification(),
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                    DebugLogManager.log(this, "startForeground fallback with SPECIAL_USE type success")
                } else {
                    startForeground(NOTIFICATION_ID, buildForegroundNotification())
                    DebugLogManager.log(this, "startForeground fallback basic success")
                }
            } catch (ex: Exception) {
                DebugLogManager.log(this, "Critical failure starting foreground service: ${ex.message}")
                Log.e("GuardianService", "Critical failure starting foreground service: ${ex.message}", ex)
            }
        }

        // Collect and adjust floating robot enabled status dynamically
        serviceScope.launch {
            isRobotEnabled.collect { enabled ->
                try {
                    if (enabled) {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this@GuardianForegroundService)) {
                            if (floatingRobotManager == null) {
                                floatingRobotManager = com.example.overlay.FloatingRobotOverlayManager(this@GuardianForegroundService)
                                floatingRobotManager?.start()
                                DebugLogManager.log(this@GuardianForegroundService, "FloatingRobotOverlayManager enabled and started")
                            }
                        } else {
                            DebugLogManager.log(this@GuardianForegroundService, "FloatingRobot overlay permission not granted yet")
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

        serviceScope.launch(Dispatchers.IO) {
            val isSmartEnabled = prahariRepository.getSetting("smart_auto_detect_enabled", "true") == "true"
            if (isSmartEnabled) {
                try {
                    activityRecognitionManager = com.example.service.PrahariActivityRecognitionManager(this@GuardianForegroundService)
                    activityRecognitionManager?.startTracking()
                    DebugLogManager.log(this@GuardianForegroundService, "Activity recognition tracking started in GuardianForegroundService")
                } catch (e: Exception) {
                    DebugLogManager.log(this@GuardianForegroundService, "Failed to start activity recognition: ${e.message}")
                }
            } else {
                DebugLogManager.log(this@GuardianForegroundService, "[SYS-AI] Smart Auto-Detect is disabled. Sensor hardware listeners not registered on startup to conserve 100% battery.")
            }
        }

        // Plan B: Register Telephony Listener & Broadcast Receiver
        registerCallStateListener()
        registerPhoneStateReceiver()

        _serviceRunning.value = true
        DebugLogManager.log(this, "GuardianForegroundService onCreate completed, service is running")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("GuardianService", "Service onStartCommand triggered. Action: ${intent?.action}")
        when (intent?.action) {
            ACTION_TRIGGER_EMERGENCY_ALARM -> {
                val senderNumber = intent.getStringExtra(EXTRA_SENDER_INFO) ?: intent.getStringExtra("sender_number")
                triggerEmergencyAlarm(senderNumber)
            }
            ACTION_STOP_EMERGENCY_ALARM -> {
                stopEmergencyAlarm()
            }
            ACTION_RESTART_ACTIVITY_TRACKING -> {
                try {
                    activityRecognitionManager?.stopTracking()
                } catch (e: Exception) {
                    DebugLogManager.log(this, "Failed to stop activity tracking: ${e.message}")
                }
                
                serviceScope.launch(Dispatchers.IO) {
                    val isSmartEnabled = prahariRepository.getSetting("smart_auto_detect_enabled", "true") == "true"
                    if (isSmartEnabled) {
                        try {
                            activityRecognitionManager = com.example.service.PrahariActivityRecognitionManager(this@GuardianForegroundService)
                            activityRecognitionManager?.startTracking()
                            DebugLogManager.log(this@GuardianForegroundService, "[SYS-AI] Re-registered Activity Transition sensor updates successfully.")
                        } catch (e: Exception) {
                            DebugLogManager.log(this@GuardianForegroundService, "Failed to start activity recognition: ${e.message}")
                        }
                    } else {
                        DebugLogManager.log(this@GuardianForegroundService, "[SYS-AI] Smart Auto-Detect is disabled. Sensor hardware listeners unregistered to conserve 100% battery.")
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        DebugLogManager.log(this, "GuardianForegroundService onDestroy triggered")
        Log.d("GuardianService", "Service onDestroy triggered.")
        floatingRobotManager?.let {
            it.stop()
            floatingRobotManager = null
        }
        activityRecognitionManager?.let {
            it.stopTracking()
            activityRecognitionManager = null
        }

        // Plan B: Unregister Telephony Listener & Broadcast Receiver
        unregisterCallStateListener()
        unregisterPhoneStateReceiver()

        stopEmergencyAlarm()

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
            .setContentText("Kavach Active - Monitoring background threats")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    // ==========================================
    // PLAN B: TELEPHONY INTERCEPTOR PIPELINE
    // ==========================================

    private fun registerCallStateListener() {
        val telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val callback = PrahariTelephonyCallback { state ->
                    handleCallStateChanged(state)
                }
                telephonyCallback = callback
                telephonyManager.registerTelephonyCallback(mainExecutor, callback)
                DebugLogManager.log(this, "Plan B Call State Listener registered via TelephonyCallback (API 31+)")
            } else {
                val listener = PrahariPhoneStateListener { state ->
                    handleCallStateChanged(state)
                }
                phoneStateListener = listener
                @Suppress("DEPRECATION")
                telephonyManager.listen(listener, android.telephony.PhoneStateListener.LISTEN_CALL_STATE)
                DebugLogManager.log(this, "Plan B Call State Listener registered via PhoneStateListener (API < 31)")
            }
        } catch (e: Exception) {
            DebugLogManager.log(this, "Failed to register Call State Listener: ${e.message}")
        }
    }

    private fun unregisterCallStateListener() {
        val telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                telephonyCallback?.let {
                    telephonyManager.unregisterTelephonyCallback(it as android.telephony.TelephonyCallback)
                    DebugLogManager.log(this, "TelephonyCallback unregistered")
                }
                telephonyCallback = null
            } else {
                phoneStateListener?.let {
                    @Suppress("DEPRECATION")
                    telephonyManager.listen(it as android.telephony.PhoneStateListener, android.telephony.PhoneStateListener.LISTEN_NONE)
                    DebugLogManager.log(this, "PhoneStateListener unregistered")
                }
                phoneStateListener = null
            }
        } catch (e: Exception) {
            DebugLogManager.log(this, "Failed to unregister Call State Listener: ${e.message}")
        }
    }

    private fun registerPhoneStateReceiver() {
        phoneStateReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
                
                val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
                val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                
                DebugLogManager.log(
                    context,
                    "PhoneStateReceiver: Broadcast received. State=$stateStr, Number=$incomingNumber"
                )
                
                if (stateStr == TelephonyManager.EXTRA_STATE_RINGING && !incomingNumber.isNullOrEmpty()) {
                    handleIncomingCall(incomingNumber)
                }
            }
        }
        val filter = android.content.IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
        registerReceiver(phoneStateReceiver, filter)
        DebugLogManager.log(this, "Plan B Call Interceptor BroadcastReceiver dynamically registered")
    }

    private fun unregisterPhoneStateReceiver() {
        phoneStateReceiver?.let {
            unregisterReceiver(it)
            DebugLogManager.log(this, "Plan B Call Interceptor BroadcastReceiver unregistered")
        }
        phoneStateReceiver = null
    }

    private fun handleCallStateChanged(state: Int) {
        val stateName = when (state) {
            TelephonyManager.CALL_STATE_IDLE -> "IDLE"
            TelephonyManager.CALL_STATE_RINGING -> "RINGING"
            TelephonyManager.CALL_STATE_OFFHOOK -> "OFFHOOK"
            else -> "UNKNOWN ($state)"
        }
        DebugLogManager.log(this, "Plan B: onCallStateChanged state triggered: $stateName")
    }

    private fun handleIncomingCall(phoneNumber: String) {
        DebugLogManager.log(this, "Plan B: Processing incoming call for: $phoneNumber")
        
        val database = com.example.data.db.AppDatabase.getDatabase(applicationContext)
        val repository = com.example.data.repository.PrahariRepository(database)
        
        serviceScope.launch {
            try {
                // Fetch settings and whitelist from Database
                val isRobotEnabled = repository.getSetting("is_robot_enabled", "true") == "true"
                val isUserDriving = repository.getSetting("is_user_driving", "false") == "true"
                val isWhitelisted = repository.isNumberWhitelisted(phoneNumber)
                
                DebugLogManager.log(
                    this@GuardianForegroundService,
                    "Plan B: Database Check - Caller=$phoneNumber, isRobot=$isRobotEnabled, isDriving=$isUserDriving, isWhitelisted=$isWhitelisted"
                )
                
                if (isRobotEnabled && isUserDriving && isWhitelisted) {
                    DebugLogManager.log(
                        this@GuardianForegroundService,
                        "Plan B: Interception criteria MET. Sending auto-SMS to $phoneNumber (Phone will continue ringing)..."
                    )
                    
                    // Voice announcement on incoming call while driving
                    try {
                        val tts = TtsManager.getInstance(this@GuardianForegroundService)
                        tts.speak("Aap gaadi chala rahe hain. Auto-SMS bhej diya gaya hai.")
                    } catch (e: Exception) {
                        Log.e("GuardianService", "TTS failure on call notification: ${e.message}")
                    }
                    
                    // Auto-SMS Reply (Call continues ringing naturally)
                    sendAutoResponseSms(phoneNumber)
                } else {
                    DebugLogManager.log(
                        this@GuardianForegroundService,
                        "Plan B: Interception conditions not fully met (Robot=$isRobotEnabled, Driving=$isUserDriving, Whitelisted=$isWhitelisted)."
                    )
                }
            } catch (e: Exception) {
                DebugLogManager.log(
                    this@GuardianForegroundService,
                    "Plan B: Error processing incoming call database logic: ${e.message}"
                )
            }
        }
    }

    private fun terminateCall() {
        // Call termination disabled: phone will continue ringing normally while auto-reply is dispatched.
        DebugLogManager.log(this, "Plan B: Call termination disabled. Incoming call allowed to ring normally.")
    }

    private fun sendAutoResponseSms(phoneNumber: String) {
        try {
            val message = "Boss is driving right now. If it's an emergency, reply with 1."
            val smsManager: android.telephony.SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                applicationContext.getSystemService(android.telephony.SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                android.telephony.SmsManager.getDefault()
            }
            smsManager.sendTextMessage(phoneNumber, null, message, null, null)
            DebugLogManager.log(applicationContext, "Plan B: SMS auto-reply successfully sent to $phoneNumber")
        } catch (e: Exception) {
            DebugLogManager.log(applicationContext, "Plan B: Failed to send auto-reply SMS: ${e.message}")
        }
    }

    private fun triggerEmergencyAlarm(senderNumber: String?) {
        val sender = senderNumber ?: "Unknown Whitelisted Contact"
        DebugLogManager.log(this, "Plan B Service: triggerEmergencyAlarm invoked from sender: $sender")
        
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager

        // 1. Bypass Do Not Disturb (DND) / Interruption Filters
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && notificationManager != null) {
            try {
                if (notificationManager.isNotificationPolicyAccessGranted) {
                    notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                    DebugLogManager.log(this, "Plan B Service Bypass: DND filter set to ALL")
                } else {
                    DebugLogManager.log(this, "Plan B Service Bypass: Notification Policy access not granted, skipping DND toggle.")
                }
            } catch (e: Exception) {
                DebugLogManager.log(this, "Plan B Service Bypass: DND bypass error: ${e.message}")
            }
        }

        // 2. Unmute & Maximize Ringtone and Alarm Volumes
        if (audioManager != null) {
            try {
                audioManager.ringerMode = android.media.AudioManager.RINGER_MODE_NORMAL
                
                val maxRingVol = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_RING)
                val maxAlarmVol = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_ALARM)
                
                audioManager.setStreamVolume(android.media.AudioManager.STREAM_RING, maxRingVol, android.media.AudioManager.FLAG_PLAY_SOUND)
                audioManager.setStreamVolume(android.media.AudioManager.STREAM_ALARM, maxAlarmVol, android.media.AudioManager.FLAG_PLAY_SOUND)
                
                DebugLogManager.log(this, "Plan B Service Bypass: Ringer mode set to NORMAL. Ring volume=$maxRingVol, Alarm volume=$maxAlarmVol")
            } catch (e: Exception) {
                DebugLogManager.log(this, "Plan B Service Bypass: Error configuring audio levels: ${e.message}")
            }
        }

        // 3. Play Looping Default System RINGTONE Sound (High Impact)
        try {
            // Stop any existing mediaPlayer playing
            stopEmergencyAlarm()

            val alarmUri: android.net.Uri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE)
                ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
            
            mediaPlayer = android.media.MediaPlayer().apply {
                setDataSource(applicationContext, alarmUri)
                setAudioStreamType(android.media.AudioManager.STREAM_ALARM)
                isLooping = true
                prepare()
                start()
            }
            DebugLogManager.log(this, "Plan B Service: Louder-than-DND Priority Alarm MediaPlayer looping started successfully!")
        } catch (e: Exception) {
            DebugLogManager.log(this, "Plan B Service: Error starting alarm MediaPlayer: ${e.message}")
            // Fallback to Ringtone
            try {
                val alarmUri: android.net.Uri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE)
                    ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
                val ringtone = android.media.RingtoneManager.getRingtone(applicationContext, alarmUri)
                ringtone?.let {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        it.isLooping = true
                    }
                    it.play()
                    DebugLogManager.log(this, "Plan B Service: Fallback Ringtone started.")
                }
            } catch (ex: Exception) {
                DebugLogManager.log(this, "Plan B Service: Fallback Ringtone error: ${ex.message}")
            }
        }

        // 4. Update Foreground Service Notification to alert user and add STOP ALARM button
        try {
            val stopIntent = Intent(this, GuardianForegroundService::class.java).apply {
                action = ACTION_STOP_EMERGENCY_ALARM
            }
            val stopPendingIntent = PendingIntent.getService(
                this,
                1,
                stopIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val stopAction = NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_close_clear_cancel,
                "STOP ALARM",
                stopPendingIntent
            ).build()

            val updatedNotification = NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("🚨 Emergency Priority Bypass!")
                .setContentText("Triggered by: $sender")
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentIntent(PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                ))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setOngoing(true)
                .addAction(stopAction)
                .build()

            notificationManager?.notify(NOTIFICATION_ID, updatedNotification)
            DebugLogManager.log(this, "Plan B Service: Foreground notification dynamically updated to ALERT mode with action button.")
        } catch (e: Exception) {
            DebugLogManager.log(this, "Plan B Service: Failed to update dynamic alert notification: ${e.message}")
        }
    }

    private fun stopEmergencyAlarm() {
        try {
            mediaPlayer?.let {
                if (it.isPlaying) {
                    it.stop()
                }
                it.release()
                DebugLogManager.log(this, "Plan B Service: Emergency Alarm MediaPlayer stopped and released.")
            }
            mediaPlayer = null
        } catch (e: Exception) {
            DebugLogManager.log(this, "Plan B Service: Error stopping alarm: ${e.message}")
        }

        // Revert Foreground Service notification back to standard active state
        try {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            manager?.notify(NOTIFICATION_ID, buildForegroundNotification())
            DebugLogManager.log(this, "Plan B Service: Foreground Notification reverted to standard active state.")
        } catch (e: Exception) {
            DebugLogManager.log(this, "Plan B Service: Error reverting notification to standard: ${e.message}")
        }
    }

    companion object {
        const val CHANNEL_ID = "prahari_guardian_channel"
        const val NOTIFICATION_ID = 8848
        const val ACTION_PREVIEW_OVERLAY = "com.example.action.PREVIEW_OVERLAY"
        const val ACTION_TRIGGER_EMERGENCY_ALARM = "com.example.service.action.TRIGGER_EMERGENCY_ALARM"
        const val ACTION_STOP_EMERGENCY_ALARM = "com.example.service.action.STOP_EMERGENCY_ALARM"
        const val ACTION_RESTART_ACTIVITY_TRACKING = "com.example.service.action.RESTART_ACTIVITY_TRACKING"
        const val EXTRA_SENDER_INFO = "EXTRA_SENDER_INFO"

        private val _serviceRunning = MutableStateFlow(false)
        val serviceRunning: StateFlow<Boolean> = _serviceRunning

        private val _isGuardArmed = MutableStateFlow(false)
        val isGuardArmed: StateFlow<Boolean> = _isGuardArmed

        private val _isRobotEnabled = MutableStateFlow(true)
        val isRobotEnabled: StateFlow<Boolean> = _isRobotEnabled

        fun setGuardArmed(context: Context, armed: Boolean) {
            _isGuardArmed.value = false
            updateServiceState(context)
        }

        fun setRobotEnabled(context: Context, enabled: Boolean) {
            _isRobotEnabled.value = enabled
            updateServiceState(context)
        }

        private fun updateServiceState(context: Context) {
            val shouldRun = _isRobotEnabled.value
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

// Helper Call State Listeners for Plan B Pipeline
@androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
private class PrahariTelephonyCallback(
    private val onCallState: (Int) -> Unit
) : android.telephony.TelephonyCallback(), android.telephony.TelephonyCallback.CallStateListener {
    override fun onCallStateChanged(state: Int) {
        onCallState(state)
    }
}

@Suppress("DEPRECATION")
private class PrahariPhoneStateListener(
    private val onCallState: (Int) -> Unit
) : android.telephony.PhoneStateListener() {
    override fun onCallStateChanged(state: Int, incomingNumber: String?) {
        onCallState(state)
    }
}
