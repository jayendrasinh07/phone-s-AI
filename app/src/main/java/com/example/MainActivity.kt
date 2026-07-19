package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
                                onNavigateToSettings = { navController.navigate("settings") }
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
    }
}

