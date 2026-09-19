package com.example.ui.components

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher
import androidx.core.content.ContextCompat

object PrahariPermissionManager {

    /**
     * Set of standard Android runtime permissions needed for Prahari's
     * Autonomous Intelligent Responder to intercept calls, track driving, and send emergency SMS responses.
     */
    fun getRequiredRuntimePermissions(): List<String> {
        val permissions = mutableListOf<String>()
        
        // SMS handling for Priority Alarm Bypass and auto-responses
        permissions.add(android.Manifest.permission.SEND_SMS)
        permissions.add(android.Manifest.permission.RECEIVE_SMS)
        permissions.add(android.Manifest.permission.READ_SMS)
        
        // Phone state and answering calls for call screening and handling
        permissions.add(android.Manifest.permission.READ_PHONE_STATE)
        permissions.add(android.Manifest.permission.READ_CALL_LOG)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            permissions.add(android.Manifest.permission.ANSWER_PHONE_CALLS)
        }
        
        // Activity recognition to detect user driving status
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            permissions.add(android.Manifest.permission.ACTIVITY_RECOGNITION)
        }
        
        return permissions
    }

    /**
     * Checks if all required runtime permissions are granted
     */
    fun areAllRuntimePermissionsGranted(context: Context): Boolean {
        return getRequiredRuntimePermissions().all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Checks if the app has been granted the default Call Screening role (Required on Android 10+)
     */
    fun isCallScreeningRoleHeld(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            roleManager != null && roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        } else {
            true
        }
    }

    /**
     * Triggers the OS system prompt asking the user to make PRAHARI the default Call Screening App
     */
    fun requestCallScreeningRole(launcher: ActivityResultLauncher<Intent>, context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as RoleManager
            val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
            launcher.launch(intent)
        }
    }

    /**
     * Checks if the app has permission to override/bypass Do Not Disturb (DND)
     */
    fun isNotificationPolicyAccessGranted(context: Context): Boolean {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            notificationManager.isNotificationPolicyAccessGranted
        } else {
            true
        }
    }

    /**
     * Launches the system settings screen to allow the user to grant Do Not Disturb bypass permission
     */
    fun requestNotificationPolicyAccess(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
