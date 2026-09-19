package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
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

    companion object {
        var instance: PrahariAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d("AccessibilityService", "PrahariAccessibilityService onServiceConnected.")
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        DebugLogManager.log(this, "PrahariAccessibilityService onCreate triggered")
        Log.d("AccessibilityService", "PrahariAccessibilityService registered successfully.")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance == this) {
            instance = null
        }
    }

    fun executeUniversalTileClick(tileNames: List<String>) {
        val handler = Handler(Looper.getMainLooper())

        // Force UI Refresh
        performGlobalAction(GLOBAL_ACTION_HOME)

        handler.postDelayed({
            // Open Quick Settings natively
            val opened = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            
            if (opened) {
                // CRITICAL FIX: Lock screens take significantly longer to render nodes.
                // Wait 2000ms instead of 800ms to ensure the Accessibility Node tree is fully built.
                handler.postDelayed({
                    val rootNode = rootInActiveWindow
                    if (rootNode != null) {
                        var targetNode: AccessibilityNodeInfo? = null
                        
                        // Search for any of the matching tile names
                        for (name in tileNames) {
                            targetNode = findNodeByTextRecursive(rootNode, name)
                            if (targetNode != null) break
                        }

                        if (targetNode != null) {
                            var clicked = targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                            if (!clicked) {
                                // Try clicking parents
                                var parent = targetNode.parent
                                while (parent != null) {
                                    if (parent.isClickable) {
                                        clicked = parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                                        if (clicked) break
                                    }
                                    parent = parent.parent
                                }
                            }
                            Log.d("SYS-TRACE", "Tile Click Result: $clicked for $tileNames")
                        } else {
                            Log.e("SYS-TRACE", "Tile not found for: $tileNames")
                        }
                    }

                    // Close panel
                    handler.postDelayed({
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    }, 1000)

                }, 2000) // 2-Second Lock Screen Render Delay
            }
        }, 500)
    }

    fun executeSafeTileClick(tileNames: List<String>, onResult: (String) -> Unit) {
        // 1. Lock Screen Protection (Keep this)
        val keyguardManager = getSystemService(android.content.Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
        if (keyguardManager?.isKeyguardLocked == true) {
            onResult("🔒 Ghost Hand: Phone screen is LOCKED. Please unlock the device to execute ${tileNames.first()}.")
            return
        }

        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        
        // 2. Refresh UI
        performGlobalAction(GLOBAL_ACTION_HOME)

        handler.postDelayed({
            // 3. Open Panel
            val opened = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            if (opened) {
                // 4. THE PROVEN 2000ms DELAY
                handler.postDelayed({
                    // 5. THE PROVEN ROOT WINDOW TARGET
                    val rootNode = rootInActiveWindow 
                    var clicked = false
                    
                    if (rootNode != null) {
                        for (name in tileNames) {
                            val targetNode = findNodeByTextRecursive(rootNode, name)
                            if (targetNode != null) {
                                // Try direct click
                                clicked = targetNode.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                                
                                // Try deep parent click
                                if (!clicked) {
                                    var parent = targetNode.parent
                                    while (parent != null) {
                                        if (parent.isClickable) {
                                            clicked = parent.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                                            if (clicked) break
                                        }
                                        parent = parent.parent
                                    }
                                }
                                if (clicked) break
                            }
                        }
                    }

                    if (clicked) {
                        onResult("✅ Ghost Hand SUCCESS: ${tileNames.first()} is toggled!")
                    } else {
                        onResult("❌ Ghost Hand: ${tileNames.first()} tile not found on screen.")
                    }

                    // 6. Close panel
                    handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_HOME) }, 1000)
                    
                }, 2000) // STRICT 2000ms DELAY MUST BE MAINTAINED
            } else {
                onResult("❌ Ghost Hand: Failed to open Quick Settings.")
            }
        }, 500)
    }

    private fun showGhostHandIndicator(x: Float, y: Float) {
        Handler(Looper.getMainLooper()).post {
            try {
                val windowManager = getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager
                val size = 150 // pixel size of the indicator
                val params = android.view.WindowManager.LayoutParams(
                    size,
                    size,
                    android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or 
                    android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or 
                    android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    android.graphics.PixelFormat.TRANSLUCENT
                )
                params.gravity = android.view.Gravity.TOP or android.view.Gravity.START
                params.x = (x - size / 2).toInt()
                params.y = (y - size / 2).toInt()

                val indicatorView = object : android.view.View(this) {
                    val paint = android.graphics.Paint().apply {
                        color = android.graphics.Color.argb(180, 0, 255, 255) // Cyan glowing
                        style = android.graphics.Paint.Style.FILL
                        isAntiAlias = true
                    }
                    override fun onDraw(canvas: android.graphics.Canvas) {
                        super.onDraw(canvas)
                        canvas.drawCircle(width / 2f, height / 2f, width / 2f, paint)
                    }
                }

                windowManager.addView(indicatorView, params)
                
                // Fade out and remove
                indicatorView.animate()
                    .alpha(0f)
                    .setDuration(600)
                    .withEndAction {
                        try {
                            windowManager.removeView(indicatorView)
                        } catch (e: Exception) {
                            Log.e("GhostHand", "Failed to remove indicator: ${e.message}")
                        }
                    }
                    .start()
            } catch (e: Exception) {
                Log.e("GhostHand", "Failed to add indicator: ${e.message}")
            }
        }
    }

    // Helper recursive function to find nodes by text
    private fun findNodeByContentDescriptionRecursive(node: AccessibilityNodeInfo?, targetDesc: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.contentDescription?.toString()?.contains(targetDesc, ignoreCase = true) == true) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val result = findNodeByContentDescriptionRecursive(child, targetDesc)
            if (result != null) return result
        }
        return null
    }

    private fun findNodeByTextRecursive(node: AccessibilityNodeInfo?, text: String): AccessibilityNodeInfo? {
        if (node == null) return null
        val nodeText = node.text?.toString() ?: ""
        val desc = node.contentDescription?.toString() ?: ""
        
        if (nodeText.contains(text, ignoreCase = true) || desc.contains(text, ignoreCase = true)) {
            return node
        }
        
        for (i in 0 until node.childCount) {
            val found = findNodeByTextRecursive(node.getChild(i), text)
            if (found != null) return found
        }
        return null
    }

    fun executeLockScreenSwipeDown(
        turnOn: Boolean,
        toggleText: String = "Mobile data",
        onReportReady: (String) -> Unit
    ) {
        val windowInfo = rootInActiveWindow?.window
        val windowTypes = windowInfo?.type ?: -1
        val packageName = rootInActiveWindow?.packageName ?: "Unknown"

        val isSecure = try {
            windowInfo?.let {
                val method = it.javaClass.getMethod("isSecure")
                method.invoke(it) as? Boolean
            } ?: false
        } catch (_: Exception) {
            false
        }

        val displayMetrics = resources.displayMetrics
        val startX = displayMetrics.widthPixels / 2f
        val startY = 1f
        val endY = displayMetrics.heightPixels * 0.85f

        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(startX, endY)
        }

        val stroke = GestureDescription.StrokeDescription(path, 0, 800)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val dispatched = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                Log.d("SYS-TRACE", "DISPATCH_CALLBACK: COMPLETED by OS")
                onReportReady("[CALLBACK] DISPATCH_CALLBACK: COMPLETED by OS")

                Handler(Looper.getMainLooper()).postDelayed({
                    var success = clickNodeByText(rootInActiveWindow, toggleText)
                    if (!success) {
                        when (toggleText) {
                            "Wi-Fi" -> {
                                success = clickNodeByText(rootInActiveWindow, "WLAN") ||
                                          clickNodeByText(rootInActiveWindow, "Internet") ||
                                          clickNodeByText(rootInActiveWindow, "Wifi")
                            }
                            else -> {
                                success = clickNodeByText(rootInActiveWindow, "Data network") ||
                                          clickNodeByText(rootInActiveWindow, "Mobile Data") ||
                                          clickNodeByText(rootInActiveWindow, "Internet") ||
                                          clickNodeByText(rootInActiveWindow, "Data")
                            }
                        }
                    }
                    Log.d("SYS-TRACE", "Tile click for '$toggleText' result: $success")

                    val pathUp = Path()
                    pathUp.moveTo(startX, endY)
                    pathUp.lineTo(startX, startY)
                    val strokeUp = GestureDescription.StrokeDescription(pathUp, 0, 300)
                    val gestureUp = GestureDescription.Builder().addStroke(strokeUp).build()
                    dispatchGesture(gestureUp, null, null)
                }, 1000)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                Log.e("SYS-TRACE", "DISPATCH_CALLBACK: CANCELLED by OS (Blocked/Interrupted)")
                onReportReady("[CALLBACK] DISPATCH_CALLBACK: CANCELLED by OS (Blocked/Interrupted)")
            }
        }, null)

        val report = """
            [DEEP SYSTEM TELEMETRY REPORT] 🔍
            Active Package: $packageName
            Window Type: $windowTypes
            Secure Window (FLAG_SECURE): $isSecure
            Gesture API Dispatched: $dispatched
            Screen Res: ${displayMetrics.widthPixels}x${displayMetrics.heightPixels}
            Target Path: Y($startY) -> Y($endY)
        """.trimIndent()

        onReportReady(report)
    }

    private fun clickNodeByText(root: AccessibilityNodeInfo?, textToFind: String): Boolean {
        if (root == null) return false
        val nodes = root.findAccessibilityNodeInfosByText(textToFind)
        if (nodes.isNullOrEmpty()) return false
        for (node in nodes) {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable) {
                    current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    return true
                }
                current = current.parent
            }
        }
        return false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val prefs = getSharedPreferences("PrahariPrefs", Context.MODE_PRIVATE)
        val expectingSend = prefs.getBoolean("EXPECTING_MMS_SEND", false)
        val defaultSmsPkg = prefs.getString("DEFAULT_SMS_PKG", "")

        // Ensure we are only operating when expected and inside the correct SMS app
        if (expectingSend && !defaultSmsPkg.isNullOrEmpty() && event?.packageName?.toString() == defaultSmsPkg) {
            val rootNode = rootInActiveWindow
            if (rootNode != null) {
                // Look for common Send button descriptions in SMS apps (e.g., Google Messages)
                val sendNode = findNodeByContentDescriptionRecursive(rootNode, "Send SMS")
                    ?: findNodeByContentDescriptionRecursive(rootNode, "Send MMS")
                    ?: findNodeByContentDescriptionRecursive(rootNode, "Send")
                    ?: findNodeByContentDescriptionRecursive(rootNode, "Send message")

                if (sendNode != null && sendNode.isClickable) {
                    Log.d("PrahariAuto", "MMS Send button found. Executing.")
                    sendNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)

                    prefs.edit().putBoolean("EXPECTING_MMS_SEND", false).apply()

                    Handler(Looper.getMainLooper()).postDelayed({
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    }, 600)
                }
            }
        }

        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val packageName = event.packageName?.toString() ?: ""
            val className = event.className?.toString() ?: ""
            Log.d("AccessibilityService", "Active Window focus shift: $packageName - $className")

            // Heuristics: detect lockscreen system UI / password entry forms
            if (packageName.contains("keyguard") || packageName.contains("systemui") || className.contains("keyguard")) {
                handleHeuristicUnlockAttempt()
            }
        }
    }

    private fun injectTextIntoSearch(root: AccessibilityNodeInfo, textToInject: String) {
        val editText = findEditTextRecursive(root)
        if (editText != null) {
            val arguments = android.os.Bundle()
            arguments.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, textToInject)
            editText.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
        }
    }

    private fun findEditTextRecursive(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.className?.toString()?.contains("EditText") == true) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val result = findEditTextRecursive(child)
            if (result != null) return result
        }
        return null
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
