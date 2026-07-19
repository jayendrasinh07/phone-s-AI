package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.NotificationEntity
import com.example.ui.PrahariViewModel
import com.example.ui.components.SecurityStatusDashboardOverlay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.widget.Toast
import android.os.Build
import android.provider.Settings
import android.net.Uri
import android.content.Intent

@Composable
fun DashboardScreen(
    viewModel: PrahariViewModel,
    onNavigateToNotifications: () -> Unit,
    onNavigateToIntruders: () -> Unit,
    onNavigateToBedtime: () -> Unit,
    onNavigateToEnrollment: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val context = LocalContext.current
    val isServiceActive by viewModel.isServiceActive.collectAsState()
    val isGuardArmed by viewModel.isGuardArmed.collectAsState()
    val isRobotEnabled by viewModel.isRobotEnabled.collectAsState()
    val isFaceEnrolled by viewModel.isFaceEnrolled.collectAsState()
    val notifications by viewModel.allNotifications.collectAsState()
    val intruderLogs by viewModel.intruderLogs.collectAsState()

    var showOverlayPermissionDialog by remember { mutableStateOf(false) }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val cameraGranted = results[Manifest.permission.CAMERA] ?: (ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED)
        if (cameraGranted) {
            viewModel.saveGuardArmed(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                showOverlayPermissionDialog = true
            }
        } else {
            Toast.makeText(
                context,
                "Camera permission is required to start the Guardian Service",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val baseBackground = Color(0xFF0B0F17)
    val neonAccent = Color(0xFF2D7FF9) // Electric Blue
    val textPrimary = Color.White
    val textSecondary = Color(0xFF8A93A3)
    val glassCardBg = Color(0x12FFFFFF)
    val glassCardBorder = Color(0x20FFFFFF)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBackground)
    ) {
        // Aesthetic Ambient Glowing Backdrops
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x1F2D7FF9), Color.Transparent),
                    center = Offset(size.width * 0.8f, size.height * 0.15f),
                    radius = size.width * 0.7f
                ),
                center = Offset(size.width * 0.8f, size.height * 0.15f),
                radius = size.width * 0.7f
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x10FF007F), Color.Transparent),
                    center = Offset(size.width * 0.1f, size.height * 0.8f),
                    radius = size.width * 0.6f
                ),
                center = Offset(size.width * 0.1f, size.height * 0.8f),
                radius = size.width * 0.6f
            )

            // High-Tech Dot Grid System
            val gridSpacing = 24.dp.toPx()
            val dotSize = 1.2.dp.toPx()
            for (x in 0..size.width.toInt() step gridSpacing.toInt()) {
                for (y in 0..size.height.toInt() step gridSpacing.toInt()) {
                    drawCircle(
                        color = Color(0x08FFFFFF),
                        radius = dotSize,
                        center = Offset(x.toFloat(), y.toFloat())
                    )
                }
            }
        }

        // Main Scroll Layout
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 24.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header Branding Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "PRAHARI",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            letterSpacing = 2.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "Your Personal AI Guardian System",
                            fontSize = 11.sp,
                            color = textSecondary
                        )
                    }

                    // Face Enrollment Status Quick Ring
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(glassCardBg)
                            .border(
                                1.dp,
                                if (isFaceEnrolled) Color(0xFF00FF66) else Color(0xFFFF9900),
                                CircleShape
                            )
                            .clickable { onNavigateToEnrollment() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFaceEnrolled) Icons.Default.VerifiedUser else Icons.Default.Face,
                            contentDescription = "Enroll",
                            tint = if (isFaceEnrolled) Color(0xFF00FF66) else Color(0xFFFF9900),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Real-Time Security Status Dashboard Overlay
            item {
                SecurityStatusDashboardOverlay(viewModel = viewModel)
            }

            // Core Guardian Shield Active Toggle Card
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Card 1: Prahari Screen Lock Guard
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(glassCardBg)
                            .border(1.dp, glassCardBorder, RoundedCornerShape(24.dp))
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (isGuardArmed) Color(0x1F00FF66) else Color(0x15FFFFFF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isGuardArmed) Icons.Default.Shield else Icons.Default.ShieldMoon,
                                        contentDescription = "Shield Active",
                                        tint = if (isGuardArmed) Color(0xFF00FF66) else textSecondary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = if (isGuardArmed) "Prahari Lock Guard" else "Guard is Disarmed",
                                        color = textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = if (isGuardArmed) "Monitoring lock screen & privacy" else "Tap right to engage main lock shield",
                                        color = textSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                            }

                            Switch(
                                checked = isGuardArmed,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        val hasCamera = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        
                                        val hasNotification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) == PackageManager.PERMISSION_GRANTED
                                        } else {
                                            true
                                        }

                                        if (hasCamera && hasNotification) {
                                            viewModel.saveGuardArmed(true)
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                                                showOverlayPermissionDialog = true
                                            }
                                        } else {
                                            val list = mutableListOf(Manifest.permission.CAMERA)
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotification) {
                                                list.add(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                            permissionsLauncher.launch(list.toTypedArray())
                                        }
                                    } else {
                                        viewModel.saveGuardArmed(false)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = neonAccent,
                                    uncheckedThumbColor = textSecondary,
                                    uncheckedTrackColor = Color(0x20FFFFFF)
                                )
                            )
                        }
                    }

                    // Card 2: Floating Assistant Robot
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(glassCardBg)
                            .border(1.dp, glassCardBorder, RoundedCornerShape(24.dp))
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (isRobotEnabled) Color(0x1F2D7FF9) else Color(0x15FFFFFF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Android,
                                        contentDescription = "Robot Assistant",
                                        tint = if (isRobotEnabled) Color(0xFF2D7FF9) else textSecondary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = "AI Prahari Robot Assistant",
                                        color = textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = if (isRobotEnabled) "Floating Robot is active on your screen" else "Enable to see Floating Robot everywhere",
                                        color = textSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                            }

                            Switch(
                                checked = isRobotEnabled,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        viewModel.saveRobotEnabled(true)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                                            showOverlayPermissionDialog = true
                                        }
                                    } else {
                                        viewModel.saveRobotEnabled(false)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = neonAccent,
                                    uncheckedThumbColor = textSecondary,
                                    uncheckedTrackColor = Color(0x20FFFFFF)
                                )
                            )
                        }
                    }
                }
            }

            // Grid Stats Section (Two-Columns for key indices)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    StatCard(
                        title = "Notifications Today",
                        value = "${notifications.size}",
                        icon = Icons.Default.Notifications,
                        color = neonAccent,
                        onClick = onNavigateToNotifications,
                        modifier = Modifier.weight(1f),
                        glassCardBg = glassCardBg,
                        glassCardBorder = glassCardBorder
                    )

                    StatCard(
                        title = "Intruder Warnings",
                        value = "${intruderLogs.size}",
                        icon = Icons.Default.Warning,
                        color = Color(0xFFFF3366),
                        onClick = onNavigateToIntruders,
                        modifier = Modifier.weight(1f),
                        glassCardBg = glassCardBg,
                        glassCardBorder = glassCardBorder
                    )
                }
            }

            // Quick Actions Hub
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(glassCardBg)
                        .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Guardian Sub-Systems",
                        color = textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    ListItemRow(
                        title = "Bedtime Speech Reminders",
                        description = "Configure scheduled voice alerts",
                        icon = Icons.Default.Bedtime,
                        onClick = onNavigateToBedtime,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        neonAccent = neonAccent
                    )

                    Divider(color = Color(0x10FFFFFF), modifier = Modifier.padding(vertical = 4.dp))

                    ListItemRow(
                        title = "Face Privacy Shield",
                        description = "Enroll owner biometric templates",
                        icon = Icons.Default.Face,
                        onClick = onNavigateToEnrollment,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        neonAccent = neonAccent
                    )

                    Divider(color = Color(0x10FFFFFF), modifier = Modifier.padding(vertical = 4.dp))

                    ListItemRow(
                        title = "Guardian Settings",
                        description = "Configure thresholds & alerts",
                        icon = Icons.Default.Settings,
                        onClick = onNavigateToSettings,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        neonAccent = neonAccent
                    )
                }
            }

            // Real-Time Simulator Testing Hub (CRITICAL FOR LIVE EXECUTIONS!)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(glassCardBg)
                        .border(1.dp, Color(0x302D7FF9), RoundedCornerShape(20.dp)) // Electric blue thin border for notice
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Duo,
                            contentDescription = "Simulate",
                            tint = neonAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Interactive Simulation Hub",
                            color = textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Text(
                        text = "Because background listener access requires custom permissions inside system settings, use these live simulator commands to preview the Prahari shield in real-time.",
                        color = textSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                                    showOverlayPermissionDialog = true
                                } else {
                                    viewModel.previewOverlay()
                                    Toast.makeText(context, "Lockscreen Shield Loaded. Swipe down or verify owner to dismiss.", Toast.LENGTH_LONG).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = neonAccent.copy(alpha = 0.25f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1.2f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                        ) {
                            Text("Preview Shield 🛡️", color = textPrimary, fontSize = 10.sp, maxLines = 1)
                        }

                        Button(
                            onClick = {
                                viewModel.simulateNotification(
                                    packageName = "com.whatsapp",
                                    sender = "Mom",
                                    text = "Are you home yet? Bring milk.",
                                    isPrivate = true
                                )
                                Toast.makeText(context, "Simulated WhatsApp notification logged!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0x2000FF66)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                        ) {
                            Text("Sim WA", color = textPrimary, fontSize = 10.sp, maxLines = 1)
                        }

                        Button(
                            onClick = {
                                viewModel.simulateIntruder()
                                Toast.makeText(context, "Simulated intruder log captured!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0x1FFF3366)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                        ) {
                            Text("Sim Intruder", color = textPrimary, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }

            // Recent Logs quick preview list
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Notification Logs",
                        color = textSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "See All",
                        color = neonAccent,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clickable { onNavigateToNotifications() }
                            .padding(4.dp)
                    )
                }
            }

            if (notifications.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glassCardBg)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No notification entries found.\nTap 'Sim WhatsApp' above to instantly generate.",
                            color = textSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(notifications.take(3)) { notification ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glassCardBg)
                            .border(1.dp, glassCardBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (notification.isPrivate) Color(0x25FF0033) else Color(0x10FFFFFF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (notification.isPrivate) Icons.Default.PrivacyTip else Icons.Default.ChatBubbleOutline,
                                contentDescription = "type",
                                tint = if (notification.isPrivate) Color(0xFFFF3366) else neonAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = notification.sender,
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = notification.text,
                                color = textSecondary,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (showOverlayPermissionDialog) {
            AlertDialog(
                onDismissRequest = { showOverlayPermissionDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Warning",
                            tint = Color(0xFFFF4D4D)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Overlay Permission Required", color = Color.White)
                    }
                },
                text = {
                    Text(
                        text = "Lockscreen par real notification aur security shields dikhane ke liye 'Display Over Other Apps' (Overlay) permission zaroori hai. Please settings me jaakar isey enable karein.",
                        color = textSecondary
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showOverlayPermissionDialog = false
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            }
                        }
                    ) {
                        Text("Enable", color = neonAccent, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showOverlayPermissionDialog = false }) {
                        Text("Cancel", color = textSecondary)
                    }
                },
                containerColor = Color(0xFF131924)
            )
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glassCardBg: Color,
    glassCardBorder: Color
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(glassCardBg)
            .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = color,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = value,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = title,
                fontSize = 11.sp,
                color = Color(0xFF8A93A3)
            )
        }
    }
}

@Composable
fun ListItemRow(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    textPrimary: Color,
    textSecondary: Color,
    neonAccent: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = neonAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = description,
                    color = textSecondary,
                    fontSize = 11.sp
                )
            }
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = textSecondary,
            modifier = Modifier.size(16.dp)
        )
    }
}
