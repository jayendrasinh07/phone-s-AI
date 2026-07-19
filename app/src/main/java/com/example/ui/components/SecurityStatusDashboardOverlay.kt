package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.PrahariViewModel

@Composable
fun SecurityStatusDashboardOverlay(
    viewModel: PrahariViewModel,
    modifier: Modifier = Modifier
) {
    val securityState by viewModel.simulatedSecurityState.collectAsState()
    val isServiceActive by viewModel.isServiceActive.collectAsState()

    var isMinimized by remember { mutableStateOf(false) }

    // Pulsing/Rotating Animations
    val infiniteTransition = rememberInfiniteTransition(label = "security_status_effects")
    
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val rotateAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotateAngle"
    )

    // Colors & Icons based on state
    val stateColor = when (securityState) {
        "Active" -> Color(0xFF00FF66) // Vibrant Mint Green
        "Locked" -> Color(0xFFFF9900) // Safety Amber
        "Monitoring" -> Color(0xFF2D7FF9) // Cyber Blue
        else -> Color(0xFF8A93A3)
    }

    val stateIcon = when (securityState) {
        "Active" -> Icons.Default.Shield
        "Locked" -> Icons.Default.Lock
        "Monitoring" -> Icons.Default.CenterFocusStrong
        else -> Icons.Default.HelpOutline
    }

    val stateLabel = when (securityState) {
        "Active" -> "SHIELD ACTIVE"
        "Locked" -> "SYSTEM SECURED"
        "Monitoring" -> "LIVE MONITORING"
        else -> "UNKNOWN STATUS"
    }

    val stateDesc = when (securityState) {
        "Active" -> "All protective background engines are fully armed and ready."
        "Locked" -> "Device access is restricted. Verification overlay is on standby."
        "Monitoring" -> "Front lens analyzing face biometrics against owner signature."
        else -> "Engage the security module to activate Prahari systems."
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .border(
                1.dp,
                Brush.horizontalGradient(
                    listOf(stateColor.copy(alpha = 0.4f), Color(0x10FFFFFF))
                ),
                RoundedCornerShape(20.dp)
            )
            .testTag("security_status_dashboard_overlay"),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF0F141C).copy(alpha = 0.95f)
        ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header: Status Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Status Beacon (Real-time animated icon)
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Pulsing outer glow ring
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(stateColor.copy(alpha = pulseAlpha))
                        )

                        // Rotating sonar lines for monitoring state
                        if (securityState == "Monitoring") {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    color = stateColor,
                                    radius = size.width / 2 - 2.dp.toPx(),
                                    style = Stroke(
                                        width = 1.5.dp.toPx(),
                                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                            floatArrayOf(12f, 12f),
                                            rotateAngle
                                        )
                                    )
                                )
                            }
                        }

                        // Static border for non-monitoring
                        if (securityState != "Monitoring") {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .border(1.5.dp, stateColor.copy(alpha = 0.7f), CircleShape)
                            )
                        }

                        Icon(
                            imageVector = stateIcon,
                            contentDescription = stateLabel,
                            tint = stateColor,
                            modifier = Modifier
                                .size(18.dp)
                                .then(
                                    if (securityState == "Monitoring") Modifier.rotate(rotateAngle * 0.1f) else Modifier
                                )
                        )
                    }

                    Column {
                        Text(
                            text = stateLabel,
                            color = stateColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = if (isServiceActive) "Prahari Daemon: ONLINE" else "Prahari Daemon: OFFLINE",
                            color = if (isServiceActive) Color(0xFF00FF66).copy(alpha = 0.8f) else Color(0xFFFF9900).copy(alpha = 0.8f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Expand / Minimize action icon
                IconButton(
                    onClick = { isMinimized = !isMinimized },
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("toggle_overlay_minimize_btn")
                ) {
                    Icon(
                        imageVector = if (isMinimized) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                        contentDescription = if (isMinimized) "Expand Status Panel" else "Minimize Status Panel",
                        tint = Color(0xFF8A93A3)
                    )
                }
            }

            AnimatedVisibility(
                visible = !isMinimized,
                enter = expandVertically(animationSpec = tween(250)) + fadeIn(),
                exit = shrinkVertically(animationSpec = tween(250)) + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stateDesc,
                        color = Color(0xFF8A93A3),
                        fontSize = 12.sp,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Real-Time Simulator selector buttons
                    Text(
                        text = "SIMULATION STATE OVERRIDE",
                        color = Color(0xFF8A93A3).copy(alpha = 0.7f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Active", "Locked", "Monitoring").forEach { state ->
                            val isSelected = securityState == state
                            val selectedColor = when (state) {
                                "Active" -> Color(0xFF00FF66)
                                "Locked" -> Color(0xFFFF9900)
                                "Monitoring" -> Color(0xFF2D7FF9)
                                else -> Color.White
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) selectedColor.copy(alpha = 0.12f) else Color(0x05FFFFFF))
                                    .border(
                                        1.dp,
                                        if (isSelected) selectedColor.copy(alpha = 0.8f) else Color(0x10FFFFFF),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        viewModel.setSecurityState(state)
                                    }
                                    .testTag("simulate_state_${state.lowercase()}_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val icon = when (state) {
                                        "Active" -> Icons.Default.Shield
                                        "Locked" -> Icons.Default.Lock
                                        "Monitoring" -> Icons.Default.CenterFocusStrong
                                        else -> Icons.Default.Help
                                    }

                                    Icon(
                                        imageVector = icon,
                                        contentDescription = state,
                                        tint = if (isSelected) selectedColor else Color(0xFF8A93A3),
                                        modifier = Modifier.size(12.dp)
                                    )

                                    Text(
                                        text = state,
                                        color = if (isSelected) Color.White else Color(0xFF8A93A3),
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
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
