package com.example.overlay

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.NotificationEntity
import com.example.data.db.FaceEmbeddingEntity
import com.example.face.CameraFaceVerificationComponent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LockScreenOverlayContent(
    notificationsFlow: StateFlow<List<NotificationEntity>>,
    batteryPercentFlow: StateFlow<Int>,
    isChargingFlow: StateFlow<Boolean>,
    isOwnerMatchedFlow: StateFlow<Boolean>,
    isCameraScanningFlow: StateFlow<Boolean>,
    storedEmbeddingsFlow: StateFlow<List<FaceEmbeddingEntity>>,
    voiceMfaEnabledFlow: StateFlow<Boolean>,
    voiceMfaPassphraseFlow: StateFlow<String>,
    onDismiss: () -> Unit,
    onScanOwner: () -> Unit,
    onVerificationSuccess: (FloatArray, android.graphics.Bitmap) -> Unit,
    onVerificationFailure: (String) -> Unit,
    isActivityMode: Boolean = false
) {
    val notifications by notificationsFlow.collectAsState()
    val batteryPercent by batteryPercentFlow.collectAsState()
    val isCharging by isChargingFlow.collectAsState()
    val isOwnerMatched by isOwnerMatchedFlow.collectAsState()
    val isCameraScanning by isCameraScanningFlow.collectAsState()
    val storedEmbeddings by storedEmbeddingsFlow.collectAsState()
    val isVoiceMfaEnabled by voiceMfaEnabledFlow.collectAsState()
    val voiceMfaPassphrase by voiceMfaPassphraseFlow.collectAsState()

    var currentTime by remember { mutableStateFlowOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = System.currentTimeMillis()
            delay(1000)
        }
    }

    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val amPmFormat = remember { SimpleDateFormat("a", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()) }

    val formattedTime = timeFormat.format(Date(currentTime))
    val formattedAmPm = amPmFormat.format(Date(currentTime))
    val formattedDate = dateFormat.format(Date(currentTime))

    // Intro Animation states for smooth mask/wallpaper initialization cross-fade
    var isInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isInitialized = true
    }
    val introAlpha by animateFloatAsState(
        targetValue = if (isInitialized) 1f else 0f,
        animationSpec = tween(durationMillis = 800, easing = EaseInOutQuad),
        label = "OverlayIntro"
    )

    // Theme Colors
    val baseBackground = Color(0xFF0B0F17)
    val neonAccent = Color(0xFF2D7FF9) // Electric Blue
    val textPrimary = Color.White
    val textSecondary = Color(0xFF8A93A3)
    val glassCardBg = Color(0x15FFFFFF)
    val glassCardBorder = Color(0x20FFFFFF)

    val context = LocalContext.current
    val wallpaperBitmap = remember {
        try {
            val wallpaperManager = android.app.WallpaperManager.getInstance(context)
            val drawable = wallpaperManager.drawable
            if (drawable != null) {
                val width = drawable.intrinsicWidth.coerceAtLeast(1)
                val height = drawable.intrinsicHeight.coerceAtLeast(1)
                val bmp = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                drawable.setBounds(0, 0, width, height)
                drawable.draw(canvas)
                bmp.asImageBitmap()
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBackground) // Secure solid fallback
    ) {
        // Wallpaper Background layer
        if (wallpaperBitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = wallpaperBitmap,
                contentDescription = "Wallpaper Background",
                modifier = Modifier
                    .fillMaxSize()
                    .blur(25.dp)
                    .graphicsLayer(alpha = introAlpha),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
            // Premium Cyber slate tint overlay - darker tint for crisp text legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCD05080E)) // Solid opaque-feeling premium slate dimming
                    .graphicsLayer(alpha = introAlpha)
            )
        } else {
            // Opaque futuristic slate gradient so nothing under the lock screen can leak
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF05080E),
                                Color(0xFF0E1320),
                                Color(0xFF05080E)
                            )
                        )
                    )
                    .graphicsLayer(alpha = introAlpha)
            )
        }

        // --- VISUAL DEBUG STATUS BAR OVERLAY ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = if (isActivityMode) {
                            listOf(Color(0xFF00FF66), Color(0xFF00B2FE)) // Neon Green to Electric Blue for Activity mode
                        } else {
                            listOf(Color(0xFFFF9100), Color(0xFFFF3D00)) // Warning Amber to Red for WindowManager overlay mode
                        }
                    )
                )
                .align(Alignment.TopCenter)
                .graphicsLayer(alpha = introAlpha),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "🛡️ PRAHARI DRAWING CONTEXT OK",
                    color = Color.Black,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "MODE: ${if (isActivityMode) "SECURE_ACTIVITY" else "WINDOW_MANAGER"} | RENDERING: TRUE",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        // Futuristic Glowing Canvas Details
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(alpha = introAlpha)
        ) {
            // Draw custom radial ambient glow blobs
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x1F2D7FF9), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.15f),
                    radius = size.width * 0.6f
                ),
                center = Offset(size.width * 0.2f, size.height * 0.15f),
                radius = size.width * 0.6f
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x10FF007F), Color.Transparent), // Magenta secondary glow
                    center = Offset(size.width * 0.8f, size.height * 0.7f),
                    radius = size.width * 0.5f
                ),
                center = Offset(size.width * 0.8f, size.height * 0.7f),
                radius = size.width * 0.5f
            )

            // Draw a high-tech dot-grid overlay pattern
            val gridSpacing = 24.dp.toPx()
            val dotSize = 1.5.dp.toPx()
            for (x in 0..size.width.toInt() step gridSpacing.toInt()) {
                for (y in 0..size.height.toInt() step gridSpacing.toInt()) {
                    drawCircle(
                        color = Color(0x0AFFFFFF),
                        radius = dotSize,
                        center = Offset(x.toFloat(), y.toFloat())
                    )
                }
            }
        }

        // Main Screen Scaffold layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .graphicsLayer(alpha = introAlpha),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // Upper Header (Battery indicator & Close Overlay shortcut)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Battery Indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(glassCardBg)
                        .border(1.dp, glassCardBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        contentDescription = "Battery Status",
                        tint = if (isCharging) Color(0xFF00FF66) else neonAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$batteryPercent%",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    )
                }

                // Unlock/Dismiss Keyguard Button
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(glassCardBg)
                        .border(1.dp, glassCardBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss Shield Overlay",
                        tint = textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            // Oversized Modern Digital Clock
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formattedTime,
                        fontSize = 72.sp,
                        fontWeight = FontWeight.Light,
                        color = textPrimary,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = (-2).sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = formattedAmPm,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = neonAccent,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = textSecondary,
                        fontWeight = FontWeight.Normal
                    )
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            // Central Face Guardian Status Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(glassCardBg)
                    .border(1.dp, glassCardBorder, RoundedCornerShape(24.dp))
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val statusIcon = when {
                        isCameraScanning -> Icons.Default.CenterFocusWeak
                        isOwnerMatched -> Icons.Default.LockOpen
                        else -> Icons.Default.Lock
                    }
                    val statusColor = when {
                        isCameraScanning -> Color(0xFFFF9900)
                        isOwnerMatched -> Color(0xFF00FF66)
                        else -> neonAccent
                    }
                    val statusTitle = when {
                        isCameraScanning -> "Scanning Face..."
                        isOwnerMatched -> "Shield Unlocked (Owner Confirmed)"
                        else -> "Notification Shield Active"
                    }
                    val statusSub = when {
                        isCameraScanning -> "Front FacePrivacyGuard camera processing..."
                        isOwnerMatched -> "Tap any message to view or use shortcut."
                        else -> "Confirming owner face is required to reveal contents."
                    }

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.15f))
                            .border(1.dp, statusColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = "Guardian Status",
                            tint = statusColor,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = statusSub,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = textSecondary,
                            textAlign = TextAlign.Center
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Crossfade(
                        targetState = isCameraScanning,
                        animationSpec = tween(durationMillis = 600, easing = EaseInOutQuad),
                        label = "CameraActivationCrossfade"
                    ) { scanning ->
                        if (!isOwnerMatched && !scanning) {
                            Button(
                                onClick = onScanOwner,
                                colors = ButtonDefaults.buttonColors(containerColor = neonAccent),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Face, contentDescription = "Scan")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Scan Face to Authorize")
                            }
                        } else if (scanning) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                CameraFaceVerificationComponent(
                                    isEnrollmentMode = false,
                                    storedEmbeddings = storedEmbeddings,
                                    confidenceThreshold = 0.75f,
                                    isVoiceMfaEnabled = isVoiceMfaEnabled,
                                    requiredVoicePassphrase = voiceMfaPassphrase,
                                    onSuccess = { embedding, bitmap ->
                                        onVerificationSuccess(embedding, bitmap)
                                    },
                                    onFailure = { photoPath ->
                                        onVerificationFailure(photoPath)
                                    },
                                    onCancel = {
                                        // Cancel scanning (handled by resetting state)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Notifications Area Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Notification Shield Logs",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = "${notifications.size} unread",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = neonAccent,
                        fontFamily = FontFamily.Monospace
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Real-time List of Notifications
            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.NotificationsNone,
                            contentDescription = "No notifications",
                            tint = textSecondary.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No unread alerts",
                            color = textSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(notifications.take(8)) { notification ->
                        NotificationOverlayCard(
                            notification = notification,
                            isOwnerMatched = isOwnerMatched,
                            neonAccent = neonAccent,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            glassCardBg = glassCardBg,
                            glassCardBorder = glassCardBorder
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationOverlayCard(
    notification: NotificationEntity,
    isOwnerMatched: Boolean,
    neonAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    glassCardBg: Color,
    glassCardBorder: Color
) {
    val shouldBlur = notification.isPrivate && !isOwnerMatched

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(glassCardBg)
            .border(1.dp, glassCardBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // App Source Icon Identifier
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (notification.isPrivate) Color(0x30E02424) else Color(0x15FFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when {
                    notification.isPrivate -> Icons.Default.PrivacyTip
                    notification.isImportant -> Icons.Default.Star
                    else -> Icons.Default.Notifications
                },
                contentDescription = "Type Icon",
                tint = when {
                    notification.isPrivate -> Color(0xFFFF4D4D)
                    notification.isImportant -> Color(0xFFFFD700)
                    else -> neonAccent
                },
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        // Notification Sender / Metadata Details
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (shouldBlur) "🔒 WhatsApp Secure Msg" else notification.sender,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                val format = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                Text(
                    text = format.format(Date(notification.timestamp)),
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = textSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (shouldBlur) "Contents blurred. Verify owner face to show." else notification.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (shouldBlur) textSecondary.copy(alpha = 0.5f) else textSecondary,
                    fontFamily = if (shouldBlur) FontFamily.Monospace else FontFamily.Default
                ),
                modifier = if (shouldBlur) Modifier.blur(4.dp) else Modifier
            )
        }
    }
}

// Utility mutableStateFlowOf for Compose tracking
fun <T> mutableStateFlowOf(value: T): MutableState<T> = mutableStateOf(value)
