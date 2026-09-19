package com.example.util

import android.annotation.SuppressLint
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.text.TextUtils
import com.example.service.NovaAccessibilityService
import org.json.JSONObject

object DeviceActionExecutor {

    /**
     * Executes physical hardware, app automation, and system settings commands from JSON payload.
     */
    fun executeCommand(json: JSONObject, context: Context): String {
        val command = json.optString("command", "").lowercase().trim()
        val state = json.optString("state", "on")
        val query = json.optString("query", "")
        val contact = json.optString("contact", "")
        val message = json.optString("message", "")
        val hour = json.optInt("hour", -1)
        val minute = json.optInt("minute", -1)

        return executeCommand(
            action = command,
            state = state,
            query = query,
            contact = contact,
            message = message,
            hour = hour,
            minute = minute,
            context = context,
            jsonObject = json
        )
    }

    /**
     * Executes physical hardware, app automation, and system settings commands.
     * @param action The device command to execute (e.g. "flashlight", "wifi", "bluetooth", "search_youtube", "send_whatsapp", "set_alarm")
     * @param state Target state ("on" or "off")
     * @param query Search text for YouTube search
     * @param contact Contact name for messaging
     * @param message Text message content for WhatsApp or Alarm message
     * @param hour Hour for setting alarm (0-23)
     * @param minute Minute for setting alarm (0-59)
     * @param context Android Application context
     * @param jsonObject Optional full JSON object for direct parsing
     * @return User-friendly result status message
     */
    fun executeCommand(
        action: String,
        state: String = "on",
        query: String = "",
        contact: String = "",
        message: String = "",
        hour: Int = -1,
        minute: Int = -1,
        context: Context,
        jsonObject: JSONObject? = null
    ): String {
        val normalizedAction = action.lowercase().trim()
        val normalizedState = state.lowercase().trim()

        return when (normalizedAction) {
            "flashlight" -> {
                try {
                    val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                    val cameraId = cameraManager?.cameraIdList?.firstOrNull()
                    if (cameraManager != null && cameraId != null) {
                        val turnOn = normalizedState == "on" || normalizedState == "true"
                        cameraManager.setTorchMode(cameraId, turnOn)
                        "Flashlight turned $normalizedState 🔦"
                    } else {
                        "⚠️ Flashlight failed: Camera hardware unavailable"
                    }
                } catch (e: CameraAccessException) {
                    "⚠️ Flashlight error: CameraAccessException - ${e.message}"
                } catch (e: Exception) {
                    "⚠️ Flashlight error: ${e.message}"
                }
            }
            "volume" -> {
                try {
                    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    val level = jsonObject?.optString("level", "") ?: ""
                    val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

                    if (level == "100") {
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxVolume, AudioManager.FLAG_SHOW_UI)
                        "Volume set to maximum. 🔊"
                    } else if (level == "0") {
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                        "System muted. 🔇"
                    } else {
                        "Volume adjusted."
                    }
                } catch (e: Exception) {
                    "Failed to change volume. ❌"
                }
            }
            "brightness" -> {
                if (!Settings.System.canWrite(context)) {
                    val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                        data = Uri.parse("package:" + context.packageName)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    try {
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        // ignore
                    }
                    "Brightness control ke liye ek baar 'Modify System Settings' permission allow kijiye. ⚙️"
                } else {
                    try {
                        val levelString = jsonObject?.optString("level", "") ?: ""
                        val percentage = levelString.toIntOrNull() ?: 50

                        val brightnessValue = (percentage * 255) / 100

                        Settings.System.putInt(
                            context.contentResolver,
                            Settings.System.SCREEN_BRIGHTNESS,
                            brightnessValue
                        )
                        "Brightness set to $percentage%. ☀️"
                    } catch (e: Exception) {
                        "Failed to change brightness. ❌"
                    }
                }
            }
            "open_dialer" -> {
                val intent = Intent(Intent.ACTION_DIAL).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                try {
                    context.startActivity(intent)
                    "Dialer opened. 📞"
                } catch (e: Exception) {
                    "Could not open dialer. ❌"
                }
            }
            "bluetooth" -> {
                if (!isGhostHandEnabled(context)) {
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    try {
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        // ignore
                    }
                    "Ghost Hand (Accessibility) band hai! Settings open kar raha hoon, please Prahari ko ON kijiye. 🔴"
                } else {
                    val intent = Intent("com.prahari.ACTION_GHOST_TOGGLE").apply {
                        putExtra("toggle_type", "Bluetooth")
                        setPackage(context.packageName)
                    }
                    context.sendBroadcast(intent)
                    val stateStr = jsonObject?.optString("state", "toggle")?.uppercase() ?: normalizedState.uppercase()
                    "Bluetooth $stateStr sequence initiated... 🔵"
                }
            }
            "wifi" -> {
                if (!isGhostHandEnabled(context)) {
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    try {
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        // ignore
                    }
                    "Ghost Hand (Accessibility) band hai! Settings open kar raha hoon, please Prahari ko ON kijiye. 🔴"
                } else {
                    val intent = Intent("com.prahari.ACTION_GHOST_TOGGLE").apply {
                        putExtra("toggle_type", "Wi-Fi")
                        setPackage(context.packageName)
                    }
                    context.sendBroadcast(intent)
                    val stateStr = jsonObject?.optString("state", "toggle")?.uppercase() ?: normalizedState.uppercase()
                    "WiFi $stateStr sequence initiated... 📶"
                }
            }
            "mobile_data" -> {
                if (!isGhostHandEnabled(context)) {
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    try {
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        // ignore
                    }
                    "Ghost Hand (Accessibility) band hai! Settings open kar raha hoon, please Prahari ko ON kijiye. 🔴"
                } else {
                    val intent = Intent("com.prahari.ACTION_GHOST_TOGGLE").apply {
                        putExtra("toggle_type", "Mobile data")
                        setPackage(context.packageName)
                    }
                    context.sendBroadcast(intent)
                    val stateStr = jsonObject?.optString("state", "toggle")?.uppercase() ?: normalizedState.uppercase()
                    "Mobile Data $stateStr sequence initiated... 🌐"
                }
            }
            "open_settings" -> {
                val intent = Intent(Settings.ACTION_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                try {
                    context.startActivity(intent)
                    "Settings opened. ⚙️"
                } catch (e: Exception) {
                    "Could not open settings. ❌"
                }
            }
            "open_camera", "open_camera_front" -> {
                val intent = Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                try {
                    context.startActivity(intent)
                    "Camera opened. 📸"
                } catch (e: Exception) {
                    "Camera app not found. ❌"
                }
            }
            "get_battery" -> {
                try {
                    val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { ifilter ->
                        context.registerReceiver(null, ifilter)
                    }
                    val level: Int = batteryStatus?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                    val scale: Int = batteryStatus?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
                    val batteryPct = if (scale > 0) level * 100 / scale.toFloat() else 0f
                    "Current battery level is ${batteryPct.toInt()}%. 🔋"
                } catch (e: Exception) {
                    "Could not read battery level. ❌"
                }
            }
            "lock_screen" -> {
                "To lock the screen, please use the physical power button (Android security policy). 🔒"
            }
            "open_app" -> {
                val pkg = jsonObject?.optString("package", "") ?: ""
                if (pkg.isNotBlank()) {
                    try {
                        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                        if (launchIntent != null) {
                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(launchIntent)
                            "Opening application... 🚀"
                        } else {
                            "Application ($pkg) not found on device. ❌"
                        }
                    } catch (e: Exception) {
                        "Failed to open application ($pkg). ❌"
                    }
                } else {
                    "Application package name missing. ❌"
                }
            }
            "search_youtube" -> {
                try {
                    val intent = Intent(Intent.ACTION_SEARCH).apply {
                        setPackage("com.google.android.youtube")
                        putExtra(SearchManager.QUERY, query)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (intent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(intent)
                    } else {
                        // Web fallback if YouTube app is not present
                        val webIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
                        ).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(webIntent)
                    }
                    "Searching YouTube for: $query 🎬"
                } catch (e: Exception) {
                    "⚠️ YouTube Search error: ${e.message}"
                }
            }
            "send_whatsapp" -> {
                val phoneNumber = getPhoneNumber(context, contact)

                if (phoneNumber != null) {
                    // Direct chat URI with strict phone number
                    val uri = Uri.parse("whatsapp://send?phone=$phoneNumber&text=${Uri.encode(message)}")
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        // Force standard WhatsApp package to bypass Dual App chooser
                        setPackage("com.whatsapp")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }

                    try {
                        NovaAccessibilityService.isAutoSendCommandActive = true
                        context.startActivity(intent)
                        "Opening WhatsApp chat for $contact... 💬 (Ensure NOVA Accessibility Service is ON for Ghost Hand auto-send)"
                    } catch (e: ActivityNotFoundException) {
                        NovaAccessibilityService.isAutoSendCommandActive = false
                        "Standard WhatsApp not installed. ❌"
                    } catch (e: Exception) {
                        NovaAccessibilityService.isAutoSendCommandActive = false
                        "⚠️ WhatsApp error: ${e.message}"
                    }
                } else {
                    if (contact.isNotBlank()) {
                        "Could not find a phone number for $contact in contacts. ❌"
                    } else {
                        try {
                            val encodedMessage = Uri.encode(message)
                            val whatsappUri = Uri.parse("https://api.whatsapp.com/send?text=$encodedMessage")
                            val intent = Intent(Intent.ACTION_VIEW, whatsappUri).apply {
                                setPackage("com.whatsapp")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            NovaAccessibilityService.isAutoSendCommandActive = true
                            context.startActivity(intent)
                            "Opening WhatsApp... 💬"
                        } catch (e: ActivityNotFoundException) {
                            NovaAccessibilityService.isAutoSendCommandActive = false
                            "Standard WhatsApp not installed. ❌"
                        } catch (e: Exception) {
                            NovaAccessibilityService.isAutoSendCommandActive = false
                            "⚠️ WhatsApp error: ${e.message}"
                        }
                    }
                }
            }
            "set_alarm" -> {
                val alarmHour = if (hour != -1) hour else jsonObject?.optInt("hour", -1) ?: -1
                val alarmMinute = if (minute != -1) minute else jsonObject?.optInt("minute", -1) ?: -1
                val alarmMessage = when {
                    message.isNotBlank() -> message
                    jsonObject?.has("message") == true -> jsonObject.optString("message", "NOVA Alarm")
                    else -> "NOVA Alarm"
                }

                if (alarmHour != -1 && alarmMinute != -1) {
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, alarmHour)
                        putExtra(AlarmClock.EXTRA_MINUTES, alarmMinute)
                        putExtra(AlarmClock.EXTRA_MESSAGE, alarmMessage)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, true) // Sets alarm silently in background
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }

                    try {
                        context.startActivity(intent)
                        "Alarm set successfully for $alarmHour:$alarmMinute! ⏰"
                    } catch (e: ActivityNotFoundException) {
                        "No Clock app found to set the alarm. ❌"
                    } catch (e: Exception) {
                        "⚠️ Alarm error: ${e.message}"
                    }
                } else {
                    "Invalid time provided for the alarm. ❌"
                }
            }
            else -> {
                "⚠️ Unknown command: $action"
            }
        }
    }

    @SuppressLint("Range")
    private fun getPhoneNumber(context: Context, name: String): String? {
        if (name.isBlank()) return null
        var phoneNumber: String? = null
        val contentResolver: ContentResolver = context.contentResolver
        try {
            val cursor = contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$name%"),
                null
            )
            cursor?.use {
                if (it.moveToFirst()) {
                    phoneNumber = it.getString(it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER))
                    // Clean the number (remove spaces, dashes)
                    phoneNumber = phoneNumber?.replace("\\s+".toRegex(), "")?.replace("-", "")
                    // Ensure country code exists for Indian numbers if missing
                    if (phoneNumber != null && !phoneNumber!!.startsWith("+")) {
                        if (phoneNumber!!.length == 10) phoneNumber = "+91$phoneNumber"
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return phoneNumber
    }

    private fun isGhostHandEnabled(context: Context): Boolean {
        val expectedComponentName = ComponentName(context, NovaAccessibilityService::class.java)

        val enabledServicesSetting = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val colonSplitter = TextUtils.SimpleStringSplitter(':')
        colonSplitter.setString(enabledServicesSetting)

        while (colonSplitter.hasNext()) {
            val componentNameString = colonSplitter.next()
            val enabledComponent = ComponentName.unflattenFromString(componentNameString)
            if (enabledComponent != null && enabledComponent.className == expectedComponentName.className) {
                return true
            }
        }
        return false
    }
}
