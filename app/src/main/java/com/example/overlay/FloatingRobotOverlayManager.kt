package com.example.overlay

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.data.db.AppDatabase
import com.example.data.db.IntruderEntity
import com.example.data.repository.PrahariRepository
import com.example.ui.components.PrahariRobotView
import com.example.ui.components.RobotState
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class FloatingRobotOverlayManager(private val context: Context) : LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: ComposeView? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var repository: PrahariRepository

    private val _intruders = MutableStateFlow<List<IntruderEntity>>(emptyList())

    init {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        val db = AppDatabase.getDatabase(context)
        repository = PrahariRepository(db)
    }

    fun start() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        
        // Listen to intruder logs to dynamically show alert/warning states on the floating robot
        scope.launch {
            repository.allIntruderLogs.collect { list ->
                _intruders.value = list
            }
        }
        
        showFloatingRobot()
    }

    fun stop() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        hideFloatingRobot()
        scope.cancel()
    }

    private fun showFloatingRobot() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            Log.e("FloatingRobot", "Cannot draw overlay: BIND_SYSTEM_ALERT_WINDOW not active.")
            return
        }

        if (overlayView != null) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 80
            y = 250
        }

        overlayView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@FloatingRobotOverlayManager)
            setViewTreeSavedStateRegistryOwner(this@FloatingRobotOverlayManager)
            setContent {
                val intruders by _intruders.collectAsState()
                
                var isMenuExpanded by remember { mutableStateOf(false) }
                
                val robotState = when {
                    intruders.isNotEmpty() -> RobotState.WARNING
                    else -> RobotState.HAPPY
                }

                Box(
                    modifier = Modifier
                        .wrapContentSize()
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                params.x += dragAmount.x.toInt()
                                params.y += dragAmount.y.toInt()
                                try {
                                    windowManager.updateViewLayout(overlayView, params)
                                } catch (e: Exception) {
                                    // Handle layout update errors gracefully
                                }
                            }
                        }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(6.dp)
                    ) {
                        // Clickable Robot Head to toggle Menu / Quick actions
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clickable {
                                    isMenuExpanded = !isMenuExpanded
                                }
                        ) {
                            PrahariRobotView(
                                state = robotState,
                                sizeDp = 64
                            )
                        }

                        // Compact status tag under robot
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xE00F141C))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (robotState == RobotState.WARNING) "ALERT" else "ACTIVE",
                                color = if (robotState == RobotState.WARNING) Color(0xFFFF3366) else Color(0xFF00FF66),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Floating menu for quick access
                        if (isMenuExpanded) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xF20F141C)),
                                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                                modifier = Modifier.width(110.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    // Open App
                                    TextButton(
                                        onClick = {
                                            isMenuExpanded = false
                                            val intent = Intent(context, MainActivity::class.java).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(intent)
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Open App", color = Color(0xFF2D7FF9), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                    
                                    // Quick Status Announcement
                                    TextButton(
                                        onClick = {
                                            isMenuExpanded = false
                                            val tts = com.example.voice.TtsManager.getInstance(context)
                                            val report = if (intruders.isNotEmpty()) {
                                                "Boss! Maine ${intruders.size} intruders detect kiye hain! Ek baar check kijiye."
                                            } else {
                                                "Sab kuch safe hai Boss! Prahari shield active hai."
                                            }
                                            tts.speak(report)
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Speak Status", color = Color(0xFF2D7FF9), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }

                                    // Close menu button
                                    TextButton(
                                        onClick = { isMenuExpanded = false },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Close Menu", color = Color.Gray, fontSize = 9.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        try {
            windowManager.addView(overlayView, params)
            Log.d("FloatingRobot", "Floating robot overlay added to WindowManager.")
        } catch (e: Exception) {
            Log.e("FloatingRobot", "Error adding floating robot overlay: ${e.message}", e)
        }
    }

    private fun hideFloatingRobot() {
        overlayView?.let {
            try {
                windowManager.removeView(it)
                Log.d("FloatingRobot", "Floating robot overlay removed from WindowManager.")
            } catch (e: Exception) {
                // Ignore exception if view was not added or already removed
            }
            overlayView = null
        }
    }
}
