package com.example.overlay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.SavedStateRegistryController
import com.example.data.db.AppDatabase
import com.example.data.db.NotificationEntity
import com.example.data.db.FaceEmbeddingEntity
import com.example.data.repository.PrahariRepository
import com.example.data.DebugLogManager
import com.example.service.PrahariNotificationListenerService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class LockScreenOverlayManager(private val context: Context) : LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: ComposeView? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    // UI State flows
    private val _notifications = MutableStateFlow<List<NotificationEntity>>(emptyList())
    private val _batteryPercent = MutableStateFlow(100)
    private val _isCharging = MutableStateFlow(false)
    private val _isOwnerMatched = MutableStateFlow(false)
    private val _isCameraScanning = MutableStateFlow(false)
    private val _storedEmbeddings = MutableStateFlow<List<FaceEmbeddingEntity>>(emptyList())
    private val _voiceMfaEnabled = MutableStateFlow(true)
    private val _voiceMfaPassphrase = MutableStateFlow("prahari shield unlock")

    private lateinit var repository: PrahariRepository

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> {
                    Log.d("OverlayManager", "Screen on: displaying overlay card via Activity.")
                    DebugLogManager.log(context, "OverlayManager: ACTION_SCREEN_ON received")
                    updateBatteryStatus()
                    try {
                        val activityIntent = Intent(context, LockScreenOverlayActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        context.startActivity(activityIntent)
                        DebugLogManager.log(context, "OverlayManager: Successfully started LockScreenOverlayActivity on Screen ON")
                    } catch (e: Exception) {
                        DebugLogManager.log(context, "OverlayManager: Failed to start LockScreenOverlayActivity: ${e.message}. Falling back to WindowManager Overlay.")
                        Log.e("OverlayManager", "Failed to start LockScreenOverlayActivity", e)
                        showOverlay()
                    }
                }
                Intent.ACTION_SCREEN_OFF -> {
                    Log.d("OverlayManager", "Screen off: dismissing overlay.")
                    hideOverlay()
                    _isOwnerMatched.value = false
                }
                Intent.ACTION_USER_PRESENT -> {
                    Log.d("OverlayManager", "User unlocked: dismissing overlay.")
                    hideOverlay()
                }
            }
        }
    }

    init {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        val db = AppDatabase.getDatabase(context)
        repository = PrahariRepository(db)
    }

    fun startMonitoring() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        try {
            ContextCompat.registerReceiver(
                context,
                screenReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (e: Exception) {
            Log.e("OverlayManager", "Failed to register screenReceiver: ${e.message}", e)
        }

        // Bind database notification updates directly so both real and simulated show up instantly
        scope.launch {
            repository.allNotifications.collect { list ->
                _notifications.value = list
            }
        }
    }

    fun stopMonitoring() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        try {
            context.unregisterReceiver(screenReceiver)
        } catch (e: Exception) {
            // Unregister safety check
        }
        hideOverlay()
        scope.cancel()
    }

    private fun updateBatteryStatus() {
        try {
            val batteryStatus = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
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

    private fun showOverlay() {
        // Draw over other apps permission verify
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            Log.e("OverlayManager", "Cannot draw overlay: BIND_SYSTEM_ALERT_WINDOW not active.")
            return
        }

        if (overlayView != null) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        // Query stored owner face templates to match against and voice settings
        scope.launch {
            _storedEmbeddings.value = repository.getEmbeddings("owner")
            _voiceMfaEnabled.value = repository.getSetting("voice_mfa_enabled", "true") == "true"
            _voiceMfaPassphrase.value = repository.getSetting("voice_mfa_passphrase", "prahari shield unlock")
        }

        overlayView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@LockScreenOverlayManager)
            setViewTreeSavedStateRegistryOwner(this@LockScreenOverlayManager)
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
                    onDismiss = { hideOverlay() },
                    onScanOwner = { triggerFaceScanning() },
                    onVerificationSuccess = { embedding, bitmap ->
                        _isOwnerMatched.value = true
                        _isCameraScanning.value = false

                        scope.launch {
                            repository.insertFaceAuthLog(
                                com.example.data.db.FaceAuthLogEntity(
                                    timestamp = System.currentTimeMillis(),
                                    status = "Authorized",
                                    details = "Owner face matched successfully.",
                                    isOwnerMatched = true
                                )
                            )
                        }
                    },
                    onVerificationFailure = { photoPath ->
                        _isOwnerMatched.value = false
                        _isCameraScanning.value = false

                        // Capture/register the intruder log dynamically and trigger alarming!
                        scope.launch {
                            val timestamp = System.currentTimeMillis()
                            val log = com.example.data.db.IntruderEntity(
                                timestamp = timestamp,
                                photoPath = photoPath
                            )
                            repository.insertIntruderLog(log)

                            repository.insertFaceAuthLog(
                                com.example.data.db.FaceAuthLogEntity(
                                    timestamp = timestamp,
                                    status = "Denied",
                                    details = "Unrecognized face. Snapshot captured.",
                                    isOwnerMatched = false
                                )
                            )

                            val tts = com.example.voice.TtsManager.getInstance(context)
                            tts.speak("Aap mere boss nahi ho, is phone ko aap open nahi kar sakte.")
                        }
                    },
                    isActivityMode = false
                )
            }
        }

        try {
            windowManager.addView(overlayView, params)
            Log.d("OverlayManager", "Overlay added to WindowManager.")

            // Always trigger face scanning automatically on launch
            triggerFaceScanning()
        } catch (e: Exception) {
            Log.e("OverlayManager", "Error drawing window overlay: ${e.message}", e)
        }
    }

    private fun hideOverlay() {
        overlayView?.let {
            try {
                windowManager.removeView(it)
                Log.d("OverlayManager", "Overlay removed from WindowManager.")
            } catch (e: Exception) {
                // Safety cleanup
            }
            overlayView = null
        }
    }

    private fun triggerFaceScanning() {
        _isCameraScanning.value = true
    }

    fun showOverlayManual() {
        try {
            val activityIntent = Intent(context, LockScreenOverlayActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            context.startActivity(activityIntent)
            DebugLogManager.log(context, "OverlayManager: Started LockScreenOverlayActivity manually")
        } catch (e: Exception) {
            DebugLogManager.log(context, "OverlayManager: Failed manual activity launch: ${e.message}. Falling back to WindowManager Overlay.")
            showOverlay()
        }
    }
}
