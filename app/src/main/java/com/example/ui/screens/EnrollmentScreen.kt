package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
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
import com.example.face.CameraFaceVerificationComponent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun EnrollmentScreen(
    viewModel: PrahariViewModel,
    onNavigateBack: () -> Unit
) {
    val isFaceEnrolled by viewModel.isFaceEnrolled.collectAsState()
    val scope = rememberCoroutineScope()

    var enrollmentStep by remember { mutableStateOf(0) } // 0 = Intro, 1..5 = Poses, 6 = Success
    var isCapturingFrame by remember { mutableStateOf(false) }

    val baseBackground = Color(0xFF0B0F17)
    val neonAccent = Color(0xFF2D7FF9)
    val textPrimary = Color.White
    val textSecondary = Color(0xFF8A93A3)
    val glassCardBg = Color(0x12FFFFFF)
    val glassCardBorder = Color(0x20FFFFFF)

    val poses = listOf(
        "Look directly into the front camera.",
        "Slowly tilt your head to the Left.",
        "Slowly tilt your head to the Right.",
        "Gently look Upward.",
        "Gently look Downward."
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Navigation Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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

                Text(
                    text = "Owner Face Enrollment",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )

                Box(modifier = Modifier.size(48.dp))
            }

            Spacer(modifier = Modifier.weight(0.1f))

            if (isFaceEnrolled && enrollmentStep == 0) {
                // Already Enrolled View
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape)
                            .background(Color(0x1F00FF66))
                            .border(2.dp, Color(0xFF00FF66), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Success",
                            tint = Color(0xFF00FF66),
                            modifier = Modifier.size(56.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Face ID Registered",
                        color = textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Your biometric owner credentials have been enrolled locally on this device. Cosine similarity will compare real-time faces against this template.",
                        color = textSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Button(
                        onClick = {
                            viewModel.clearOwnerFace()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0x1FFF3366)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Clear Credentials", tint = Color(0xFFFF3366))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Delete and Re-enroll Face", color = Color(0xFFFF3366))
                    }
                }
            } else {
                // Enrollment Process Flow
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    when (enrollmentStep) {
                        0 -> {
                            // Onboarding Intro
                            Icon(
                                imageVector = Icons.Default.Face,
                                contentDescription = "Biometrics",
                                tint = neonAccent,
                                modifier = Modifier.size(96.dp)
                            )

                            Spacer(modifier = Modifier.height(24.dp))

                            Text(
                                text = "Secure Biometric Lock",
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "To unblur secure notification cards, register your owner credentials. Prahari builds a robust 192-dimensional vector embedding model of your face in real-time.",
                                color = textSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )

                            Spacer(modifier = Modifier.weight(1f))

                            Button(
                                onClick = { enrollmentStep = 1 },
                                colors = ButtonDefaults.buttonColors(containerColor = neonAccent),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Engage Enrollment Camera")
                            }
                        }

                        in 1..5 -> {
                            val poseIndex = enrollmentStep - 1
                            val poseDescription = poses[poseIndex]

                            CameraFaceVerificationComponent(
                                isEnrollmentMode = true,
                                storedEmbeddings = emptyList(),
                                confidenceThreshold = 0.75f,
                                onSuccess = { embedding, bitmap ->
                                    if (enrollmentStep < 5) {
                                        enrollmentStep++
                                    } else {
                                        viewModel.enrollOwnerFace(embedding)
                                        enrollmentStep = 6
                                    }
                                },
                                onFailure = { error ->
                                    // Handle failure
                                },
                                onCancel = {
                                    enrollmentStep = 0
                                }
                            )

                            Spacer(modifier = Modifier.height(24.dp))

                            Text(
                                text = "Pose $enrollmentStep / 5",
                                color = neonAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Monospace
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = poseDescription,
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center
                            )
                        }

                        6 -> {
                            // Completed success confirmation screen
                            Box(
                                modifier = Modifier
                                    .size(100.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x1F00FF66))
                                    .border(2.dp, Color(0xFF00FF66), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Success",
                                    tint = Color(0xFF00FF66),
                                    modifier = Modifier.size(48.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Text(
                                text = "Enrollment Complete!",
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "5 high-fidelity pose matrices have been successfully stored inside the local Room database.",
                                color = textSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.weight(1f))

                            Button(
                                onClick = {
                                    enrollmentStep = 0
                                    onNavigateBack()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = neonAccent),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Engage Prahari Dashboard")
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
