package com.example.ui.components

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class RobotState {
    HAPPY,     // Secure, operational, smiling
    ALERT,     // Face verification running, scanning
    WARNING,   // Intruder detected, warning flashing
    SLEEPING,  // Protection disabled, eyes closed
    TALKING    // Currently speaking or responding
}

enum class RobotType {
    PRAHARI_AI,      // Friendly smart AI chat assistant (Type 1)
    KAVACH_SENTINEL  // Bold robust security guard/sentinel (Type 2)
}

@Composable
fun PrahariRobotView(
    state: RobotState,
    modifier: Modifier = Modifier,
    sizeDp: Int = 110,
    type: RobotType = RobotType.PRAHARI_AI
) {
    val infiniteTransition = rememberInfiniteTransition(label = "robot_anim")

    // Gentle floating/bobbing animation
    val bobbingOffset by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bobbingOffset"
    )

    // Pulsing shadow size under the robot
    val shadowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shadowAlpha"
    )
    val shadowScale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shadowScale"
    )

    // Glowing lights pulse
    val lightPulse by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = EaseInOutQuad),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lightPulse"
    )

    // Eyes blink animation timer
    var isEyeBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(key1 = state) {
        if (state != RobotState.SLEEPING) {
            while (true) {
                kotlinx.coroutines.delay(4000)
                isEyeBlinking = true
                kotlinx.coroutines.delay(150)
                isEyeBlinking = false
            }
        }
    }

    // Horizontal scanning laser bar for the ALERT state
    val laserOffsetPercent by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 100f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laserOffsetPercent"
    )

    val context = LocalContext.current
    val customThemeColorHex = remember(state) {
        val sharedPrefs = context.getSharedPreferences("prahari_prefs", Context.MODE_PRIVATE)
        sharedPrefs.getString("robot_theme_color", "#2D7FF9") ?: "#2D7FF9"
    }
    val customThemeColor = remember(customThemeColorHex) {
        try {
            Color(android.graphics.Color.parseColor(customThemeColorHex))
        } catch (e: Exception) {
            Color(0xFF2D7FF9)
        }
    }

    // Map state to colors uniquely for each robot style
    val primaryColor = if (type == RobotType.KAVACH_SENTINEL) {
        when (state) {
            RobotState.HAPPY -> Color(0xFFFF9900)    // Defensive Amber / Gold
            RobotState.ALERT -> Color(0xFF00FF99)    // Scanner Emerald Green
            RobotState.WARNING -> Color(0xFFFF2255)  // Red Alarm
            RobotState.SLEEPING -> Color(0xFF6C7A89) // Sleepy Steel Blue
            RobotState.TALKING -> Color(0xFFFFB300)  // Golden talking voice glow
        }
    } else {
        when (state) {
            RobotState.HAPPY -> customThemeColor     // AI Customizable Blue/Cyan
            RobotState.ALERT -> Color(0xFF00FF66)    // Tech scanning green
            RobotState.WARNING -> Color(0xFFFF3366)  // Red alert
            RobotState.SLEEPING -> Color(0xFFFFB300) // Sleepy amber
            RobotState.TALKING -> customThemeColor   // Speaking/Thinking state
        }
    }

    val glowColor = primaryColor.copy(alpha = 0.35f)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Floating Robot body
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .offset(y = bobbingOffset.dp),
            contentAlignment = Alignment.Center
        ) {
            // Background Ambient Glow behind the robot
            Box(
                modifier = Modifier
                    .size((sizeDp * 0.8).dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(glowColor, Color.Transparent)))
                    .blur(16.dp)
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val centerX = w * 0.5f

                if (type == RobotType.KAVACH_SENTINEL) {
                    // ==========================================
                    // --- STYLE 2: KAVACH SENTINEL (Shield Robot) ---
                    // ==========================================

                    // 1. TACTICAL SIDE WING-LIKE DIAGONAL HORNS / ANTENNAS
                    // Left Horn
                    val leftHornPath = Path().apply {
                        moveTo(w * 0.26f, h * 0.35f)
                        lineTo(w * 0.12f, h * 0.12f)
                        lineTo(w * 0.32f, h * 0.22f)
                        close()
                    }
                    drawPath(leftHornPath, color = Color(0xFF4A5568))
                    drawCircle(
                        color = primaryColor.copy(alpha = lightPulse),
                        radius = w * 0.04f,
                        center = Offset(w * 0.12f, h * 0.12f)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.02f,
                        center = Offset(w * 0.12f, h * 0.12f)
                    )

                    // Right Horn
                    val rightHornPath = Path().apply {
                        moveTo(w * 0.74f, h * 0.35f)
                        lineTo(w * 0.88f, h * 0.12f)
                        lineTo(w * 0.68f, h * 0.22f)
                        close()
                    }
                    drawPath(rightHornPath, color = Color(0xFF4A5568))
                    drawCircle(
                        color = primaryColor.copy(alpha = lightPulse),
                        radius = w * 0.04f,
                        center = Offset(w * 0.88f, h * 0.12f)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.02f,
                        center = Offset(w * 0.88f, h * 0.12f)
                    )

                    // 2. SIDE TACTICAL ARMOR PODS (Block Ears)
                    val earWidth = w * 0.11f
                    val earHeight = h * 0.24f
                    val earY = h * 0.44f

                    // Left Block Ear
                    drawRoundRect(
                        color = Color(0xFF141A24),
                        topLeft = Offset(w * 0.04f, earY),
                        size = Size(earWidth, earHeight),
                        cornerRadius = CornerRadius(w * 0.02f)
                    )
                    drawRect(
                        color = primaryColor,
                        topLeft = Offset(w * 0.04f + (earWidth * 0.3f), earY + (earHeight * 0.35f)),
                        size = Size(earWidth * 0.4f, earHeight * 0.3f)
                    )

                    // Right Block Ear
                    drawRoundRect(
                        color = Color(0xFF141A24),
                        topLeft = Offset(w * 0.85f, earY),
                        size = Size(earWidth, earHeight),
                        cornerRadius = CornerRadius(w * 0.02f)
                    )
                    drawRect(
                        color = primaryColor,
                        topLeft = Offset(w * 0.85f + (earWidth * 0.3f), earY + (earHeight * 0.35f)),
                        size = Size(earWidth * 0.4f, earHeight * 0.3f)
                    )

                    // 3. MAIN ROBOT HEAD (Sharp hexagonal shield-like armor)
                    val headPath = Path().apply {
                        moveTo(centerX, h * 0.20f)           // Top Tip
                        lineTo(w * 0.83f, h * 0.32f)         // Top-Right Shoulder
                        lineTo(w * 0.83f, h * 0.70f)         // Bottom-Right Corner
                        lineTo(centerX, h * 0.88f)           // Bottom Tip (Shield edge)
                        lineTo(w * 0.17f, h * 0.70f)         // Bottom-Left Corner
                        lineTo(w * 0.17f, h * 0.32f)         // Top-Left Shoulder
                        close()
                    }
                    
                    // Draw outer metallic collar under shield head
                    val neckPath = Path().apply {
                        moveTo(w * 0.35f, h * 0.80f)
                        lineTo(w * 0.65f, h * 0.80f)
                        lineTo(w * 0.72f, h * 0.90f)
                        lineTo(w * 0.28f, h * 0.90f)
                        close()
                    }
                    drawPath(neckPath, color = Color(0xFF1E293B))

                    // Draw head plate
                    drawPath(headPath, color = Color(0xFF0F172A))
                    drawPath(
                        path = headPath,
                        color = primaryColor,
                        style = Stroke(width = w * 0.032f)
                    )

                    // 4. INNER VISOR SCREEN (Angled visor glass)
                    val visorPath = Path().apply {
                        moveTo(centerX, h * 0.34f)
                        lineTo(w * 0.74f, h * 0.42f)
                        lineTo(w * 0.74f, h * 0.62f)
                        lineTo(centerX, h * 0.72f)
                        lineTo(w * 0.26f, h * 0.62f)
                        lineTo(w * 0.26f, h * 0.42f)
                        close()
                    }
                    drawPath(visorPath, color = Color(0xFF020617))

                    // 5. SECURITY DIGITS & VISOR EYE EXPRESSIONS
                    val eyeY = h * 0.52f
                    val leftEyeX = w * 0.38f
                    val rightEyeX = w * 0.62f
                    val eyeRadius = w * 0.042f

                    if (isEyeBlinking && state != RobotState.SLEEPING) {
                        drawLine(
                            color = primaryColor,
                            start = Offset(leftEyeX - eyeRadius, eyeY),
                            end = Offset(leftEyeX + eyeRadius, eyeY),
                            strokeWidth = w * 0.02f
                        )
                        drawLine(
                            color = primaryColor,
                            start = Offset(rightEyeX - eyeRadius, eyeY),
                            end = Offset(rightEyeX + eyeRadius, eyeY),
                            strokeWidth = w * 0.02f
                        )
                    } else {
                        when (state) {
                            RobotState.HAPPY -> {
                                // Confident sharp sentinel scan eyes
                                drawLine(
                                    color = primaryColor,
                                    start = Offset(leftEyeX - eyeRadius, eyeY - (eyeRadius * 0.4f)),
                                    end = Offset(leftEyeX + eyeRadius * 0.4f, eyeY),
                                    strokeWidth = w * 0.026f
                                )
                                drawLine(
                                    color = primaryColor,
                                    start = Offset(leftEyeX + eyeRadius * 0.4f, eyeY),
                                    end = Offset(leftEyeX - eyeRadius * 0.8f, eyeY + (eyeRadius * 0.5f)),
                                    strokeWidth = w * 0.026f
                                )

                                drawLine(
                                    color = primaryColor,
                                    start = Offset(rightEyeX + eyeRadius, eyeY - (eyeRadius * 0.4f)),
                                    end = Offset(rightEyeX - eyeRadius * 0.4f, eyeY),
                                    strokeWidth = w * 0.026f
                                )
                                drawLine(
                                    color = primaryColor,
                                    start = Offset(rightEyeX - eyeRadius * 0.4f, eyeY),
                                    end = Offset(rightEyeX + eyeRadius * 0.8f, eyeY + (eyeRadius * 0.5f)),
                                    strokeWidth = w * 0.026f
                                )
                            }
                            RobotState.SLEEPING -> {
                                // Closed angular defensive locks (downwards flat paths)
                                drawLine(
                                    color = primaryColor.copy(alpha = 0.55f),
                                    start = Offset(leftEyeX - eyeRadius, eyeY - eyeRadius * 0.1f),
                                    end = Offset(leftEyeX + eyeRadius, eyeY + eyeRadius * 0.2f),
                                    strokeWidth = w * 0.022f
                                )
                                drawLine(
                                    color = primaryColor.copy(alpha = 0.55f),
                                    start = Offset(rightEyeX - eyeRadius, eyeY + eyeRadius * 0.2f),
                                    end = Offset(rightEyeX + eyeRadius, eyeY - eyeRadius * 0.1f),
                                    strokeWidth = w * 0.022f
                                )
                            }
                            RobotState.ALERT -> {
                                // Dynamic targeting crosshair inside visor
                                drawCircle(
                                    color = primaryColor,
                                    radius = eyeRadius * 1.5f,
                                    center = Offset(centerX, eyeY),
                                    style = Stroke(width = w * 0.012f)
                                )
                                drawLine(
                                    color = primaryColor.copy(alpha = 0.5f),
                                    start = Offset(centerX - eyeRadius * 2.5f, eyeY),
                                    end = Offset(centerX + eyeRadius * 2.5f, eyeY),
                                    strokeWidth = w * 0.008f
                                )
                                drawCircle(
                                    color = primaryColor,
                                    radius = eyeRadius * 0.45f,
                                    center = Offset(centerX + (laserOffsetPercent - 50) / 100f * (eyeRadius * 1.6f), eyeY)
                                )
                            }
                            RobotState.WARNING -> {
                                // Alarmed bold red hazards (diamond eyes)
                                val pLeft = Path().apply {
                                    moveTo(leftEyeX, eyeY - eyeRadius * 1.1f)
                                    lineTo(leftEyeX + eyeRadius * 1.1f, eyeY)
                                    lineTo(leftEyeX, eyeY + eyeRadius * 1.1f)
                                    lineTo(leftEyeX - eyeRadius * 1.1f, eyeY)
                                    close()
                                }
                                val pRight = Path().apply {
                                    moveTo(rightEyeX, eyeY - eyeRadius * 1.1f)
                                    lineTo(rightEyeX + eyeRadius * 1.1f, eyeY)
                                    lineTo(rightEyeX, eyeY + eyeRadius * 1.1f)
                                    lineTo(rightEyeX - eyeRadius * 1.1f, eyeY)
                                    close()
                                }
                                drawPath(pLeft, color = primaryColor)
                                drawPath(pRight, color = primaryColor)

                                // Hazard screen flash
                                val flashTimer = (lightPulse * 15).toInt()
                                if (flashTimer % 2 == 0) {
                                    drawPath(visorPath, color = Color(0x2AEE3B5F))
                                }
                            }
                            RobotState.TALKING -> {
                                // Solid defensive glowing nodes with a dynamic speaker bar
                                drawCircle(color = primaryColor, radius = eyeRadius * 0.8f, center = Offset(leftEyeX, eyeY))
                                drawCircle(color = primaryColor, radius = eyeRadius * 0.8f, center = Offset(rightEyeX, eyeY))

                                val speakerWidth = (lightPulse * (w * 0.15f))
                                drawLine(
                                    color = primaryColor,
                                    start = Offset(centerX - w * 0.11f, h * 0.64f),
                                    end = Offset(centerX + w * 0.11f, h * 0.64f),
                                    strokeWidth = w * 0.016f
                                )
                                drawLine(
                                    color = Color.White,
                                    start = Offset(centerX - speakerWidth, h * 0.64f),
                                    end = Offset(centerX + speakerWidth, h * 0.64f),
                                    strokeWidth = w * 0.010f
                                )
                            }
                        }
                    }
                } else {
                    // ==========================================
                    // --- STYLE 1: PRAHARI AI (Friendly Capsule Robot) ---
                    // ==========================================

                    // 1. Sleek Central Antenna & Beacon Light
                    val antennaTopY = h * 0.12f
                    val antennaBaseY = h * 0.28f

                    // Draw antenna rod
                    drawLine(
                        color = Color(0xFF4F5B73),
                        start = Offset(centerX, antennaBaseY),
                        end = Offset(centerX, antennaTopY),
                        strokeWidth = w * 0.04f
                    )

                    // Draw glowing beacon bulb
                    drawCircle(
                        color = primaryColor.copy(alpha = lightPulse),
                        radius = w * 0.06f,
                        center = Offset(centerX, antennaTopY)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.03f,
                        center = Offset(centerX, antennaTopY)
                    )

                    // 2. Smooth Cybernetic Side Ear Pods
                    val earWidth = w * 0.12f
                    val earHeight = h * 0.25f
                    val earY = h * 0.42f

                    // Left Ear Pod
                    drawRoundRect(
                        color = Color(0xFF1B2330),
                        topLeft = Offset(w * 0.05f, earY),
                        size = Size(earWidth, earHeight),
                        cornerRadius = CornerRadius(w * 0.04f)
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(w * 0.05f + (earWidth * 0.25f), earY + (earHeight * 0.3f)),
                        size = Size(earWidth * 0.5f, earHeight * 0.4f),
                        cornerRadius = CornerRadius(w * 0.02f)
                    )

                    // Right Ear Pod
                    drawRoundRect(
                        color = Color(0xFF1B2330),
                        topLeft = Offset(w * 0.83f, earY),
                        size = Size(earWidth, earHeight),
                        cornerRadius = CornerRadius(w * 0.04f)
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(w * 0.83f + (earWidth * 0.25f), earY + (earHeight * 0.3f)),
                        size = Size(earWidth * 0.5f, earHeight * 0.4f),
                        cornerRadius = CornerRadius(w * 0.02f)
                    )

                    // 3. Main Oval helmet structure
                    val headX = w * 0.15f
                    val headY = h * 0.26f
                    val headW = w * 0.7f
                    val headH = h * 0.56f

                    // Neck collar
                    val neckPath = Path().apply {
                        moveTo(w * 0.4f, h * 0.8f)
                        lineTo(w * 0.6f, h * 0.8f)
                        lineTo(w * 0.7f, h * 0.9f)
                        lineTo(w * 0.3f, h * 0.9f)
                        close()
                    }
                    drawPath(neckPath, color = Color(0xFF263244))

                    // Draw main helmet
                    drawRoundRect(
                        color = Color(0xFF0F141C),
                        topLeft = Offset(headX, headY),
                        size = Size(headW, headH),
                        cornerRadius = CornerRadius(w * 0.12f)
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(headX, headY),
                        size = Size(headW, headH),
                        cornerRadius = CornerRadius(w * 0.12f),
                        style = Stroke(width = w * 0.028f)
                    )

                    // 4. INNER VISOR SCREEN (Dark smooth rounded screen)
                    val visorX = w * 0.22f
                    val visorY = h * 0.34f
                    val visorW = w * 0.56f
                    val visorH = h * 0.4f

                    drawRoundRect(
                        color = Color(0xFF05080C),
                        topLeft = Offset(visorX, visorY),
                        size = Size(visorW, visorH),
                        cornerRadius = CornerRadius(w * 0.08f)
                    )

                    // 5. DIGITAL EYE EXPRESSIONS & EFFECTS
                    val eyeY = visorY + (visorH * 0.42f)
                    val leftEyeX = visorX + (visorW * 0.26f)
                    val rightEyeX = visorX + (visorW * 0.74f)
                    val eyeRadius = w * 0.055f

                    if (isEyeBlinking && state != RobotState.SLEEPING) {
                        drawLine(
                            color = primaryColor,
                            start = Offset(leftEyeX - (eyeRadius * 0.9f), eyeY),
                            end = Offset(leftEyeX + (eyeRadius * 0.9f), eyeY),
                            strokeWidth = w * 0.025f
                        )
                        drawLine(
                            color = primaryColor,
                            start = Offset(rightEyeX - (eyeRadius * 0.9f), eyeY),
                            end = Offset(rightEyeX + (eyeRadius * 0.9f), eyeY),
                            strokeWidth = w * 0.025f
                        )
                    } else {
                        when (state) {
                            RobotState.HAPPY -> {
                                val pathLeft = Path().apply {
                                    moveTo(leftEyeX - eyeRadius, eyeY + (eyeRadius * 0.3f))
                                    quadraticTo(leftEyeX, eyeY - eyeRadius, leftEyeX + eyeRadius, eyeY + (eyeRadius * 0.3f))
                                }
                                val pathRight = Path().apply {
                                    moveTo(rightEyeX - eyeRadius, eyeY + (eyeRadius * 0.3f))
                                    quadraticTo(rightEyeX, eyeY - eyeRadius, rightEyeX + eyeRadius, eyeY + (eyeRadius * 0.3f))
                                }
                                drawPath(pathLeft, color = primaryColor, style = Stroke(width = w * 0.032f))
                                drawPath(pathRight, color = primaryColor, style = Stroke(width = w * 0.032f))
                            }
                            RobotState.SLEEPING -> {
                                val pathLeft = Path().apply {
                                    moveTo(leftEyeX - eyeRadius, eyeY - (eyeRadius * 0.2f))
                                    quadraticTo(leftEyeX, eyeY + (eyeRadius * 0.4f), leftEyeX + eyeRadius, eyeY - (eyeRadius * 0.2f))
                                }
                                val pathRight = Path().apply {
                                    moveTo(rightEyeX - eyeRadius, eyeY - (eyeRadius * 0.2f))
                                    quadraticTo(rightEyeX, eyeY + (eyeRadius * 0.4f), rightEyeX + eyeRadius, eyeY - (eyeRadius * 0.2f))
                                }
                                drawPath(pathLeft, color = primaryColor, style = Stroke(width = w * 0.025f))
                                drawPath(pathRight, color = primaryColor, style = Stroke(width = w * 0.025f))
                            }
                            RobotState.ALERT -> {
                                drawCircle(
                                    color = primaryColor,
                                    radius = eyeRadius,
                                    center = Offset(leftEyeX, eyeY),
                                    style = Stroke(width = w * 0.015f)
                                )
                                drawCircle(
                                    color = primaryColor,
                                    radius = eyeRadius * 0.35f,
                                    center = Offset(leftEyeX + (laserOffsetPercent - 50) / 100f * (eyeRadius * 0.5f), eyeY)
                                )

                                drawCircle(
                                    color = primaryColor,
                                    radius = eyeRadius,
                                    center = Offset(rightEyeX, eyeY),
                                    style = Stroke(width = w * 0.015f)
                                )
                                drawCircle(
                                    color = primaryColor,
                                    radius = eyeRadius * 0.35f,
                                    center = Offset(rightEyeX + (laserOffsetPercent - 50) / 100f * (eyeRadius * 0.5f), eyeY)
                                )

                                // Scanning sweep bar
                                val sweepY = visorY + (visorH * (laserOffsetPercent / 100f))
                                drawLine(
                                    color = Color(0x7300FF66),
                                    start = Offset(visorX, sweepY),
                                    end = Offset(visorX + visorW, sweepY),
                                    strokeWidth = w * 0.015f
                                )
                            }
                            RobotState.WARNING -> {
                                drawLine(
                                    color = primaryColor,
                                    start = Offset(leftEyeX - eyeRadius * 0.7f, eyeY - eyeRadius * 0.7f),
                                    end = Offset(leftEyeX + eyeRadius * 0.7f, eyeY + eyeRadius * 0.7f),
                                    strokeWidth = w * 0.035f
                                )
                                drawLine(
                                    color = primaryColor,
                                    start = Offset(leftEyeX + eyeRadius * 0.7f, eyeY - eyeRadius * 0.7f),
                                    end = Offset(leftEyeX - eyeRadius * 0.7f, eyeY + eyeRadius * 0.7f),
                                    strokeWidth = w * 0.035f
                                )

                                drawLine(
                                    color = primaryColor,
                                    start = Offset(rightEyeX - eyeRadius * 0.7f, eyeY - eyeRadius * 0.7f),
                                    end = Offset(rightEyeX + eyeRadius * 0.7f, eyeY + eyeRadius * 0.7f),
                                    strokeWidth = w * 0.035f
                                )
                                drawLine(
                                    color = primaryColor,
                                    start = Offset(rightEyeX + eyeRadius * 0.7f, eyeY - eyeRadius * 0.7f),
                                    end = Offset(rightEyeX - eyeRadius * 0.7f, eyeY + eyeRadius * 0.7f),
                                    strokeWidth = w * 0.035f
                                )

                                val hazardPulse = (lightPulse * 15).toInt()
                                if (hazardPulse % 2 == 0) {
                                    drawRoundRect(
                                        color = Color(0x33FF3366),
                                        topLeft = Offset(visorX, visorY),
                                        size = Size(visorW, visorH),
                                        cornerRadius = CornerRadius(w * 0.08f)
                                    )
                                }
                            }
                            RobotState.TALKING -> {
                                drawCircle(color = primaryColor, radius = eyeRadius * 0.8f, center = Offset(leftEyeX, eyeY))
                                drawCircle(color = Color.White, radius = eyeRadius * 0.3f, center = Offset(leftEyeX - 2, eyeY - 2))

                                drawCircle(color = primaryColor, radius = eyeRadius * 0.8f, center = Offset(rightEyeX, eyeY))
                                drawCircle(color = Color.White, radius = eyeRadius * 0.3f, center = Offset(rightEyeX - 2, eyeY - 2))

                                // Dynamic mouth line wave
                                val mouthY = visorY + (visorH * 0.78f)
                                val talkWaveOffset = (lightPulse * (w * 0.08f))
                                drawLine(
                                    color = primaryColor,
                                    start = Offset(centerX - w * 0.07f, mouthY - talkWaveOffset * 0.3f),
                                    end = Offset(centerX - w * 0.02f, mouthY + talkWaveOffset),
                                    strokeWidth = w * 0.02f
                                )
                                drawLine(
                                    color = primaryColor,
                                    start = Offset(centerX - w * 0.02f, mouthY + talkWaveOffset),
                                    end = Offset(centerX + w * 0.02f, mouthY - talkWaveOffset),
                                    strokeWidth = w * 0.02f
                                )
                                drawLine(
                                    color = primaryColor,
                                    start = Offset(centerX + w * 0.02f, mouthY - talkWaveOffset),
                                    end = Offset(centerX + w * 0.07f, mouthY + talkWaveOffset * 0.3f),
                                    strokeWidth = w * 0.02f
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Hover Ring / Shadow under base
        Canvas(
            modifier = Modifier
                .width((sizeDp * 0.55).dp)
                .height(10.dp)
        ) {
            val sw = size.width
            val sh = size.height
            drawOval(
                color = primaryColor.copy(alpha = shadowAlpha),
                topLeft = Offset((sw - (sw * shadowScale)) / 2, (sh - (sh * shadowScale)) / 2),
                size = Size(sw * shadowScale, sh * shadowScale)
            )
        }
    }
}
