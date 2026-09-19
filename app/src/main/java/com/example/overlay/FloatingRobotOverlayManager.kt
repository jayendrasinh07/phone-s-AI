package com.example.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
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
import com.example.data.KavachLogStream
import com.example.data.NovaLogStream
import com.example.data.PrahariLogStream
import com.example.data.db.AppDatabase
import com.example.data.db.IntruderEntity
import com.example.data.repository.PrahariRepository
import com.example.ui.components.PrahariRobotView
import com.example.ui.components.RobotState
import com.example.ui.components.RobotType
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
            Log.w("FloatingRobot", "Cannot draw overlay: BIND_SYSTEM_ALERT_WINDOW permission not active.")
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
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 80
            y = 250
        }

        val isMenuOpenState = mutableStateOf(false)
        val isConsoleExpandedState = mutableStateOf(false)
        var isPeeking = false

        var peekJob: Job? = null

        val scheduleEdgePeek = schedulePeek@{
            peekJob?.cancel()
            if (isMenuOpenState.value || isConsoleExpandedState.value) return@schedulePeek

            peekJob = scope.launch {
                delay(3000)
                if (isMenuOpenState.value || isConsoleExpandedState.value) return@launch

                val displayMetrics = context.resources.displayMetrics
                val screenWidth = displayMetrics.widthPixels
                val currentX = params.x
                val viewWidth = overlayView?.width?.takeIf { it > 0 } ?: (64 * displayMetrics.density).toInt()

                val isLeft = currentX <= 0 || (currentX + viewWidth / 2) < screenWidth / 2
                val targetX = if (isLeft) {
                    -(viewWidth / 2)
                } else {
                    screenWidth - (viewWidth / 2)
                }

                if (currentX != targetX) {
                    ValueAnimator.ofInt(currentX, targetX).apply {
                        duration = 300
                        interpolator = DecelerateInterpolator()
                        addUpdateListener { animation ->
                            params.x = animation.animatedValue as Int
                            try {
                                overlayView?.let { windowManager.updateViewLayout(it, params) }
                            } catch (e: Exception) {
                                // Handle layout update errors gracefully
                            }
                        }
                        addListener(object : AnimatorListenerAdapter() {
                            override fun onAnimationEnd(animation: Animator) {
                                isPeeking = true
                            }
                        })
                        start()
                    }
                } else {
                    isPeeking = true
                }
            }
        }

        overlayView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@FloatingRobotOverlayManager)
            setViewTreeSavedStateRegistryOwner(this@FloatingRobotOverlayManager)
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    // Only dismiss if the Sentinel Menu is OPEN and Console is CLOSED
                    if (isMenuOpenState.value && !isConsoleExpandedState.value) {
                        isMenuOpenState.value = false
                        return@setOnTouchListener true
                    }
                }
                false
            }
            setContent {
                val configuration = LocalConfiguration.current
                if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                    return@setContent
                }

                val intruders by _intruders.collectAsState()
                
                var isMenuExpanded by isMenuOpenState
                var isConsoleExpanded by isConsoleExpandedState
                var isContentReady by remember { mutableStateOf(false) }

                var targetAlpha by remember { mutableFloatStateOf(1f) }
                var interactionTrigger by remember { mutableIntStateOf(0) }

                LaunchedEffect(isMenuExpanded, isConsoleExpanded) {
                    if (isMenuExpanded || isConsoleExpanded) {
                        peekJob?.cancel()
                        isPeeking = false
                    } else {
                        scheduleEdgePeek()
                    }
                }

                LaunchedEffect(interactionTrigger) {
                    targetAlpha = 1f
                    delay(3500)
                    targetAlpha = 0.4f
                }

                val botAlpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    animationSpec = tween(durationMillis = 600),
                    label = "botAlpha"
                )

                LaunchedEffect(isConsoleExpanded) {
                    if (isConsoleExpanded) {
                        delay(150)
                        isContentReady = true
                    } else {
                        isContentReady = false
                    }
                }
                
                var consoleWidth by remember { mutableStateOf(350.dp) }
                var consoleHeight by remember { mutableStateOf(200.dp) }
                
                var selectedSystem by remember { mutableStateOf("NOVA") }
                val novaLogs by NovaLogStream.logs.collectAsState()
                val prahariLogs by PrahariLogStream.logs.collectAsState()
                val activeLogs = if (selectedSystem == "NOVA") novaLogs else prahariLogs

                val listState = rememberLazyListState()
                val density = LocalDensity.current
                val clipboardManager = LocalClipboardManager.current

                LaunchedEffect(activeLogs.size) {
                    if (activeLogs.isNotEmpty()) {
                        listState.animateScrollToItem(activeLogs.size - 1)
                    }
                }

                val robotState = when {
                    intruders.isNotEmpty() -> RobotState.WARNING
                    else -> RobotState.HAPPY
                }


                val snapToEdge = {
                    peekJob?.cancel()
                    isPeeking = false
                    val displayMetrics = context.resources.displayMetrics
                    val screenWidth = displayMetrics.widthPixels
                    val currentX = params.x
                    val viewWidth = overlayView?.width?.takeIf { it > 0 } ?: (64 * displayMetrics.density).toInt()
                    val midPoint = currentX + viewWidth / 2
                    val targetX = if (midPoint < screenWidth / 2) 0 else (screenWidth - viewWidth)

                    if (currentX != targetX) {
                        ValueAnimator.ofInt(currentX, targetX).apply {
                            duration = 250
                            interpolator = DecelerateInterpolator()
                            addUpdateListener { animation ->
                                params.x = animation.animatedValue as Int
                                try {
                                    overlayView?.let { windowManager.updateViewLayout(it, params) }
                                } catch (e: Exception) {
                                    // Handle layout update errors gracefully
                                }
                            }
                            start()
                        }
                    }
                    scheduleEdgePeek()
                }

                Box(
                    modifier = Modifier
                        .wrapContentSize()
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = { snapToEdge() },
                                onDragCancel = { snapToEdge() },
                                onDrag = { change, dragAmount ->
                                    peekJob?.cancel()
                                    isPeeking = false
                                    interactionTrigger++
                                    change.consume()
                                    params.x += dragAmount.x.toInt()
                                    params.y += dragAmount.y.toInt()
                                    try {
                                        overlayView?.let { windowManager.updateViewLayout(it, params) }
                                    } catch (e: Exception) {
                                        // Handle layout update errors gracefully
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.TopStart
                ) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier
                            .wrapContentSize()
                            .padding(8.dp)
                    ) {
                        // Clickable Robot Head to toggle Menu / Quick actions
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .alpha(botAlpha)
                                .clickable {
                                    interactionTrigger++
                                    if (isConsoleExpanded) {
                                        isConsoleExpanded = false
                                    } else if (isPeeking) {
                                        peekJob?.cancel()
                                        val displayMetrics = context.resources.displayMetrics
                                        val screenWidth = displayMetrics.widthPixels
                                        val currentX = params.x
                                        val viewWidth = overlayView?.width?.takeIf { it > 0 } ?: (64 * displayMetrics.density).toInt()

                                        val isLeft = currentX < 0 || (currentX + viewWidth / 2) < screenWidth / 2
                                        val targetX = if (isLeft) 0 else (screenWidth - viewWidth)

                                        ValueAnimator.ofInt(currentX, targetX).apply {
                                            duration = 300
                                            interpolator = DecelerateInterpolator()
                                            addUpdateListener { animation ->
                                                params.x = animation.animatedValue as Int
                                                try {
                                                    overlayView?.let { windowManager.updateViewLayout(it, params) }
                                                } catch (e: Exception) {
                                                    // Handle layout update errors gracefully
                                                }
                                            }
                                            addListener(object : AnimatorListenerAdapter() {
                                                override fun onAnimationEnd(animation: Animator) {
                                                    isPeeking = false
                                                    isMenuOpenState.value = true
                                                }
                                            })
                                            start()
                                        }
                                    } else {
                                        isMenuExpanded = !isMenuExpanded
                                    }
                                }
                        ) {
                            PrahariRobotView(
                                state = robotState,
                                sizeDp = 64,
                                type = RobotType.KAVACH_SENTINEL
                            )
                        }

                        // Overlapping Container for Menu & Console
                        Box(contentAlignment = Alignment.TopStart) {
                            // Floating menu for quick access
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isMenuExpanded,
                                enter = fadeIn(animationSpec = tween(250)),
                                exit = fadeOut(animationSpec = tween(200))
                            ) {
                                Column(horizontalAlignment = Alignment.Start) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xF20F141C)),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                                        modifier = Modifier.requiredWidth(250.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "Kavach Sentinel",
                                                color = Color(0xFFFF9900),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                                            )
                                            
                                            HorizontalDivider(color = Color(0x1AFFFFFF), modifier = Modifier.padding(horizontal = 4.dp))

                                            // Toggle Live Console
                                            TextButton(
                                                onClick = {
                                                    isConsoleExpanded = !isConsoleExpanded
                                                    isMenuExpanded = false
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier.requiredWidth(238.dp)
                                            ) {
                                                Text(
                                                    if (isConsoleExpanded) "Hide Console" else "Live Console",
                                                    color = Color(0xFF00E5FF),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }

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
                                                modifier = Modifier.requiredWidth(238.dp)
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
                                                modifier = Modifier.requiredWidth(238.dp)
                                            ) {
                                                Text("Speak Status", color = Color(0xFF2D7FF9), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }

                                            // Sleep / Hide Kavach
                                            TextButton(
                                                onClick = {
                                                    isMenuExpanded = false
                                                    hideFloatingRobot()
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier.requiredWidth(238.dp)
                                            ) {
                                                Text("Sleep / Hide Kavach", color = Color(0xFFFF5252), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }

                                            // Close menu button
                                            TextButton(
                                                onClick = { isMenuExpanded = false },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier.requiredWidth(238.dp)
                                            ) {
                                                Text("Close Menu", color = Color.Gray, fontSize = 9.sp)
                                            }
                                        }
                                    }
                                }
                            }

                            // Resizable Live Debug Console Window
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isConsoleExpanded,
                                enter = fadeIn(animationSpec = tween(250)),
                                exit = fadeOut(animationSpec = tween(200))
                            ) {
                            Column(horizontalAlignment = Alignment.Start) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFA0B0F17)),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E5FF)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                                    modifier = Modifier
                                        .width(320.dp)
                                        .height(420.dp)
                                ) {
                                    Box(modifier = Modifier.width(320.dp).height(420.dp)) {
                                        Column(modifier = Modifier.width(320.dp).height(420.dp).padding(8.dp)) {
                                            // Console Top Bar Header
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.Terminal,
                                                        contentDescription = "Console",
                                                        tint = Color(0xFF00E5FF),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))

                                                    // System Toggle Tabs
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(Color(0x33000000))
                                                            .border(0.5.dp, Color(0x3300E5FF), RoundedCornerShape(6.dp))
                                                            .padding(2.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        listOf("NOVA", "PRAHARI").forEach { sys ->
                                                            val isSelected = selectedSystem == sys
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(4.dp))
                                                                    .background(if (isSelected) Color(0xFF00E5FF).copy(alpha = 0.25f) else Color.Transparent)
                                                                    .clickable { selectedSystem = sys }
                                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                            ) {
                                                                Text(
                                                                    text = sys,
                                                                    color = if (isSelected) Color(0xFF00E5FF) else Color.Gray,
                                                                    fontSize = 10.sp,
                                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                                    fontFamily = FontFamily.Monospace
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    // Copy logs button
                                                    IconButton(
                                                        onClick = {
                                                            val logsString = activeLogs.joinToString("\n")
                                                            clipboardManager.setText(AnnotatedString(logsString))
                                                            Toast.makeText(context, "$selectedSystem Logs Copied to Clipboard!", Toast.LENGTH_SHORT).show()
                                                        },
                                                        modifier = Modifier.size(20.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.ContentCopy,
                                                            contentDescription = "Copy Logs",
                                                            tint = Color.Gray,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    // Clear logs button
                                                    IconButton(
                                                        onClick = {
                                                            if (selectedSystem == "NOVA") {
                                                                NovaLogStream.clear()
                                                            } else {
                                                                PrahariLogStream.clear()
                                                            }
                                                        },
                                                        modifier = Modifier.size(20.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Clear",
                                                            tint = Color.Gray,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    // Close console button
                                                    IconButton(
                                                        onClick = { isConsoleExpanded = false },
                                                        modifier = Modifier.size(20.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Close,
                                                            contentDescription = "Close",
                                                            tint = Color.Gray,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            HorizontalDivider(
                                                color = Color(0x3300E5FF),
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            )
                                            
                                            com.example.data.LiveMessageTrackerHUD()

                                            // Scrollable Log Console View
                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = isContentReady,
                                                enter = fadeIn(animationSpec = tween(300)),
                                                exit = fadeOut(animationSpec = tween(100))
                                            ) {
                                                if (activeLogs.isEmpty()) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(max = 340.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = "> Waiting for $selectedSystem log stream...",
                                                            color = Color.Gray,
                                                            fontSize = 10.sp,
                                                            fontFamily = FontFamily.Monospace
                                                        )
                                                    }
                                                } else {
                                                    LazyColumn(
                                                        state = listState,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(max = 340.dp),
                                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        items(activeLogs) { logMsg ->
                                                            Text(
                                                                text = logMsg,
                                                                color = if (logMsg.contains("Error", ignoreCase = true) || logMsg.contains("CRASH", ignoreCase = true)) Color(0xFFFF5252) else Color(0xFF00E676),
                                                                fontSize = 10.sp,
                                                                fontFamily = FontFamily.Monospace,
                                                                lineHeight = 12.sp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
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
