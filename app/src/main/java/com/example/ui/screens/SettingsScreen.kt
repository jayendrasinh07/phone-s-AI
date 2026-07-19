package com.example.ui.screens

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

    val baseBackground = Color(0xFF0B0F17)
    val neonAccent = Color(0xFF2D7FF9)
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

                // Render Logs in a static column to avoid nested verticalScroll conflicts
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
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
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Show top 15 log entries to keep it light
                            debugLogs.take(15).forEach { logLine ->
                                Text(
                                    text = logLine,
                                    color = if (logLine.contains("failed") || logLine.contains("critical", ignoreCase = true) || logLine.contains("🚨") || logLine.contains("DISCONNECTED")) {
                                        Color(0xFFFF5E5E)
                                    } else if (logLine.contains("CONNECTED") || logLine.contains("success")) {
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
