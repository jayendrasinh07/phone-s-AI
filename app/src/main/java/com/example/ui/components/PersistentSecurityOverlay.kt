package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ui.PrahariViewModel

@Composable
fun PersistentSecurityOverlay(
    viewModel: PrahariViewModel,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isServiceActive by viewModel.isServiceActive.collectAsState()
    val isGuardArmed by viewModel.isGuardArmed.collectAsState()
    val isFaceEnrolled by viewModel.isFaceEnrolled.collectAsState()
    val intruderLogs by viewModel.intruderLogs.collectAsState()
    val intruderGuardEnabled by viewModel.intruderGuardEnabled.collectAsState()
    val bedtimeAlertEnabled by viewModel.bedtimeAlertEnabled.collectAsState()

    var isExpanded by remember { mutableStateOf(false) }
    var privacyDimLevel by remember { mutableStateOf(0.0f) } // slider 0.0 to 0.85

    // Interactive AI Security Robot States
    var robotQueryText by remember { mutableStateOf("") }
    var robotReplyText by remember(isGuardArmed, intruderLogs) {
        mutableStateOf(
            if (intruderLogs.isNotEmpty()) {
                "Boss! 🚨 Alarming news! Maine ${intruderLogs.size} intruders detect kiye hain! Ek baar unki details check kijiye aur alert rahiye!"
            } else if (isGuardArmed) {
                "Namaste Boss! 🛡️ Main active hoon aur aapki privacy ko lock screen se monitor kar raha hoon. Sab kuch safe hai!"
            } else {
                "Aapki protection off hai, Boss! 😴 Koshish karein ki mujhe jald se jald engage karein taaki aapka phone aur privacy secure rahe!"
            }
        )
    }
    
    var robotMood by remember(isServiceActive, intruderLogs) {
        mutableStateOf(
            if (intruderLogs.isNotEmpty()) {
                RobotState.WARNING
            } else if (isServiceActive) {
                RobotState.HAPPY
            } else {
                RobotState.SLEEPING
            }
        )
    }

    // Interactive speech controller for typed commands or chip taps
    val handleRobotAction: (String) -> Unit = { rawQuery ->
        val q = rawQuery.trim().lowercase()
        robotMood = RobotState.TALKING
        
        when {
            q.contains("start") || q.contains("on") || q.contains("activate") || q.contains("chalu") || q.contains("arm") || q.contains("engage") -> {
                viewModel.saveGuardArmed(true)
                robotReplyText = "Ji Boss! 🛡️ Guardian system active kar diya hai. Main poori tarah se alert aur active hoon!"
                robotMood = RobotState.HAPPY
                com.example.voice.TtsManager.getInstance(context).speak("Ji Boss! Security system active kar diya hai. Main poori tarah se alert hoon.")
            }
            q.contains("stop") || q.contains("off") || q.contains("deactivate") || q.contains("band") || q.contains("disarm") || q.contains("sleep") -> {
                viewModel.saveGuardArmed(false)
                robotReplyText = "Ji Boss! 😴 Maine protection sleeping state par dal di hai. Suraksha ab aapke haath me hai!"
                robotMood = RobotState.SLEEPING
                com.example.voice.TtsManager.getInstance(context).speak("Ji Boss! Maine protection sleeping state par dal di hai.")
            }
            q.contains("dim") || q.contains("privacy") || q.contains("shade") || q.contains("screen") -> {
                privacyDimLevel = 0.75f
                robotReplyText = "Ambient Privacy dimmer engaged! 🌑 Maine screen ko 75% dark kar diya hai taaki koi onlooker na dekh sake!"
                robotMood = RobotState.ALERT
                com.example.voice.TtsManager.getInstance(context).speak("Ambient Privacy dimmer engaged, screen security protected!")
            }
            q.contains("undim") || q.contains("bright") || q.contains("clear") || q.contains("normal") -> {
                privacyDimLevel = 0.0f
                robotReplyText = "Screen dimmer removed! ☀️ Screen ab normal brightness par hai."
                robotMood = RobotState.HAPPY
                com.example.voice.TtsManager.getInstance(context).speak("Dimmer removed. Screen is bright again.")
            }
            q.contains("status") || q.contains("report") || q.contains("kaise") || q.contains("kya") -> {
                val activeStr = if (isServiceActive) "active aur fully armed" else "sleeping state mein"
                val intrStr = if (intruderLogs.isNotEmpty()) "aur maine ${intruderLogs.size} intruders detect kiye hain! Please dhyan dijiye" else "aur koi intruder nahi mila hai, sab kuch safe hai"
                robotReplyText = "Boss! 📊 Mera current status yeh hai: Main abhi $activeStr hoon $intrStr!"
                robotMood = if (intruderLogs.isNotEmpty()) RobotState.WARNING else RobotState.HAPPY
                com.example.voice.TtsManager.getInstance(context).speak(robotReplyText.replace("🛡️", "").replace("😴", "").replace("🚨", "").replace("📊", ""))
            }
            q.contains("hello") || q.contains("hi") || q.contains("namaste") || q.contains("hey") -> {
                robotReplyText = "Namaste Boss! 🙏 Mera naam Prahari AI Bot hai. Main aapki privacy secure rakhne ke liye yahan hoon! Kuch help chahiye?"
                robotMood = RobotState.HAPPY
                com.example.voice.TtsManager.getInstance(context).speak("Namaste Boss! Mera naam Prahari AI Bot hai. Main aapki privacy secure rakhne ke liye yahan hoon.")
            }
            q.contains("intruder") || q.contains("simulate") || q.contains("test") -> {
                viewModel.simulateIntruder()
                robotReplyText = "Alert! Simulated intruder triggered! 🚨 Alarm voice sound active ho chuka hai!"
                robotMood = RobotState.WARNING
            }
            else -> {
                robotReplyText = "Samajh nahi aaya Boss! 🤔 Please niche diye quick action chips use karein, ya 'start guard', 'stop guard' type karein."
                robotMood = RobotState.TALKING
                com.example.voice.TtsManager.getInstance(context).speak("Samajh nahi aaya Boss! Please quick chips use karein.")
            }
        }
    }

    // Pulsing circle animation for the floating badge
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val hasCameraPermission = remember(isServiceActive) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Main App Content underneath
        content()

        // 1. App-wide Dimmer Layer for privacy screen protection (Stealth Mode)
        if (privacyDimLevel > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = privacyDimLevel))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        // Absorb clicks on the dimmer layer when active
                    }
                    .testTag("privacy_dimmer_layer")
            )
        }

        // 2. Expanded Tech HUD Panel
        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn(animationSpec = tween(300)) + slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(300, easing = FastOutSlowInEasing)
            ),
            exit = fadeOut(animationSpec = tween(300)) + slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(300, easing = FastOutSlowInEasing)
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        isExpanded = false
                    },
                contentAlignment = Alignment.BottomCenter
            ) {
                // Main Console card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 32.dp, top = 64.dp)
                        .border(
                            1.dp,
                            Brush.verticalGradient(
                                listOf(Color(0xFF2D7FF9).copy(alpha = 0.3f), Color.Transparent)
                            ),
                            RoundedCornerShape(24.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            // Prevent clicks from dismissing card
                        }
                        .testTag("security_hud_console"),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF0F141C)
                    ),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (isServiceActive) Color(0xFF00FF66) else Color(0xFFFF9900))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "PRAHARI GUARD CONSOLE",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }

                            IconButton(
                                onClick = { isExpanded = false },
                                modifier = Modifier.testTag("close_hud_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Console",
                                    tint = Color(0xFF8A93A3)
                                )
                            }
                        }

                        Divider(color = Color(0x1F8A93A3), modifier = Modifier.padding(vertical = 12.dp))

                        // Interactive Prahari Bot Assistant Section
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0x12FFFFFF), RoundedCornerShape(18.dp))
                                .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(18.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Glowing animated Robot Avatar
                            PrahariRobotView(
                                state = robotMood,
                                sizeDp = 76
                            )
                            
                            Spacer(modifier = Modifier.width(12.dp))
                            
                            // Cyber Speech Bubble
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF1B2330), RoundedCornerShape(12.dp))
                                        .border(1.dp, Color(0x20FFFFFF), RoundedCornerShape(12.dp))
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = robotReplyText,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                
                                Spacer(modifier = Modifier.height(4.dp))
                                
                                // Text to Speech Voice Trigger Button
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clickable {
                                            com.example.voice.TtsManager.getInstance(context).speak(
                                                robotReplyText.replace("🛡️", "").replace("😴", "").replace("🚨", "").replace("📊", "").replace("🙏", "")
                                            )
                                        }
                                        .padding(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VolumeUp,
                                        contentDescription = "Speak",
                                        tint = Color(0xFF2D7FF9),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Tap to speak aloud",
                                        color = Color(0xFF2D7FF9),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Interactive typed prompt input for the robot!
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0B0F17), RoundedCornerShape(14.dp))
                                .border(1.dp, Color(0x1F8A93A3), RoundedCornerShape(14.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextField(
                                value = robotQueryText,
                                onValueChange = { robotQueryText = it },
                                placeholder = {
                                    Text(
                                        text = "Ask Prahari Bot (e.g. 'start guard')",
                                        color = Color(0xFF8A93A3),
                                        fontSize = 11.sp
                                    )
                                },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            
                            IconButton(
                                onClick = {
                                    if (robotQueryText.isNotBlank()) {
                                        handleRobotAction(robotQueryText)
                                        robotQueryText = ""
                                    }
                                },
                                enabled = robotQueryText.isNotBlank()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Send,
                                    contentDescription = "Send",
                                    tint = if (robotQueryText.isNotBlank()) Color(0xFF2D7FF9) else Color(0x33FFFFFF),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Quick action suggestion chips row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val chips = listOf("🛡️ Arm", "😴 Sleep", "🌑 Dim", "📊 Status")
                            chips.forEach { label ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0x122D7FF9))
                                        .border(1.dp, Color(0x202D7FF9), RoundedCornerShape(8.dp))
                                        .clickable {
                                            val query = when (label) {
                                                "🛡️ Arm" -> "start guard"
                                                "😴 Sleep" -> "stop guard"
                                                "🌑 Dim" -> "dim screen"
                                                else -> "status"
                                            }
                                            handleRobotAction(query)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = Color(0xFF2D7FF9),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Privacy screen Dimmer control slider
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0x1A2D7FF9), RoundedCornerShape(16.dp))
                                .border(1.dp, Color(0x1A2D7FF9), RoundedCornerShape(16.dp))
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.VisibilityOff,
                                        contentDescription = "Privacy Shield",
                                        tint = Color(0xFF2D7FF9),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Ambient Privacy Dimmer",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "${(privacyDimLevel * 100).toInt()}% Shade",
                                    color = Color(0xFF2D7FF9),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Slider(
                                value = privacyDimLevel,
                                onValueChange = { privacyDimLevel = it },
                                valueRange = 0.0f..0.85f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFF2D7FF9),
                                    activeTrackColor = Color(0xFF2D7FF9),
                                    inactiveTrackColor = Color(0x338A93A3)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("privacy_dim_slider")
                            )

                            Text(
                                text = "Dims screen app-wide to prevent nearby onlookers from viewing private data",
                                color = Color(0xFF8A93A3),
                                fontSize = 11.sp,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Status indicators matrix
                        Text(
                            text = "LIVE SHIELD METRICS",
                            color = Color(0xFF8A93A3),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Start
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusIndicatorCard(
                                modifier = Modifier.weight(1f),
                                label = "Guardian Service",
                                value = if (isServiceActive) "ARMED" else "DISARMED",
                                color = if (isServiceActive) Color(0xFF00FF66) else Color(0xFFFF9900),
                                icon = Icons.Default.Security
                            )
                            StatusIndicatorCard(
                                modifier = Modifier.weight(1f),
                                label = "Camera Node",
                                value = if (hasCameraPermission) "ONLINE" else "BLOCKED",
                                color = if (hasCameraPermission) Color(0xFF00FF66) else Color(0xFFFF4D4D),
                                icon = Icons.Default.CameraAlt
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusIndicatorCard(
                                modifier = Modifier.weight(1f),
                                label = "Intruders Logged",
                                value = "${intruderLogs.size} logs",
                                color = if (intruderLogs.isNotEmpty()) Color(0xFFFF4D4D) else Color(0xFF00FF66),
                                icon = Icons.Default.Warning
                            )
                            StatusIndicatorCard(
                                modifier = Modifier.weight(1f),
                                label = "Biometrics",
                                value = if (isFaceEnrolled) "ENROLLED" else "SETUP NEEDED",
                                color = if (isFaceEnrolled) Color(0xFF00FF66) else Color(0xFFFF9900),
                                icon = Icons.Default.Face
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Inline control buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.saveGuardArmed(!isGuardArmed) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("toggle_service_hud_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isGuardArmed) Color(0x1AFF4D4D) else Color(0x1A00FF66),
                                    contentColor = if (isGuardArmed) Color(0xFFFF4D4D) else Color(0xFF00FF66)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isGuardArmed) Color(0x33FF4D4D) else Color(0x3300FF66)
                                )
                            ) {
                                Text(
                                    text = if (isGuardArmed) "Stop Guard" else "Start Guard",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = { viewModel.saveIntruderToggle(!intruderGuardEnabled) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("toggle_intruder_hud_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (intruderGuardEnabled) Color(0x1AFF4D4D) else Color(0x1A00FF66),
                                    contentColor = if (intruderGuardEnabled) Color(0xFFFF4D4D) else Color(0xFF00FF66)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (intruderGuardEnabled) Color(0x33FF4D4D) else Color(0x3300FF66)
                                )
                            ) {
                                Text(
                                    text = if (intruderGuardEnabled) "Disable Intruder" else "Enable Intruder",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Floating HUD Badge (Bottom-Right corner with interactive Robot)
        if (!isExpanded) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(end = 12.dp, bottom = 80.dp) // Offset above standard bottom-bar layouts
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { isExpanded = true }
                ) {
                    val robotState = when {
                        !isServiceActive -> RobotState.SLEEPING
                        intruderLogs.isNotEmpty() -> RobotState.WARNING
                        else -> RobotState.HAPPY
                    }
                    
                    PrahariRobotView(
                        state = robotState,
                        sizeDp = 64
                    )
                    
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF0F141C).copy(alpha = 0.85f))
                            .border(1.dp, if (isServiceActive) Color(0xFF00FF66).copy(alpha = 0.5f) else Color(0xFFFF9900).copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isServiceActive) "ACTIVE" else "SLEEPY",
                            color = if (isServiceActive) Color(0xFF00FF66) else Color(0xFFFF9900),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
        }

        // 4. Subtle Bedtime Reminder Notification Overlay (Midnight Sleep Theme)
        val isBedtimeTriggered by viewModel.isBedtimeTriggered.collectAsState()
        val triggeredBedtimePhrase by viewModel.triggeredBedtimePhrase.collectAsState()

        AnimatedVisibility(
            visible = isBedtimeTriggered,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .border(
                        1.dp,
                        Brush.horizontalGradient(
                            listOf(Color(0xFF8A2BE2).copy(alpha = 0.5f), Color(0xFF2D7FF9).copy(alpha = 0.5f))
                        ),
                        RoundedCornerShape(24.dp)
                    )
                    .testTag("bedtime_notification_overlay"),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF0A0E17).copy(alpha = 0.95f)
                ),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Pulsing/Glowing sleep beacon
                            Box(
                                modifier = Modifier.size(36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val sleepPulseAlpha by infiniteTransition.animateFloat(
                                    initialValue = 0.15f,
                                    targetValue = 0.55f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(1800, easing = LinearOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "sleepPulseAlpha"
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(Color(0xFF8A2BE2).copy(alpha = sleepPulseAlpha))
                                )
                                Icon(
                                    imageVector = Icons.Default.Bedtime,
                                    contentDescription = "Bedtime Mode",
                                    tint = Color(0xFFCE93D8),
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column {
                                Text(
                                    text = "BEDTIME REMINDER",
                                    color = Color(0xFFCE93D8),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "Scheduled Protection Alarm",
                                    color = Color(0xFF8A93A3),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        IconButton(
                            onClick = { viewModel.dismissBedtimeAlert() },
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("dismiss_bedtime_overlay_top_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = Color(0xFF8A93A3)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = triggeredBedtimePhrase,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Dim Screen button
                        Button(
                            onClick = {
                                privacyDimLevel = 0.75f // Engage deep dimming instantly
                                viewModel.dismissBedtimeAlert()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF2D7FF9).copy(alpha = 0.15f),
                                contentColor = Color(0xFF2D7FF9)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF2D7FF9).copy(alpha = 0.3f)),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(38.dp)
                                .testTag("bedtime_dim_screen_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.BrightnessMedium,
                                contentDescription = "Dim Screen",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Dim Screen", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        // Snooze button
                        Button(
                            onClick = {
                                viewModel.dismissBedtimeAlert()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF8A93A3).copy(alpha = 0.1f),
                                contentColor = Color(0xFF8A93A3)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("bedtime_snooze_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Snooze,
                                contentDescription = "Snooze",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Snooze", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }

                        // Dismiss button
                        Button(
                            onClick = { viewModel.dismissBedtimeAlert() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF4D4D).copy(alpha = 0.15f),
                                contentColor = Color(0xFFFF4D4D)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFFF4D4D).copy(alpha = 0.3f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("bedtime_dismiss_btn")
                        ) {
                            Text("Dismiss", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusIndicatorCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    color: Color,
    icon: ImageVector
) {
    Card(
        modifier = modifier.border(1.dp, Color(0x0F8A93A3), RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = Color(0x1A080B11)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = color,
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column {
                Text(
                    text = label,
                    color = Color(0xFF8A93A3),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = value,
                    color = color,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
