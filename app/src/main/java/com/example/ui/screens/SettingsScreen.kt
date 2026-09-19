package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.util.Locale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.PrahariViewModel
import com.example.data.DebugLogManager

@Composable
fun SettingsScreen(
    viewModel: PrahariViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val intruderEnabled by viewModel.intruderGuardEnabled.collectAsState()
    val threshold by viewModel.confidenceThreshold.collectAsState()
    val isCalmingActive by viewModel.isCalmingModeActive.collectAsState()

    val baseBackground = if (isCalmingActive) Color(0xFF05070A) else Color(0xFF0B0F17)
    val neonAccent = if (isCalmingActive) Color(0xFFFFA000) else Color(0xFF2D7FF9)
    val textPrimary = Color.White
    val textSecondary = Color(0xFF8A93A3)
    val glassCardBg = Color(0x12FFFFFF)
    val glassCardBorder = Color(0x20FFFFFF)

    // Check system permission status reactively
    var hasCameraPermission by remember { mutableStateOf(false) }
    var hasOverlayPermission by remember { mutableStateOf(false) }
    var hasNotificationPermission by remember { mutableStateOf(false) }
    var debugLogs by remember { mutableStateOf(emptyList<String>()) }
    var showNotificationPermissionWarning by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        debugLogs = DebugLogManager.getLogs(context)
        hasCameraPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            context.checkSelfPermission(android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        hasOverlayPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }

        val enabledListeners = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        hasNotificationPermission = enabledListeners != null && enabledListeners.contains(context.packageName)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(glassCardBg)
                        .border(1.dp, glassCardBorder, CircleShape)
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = textPrimary)
                }

                Spacer(modifier = Modifier.width(16.dp))

                Text(
                    text = "System Tuning & Setup",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Subtitle Tuning Parameters Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassCardBg)
                    .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Text(
                    text = "Biometric Matching Accuracy",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "Cosine similarity threshold for face verification. Higher values are tighter, lower values allow easier matches.",
                    color = textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Confidence Level",
                        color = textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(Locale.US, "%.2f", threshold),
                        color = neonAccent,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                Slider(
                    value = threshold,
                    onValueChange = { viewModel.saveConfidenceThreshold(it) },
                    valueRange = 0.5f..0.95f,
                    colors = SliderDefaults.colors(
                        thumbColor = neonAccent,
                        activeTrackColor = neonAccent,
                        inactiveTrackColor = Color(0x1FFFFFFF)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Intruder Toggle Control Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassCardBg)
                    .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = neonAccent)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Intruder TTS Alarms",
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Announces warnings when unverified unlock events happen",
                                color = textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Switch(
                        checked = intruderEnabled,
                        onCheckedChange = { viewModel.saveIntruderToggle(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = neonAccent,
                            uncheckedThumbColor = textSecondary,
                            uncheckedTrackColor = Color(0x20FFFFFF)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Safe Zones Configuration Card
            SafeZonesConfigCard(
                glassCardBg = glassCardBg,
                glassCardBorder = glassCardBorder,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                neonAccent = neonAccent
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Robot Appearance & Personality Traits Card
            val robotThemeColorHex by viewModel.robotThemeColor.collectAsState()
            val robotPitch by viewModel.robotVoicePitch.collectAsState()
            val robotSpeed by viewModel.robotVoiceSpeed.collectAsState()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassCardBg)
                    .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Face,
                        contentDescription = "Robot Tuning",
                        tint = neonAccent
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Robot Tuning & Personality",
                            color = textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Customize the companion's appearance and voice characteristics.",
                            color = textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Divider(color = Color(0x10FFFFFF))
                Spacer(modifier = Modifier.height(16.dp))

                // Theme Color Selector
                Text(
                    text = "Robot Theme Color",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val colors = listOf(
                        "#2D7FF9" to "Cyber Blue",
                        "#00FF66" to "Tech Green",
                        "#FF3366" to "Rose Red",
                        "#FFA000" to "Amber Warm",
                        "#9D4EDD" to "Violet Smart"
                    )
                    colors.forEach { (hex, name) ->
                        val isSelected = robotThemeColorHex == hex
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(hex)))
                                .border(
                                    2.dp,
                                    if (isSelected) Color.White else Color.Transparent,
                                    CircleShape
                                )
                                .clickable {
                                    viewModel.saveRobotThemeColor(hex)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = name,
                                    tint = if (hex == "#00FF66" || hex == "#FFA000") Color.Black else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Speaking Pitch Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Speaking Voice Pitch",
                        color = textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(Locale.US, "%.1fx", robotPitch),
                        color = neonAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = robotPitch,
                    onValueChange = { viewModel.saveRobotVoicePitch(it) },
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = neonAccent,
                        activeTrackColor = neonAccent,
                        inactiveTrackColor = Color(0x1FFFFFFF)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Speaking Rate/Speed Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Speaking Speech Speed",
                        color = textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(Locale.US, "%.1fx", robotSpeed),
                        color = neonAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = robotSpeed,
                    onValueChange = { viewModel.saveRobotVoiceSpeed(it) },
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = neonAccent,
                        activeTrackColor = neonAccent,
                        inactiveTrackColor = Color(0x1FFFFFFF)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        val samplePhrases = listOf(
                            "Namaste Boss! Mera custom voice parameters bilkul ready hain.",
                            "Boss! Prahari active aur fully optimized hai.",
                            "Shubh ratri Boss! Sone ka samay ho gaya hai."
                        )
                        com.example.voice.TtsManager.getInstance(context).speak(samplePhrases.random())
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = neonAccent.copy(alpha = 0.15f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = "Test Voice",
                        tint = neonAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Test Custom Voice Tuning",
                        color = neonAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Voice MFA Configuration Card
            val voiceMfaEnabled by viewModel.voiceMfaEnabled.collectAsState()
            val voiceMfaPassphrase by viewModel.voiceMfaPassphrase.collectAsState()
            var localPassphraseInput by remember(voiceMfaPassphrase) { mutableStateOf(voiceMfaPassphrase) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassCardBg)
                    .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice Recognition MFA",
                            tint = neonAccent
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Voice Passphrase MFA",
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Requires spoken voice match in addition to face scanning",
                                color = textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Switch(
                        checked = voiceMfaEnabled,
                        onCheckedChange = { viewModel.saveVoiceMfaEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = neonAccent,
                            uncheckedThumbColor = textSecondary,
                            uncheckedTrackColor = Color(0x20FFFFFF)
                        )
                    )
                }

                if (voiceMfaEnabled) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Divider(color = Color(0x10FFFFFF))
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Spoken Verification Passphrase",
                        color = textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Text(
                        text = "The user must say this exact phrase during the face authorization process to pass verification.",
                        color = textSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    OutlinedTextField(
                        value = localPassphraseInput,
                        onValueChange = {
                            localPassphraseInput = it
                            viewModel.saveVoiceMfaPassphrase(it)
                        },
                        placeholder = { Text("e.g. unlock my shield", color = textSecondary.copy(alpha = 0.5f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = neonAccent,
                            unfocusedBorderColor = Color(0x20FFFFFF),
                            focusedContainerColor = Color(0x05FFFFFF),
                            unfocusedContainerColor = Color.Transparent
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Quick Presets:",
                        color = textSecondary,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("prahari shield unlock", "unlock my device", "my voice is my passport").forEach { preset ->
                            val isSelected = voiceMfaPassphrase.lowercase() == preset
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) neonAccent.copy(alpha = 0.2f) else Color(0x05FFFFFF))
                                    .border(
                                        1.dp,
                                        if (isSelected) neonAccent else Color(0x10FFFFFF),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        localPassphraseInput = preset
                                        viewModel.saveVoiceMfaPassphrase(preset)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when (preset) {
                                        "prahari shield unlock" -> "Shield"
                                        "unlock my device" -> "Unlock"
                                        else -> "Passport"
                                    },
                                    color = if (isSelected) Color.White else textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // AI Engine Configuration Card
            val aiStatus by viewModel.aiEngineStatus.collectAsState()
            val enginePref by viewModel.llmEnginePreference.collectAsState()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassCardBg)
                    .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (aiStatus.contains("Groq")) Color(0x1F2D7FF9) else if (aiStatus.contains("Gemini")) Color(0x1F9D4EDD) else Color(0x1FFF3366)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SmartToy,
                            contentDescription = "AI Engine",
                            tint = if (aiStatus.contains("Groq")) Color(0xFF2D7FF9) else if (aiStatus.contains("Gemini")) Color(0xFF9D4EDD) else Color(0xFFFF3366),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Intelligent Engine Status",
                            color = textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = aiStatus,
                            color = if (aiStatus.contains("Groq")) Color(0xFF2D7FF9) else if (aiStatus.contains("Gemini")) Color(0xFF9D4EDD) else Color(0xFFFF3366),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                HorizontalDivider(color = glassCardBorder)
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Manual Override",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "Force a specific engine or use Auto-Pilot fallback.",
                    color = textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                val options = listOf(
                    "AUTO" to "🤖 Auto-Pilot (Recommended)",
                    "GROQ" to "⚡ Force Groq",
                    "GEMINI" to "✨ Force Gemini"
                )

                options.forEach { (key, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.saveLlmEnginePreference(key) }
                            .padding(vertical = 8.dp)
                    ) {
                        RadioButton(
                            selected = enginePref == key,
                            onClick = { viewModel.saveLlmEnginePreference(key) },
                            colors = RadioButtonDefaults.colors(selectedColor = neonAccent, unselectedColor = textSecondary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = label, color = textPrimary, fontSize = 13.sp)
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = glassCardBorder)
                Spacer(modifier = Modifier.height(16.dp))
                
                val analyticsPrefs = context.getSharedPreferences("PrahariAnalytics", android.content.Context.MODE_PRIVATE)
                val totalGroq = analyticsPrefs.getInt("GROQ_TOTAL_USAGE", 0)
                val totalGemini = analyticsPrefs.getInt("GEMINI_TOTAL_USAGE", 0)
                
                Text(
                    text = "Today's Requests - Groq: $totalGroq | Gemini: $totalGemini",
                    color = textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // AI API Keys Configuration Card
            val groqKeys by viewModel.groqKeys.collectAsState()
            val geminiKeys by viewModel.geminiKeys.collectAsState()
            var localGroqKey by remember { mutableStateOf("") }
            var localGeminiKey by remember { mutableStateOf("") }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassCardBg)
                    .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = "API Keys",
                        tint = neonAccent
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "AI Engine API Keys",
                            color = textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Configure primary (Groq) and fallback (Gemini) engines.",
                            color = textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Groq API Key (Primary)",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = localGroqKey,
                        onValueChange = { localGroqKey = it },
                        placeholder = { Text("gsk_...", color = textSecondary.copy(alpha = 0.5f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = neonAccent,
                            unfocusedBorderColor = Color(0x20FFFFFF),
                            focusedContainerColor = Color(0x05FFFFFF),
                            unfocusedContainerColor = Color.Transparent
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            viewModel.addGroqKey(localGroqKey)
                            localGroqKey = ""
                        },
                        modifier = Modifier.background(neonAccent, CircleShape)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Groq Key", tint = Color.Black)
                    }
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    groqKeys.forEach { key ->
                        val masked = if (key.length > 4) "••••${key.takeLast(4)}" else key
                        val context = LocalContext.current
                        val usage = remember(key) { com.example.service.LlmRouter.getUsageForKey(context, "GROQ", key) }
                        
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x05FFFFFF))
                                .border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, tint = neonAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = masked, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(text = "Requests Today: $usage", color = textSecondary, fontSize = 11.sp)
                            }
                            IconButton(onClick = { viewModel.removeGroqKey(key) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF3366), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Gemini API Key (Fallback)",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = localGeminiKey,
                        onValueChange = { localGeminiKey = it },
                        placeholder = { Text("AIza...", color = textSecondary.copy(alpha = 0.5f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = neonAccent,
                            unfocusedBorderColor = Color(0x20FFFFFF),
                            focusedContainerColor = Color(0x05FFFFFF),
                            unfocusedContainerColor = Color.Transparent
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            viewModel.addGeminiKey(localGeminiKey)
                            localGeminiKey = ""
                        },
                        modifier = Modifier.background(neonAccent, CircleShape)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Gemini Key", tint = Color.Black)
                    }
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    geminiKeys.forEach { key ->
                        val masked = if (key.length > 4) "••••${key.takeLast(4)}" else key
                        val context = LocalContext.current
                        val usage = remember(key) { com.example.service.LlmRouter.getUsageForKey(context, "GEMINI", key) }
                        
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x05FFFFFF))
                                .border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, tint = neonAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = masked, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(text = "Requests Today: $usage", color = textSecondary, fontSize = 11.sp)
                            }
                            IconButton(onClick = { viewModel.removeGeminiKey(key) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF3366), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Permissions Status Dashboard
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassCardBg)
                    .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Text(
                    text = "System Permissions Checkup",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                PermissionStatusItem(
                    name = "Front Camera Access",
                    granted = hasCameraPermission,
                    onRequest = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    },
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    neonAccent = neonAccent
                )

                Divider(color = Color(0x10FFFFFF), modifier = Modifier.padding(vertical = 12.dp))

                PermissionStatusItem(
                    name = "Display Over Other Apps",
                    granted = hasOverlayPermission,
                    onRequest = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            try {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                try {
                                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                                    context.startActivity(intent)
                                } catch (ex: Exception) {
                                    android.widget.Toast.makeText(context, "Cannot open Display Over Apps settings directly.", android.widget.Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    neonAccent = neonAccent
                )

                Divider(color = Color(0x10FFFFFF), modifier = Modifier.padding(vertical = 12.dp))

                PermissionStatusItem(
                    name = "Notification Listener",
                    granted = hasNotificationPermission,
                    onRequest = {
                        if (hasNotificationPermission) {
                            try {
                                val intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(context, "Cannot open Notification Access directly.", android.widget.Toast.LENGTH_LONG).show()
                            }
                        } else {
                            showNotificationPermissionWarning = true
                        }
                    },
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    neonAccent = neonAccent
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Battery Optimizations exemption notice
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassCardBg)
                    .border(1.dp, Color(0x30E53E3E), RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.BatteryAlert, contentDescription = null, tint = Color(0xFFE53E3E))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Exempt Battery Optimizations",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Android aggressively kills long-running background foreground services. To guarantee 24/7 continuous watch, you must whitelist Prahari under 'Unrestricted' battery consumption inside app details.",
                    color = textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            context.startActivity(intent)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0x1FE53E3E)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Exempt Battery Optimizations", color = Color(0xFFFF5E5E), fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Diagnostic Log Viewer Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassCardBg)
                    .border(1.dp, Color(0x302D7FF9), RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.List, contentDescription = null, tint = neonAccent)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Live Diagnostics Console",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    
                    Row {
                        IconButton(
                            onClick = {
                                debugLogs = DebugLogManager.getLogs(context)
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = textSecondary, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                val logString = debugLogs.joinToString("\n")
                                try {
                                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    val clip = android.content.ClipData.newPlainText("Prahari Diagnostics Logs", logString)
                                    clipboard.setPrimaryClip(clip)
                                    android.widget.Toast.makeText(context, "Logs copied to clipboard!", android.widget.Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    android.widget.Toast.makeText(context, "Failed to copy logs: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy to Clipboard", tint = neonAccent, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                DebugLogManager.clearLogs(context)
                                debugLogs = DebugLogManager.getLogs(context)
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear", tint = Color(0xFFE53E3E), modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Displays background monitoring events and connection bindings in real-time.",
                    color = textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // Render Logs in a scrollable column inside a fixed-height Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF070A0F))
                        .border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    if (debugLogs.isEmpty() || (debugLogs.size == 1 && debugLogs[0].contains("No debug logs"))) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            Text("No diagnostic logs recorded yet.", color = textSecondary, fontSize = 11.sp)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Show top 100 log entries to keep it light but highly informative and scrollable
                            debugLogs.take(100).forEach { logLine ->
                                Text(
                                    text = logLine,
                                    color = if (logLine.contains("failed") || logLine.contains("critical", ignoreCase = true) || logLine.contains("🚨") || logLine.contains("DISCONNECTED")) {
                                        Color(0xFFFF5E5E)
                                    } else if (logLine.contains("CONNECTED") || logLine.contains("success") || logLine.contains("Success")) {
                                        Color(0xFF00FF66)
                                    } else {
                                        Color(0xFFE2E8F0)
                                    },
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(48.dp))
        }

        if (showNotificationPermissionWarning) {
            AlertDialog(
                onDismissRequest = { showNotificationPermissionWarning = false },
                title = {
                    Text(
                        text = "Notification Access Required",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                text = {
                    Text(
                        text = "Android security policies ke anusar, is permission ko allow karne ke baad aapki app ek baar automatically close (restart) ho jayegi taaki background systems active ho sake.\n\nKripya settings me 'Prahari' ko dhoondh kar allow (enable) karein aur fir app ko dobara open karein.",
                        color = Color(0xFFE2E8F0),
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showNotificationPermissionWarning = false
                            try {
                                val intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(context, "Cannot open Notification Access directly.", android.widget.Toast.LENGTH_LONG).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = neonAccent)
                    ) {
                        Text("Proceed to Settings", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showNotificationPermissionWarning = false }
                    ) {
                        Text("Cancel", color = textSecondary)
                    }
                },
                containerColor = Color(0xFF131924),
                shape = RoundedCornerShape(16.dp)
            )
        }
    }
}

@Composable
fun PermissionStatusItem(
    name: String,
    granted: Boolean,
    onRequest: () -> Unit,
    textPrimary: Color,
    textSecondary: Color,
    neonAccent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
            Text(
                text = if (granted) "Status: Allowed" else "Status: Inactive (Action required)",
                color = if (granted) Color(0xFF00FF66) else Color(0xFFFF9900),
                fontSize = 11.sp
            )
        }

        Button(
            onClick = onRequest,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (granted) Color(0x15FFFFFF) else neonAccent
            ),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            modifier = Modifier.height(32.dp)
        ) {
            Text(
                text = if (granted) "Granted" else "Enable",
                color = if (granted) textSecondary else Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

data class CustomSafeZone(
    val id: String = java.util.UUID.randomUUID().toString(),
    var label: String = "",
    var lat: String = "",
    var lng: String = ""
)

@Composable
fun SafeZonesConfigCard(
    glassCardBg: Color,
    glassCardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    neonAccent: Color
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("PrahariPrefs", Context.MODE_PRIVATE) }

    fun loadCustomZones(): List<CustomSafeZone> {
        val jsonStr = prefs.getString("CUSTOM_SAFE_ZONES", null) ?: return emptyList()
        val list = mutableListOf<CustomSafeZone>()
        try {
            val array = org.json.JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    CustomSafeZone(
                        id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                        label = obj.optString("label", ""),
                        lat = obj.optString("lat", ""),
                        lng = obj.optString("lng", "")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    var homeLatText by remember { mutableStateOf(prefs.getFloat("HOME_LAT", 0.0f).toString()) }
    var homeLngText by remember { mutableStateOf(prefs.getFloat("HOME_LNG", 0.0f).toString()) }
    var classesLatText by remember { mutableStateOf(prefs.getFloat("CLASSES_LAT", 0.0f).toString()) }
    var classesLngText by remember { mutableStateOf(prefs.getFloat("CLASSES_LNG", 0.0f).toString()) }
    var customZones by remember { mutableStateOf(loadCustomZones()) }
    var saveStatus by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(glassCardBg)
            .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = neonAccent)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Safe Zones Configuration",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            IconButton(
                onClick = {
                    customZones = customZones + CustomSafeZone()
                },
                modifier = Modifier
                    .size(32.dp)
                    .background(neonAccent, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Safe Zone",
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Set home, classes, and unlimited custom safe zone coordinates for proximity checks.",
            color = textSecondary,
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text("Home Coordinates", color = textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = homeLatText,
                onValueChange = { homeLatText = it },
                label = { Text("Home Lat", color = textSecondary, fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedBorderColor = neonAccent,
                    unfocusedBorderColor = glassCardBorder
                )
            )
            OutlinedTextField(
                value = homeLngText,
                onValueChange = { homeLngText = it },
                label = { Text("Home Lng", color = textSecondary, fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedBorderColor = neonAccent,
                    unfocusedBorderColor = glassCardBorder
                )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text("Classes / Secondary Coordinates", color = textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = classesLatText,
                onValueChange = { classesLatText = it },
                label = { Text("Classes Lat", color = textSecondary, fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedBorderColor = neonAccent,
                    unfocusedBorderColor = glassCardBorder
                )
            )
            OutlinedTextField(
                value = classesLngText,
                onValueChange = { classesLngText = it },
                label = { Text("Classes Lng", color = textSecondary, fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedBorderColor = neonAccent,
                    unfocusedBorderColor = glassCardBorder
                )
            )
        }

        // Render Dynamic Custom Safe Zones
        customZones.forEachIndexed { index, zone ->
            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = Color(0x15FFFFFF))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (zone.label.isNotBlank()) "Zone: ${zone.label}" else "Custom Safe Zone #${index + 1}",
                    color = textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                IconButton(
                    onClick = {
                        customZones = customZones.filter { it.id != zone.id }
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Zone",
                        tint = Color(0xFFFF3366),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = zone.label,
                onValueChange = { newLabel ->
                    customZones = customZones.map { if (it.id == zone.id) it.copy(label = newLabel) else it }
                },
                label = { Text("Zone Name / Label (e.g. Gym, Office)", color = textSecondary, fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedBorderColor = neonAccent,
                    unfocusedBorderColor = glassCardBorder
                )
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = zone.lat,
                    onValueChange = { newLat ->
                        customZones = customZones.map { if (it.id == zone.id) it.copy(lat = newLat) else it }
                    },
                    label = { Text("Latitude", color = textSecondary, fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary,
                        focusedBorderColor = neonAccent,
                        unfocusedBorderColor = glassCardBorder
                    )
                )
                OutlinedTextField(
                    value = zone.lng,
                    onValueChange = { newLng ->
                        customZones = customZones.map { if (it.id == zone.id) it.copy(lng = newLng) else it }
                    },
                    label = { Text("Longitude", color = textSecondary, fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary,
                        focusedBorderColor = neonAccent,
                        unfocusedBorderColor = glassCardBorder
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                val hLat = homeLatText.toFloatOrNull() ?: 0.0f
                val hLng = homeLngText.toFloatOrNull() ?: 0.0f
                val cLat = classesLatText.toFloatOrNull() ?: 0.0f
                val cLng = classesLngText.toFloatOrNull() ?: 0.0f

                // Serialize custom zones to JSONArray
                val array = org.json.JSONArray()
                customZones.forEach { zone ->
                    val obj = org.json.JSONObject().apply {
                        put("id", zone.id)
                        put("label", zone.label)
                        put("lat", zone.lat)
                        put("lng", zone.lng)
                    }
                    array.put(obj)
                }

                prefs.edit()
                    .putFloat("HOME_LAT", hLat)
                    .putFloat("HOME_LNG", hLng)
                    .putFloat("CLASSES_LAT", cLat)
                    .putFloat("CLASSES_LNG", cLng)
                    .putString("CUSTOM_SAFE_ZONES", array.toString())
                    .apply()

                saveStatus = "✅ Safe Zone Coordinates Saved!"
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = neonAccent)
        ) {
            Text("Save Safe Zone Coordinates", color = Color.White, fontWeight = FontWeight.Bold)
        }

        if (saveStatus.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(saveStatus, color = neonAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
