package com.example.overlay

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import com.example.ui.components.PrahariRobotView
import com.example.ui.components.RobotState
import com.example.ui.components.RobotType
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
    isOwnerMatchedFlow: StateFlow<Boolean> = kotlinx.coroutines.flow.MutableStateFlow(true),
    isCameraScanningFlow: StateFlow<Boolean> = kotlinx.coroutines.flow.MutableStateFlow(false),
    storedEmbeddingsFlow: StateFlow<List<FaceEmbeddingEntity>> = kotlinx.coroutines.flow.MutableStateFlow(emptyList()),
    voiceMfaEnabledFlow: StateFlow<Boolean> = kotlinx.coroutines.flow.MutableStateFlow(false),
    voiceMfaPassphraseFlow: StateFlow<String> = kotlinx.coroutines.flow.MutableStateFlow(""),
    isRobotEnabledFlow: StateFlow<Boolean> = com.example.service.GuardianForegroundService.isRobotEnabled,
    onDismiss: () -> Unit,
    onScanOwner: () -> Unit = {},
    onVerificationSuccess: (FloatArray, android.graphics.Bitmap) -> Unit = { _, _ -> },
    onVerificationFailure: (String) -> Unit = {},
    isActivityMode: Boolean = false
) {
    val isRobotEnabled by isRobotEnabledFlow.collectAsState()
    val notifications by notificationsFlow.collectAsState()
    val batteryPercent by batteryPercentFlow.collectAsState()
    val isCharging by isChargingFlow.collectAsState()

    var currentTime by remember { mutableStateOf("") }
    var currentDate by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val sdfTime = SimpleDateFormat("HH:mm", Locale.getDefault())
        val sdfDate = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
        while (true) {
            val now = Date()
            currentTime = sdfTime.format(now)
            currentDate = sdfDate.format(now)
            delay(1000)
        }
    }

    var isInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isInitialized = true
    }
    val introAlpha by animateFloatAsState(
        targetValue = if (isInitialized) 1f else 0f,
        animationSpec = tween(durationMillis = 800, easing = EaseInOutQuad),
        label = "OverlayIntro"
    )

    // Beautiful slate-to-black gradient background that handles back button and screen touches elegantly
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0F172A), // Deep Slate
                        Color(0xFF030712)  // Cyber Black
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onDismiss()
            }
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Section: Digital Clock, Calendar Date & Battery Indicators
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Text(
                    text = currentTime,
                    color = Color.White,
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = currentDate,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Battery status chip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0x1AFFFFFF))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        contentDescription = "Battery info",
                        tint = if (isCharging) Color(0xFF00FF66) else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$batteryPercent%${if (isCharging) " • Charging" else ""}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Middle Section: Kavach Shield Sentinel Robot and Secure Notification list
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 20.dp)
            ) {
                Spacer(modifier = Modifier.weight(0.2f))
                
                if (isRobotEnabled) {
                    Box(
                        modifier = Modifier
                            .size(130.dp)
                            .clip(CircleShape)
                            .background(Color(0x10FFFFFF))
                            .border(1.5.dp, Color(0xFFFF9900).copy(alpha = 0.4f), CircleShape)
                            .graphicsLayer(alpha = introAlpha),
                        contentAlignment = Alignment.Center
                    ) {
                        PrahariRobotView(
                            state = RobotState.HAPPY,
                            sizeDp = 100,
                            type = RobotType.KAVACH_SENTINEL
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(14.dp))
                    
                    Text(
                        text = "KAVACH SECURITY ACTIVE",
                        color = Color(0xFFFF9900),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    )
                    
                    Text(
                        text = "Tap screen or swipe up to unlock",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                
                Spacer(modifier = Modifier.weight(0.3f))
                
                // Private notification preview list
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SECURED NOTIFICATIONS",
                        color = Color.White.copy(alpha = 0.4f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    
                    Text(
                        text = "BLURRED FOR PRIVACY",
                        color = Color(0xFFFF4D4D),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x25FF4D4D))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                
                if (notifications.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x0AFFFFFF))
                            .border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No private notifications • Guarded",
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(notifications.take(2)) { notification ->
                            NotificationOverlayCard(
                                notification = notification,
                                isOwnerMatched = false, // Always keep private notifications safely blurred on the secure lock screen
                                neonAccent = Color(0xFF2D7FF9),
                                textPrimary = Color.White,
                                textSecondary = Color.White.copy(alpha = 0.7f),
                                glassCardBg = Color(0x15FFFFFF),
                                glassCardBorder = Color(0x1AFFFFFF)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(0.2f))
            }

            // Bottom Section: Slide/Click button to dismiss and reveal native pattern/pin keypad
            Button(
                onClick = { onDismiss() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2D7FF9),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(50.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = "Unlock",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "DISMISS SHIELD TO UNLOCK",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.5.sp
                    )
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
