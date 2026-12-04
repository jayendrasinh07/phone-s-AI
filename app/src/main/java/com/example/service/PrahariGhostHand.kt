package com.example.service

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.location.Location
import android.media.AudioManager
import android.provider.Settings
import com.example.data.DebugLogManager
import com.example.util.DeviceActionExecutor
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

object PrahariGhostHand {

    private val locationRegex = Regex(".*(kaha|kahan|where|kidhar).*(ho|hai|are).*|.*(location|status).*", RegexOption.IGNORE_CASE)

    /**
     * Strictly parse incoming messages for commands to avoid false positives.
     * Executes offline hardware APIs and returns a confirmation string, or null if no command was matched.
     */
    suspend fun parseAndExecuteCommand(
        context: Context, 
        message: String, 
        isMasterGhostHandAllowed: Boolean,
        allowFlashlight: Boolean,
        allowVolume: Boolean,
        allowNetworkToggles: Boolean,
        isCameraConsentGranted: Boolean,
        contactNumber: String,
        canSeeLocation: Boolean = false
    ): String? {
        if (!isMasterGhostHandAllowed) return null // Fallthrough to LLM if totally disabled
        
        // Normalize text to lowercase and remove extra spaces
        val text = message.lowercase().trim().replace("\\s+".toRegex(), " ")

        return try {
            when {
                text.contains("flash on") || text.contains("flashlight on") -> {
                    if (!allowFlashlight) return "❌ Prahari Security: You do not have permission to use the Flashlight."
                    toggleFlashlight(context, true)
                    "Ghost Hand: Flashlight is ON. 🔦"
                }
                text.contains("photo bhejo") || text.contains("take photo") -> {
                    // STRICT CONSENT GATE
                    if (!isCameraConsentGranted) {
                        return "❌ Privacy Protocol: You do not have explicit consent to trigger the Camera Assistance feature."
                    }
                    
                    val keyguardManager = context.getSystemService(android.content.Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
                    if (keyguardManager?.isKeyguardLocked == true) {
                        return "🔒 Privacy Protocol: Device is secured. Cannot assist while locked."
                    }
                    if (!android.provider.Settings.canDrawOverlays(context) || 
                        androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        return "❌ System Error: Required OS permissions for Camera Assistance are missing."
                    }

                    val intent = android.content.Intent(context, RemoteCameraService::class.java).apply {
                        putExtra("SENDER_PHONE", contactNumber) // Pass the number to the service
                    }
                    context.startForegroundService(intent)
                    
                    "System: 📸 Initializing Authorized Camera Assistance..."
                }
                text.contains("flash off") || text.contains("flashlight off") -> {
                    if (!allowFlashlight) return "❌ Prahari Security: You do not have permission to use the Flashlight."
                    toggleFlashlight(context, false)
                    "Ghost Hand: Flashlight is OFF. 🔦"
                }
                text.contains("volume") || text.contains("awaz") || text.contains("awaaz") -> {
                    if (!allowVolume) return "❌ Prahari Security: You do not have permission to change device Volume."
                    if (text.contains("mute") || text.contains("band") || text.contains("zero")) {
                        muteVolume(context)
                        "Ghost Hand: Phone is MUTED. 🔇"
                    } else {
                        maximizeVolume(context)
                        "Ghost Hand: Volume set to MAX. 🔊"
                    }
                }
                text.contains("brightness") -> {
                    "Ghost Hand: To change Brightness, the app requires WRITE_SETTINGS permission. (Feature pending). ☀️"
                }
                text.contains("net off") || text.contains("data off") -> {
                    if (!allowNetworkToggles) return "❌ Prahari Security: You do not have permission to toggle Network settings."
                    triggerUniversalTileClick(context, "Mobile data", "Internet", "Data")
                }
                text.contains("net on") || text.contains("data on") -> {
                    if (!allowNetworkToggles) return "❌ Prahari Security: You do not have permission to toggle Network settings."
                    triggerUniversalTileClick(context, "Mobile data", "Internet", "Data")
                }
                text.contains("bluetooth on") || text.contains("bluetooth off") -> {
                    if (!allowNetworkToggles) return "❌ Prahari Security: You do not have permission to toggle Bluetooth."
                    triggerUniversalTileClick(context, "Bluetooth")
                }
                else -> null // Fallthrough
            }
        } catch (e: Exception) {
            "❌ FATAL SYSTEM CRASH in Ghost Hand: ${e.message}"
        }
    }

    private fun maximizeVolume(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxRing = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)
        val maxMusic = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val maxAlarm = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        audioManager.setStreamVolume(AudioManager.STREAM_RING, maxRing, 0)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxMusic, 0)
        audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxAlarm, 0)
    }

    private fun muteVolume(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.setStreamVolume(AudioManager.STREAM_RING, 0, 0)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
        audioManager.setStreamVolume(AudioManager.STREAM_NOTIFICATION, 0, 0)
    }

    private fun toggleFlashlight(context: Context, status: Boolean): String {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            val cameraId = cameraManager?.cameraIdList?.firstOrNull()
            if (cameraManager != null && cameraId != null) {
                cameraManager.setTorchMode(cameraId, status)
                if (status) "Ghost Hand: Flashlight is ON." else "Ghost Hand: Flashlight is OFF."
            } else {
                "Ghost Hand Error: Flashlight camera hardware unavailable."
            }
        } catch (e: Exception) {
            "Ghost Hand Error: Flashlight toggle failed (${e.message})."
        }
    }

    private suspend fun triggerUniversalTileClick(context: Context, vararg tileNames: String): String = kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
        val prahariService = PrahariAccessibilityService.instance
        val novaService = NovaAccessibilityService.instance
        
        if (prahariService != null || novaService != null) {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            val wakeLock = powerManager.newWakeLock(
                android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "Prahari:GhostHandWake"
            )
            wakeLock.acquire(5000) // Hold lock up to 5s since fast click takes ~3.5s total
            
            val callback: (String) -> Unit = { result ->
                if (wakeLock.isHeld) wakeLock.release()
                if (continuation.isActive) continuation.resume(result) {}
            }

            if (prahariService != null) {
                prahariService.executeSafeTileClick(tileNames.toList(), callback)
            } else {
                novaService?.executeSafeTileClick(tileNames.toList(), callback)
            }
        } else {
            if (continuation.isActive) continuation.resume("❌ Ghost Hand ERROR: Accessibility Service is Offline.") {}
        }
    }

    fun handleLocationCommand(context: Context, canSeeLocation: Boolean = false, onResponseReady: (String) -> Unit) {
        if (!canSeeLocation) {
            onResponseReady("Abhi mujhe live location share karne ki permission nahi hai.")
            return
        }
        val finePermission = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarsePermission = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (!finePermission && !coarsePermission) {
            onResponseReady("❌ System: Location permission denied.")
            return
        }

        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try {
                val location = PrahariResponderService.getAbsoluteLocation(context, fusedLocationClient)
                if (location != null) {
                    processLocationResult(context, location, fusedLocationClient, canSeeLocation, onResponseReady)
                } else {
                    val dynamicReply = PrahariResponderService.generateSmartLocationReply(
                        context = context,
                        fusedLocationClient = fusedLocationClient,
                        isLiveLocationAllowed = canSeeLocation
                    )
                    onResponseReady(dynamicReply)
                }
            } catch (e: Exception) {
                onResponseReady("⚠️ System: Cannot determine location right now.")
            }
        }
    }

    private fun processLocationResult(
        context: Context,
        location: android.location.Location,
        fusedLocationClient: FusedLocationProviderClient,
        canSeeLocation: Boolean,
        onResponseReady: (String) -> Unit
    ) {
        val currentLat = location.latitude
        val currentLng = location.longitude

        val homeCoords = PrahariSafeZones.getHomeCoords(context)
        val classesCoords = PrahariSafeZones.getClassesCoords(context)

        val resultsHome = FloatArray(1)
        android.location.Location.distanceBetween(currentLat, currentLng, homeCoords.first, homeCoords.second, resultsHome)

        val resultsClasses = FloatArray(1)
        android.location.Location.distanceBetween(currentLat, currentLng, classesCoords.first, classesCoords.second, resultsClasses)

        if (homeCoords.first != 0.0 && resultsHome[0] <= PrahariSafeZones.GEOFENCE_RADIUS_METERS) {
            onResponseReady("Boss abhi Ghar pe hai. 🏠")
        } else if (classesCoords.first != 0.0 && resultsClasses[0] <= PrahariSafeZones.GEOFENCE_RADIUS_METERS) {
            onResponseReady("Boss abhi Classes pe hai. 📚")
        } else {
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                try {
                    val dynamicReply = PrahariResponderService.generateSmartLocationReply(
                        context = context,
                        fusedLocationClient = fusedLocationClient,
                        isLiveLocationAllowed = canSeeLocation
                    )
                    onResponseReady(dynamicReply)
                } catch (e: Exception) {
                    android.util.Log.e("PrahariDebug", "generateSmartLocationReply Crashed!", e)
                    onResponseReady("DEBUG CRASH: ${e.javaClass.simpleName} - ${e.message}")
                }
            }
        }
    }

}
