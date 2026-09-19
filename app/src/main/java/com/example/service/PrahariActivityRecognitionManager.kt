package com.example.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.DebugLogManager
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.DetectedActivity

class PrahariActivityRecognitionManager(private val context: Context) {

    private val activityRecognitionClient = ActivityRecognition.getClient(context)

    private val pendingIntent: PendingIntent by lazy {
        val intent = Intent(context, PrahariActivityTransitionReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        PendingIntent.getBroadcast(context, 1001, intent, flags)
    }

    @SuppressLint("MissingPermission")
    fun startTracking() {
        try {
            // Register transition events for boundary state shifts. This is 100% event-driven and avoids battery-draining polling.
            val transitions = listOf(
                ActivityTransition.Builder()
                    .setActivityType(DetectedActivity.IN_VEHICLE)
                    .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                    .build(),
                ActivityTransition.Builder()
                    .setActivityType(DetectedActivity.IN_VEHICLE)
                    .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_EXIT)
                    .build(),
                ActivityTransition.Builder()
                    .setActivityType(DetectedActivity.STILL)
                    .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                    .build(),
                ActivityTransition.Builder()
                    .setActivityType(DetectedActivity.STILL)
                    .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_EXIT)
                    .build(),
                ActivityTransition.Builder()
                    .setActivityType(DetectedActivity.WALKING)
                    .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                    .build(),
                ActivityTransition.Builder()
                    .setActivityType(DetectedActivity.WALKING)
                    .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_EXIT)
                    .build()
            )
            val request = ActivityTransitionRequest(transitions)
            activityRecognitionClient.requestActivityTransitionUpdates(request, pendingIntent)
                .addOnSuccessListener {
                    DebugLogManager.log(context, "[SYS-AI] Event-Driven Activity Transition Tracking started successfully!")
                }
                .addOnFailureListener { e ->
                    DebugLogManager.log(context, "[SYS-AI] Activity Transition tracking failed to register: ${e.message}")
                }
        } catch (e: Exception) {
            DebugLogManager.log(context, "Activity Recognition: Exception starting tracking: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    fun stopTracking() {
        try {
            activityRecognitionClient.removeActivityTransitionUpdates(pendingIntent)
            DebugLogManager.log(context, "[SYS-AI] Event-Driven Activity Transition tracking stopped successfully.")
        } catch (e: Exception) {
            DebugLogManager.log(context, "Activity Recognition: Failed to stop tracking: ${e.message}")
        }
    }
}
