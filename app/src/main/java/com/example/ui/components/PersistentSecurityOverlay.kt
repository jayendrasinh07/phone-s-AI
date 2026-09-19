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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
    val isFaceEnrolled by viewModel.isFaceEnrolled.collectAsState()
    val isRobotEnabled by viewModel.isRobotEnabled.collectAsState()
    val intruderLogs by viewModel.intruderLogs.collectAsState()
    val intruderGuardEnabled by viewModel.intruderGuardEnabled.collectAsState()
    val bedtimeAlertEnabled by viewModel.bedtimeAlertEnabled.collectAsState()

    var isConsoleOpen by remember { mutableStateOf(false) }
    var isExpanded by remember { mutableStateOf(false) }
    var privacyDimLevel by remember { mutableStateOf(0.0f) } // slider 0.0 to 0.85

    // Auto-collapse timer for the animated widget (3 seconds)
    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            kotlinx.coroutines.delay(3000)
            isExpanded = false
        }
    }

    // Interactive AI Security Robot States collected from ViewModel
    var robotQueryText by remember { mutableStateOf("") }
    val robotReplyText by viewModel.aiRobotReply.collectAsState()
    val robotMood by viewModel.robotMood.collectAsState()
    val isAiLoading by viewModel.isAiLoading.collectAsState()

    // Interactive speech controller for typed commands or chip taps
    val handleRobotAction: (String) -> Unit = { rawQuery ->
        val q = rawQuery.trim().lowercase()
        
        when {
            q.contains("start") || q.contains("on") || q.contains("activate") || q.contains("chalu") || q.contains("arm") || q.contains("engage") -> {
                viewModel.saveGuardArmed(true)
                viewModel.setRobotReply("Ji Boss! 🛡️ Guardian system active kar diya hai. Main poori tarah se alert aur active hoon!")
                viewModel.setRobotMood(RobotState.HAPPY)
                com.example.voice.TtsManager.getInstance(context).speak("Ji Boss! Security system active kar diya hai. Main poori tarah se alert hoon.")
            }
            q.contains("stop") || q.contains("off") || q.contains("deactivate") || q.contains("band") || q.contains("disarm") || q.contains("sleep") -> {
                viewModel.saveGuardArmed(false)
                viewModel.setRobotReply("Ji Boss! 😴 Maine protection sleeping state par dal di hai. Suraksha ab aapke haath me hai!")
                viewModel.setRobotMood(RobotState.SLEEPING)
                com.example.voice.TtsManager.getInstance(context).speak("Ji Boss! Maine protection sleeping state par dal di hai.")
            }
            q.contains("dim") || q.contains("privacy") || q.contains("shade") || q.contains("screen") -> {
                privacyDimLevel = 0.75f
                viewModel.setRobotReply("Ambient Privacy dimmer engaged! 🌑 Maine screen ko 75% dark kar diya hai taaki koi onlooker na dekh sake!")
                viewModel.setRobotMood(RobotState.ALERT)
                com.example.voice.TtsManager.getInstance(context).speak("Ambient Privacy dimmer engaged, screen security protected!")
            }
            q.contains("undim") || q.contains("bright") || q.contains("clear") || q.contains("normal") -> {
                privacyDimLevel = 0.0f
                viewModel.setRobotReply("Screen dimmer removed! ☀️ Screen ab normal brightness par hai.")
                viewModel.setRobotMood(RobotState.HAPPY)
                com.example.voice.TtsManager.getInstance(context).speak("Dimmer removed. Screen is bright again.")
            }
            q.contains("status") || q.contains("report") || q.contains("kaise") || q.contains("kya") -> {
                val activeStr = if (isServiceActive) "active aur fully armed" else "sleeping state mein"
                val intrStr = if (intruderLogs.isNotEmpty()) "aur maine ${intruderLogs.size} intruders detect kiye hain! Please dhyan dijiye" else "aur koi intruder nahi mila hai, sab kuch safe hai"
                val reply = "Boss! 📊 Mera current status yeh hai: Main abhi $activeStr hoon $intrStr!"
                viewModel.setRobotReply(reply)
                viewModel.setRobotMood(if (intruderLogs.isNotEmpty()) RobotState.WARNING else RobotState.HAPPY)
                com.example.voice.TtsManager.getInstance(context).speak(reply.replace("🛡️", "").replace("😴", "").replace("🚨", "").replace("📊", ""))
            }
            q.contains("intruder") || q.contains("simulate") || q.contains("test") -> {
                viewModel.simulateIntruder()
                viewModel.setRobotReply("Alert! Simulated intruder triggered! 🚨 Alarm voice sound active ho chuka hai!")
                viewModel.setRobotMood(RobotState.WARNING)
            }
            else -> {
                // Not a local system command -> route to Gemini AI to answer intelligently!
                viewModel.queryPrahariBot(rawQuery)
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
            visible = isConsoleOpen,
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
                        isConsoleOpen = false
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
                                onClick = { isConsoleOpen = false },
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
                                sizeDp = 76,
                                type = RobotType.PRAHARI_AI
                            )
                            
                            Spacer(modifier = Modifier.width(12.dp))
                            
                            // Cyber Speech Bubble
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Prahari AI Bot",
                                    color = Color(0xFF2D7FF9),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
                                )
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

                        // Quick action suggestion chips row (Horizontal scrollable)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val chips = listOf(
                                "🛡️ Arm Guard" to "start guard",
                                "😴 Sleep Mode" to "stop guard",
                                "💡 Security Tip" to "generate a smart custom mobile privacy tip",
                                "🧘 Bedtime Fact" to "tell me a quick calming sleep fact or bedtime tip",
                                "🌑 Privacy Dim" to "dim screen",
                                "☀️ Normal Bright" to "undim screen",
                                "📊 Status" to "status"
                            )
                            chips.forEach { (label, command) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x122D7FF9))
                                        .border(1.dp, Color(0x202D7FF9), RoundedCornerShape(10.dp))
                                        .clickable {
                                            handleRobotAction(command)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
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
                                onClick = { viewModel.saveIntruderToggle(!intruderGuardEnabled) },
                                modifier = Modifier
                                    .fillMaxWidth()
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

        // 3. Floating HUD Action Button (Refactored into 2026-style Edge-Anchored Animated Minimized Widget)
        if (!isConsoleOpen && isRobotEnabled) {
            val infiniteTransition = rememberInfiniteTransition(label = "btn_glow")
            val shadowAlpha by infiniteTransition.animateFloat(
                initialValue = 0.12f,
                targetValue = 0.28f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200, easing = EaseInOutSine),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "shadowAlpha"
            )

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(end = 0.dp) // Sticking flat on the right edge!
                    .testTag("edge_anchored_widget_container")
            ) {
                // Soft neon background glow on the left edge of the widget
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .blur(8.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF2D7FF9).copy(alpha = shadowAlpha * 0.8f), Color(0xFF00FF66).copy(alpha = shadowAlpha * 0.4f))
                            ),
                            shape = RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp)
                        )
                )

                // Interactive edge-anchored container pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp))
                        .background(Color(0xFF0F141C))
                        .border(
                            BorderStroke(
                                1.5.dp,
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF2D7FF9), Color(0xFF00FF66))
                                )
                            ),
                            shape = RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp)
                        )
                        .animateContentSize(animationSpec = spring())
                        .clickable {
                            if (!isExpanded) {
                                isExpanded = true
                            } else {
                                isConsoleOpen = true
                                isExpanded = false
                            }
                        }
                        .padding(
                            start = 16.dp,
                            end = if (isExpanded) 16.dp else 12.dp,
                            top = 12.dp,
                            bottom = 12.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Pulsing bot icon
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0x1A2D7FF9))
                        )
                        Icon(
                            imageVector = Icons.Default.SmartToy,
                            contentDescription = "Prahari AI Bot Icon",
                            tint = Color(0xFF2D7FF9),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (isExpanded) {
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(
                                text = "Prahari AI Bot",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Small green online indicator pulse dot
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00FF66))
                                )
                                Text(
                                    text = "Ask Assistant",
                                    color = Color(0x99FFFFFF),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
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
