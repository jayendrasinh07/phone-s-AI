package com.example

import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.PrahariViewModel
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.components.PersistentSecurityOverlay
import com.example.data.DebugLogManager

class MainActivity : ComponentActivity() {
    private val viewModel: PrahariViewModel by viewModels()
    private var hasRequestedSmsPermissions = false

    private val requestSmsPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val receiveGranted = permissions[android.Manifest.permission.RECEIVE_SMS] ?: false
        val sendGranted = permissions[android.Manifest.permission.SEND_SMS] ?: false
        DebugLogManager.log(
            this,
            "[SYS-TRACE] SMS Permission Request Result - RECEIVE_SMS: ${if (receiveGranted) "GRANTED" else "DENIED"}, SEND_SMS: ${if (sendGranted) "GRANTED" else "DENIED"}"
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DebugLogManager.log(this, "MainActivity onCreate triggered")
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val navController = rememberNavController()
                val isFaceEnrolled by viewModel.isFaceEnrolled.collectAsState()

                // Direct to onboarding slide deck if no face template is set up
                val startDestination = if (isFaceEnrolled) "dashboard" else "onboarding"

                PersistentSecurityOverlay(viewModel = viewModel) {
                    NavHost(
                        navController = navController,
                        startDestination = startDestination,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable("onboarding") {
                            OnboardingScreen(
                                viewModel = viewModel,
                                onOnboardingFinished = {
                                    navController.navigate("dashboard") {
                                        popUpTo("onboarding") { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable("dashboard") {
                            DashboardScreen(
                                viewModel = viewModel,
                                onNavigateToNotifications = { navController.navigate("notifications") },
                                onNavigateToIntruders = { navController.navigate("intruders") },
                                onNavigateToBedtime = { navController.navigate("bedtime") },
                                onNavigateToEnrollment = { navController.navigate("enrollment") },
                                onNavigateToSettings = { navController.navigate("settings") },
                                onNavigateToTrustedContacts = { navController.navigate("trusted_contacts") },
                                onNavigateToNovaVault = { navController.navigate("nova_vault") }
                            )
                        }

                        composable("nova_vault") {
                            NovaDebugScreen(
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable("trusted_contacts") {
                            TrustedContactsScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable("notifications") {
                            NotificationsScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable("intruders") {
                            IntrudersScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable("bedtime") {
                            BedtimeScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable("enrollment") {
                            EnrollmentScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable("settings") {
                            SettingsScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        DebugLogManager.log(this, "MainActivity onResume triggered")
        checkAndRequestSmsPermissions()
        try {
            val stopIntent = android.content.Intent(this, com.example.service.GuardianForegroundService::class.java).apply {
                action = com.example.service.GuardianForegroundService.ACTION_STOP_EMERGENCY_ALARM
            }
            startService(stopIntent)
            DebugLogManager.log(this, "Sent stop alarm signal on app resume")
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Failed to stop emergency alarm on resume: ${e.message}")
        }
    }

    private fun checkAndRequestSmsPermissions() {
        val receiveSmsGranted = ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        val sendSmsGranted = ContextCompat.checkSelfPermission(this, android.Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        val readSmsGranted = ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

        DebugLogManager.log(
            this,
            "[SYS-TRACE] SMS Permissions Status - RECEIVE_SMS: ${if (receiveSmsGranted) "GRANTED" else "DENIED"}, SEND_SMS: ${if (sendSmsGranted) "GRANTED" else "DENIED"}"
        )

        if ((!receiveSmsGranted || !sendSmsGranted || !readSmsGranted) && !hasRequestedSmsPermissions) {
            hasRequestedSmsPermissions = true
            DebugLogManager.log(this, "[SYS-TRACE] Missing SMS permissions detected. Triggering permission dialog...")
            requestSmsPermissionsLauncher.launch(
                arrayOf(
                    android.Manifest.permission.RECEIVE_SMS,
                    android.Manifest.permission.SEND_SMS,
                    android.Manifest.permission.READ_SMS
                )
            )
        }
    }
}

