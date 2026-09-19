package com.example.ui.screens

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.example.ui.PrahariViewModel
import com.example.voice.TtsManager
import kotlinx.coroutines.flow.collect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BedtimeScreen(
    viewModel: PrahariViewModel,
    onNavigateBack: () -> Unit
) {
    val enabled by viewModel.bedtimeAlertEnabled.collectAsState()
    val bedtimeTime by viewModel.bedtimeTime.collectAsState()
    val bedtimePhrase by viewModel.bedtimePhrase.collectAsState()
    val isCalmingActive by viewModel.isCalmingModeActive.collectAsState()

    var timeInput by remember { mutableStateOf(bedtimeTime) }
    var phraseInput by remember { mutableStateOf(bedtimePhrase) }

    val baseBackground = if (isCalmingActive) Color(0xFF05070A) else Color(0xFF0B0F17)
    val neonAccent = if (isCalmingActive) Color(0xFFFFA000) else Color(0xFF2D7FF9)
    val textPrimary = Color.White
    val textSecondary = Color(0xFF8A93A3)
    val glassCardBg = Color(0x12FFFFFF)
    val glassCardBorder = Color(0x20FFFFFF)

    val context = LocalContext.current

    LaunchedEffect(bedtimeTime) {
        timeInput = bedtimeTime
    }

    LaunchedEffect(bedtimePhrase) {
        phraseInput = bedtimePhrase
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
                    text = "Bedtime Reminders",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )

                Box(modifier = Modifier.size(48.dp)) // Equalizer spacer
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Activation Switch Card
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
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = neonAccent)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Activate Bedtime Alerts",
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Engages automated voice reminder",
                                color = textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Switch(
                        checked = enabled,
                        onCheckedChange = { viewModel.saveBedtimeToggle(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = neonAccent,
                            uncheckedThumbColor = textSecondary,
                            uncheckedTrackColor = Color(0x20FFFFFF)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Calming Night Theme Toggle Card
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
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Bedtime, contentDescription = null, tint = neonAccent)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Calming Night Theme",
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Sets the UI to a sleep-friendly ultra-dark mode with soothing warm accents.",
                                color = textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Switch(
                        checked = isCalmingActive,
                        onCheckedChange = { viewModel.saveCalmingModeActive(it) },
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

            // Bedtime Time Configuration Input Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassCardBg)
                    .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Text(
                    text = "Bedtime Alarm Schedule",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                Text(
                    text = "Quick Presets:",
                    color = textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                // Quick presets Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("21:30", "22:00", "22:30", "23:00", "23:30", "00:00").forEach { preset ->
                        val isSelected = timeInput == preset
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
                                    timeInput = preset
                                    viewModel.saveBedtimeTime(preset)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset,
                                color = if (isSelected) Color.White else textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = timeInput,
                    onValueChange = { timeInput = it },
                    label = { Text("Alarm Time (24h format)", color = textSecondary) },
                    placeholder = { Text("e.g. 23:00", color = textSecondary) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary,
                        focusedBorderColor = neonAccent,
                        unfocusedBorderColor = glassCardBorder,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { 
                        viewModel.saveBedtimeTime(timeInput)
                        viewModel.saveBedtimePhrase(phraseInput)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = neonAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Save, contentDescription = "Save Schedule")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save and Apply Schedule")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Speech Customization Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassCardBg)
                    .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Text(
                    text = "Configure Speech Script",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                Text(
                    text = "Type your custom bedtime phrase. Phonetic Hinglish works beautifully with the Hindi TTS engine.",
                    color = textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                OutlinedTextField(
                    value = phraseInput,
                    onValueChange = { phraseInput = it },
                    placeholder = { Text("Phrase script...", color = textSecondary) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary,
                        focusedBorderColor = neonAccent,
                        unfocusedBorderColor = glassCardBorder,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            val tts = TtsManager.getInstance(context)
                            tts.speak(phraseInput)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0x1F00FF66)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.VolumeUp, contentDescription = "Test Speech", tint = Color(0xFF00FF66))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Test Voice Speech", color = Color(0xFF00FF66), fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            viewModel.triggerBedtimeAlert(phraseInput)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0x1F2D7FF9)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Simulate Alert Overlay", tint = Color(0xFF2D7FF9))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simulate Alert Overlay", color = Color(0xFF2D7FF9), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
