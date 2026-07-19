package com.example.overlay

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import com.example.data.DebugLogManager
import com.example.data.db.AppDatabase
import com.example.data.db.FaceEmbeddingEntity
import com.example.data.db.NotificationEntity
import com.example.data.repository.PrahariRepository
import com.example.voice.TtsManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class LockScreenOverlayActivity : ComponentActivity() {

    private val activityScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var repository: PrahariRepository

    // State flows
    private val _notifications = MutableStateFlow<List<NotificationEntity>>(emptyList())
    private val _batteryPercent = MutableStateFlow(100)
    private val _isCharging = MutableStateFlow(false)
    private val _isOwnerMatched = MutableStateFlow(false)
    private val _isCameraScanning = MutableStateFlow(false)
    private val _storedEmbeddings = MutableStateFlow<List<FaceEmbeddingEntity>>(emptyList())
    private val _voiceMfaEnabled = MutableStateFlow(true)
    private val _voiceMfaPassphrase = MutableStateFlow("prahari shield unlock")

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    DebugLogManager.log(context, "LockScreenOverlayActivity: Screen off - finishing activity")
                    finish()
                }
                Intent.ACTION_USER_PRESENT -> {
                    DebugLogManager.log(context, "LockScreenOverlayActivity: User unlocked - finishing activity")
                    finish()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DebugLogManager.log(this, "LockScreenOverlayActivity onCreate")

        // Configure activity to show on top of the secure lock screen / keyguard
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }

        // Initialize repository
        val db = AppDatabase.getDatabase(applicationContext)
        repository = PrahariRepository(db)

        // Register receivers for screen off and user present
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        try {
            ContextCompat.registerReceiver(
                this,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (e: Exception) {
            Log.e("LockScreenActivity", "Failed to register screen/user-present receiver: ${e.message}")
        }

        // Load initial state
        updateBatteryStatus()
        loadDataAndSettings()

        // Enable edge to edge
        enableEdgeToEdge()

        setContent {
            LockScreenOverlayContent(
                notificationsFlow = _notifications,
                batteryPercentFlow = _batteryPercent,
                isChargingFlow = _isCharging,
                isOwnerMatchedFlow = _isOwnerMatched,
                isCameraScanningFlow = _isCameraScanning,
                storedEmbeddingsFlow = _storedEmbeddings,
                voiceMfaEnabledFlow = _voiceMfaEnabled,
                voiceMfaPassphraseFlow = _voiceMfaPassphrase,
                onDismiss = {
                    DebugLogManager.log(this, "LockScreenOverlayActivity: dismissed by user")
                    finish()
                },
                onScanOwner = { triggerFaceScanning() },
                onVerificationSuccess = { embedding, bitmap ->
                    DebugLogManager.log(this, "LockScreenOverlayActivity: Face scan success, unlocking shield")
                    _isOwnerMatched.value = true
                    _isCameraScanning.value = false

                    activityScope.launch {
                        repository.insertFaceAuthLog(
                            com.example.data.db.FaceAuthLogEntity(
                                timestamp = System.currentTimeMillis(),
                                status = "Authorized",
                                details = "Owner face matched successfully.",
                                isOwnerMatched = true
                            )
                        )
                    }
                    
                    // Request keyguard dismissal if possible, so user is smoothly transitioned
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                        km?.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                            override fun onDismissSucceeded() {
                                DebugLogManager.log(this@LockScreenOverlayActivity, "Keyguard dismissal succeeded")
                                finish()
                            }
                            override fun onDismissCancelled() {
                                DebugLogManager.log(this@LockScreenOverlayActivity, "Keyguard dismissal cancelled")
                            }
                            override fun onDismissError() {
                                DebugLogManager.log(this@LockScreenOverlayActivity, "Keyguard dismissal error")
                            }
                        })
                    } else {
                        finish()
                    }
                },
                onVerificationFailure = { photoPath ->
                    DebugLogManager.log(this, "LockScreenOverlayActivity: Face scan failure, intruder recorded")
                    _isOwnerMatched.value = false
                    _isCameraScanning.value = false

                    activityScope.launch {
                        val timestamp = System.currentTimeMillis()
                        val logEntity = com.example.data.db.IntruderEntity(
                            timestamp = timestamp,
                            photoPath = photoPath
                        )
                        repository.insertIntruderLog(logEntity)

                        repository.insertFaceAuthLog(
                            com.example.data.db.FaceAuthLogEntity(
                                timestamp = timestamp,
                                status = "Denied",
                                details = "Unrecognized face. Snapshot captured.",
                                isOwnerMatched = false
                            )
                        )

                        try {
                            val tts = TtsManager.getInstance(applicationContext)
                            tts.speak("Aap mere boss nahi ho, is phone ko aap open nahi kar sakte.")
                        } catch (e: Exception) {
                            Log.e("LockScreenActivity", "TTS speak failed: ${e.message}")
                        }
                    }
                },
                isActivityMode = true
            )
        }
    }

    private fun updateBatteryStatus() {
        try {
            val batteryStatus = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            _batteryPercent.value = if (level != -1 && scale != -1) (level * 100 / scale) else 100

            val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            _isCharging.value = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        } catch (e: Exception) {
            _batteryPercent.value = 95
            _isCharging.value = false
        }
    }

    private fun loadDataAndSettings() {
        activityScope.launch {
            repository.allNotifications.collect { list ->
                _notifications.value = list
            }
        }

        activityScope.launch {
            _storedEmbeddings.value = repository.getEmbeddings("owner")
            _voiceMfaEnabled.value = repository.getSetting("voice_mfa_enabled", "true") == "true"
            _voiceMfaPassphrase.value = repository.getSetting("voice_mfa_passphrase", "prahari shield unlock")
            
            // Always automatically trigger face scanning on launch for immediate seamless recognition
            triggerFaceScanning()
        }
    }

    private fun triggerFaceScanning() {
        _isCameraScanning.value = true
    }

    override fun onDestroy() {
        super.onDestroy()
        DebugLogManager.log(this, "LockScreenOverlayActivity onDestroy")
        try {
            unregisterReceiver(receiver)
        } catch (e: Exception) {
            // Safe unregister
        }
        activityScope.cancel()
    }
}
