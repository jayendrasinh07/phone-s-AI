package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.DebugLogManager
import com.example.data.db.AppDatabase
import com.example.data.repository.PrahariRepository
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PrahariActivityTransitionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        var isDriving = false
        var currentActiveStatus = "Active 🛡️"
        var detected = false

        if (ActivityTransitionResult.hasResult(intent)) {
            val result = ActivityTransitionResult.extractResult(intent)
            if (result != null) {
                detected = true
                for (event in result.transitionEvents) {
                    val activityType = event.activityType
                    val transitionType = event.transitionType
                    
                    val activityStr = when (activityType) {
                        DetectedActivity.IN_VEHICLE -> "🚗 DRIVING"
                        DetectedActivity.STILL -> "🏠 STILL"
                        DetectedActivity.WALKING -> "🚶 WALKING"
                        else -> "UNKNOWN"
                    }
                    val transitionStr = when (transitionType) {
                        ActivityTransition.ACTIVITY_TRANSITION_ENTER -> "Entered"
                        ActivityTransition.ACTIVITY_TRANSITION_EXIT -> "Exited"
                        else -> "Transition"
                    }
                    
                    // Log highly visible hardware event to Diagnostics Console
                    DebugLogManager.log(context, "[SYS-AI] Hardware Interrupt: $transitionStr $activityStr state")
                    
                    // Logic Matrix
                    if (activityType == DetectedActivity.IN_VEHICLE) {
                        if (transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER) {
                            isDriving = true
                            currentActiveStatus = "Driving 🚗"
                        } else if (transitionType == ActivityTransition.ACTIVITY_TRANSITION_EXIT) {
                            isDriving = false
                            currentActiveStatus = "Active 🛡️"
                        }
                    } else if (activityType == DetectedActivity.STILL) {
                        if (transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER) {
                            isDriving = false
                            currentActiveStatus = "Still 🏠"
                        }
                    } else if (activityType == DetectedActivity.WALKING) {
                        if (transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER) {
                            isDriving = false
                            currentActiveStatus = "Walking 🚶"
                        }
                    }
                }
            }
        }

        if (detected) {
            val database = AppDatabase.getDatabase(context.applicationContext)
            val repository = PrahariRepository(database)
            CoroutineScope(Dispatchers.IO).launch {
                val isSmartEnabled = repository.getSetting("smart_auto_detect_enabled", "true") == "true"
                if (!isSmartEnabled) {
                    DebugLogManager.log(context, "[SYS-AI] Ignored background transition: Smart Auto-Detect is disabled (Manual Override active).")
                    return@launch
                }

                val oldStatus = repository.getSetting("current_active_status", "Active 🛡️")
                if (oldStatus != currentActiveStatus) {
                    DebugLogManager.log(context, "[SYS-AI] Context Shifted: $oldStatus ➔ $currentActiveStatus (Confidence: 100% - Hardware Event)")
                }

                repository.saveSetting("is_user_driving", isDriving.toString())
                repository.saveSetting("current_active_status", currentActiveStatus)
                DebugLogManager.log(context, "Autonomous Intelligent Responder updated driving status: $isDriving, status: $currentActiveStatus")
            }
        }
    }
}
