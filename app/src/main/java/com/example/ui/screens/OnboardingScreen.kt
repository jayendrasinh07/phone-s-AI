package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.PrahariViewModel

@Composable
fun OnboardingScreen(
    viewModel: PrahariViewModel,
    onOnboardingFinished: () -> Unit
) {
    var currentSlide by remember { mutableStateOf(0) }

    val baseBackground = Color(0xFF0B0F17)
    val neonAccent = Color(0xFF2D7FF9)
    val textPrimary = Color.White
    val textSecondary = Color(0xFF8A93A3)
    val glassCardBg = Color(0x12FFFFFF)
    val glassCardBorder = Color(0x20FFFFFF)

    val slideIcons = listOf(
        Icons.Default.Shield,
        Icons.Default.PrivacyTip,
        Icons.Default.Security,
        Icons.Default.PlayArrow
    )

    val slideTitles = listOf(
        "Meet Prahari Guard",
        "Notification Shield",
        "Intruder Alarms",
        "Engage Protection"
    )

    val slideDescriptions = listOf(
        "Your on-device Personal AI Guardian. Prahari protects your privacy, logs notifications securely, and warns intruders dynamically.",
        "Automatically identifies private applications like WhatsApp, blurring sensitive details on the lockscreen until you unlock your phone.",
        "Captures unauthorized access attempts and announces: 'Aap mere boss nahi ho, is phone ko aap open nahi kar sakte' in Hinglish TTS.",
        "You are fully setup to deploy Prahari's lockscreen shields. Activate the service from the dashboard to begin monitoring!"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Upper Header Branding
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "PRAHARI GUARD",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    letterSpacing = 2.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.weight(0.1f))

            // Sliding Visual Graphic Illustration Card
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(CircleShape)
                        .background(glassCardBg)
                        .border(1.dp, glassCardBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = slideIcons[currentSlide],
                        contentDescription = "Slide visual icon",
                        tint = neonAccent,
                        modifier = Modifier.size(64.dp)
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                Text(
                    text = slideTitles[currentSlide],
                    color = textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = slideDescriptions[currentSlide],
                    color = textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            // Bottom Navigation Indicators & Buttons
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Indicator dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 32.dp)
                ) {
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .size(if (currentSlide == idx) 20.dp else 8.dp, 8.dp)
                                .clip(CircleShape)
                                .background(if (currentSlide == idx) neonAccent else Color(0x30FFFFFF))
                        )
                    }
                }

                // Control Button
                Button(
                    onClick = {
                        if (currentSlide < 3) {
                            currentSlide++
                        } else {
                            onOnboardingFinished()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = neonAccent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = if (currentSlide == 3) "Engage Dashboard" else "Next Step",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
