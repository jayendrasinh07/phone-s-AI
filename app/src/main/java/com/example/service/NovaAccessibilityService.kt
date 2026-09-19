package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel

class NovaAccessibilityService : AccessibilityService() {

    private var ghostReceiver: BroadcastReceiver? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())

    companion object {
        var isAutoSendCommandActive = false
        var instance: NovaAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this

        // Register Secure Broadcast for Ghost Toggles
        ghostReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val toggleType = intent?.getStringExtra("toggle_type") ?: return
                executeGhostToggle(toggleType)
            }
        }
        val filter = IntentFilter("com.prahari.ACTION_GHOST_TOGGLE")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(ghostReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(ghostReceiver, filter)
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

    private fun executeGhostToggle(toggleText: String) {
        // 1. WAKE THE SCREEN FIRST
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        @Suppress("DEPRECATION")
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "Prahari:GhostHandWakeLock"
        )
        try {
            wakeLock?.acquire(3000)
            Log.d("SYS-TRACE", "WakeLock acquired for 3 seconds.")
        } catch (e: Exception) {
            Log.e("SYS-TRACE", "Error acquiring WakeLock: ${e.message}")
        }

        // 2. CALCULATE EXACT SCREEN COORDINATES
        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels

        // Start exactly in the middle of the top edge, swipe down to 80% of the screen
        val startX = screenWidth / 2f
        val startY = 10f // Extremely close to the top edge
        val endY = screenHeight * 0.8f

        Log.d("SYS-TRACE", "--- GHOST HAND SWIPE DEBUG ---")
        Log.d("SYS-TRACE", "Screen Res: ${screenWidth}x${screenHeight}")
        Log.d("SYS-TRACE", "Swipe Path: X=$startX, Y1=$startY -> Y2=$endY")

        val path = Path()
        path.moveTo(startX, startY)
        path.lineTo(startX, endY)

        // 3. BUILD THE GESTURE (Duration is critical: 400ms simulates a firm human pull)
        val stroke = GestureDescription.StrokeDescription(path, 0, 400)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        // 4. DISPATCH THE GESTURE
        val gestureResult = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                Log.d("SYS-TRACE", "Swipe Down Completed. Waiting for UI to settle...")

                // 5. WAIT 1 SECOND FOR PANEL TO FULLY DROP, THEN CLICK DATA/WIFI
                Handler(Looper.getMainLooper()).postDelayed({
                    var success = clickNodeByText(rootInActiveWindow, toggleText)
                    if (!success) {
                        when (toggleText) {
                            "Wi-Fi" -> {
                                success = clickNodeByText(rootInActiveWindow, "WLAN") ||
                                          clickNodeByText(rootInActiveWindow, "Internet") ||
                                          clickNodeByText(rootInActiveWindow, "Wifi")
                            }
                            "Mobile data" -> {
                                success = clickNodeByText(rootInActiveWindow, "Data network") ||
                                          clickNodeByText(rootInActiveWindow, "Mobile Data") ||
                                          clickNodeByText(rootInActiveWindow, "Internet") ||
                                          clickNodeByText(rootInActiveWindow, "Data")
                            }
                        }
                    }
                    Log.d("SYS-TRACE", "Tile click for '$toggleText' result: $success")

                    // 6. SWIPE UP TO CLOSE PANEL (Reverse Path)
                    val pathUp = Path()
                    pathUp.moveTo(startX, endY)
                    pathUp.lineTo(startX, startY)
                    val strokeUp = GestureDescription.StrokeDescription(pathUp, 0, 300)
                    val gestureUp = GestureDescription.Builder().addStroke(strokeUp).build()
                    dispatchGesture(gestureUp, null, null)

                    if (wakeLock?.isHeld == true) {
                        try {
                            wakeLock.release()
                            Log.d("SYS-TRACE", "WakeLock released.")
                        } catch (e: Exception) {
                            // ignore
                        }
                    }
                }, 1000)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                Log.e("SYS-TRACE", "Swipe Down Cancelled by OS!")
                if (wakeLock?.isHeld == true) {
                    try {
                        wakeLock.release()
                    } catch (e: Exception) {
                        // ignore
                    }
                }
            }
        }, null)

        Log.d("SYS-TRACE", "Gesture Dispatch Result: $gestureResult")
    }

    private fun clickNodeByText(root: AccessibilityNodeInfo?, textToFind: String): Boolean {
        if (root == null) return false

        // Find all nodes that contain the target text (e.g., "Bluetooth" or "Wi-Fi")
        val nodes = root.findAccessibilityNodeInfosByText(textToFind)
        if (nodes.isNullOrEmpty()) return false

        for (node in nodes) {
            var current: AccessibilityNodeInfo? = node
            // Travel up the view tree to find the actual clickable tile
            while (current != null) {
                if (current.isClickable) {
                    current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    return true // Clicked successfully
                }
                current = current.parent
            }
        }
        return false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || rootInActiveWindow == null) return

        if (!isAutoSendCommandActive) return

        // Only act if the event is from WhatsApp
        if (event.packageName == "com.whatsapp") {
            val rootNode = rootInActiveWindow ?: return
            // Find the Send button by its content description or ID (WhatsApp standard)
            val sendNodes = rootNode.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send")
            val fallbackNodes = rootNode.findAccessibilityNodeInfosByText("Send")

            val targetNode = sendNodes?.firstOrNull() ?: fallbackNodes?.firstOrNull()

            if (targetNode != null && targetNode.isClickable) {
                targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                isAutoSendCommandActive = false
            }
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        super.onDestroy()
        ghostReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (e: Exception) {
                // Ignore if not registered
            }
        }
        serviceScope.cancel()
    }
}
