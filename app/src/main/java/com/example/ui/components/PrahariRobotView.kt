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

@Composable
fun PrahariRobotView(
    state: RobotState,
    modifier: Modifier = Modifier,
    sizeDp: Int = 110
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

    // Map state to colors
    val primaryColor = when (state) {
        RobotState.HAPPY -> customThemeColor
        RobotState.ALERT -> Color(0xFF00FF66)    // Tech green
        RobotState.WARNING -> Color(0xFFFF3366)  // Red alert
        RobotState.SLEEPING -> Color(0xFFFFB300) // Sleepy amber
        RobotState.TALKING -> customThemeColor   // Dynamic theme color for speaking too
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

                // 1. ANTENNA & LIGHT
                val antennaTopY = h * 0.12f
                val antennaBaseY = h * 0.28f
                val centerX = w * 0.5f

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

                // 2. SIDE Cybernetic Ears / Pods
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

                // 3. MAIN ROBOT HEAD / METALLIC PLATE
                val headX = w * 0.15f
                val headY = h * 0.26f
                val headW = w * 0.7f
                val headH = h * 0.56f

                // Draw outer metallic neck plate/collar under the head
                val neckPath = Path().apply {
                    moveTo(w * 0.4f, h * 0.8f)
                    lineTo(w * 0.6f, h * 0.8f)
                    lineTo(w * 0.7f, h * 0.9f)
                    lineTo(w * 0.3f, h * 0.9f)
                    close()
                }
                drawPath(neckPath, color = Color(0xFF263244))

                // Draw main outer helmet plate (deep metallic blue/gray with primary colored outline)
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

                // 4. INNER VISOR SCREEN (Dark digital monitor)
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

                // 5. DIGITAL EYE EXPRESSIONS & VISOR EFFECTS
                val eyeY = visorY + (visorH * 0.42f)
                val leftEyeX = visorX + (visorW * 0.26f)
                val rightEyeX = visorX + (visorW * 0.74f)
                val eyeRadius = w * 0.055f

                if (isEyeBlinking && state != RobotState.SLEEPING) {
                    // Draw horizontal blink lines for both eyes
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
                            // Smiling arch-shaped eyes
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
                            // Sleeping simple flat lines (curving down)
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
                            // Vigilant looking circular lens rings with small inner pupil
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

                            // Scanning laser line sweep
                            val sweepY = visorY + (visorH * (laserOffsetPercent / 100f))
                            drawLine(
                                color = Color(0x7300FF66),
                                start = Offset(visorX, sweepY),
                                end = Offset(visorX + visorW, sweepY),
                                strokeWidth = w * 0.015f
                            )
                        }
                        RobotState.WARNING -> {
                            // Angry/Alarmed 'X' eyes
                            // Left eye cross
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

                            // Right eye cross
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

                            // Flashing red hazard bar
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
                            // Wide curious eyes with voice wave talking mouth below
                            drawCircle(color = primaryColor, radius = eyeRadius * 0.8f, center = Offset(leftEyeX, eyeY))
                            drawCircle(color = Color.White, radius = eyeRadius * 0.3f, center = Offset(leftEyeX - 2, eyeY - 2))

                            drawCircle(color = primaryColor, radius = eyeRadius * 0.8f, center = Offset(rightEyeX, eyeY))
                            drawCircle(color = Color.White, radius = eyeRadius * 0.3f, center = Offset(rightEyeX - 2, eyeY - 2))

                            // Draw talking voice line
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
