package com.example.ui.screens

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.telecom.TelecomManager
import android.app.role.RoleManager
import android.app.NotificationManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.PrahariViewModel
import com.example.ui.components.PrahariPermissionManager
import com.example.data.db.TrustedContactEntity
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrustedContactsScreen(
    viewModel: PrahariViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val trustedContacts by viewModel.allTrustedContacts.collectAsState()
    val isUserDriving by viewModel.isUserDriving.collectAsState()
    val currentActiveStatus by viewModel.currentActiveStatus.collectAsState()
    val smartAutoDetectEnabled by viewModel.smartAutoDetectEnabled.collectAsState()
    val isCalmingActive by viewModel.isCalmingModeActive.collectAsState()

    // Styles & Theming matches other high-tech screens
    val baseBackground = if (isCalmingActive) Color(0xFF05070A) else Color(0xFF0B0F17)
    val neonAccent = if (isCalmingActive) Color(0xFFFFA000) else Color(0xFF2D7FF9)
    val textPrimary = Color.White
    val textSecondary = Color(0xFF8A93A3)
    val glassCardBg = Color(0x12FFFFFF)
    val glassCardBorder = Color(0x20FFFFFF)

    // Contact picker launchers
    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val contactUri = result.data?.data
            if (contactUri != null) {
                try {
                    val projection = arrayOf(
                        android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER,
                        android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
                    )
                    context.contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val numberIndex = cursor.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER)
                            val nameIndex = cursor.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                            if (numberIndex != -1 && nameIndex != -1) {
                                val rawNumber = cursor.getString(numberIndex)
                                val name = cursor.getString(nameIndex)
                                
                                if (name.isNotBlank() && rawNumber.isNotBlank()) {
                                    viewModel.addTrustedContact(name.trim(), rawNumber.trim())
                                    com.example.data.DebugLogManager.log(
                                        context, 
                                        "Contact Picker: Successfully selected and added contact: $name ($rawNumber)"
                                    )
                                    Toast.makeText(context, "$name added to whitelist!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Contact name or number is empty.", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "Could not read number/name from contact.", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(context, "No contact data found.", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    com.example.data.DebugLogManager.log(
                        context, 
                        "Contact Picker Error: Failed to query contact: ${e.message}"
                    )
                    Toast.makeText(context, "Error selecting contact: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val contactPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val intent = Intent(Intent.ACTION_PICK, android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
            contactPickerLauncher.launch(intent)
        } else {
            Toast.makeText(context, "Contacts permission is required to select from phonebook.", Toast.LENGTH_LONG).show()
        }
    }

    // Diagnostic console output state
    var diagnosticLogs by remember { mutableStateOf<String?>(null) }

    // Dynamic Permission states
    var runtimeGranted by remember { mutableStateOf(false) }
    var roleHeld by remember { mutableStateOf(false) }
    var dndGranted by remember { mutableStateOf(false) }

    fun refreshPermissionStates() {
        runtimeGranted = PrahariPermissionManager.areAllRuntimePermissionsGranted(context)
        roleHeld = PrahariPermissionManager.isCallScreeningRoleHeld(context)
        dndGranted = PrahariPermissionManager.isNotificationPolicyAccessGranted(context)
    }

    // Refresh state when entering screen
    LaunchedEffect(Unit) {
        refreshPermissionStates()
    }

    // Role Manager Launcher
    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        refreshPermissionStates()
        if (PrahariPermissionManager.isCallScreeningRoleHeld(context)) {
            Toast.makeText(context, "Role granted successfully!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Default Call Screening role is required for filtering.", Toast.LENGTH_LONG).show()
        }
    }

    // Runtime Permission Launcher
    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        refreshPermissionStates()
        val allGranted = results.values.all { it }
        if (allGranted) {
            Toast.makeText(context, "All runtime permissions granted!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Some permissions were denied. Certain features may not work.", Toast.LENGTH_LONG).show()
        }
    }

    // Programmatic telecom diagnostic function
    fun runTelecomDiagnostics(): String {
        val sb = StringBuilder()
        sb.append("=== PRAHARI TELECOM DIAGNOSTICS ===\n")
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        sb.append("Checked At: $timestamp\n\n")

        // 1. RoleManager check
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
            val held = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
            sb.append("[RoleManager] ROLE_CALL_SCREENING held: $held\n")
            if (!held) {
                sb.append("  ↳ WARNING: PRAHARI is NOT configured as default screening app.\n")
            } else {
                sb.append("  ↳ SUCCESS: Active Call Screening Role held.\n")
            }
        } else {
            sb.append("[RoleManager] N/A (Android version pre-Q)\n")
        }

        // 2. TelecomManager check
        try {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            val defaultDialer = telecomManager?.defaultDialerPackage ?: "Unknown"
            sb.append("[TelecomManager] System Default Dialer: $defaultDialer\n")
            val isPrahariDefaultDialer = defaultDialer == context.packageName
            sb.append("[TelecomManager] Is PRAHARI default dialer: $isPrahariDefaultDialer\n")
        } catch (e: Exception) {
            sb.append("[TelecomManager] Error querying: ${e.message}\n")
        }

        // 3. Manifest Registration Check via PackageManager
        try {
            val componentName = ComponentName(context, "com.example.service.PrahariCallScreeningService")
            val pm = context.packageManager
            val serviceInfo = pm.getServiceInfo(componentName, PackageManager.GET_META_DATA)
            sb.append("[PackageManager] CallScreeningService check:\n")
            sb.append("  ↳ Registered: TRUE\n")
            sb.append("  ↳ Enabled: ${serviceInfo.enabled}\n")
            sb.append("  ↳ Exported: ${serviceInfo.exported}\n")
            sb.append("  ↳ Required Permission: ${serviceInfo.permission}\n")
            
            val correctPerm = serviceInfo.permission == "android.permission.BIND_SCREENING_SERVICE"
            sb.append("  ↳ BIND_SCREENING_SERVICE bound: $correctPerm\n")
            if (!correctPerm) {
                sb.append("  ↳ CRITICAL ERROR: The permission 'android.permission.BIND_SCREENING_SERVICE' is incorrect or missing!\n")
            } else {
                sb.append("  ↳ SUCCESS: Manifest declaration has correct security tags.\n")
            }
        } catch (e: Exception) {
            sb.append("[PackageManager] CRITICAL ERROR: PrahariCallScreeningService is not registered in the AndroidManifest!\n")
            sb.append("  ↳ Error details: ${e.message}\n")
        }

        // 4. Runtime Permissions Checklist
        val smsSend = context.checkSelfPermission(android.Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        val smsRecv = context.checkSelfPermission(android.Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        val phoneState = context.checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        val callLog = context.checkSelfPermission(android.Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED
        val actRecog = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.checkSelfPermission(android.Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        } else true

        sb.append("[Permissions] Status:\n")
        sb.append("  ↳ SEND_SMS: $smsSend\n")
        sb.append("  ↳ RECEIVE_SMS: $smsRecv\n")
        sb.append("  ↳ READ_PHONE_STATE: $phoneState\n")
        sb.append("  ↳ READ_CALL_LOG: $callLog\n")
        sb.append("  ↳ ACTIVITY_RECOGNITION: $actRecog\n\n")

        // 4.5 Guardian Core Foreground Service status
        val isServiceActive = com.example.service.GuardianForegroundService.serviceRunning.value
        sb.append("[Prahari Service] Core Foreground Service Active: $isServiceActive\n")
        if (!isServiceActive) {
            sb.append("  ↳ WARNING: GuardianForegroundService is stopped. Enable 'PRAHARI AUTOMATION' or turn on Guardian Guard first.\n")
        } else {
            sb.append("  ↳ SUCCESS: Foreground Service is fully active and listening for emergency intents.\n")
        }

        // 5. Battery Optimization Exemptions
        try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val ignoring = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
            sb.append("[Power] Ignoring Battery Optimization: $ignoring\n")
            if (!ignoring) {
                sb.append("  ↳ TIP: In Android 15, background services get suspended easily. Exclude from battery restrictions in App Settings for perfect screening latency.\n")
            }
        } catch (e: Exception) {
            sb.append("[Power] Error checking power status: ${e.message}\n")
        }

        // 6. Do Not Disturb access
        try {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val dndAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                notificationManager?.isNotificationPolicyAccessGranted == true
            } else true
            sb.append("[Notification] DND Override Access: $dndAccess\n")
        } catch (e: Exception) {
            sb.append("[Notification] Error checking DND access: ${e.message}\n")
        }

        sb.append("\n=== TELECOM DIAGNOSTICS COMPLETE ===")
        return sb.toString()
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
                .imePadding()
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
                    text = "Intelligent Responder Whitelist",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )

                Box(modifier = Modifier.size(48.dp)) // Spacer
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // PART 1: GATEWAY & SYSTEM PERMISSIONS
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(glassCardBg)
                            .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "SYSTEM PERMISSIONS & GATEWAYS",
                            color = neonAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        // Runtime Permissions Status Row
                        PermissionStatusRow(
                            title = "Runtime Permissions",
                            description = "SMS Intercept & Activity Recognition",
                            isGranted = runtimeGranted,
                            onGrantClick = {
                                permissionsLauncher.launch(
                                    PrahariPermissionManager.getRequiredRuntimePermissions().toTypedArray()
                                )
                            },
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            neonAccent = neonAccent
                        )

                        Divider(color = Color(0x10FFFFFF), modifier = Modifier.padding(vertical = 12.dp))

                        // Role Manager Status Row
                        PermissionStatusRow(
                            title = "Default Call Screening App",
                            description = "Intercept calls silently in background",
                            isGranted = roleHeld,
                            onGrantClick = {
                                PrahariPermissionManager.requestCallScreeningRole(roleLauncher, context)
                            },
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            neonAccent = neonAccent
                        )

                        Divider(color = Color(0x10FFFFFF), modifier = Modifier.padding(vertical = 12.dp))

                        // Notification Policy status Row
                        PermissionStatusRow(
                            title = "Do Not Disturb Override",
                            description = "Bypass silence mode during priority emergencies",
                            isGranted = dndGranted,
                            onGrantClick = {
                                PrahariPermissionManager.requestNotificationPolicyAccess(context)
                            },
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            neonAccent = neonAccent
                        )
                    }
                }

                // PART 1.5: SYSTEM DIAGNOSTICS & TELECOM VERIFIER
                item {
                    val terminalGreen = Color(0xFF00FF66)
                    val terminalBg = Color(0xFF0A0F1D)
                    val terminalBorder = Color(0x3000FF66)
                    val terminalScrollState = rememberScrollState()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(glassCardBg)
                            .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "SYSTEM & TELECOM DIAGNOSTICS",
                            color = neonAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        Text(
                            text = "Programmatically audit low-level binding states, direct boot parameters, active background phone receivers, and direct telecom system status.",
                            color = textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        Button(
                            onClick = {
                                diagnosticLogs = runTelecomDiagnostics()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0x1500FF66),
                                contentColor = terminalGreen
                            ),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, terminalGreen.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("run_telecom_diagnostics_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Run Diagnostics",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "RUN TELECOM DIAGNOSTICS",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }

                        diagnosticLogs?.let { logs ->
                            Spacer(modifier = Modifier.height(16.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(terminalBg)
                                    .border(1.5.dp, terminalBorder, RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(terminalGreen)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "PRAHARI LIVE SHELL TERMINAL",
                                            fontSize = 9.sp,
                                            color = terminalGreen,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                    IconButton(
                                        onClick = { diagnosticLogs = null },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear logs",
                                            tint = textSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(8.dp))
                                
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(terminalScrollState)
                                ) {
                                    Text(
                                        text = logs,
                                        color = terminalGreen,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // PART 2: SMART CONTEXT & AUTO-DETECT ENGINE (MANUAL OVERRIDE CONTROL)
                item {
                    Column(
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SMART AUTO-DETECT (AI)",
                                    color = neonAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                                Text(
                                    text = "When active, Prahari dynamically detects context updates via background sensors. Toggle OFF to manually force your status.",
                                    color = textSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                Text(
                                    text = "CURRENT CONTEXT: $currentActiveStatus",
                                    color = textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = smartAutoDetectEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.setSmartAutoDetectEnabled(enabled)
                                    val msg = if (enabled) "Smart Auto-Detect Enabled" else "Manual Override Mode Active"
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = neonAccent,
                                    uncheckedThumbColor = textSecondary,
                                    uncheckedTrackColor = Color(0x20FFFFFF)
                                )
                            )
                        }

                        if (!smartAutoDetectEnabled) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0x15FFFFFF)))
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            Text(
                                text = "MANUAL OVERRIDE STATUS CHIPS:",
                                color = textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                                    .testTag("manual_override_title")
                            )

                            val statuses = listOf(
                                "Active 🛡️",
                                "Driving 🚗",
                                "Still 🏠",
                                "Walking 🚶",
                                "Sleeping 😴",
                                "Meeting 💼"
                            )

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    statuses.take(3).forEach { status ->
                                        val isSelected = currentActiveStatus == status
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSelected) neonAccent else Color(0x10FFFFFF))
                                                .border(
                                                    1.dp,
                                                    if (isSelected) neonAccent else Color(0x20FFFFFF),
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .clickable {
                                                    viewModel.setManualActiveStatus(status)
                                                    Toast.makeText(context, "Context updated to: $status", Toast.LENGTH_SHORT).show()
                                                }
                                                .testTag("status_chip_${status.replace(" ", "_").lowercase()}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = status,
                                                color = if (isSelected) Color.White else textSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    statuses.drop(3).forEach { status ->
                                        val isSelected = currentActiveStatus == status
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSelected) neonAccent else Color(0x10FFFFFF))
                                                .border(
                                                    1.dp,
                                                    if (isSelected) neonAccent else Color(0x20FFFFFF),
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .clickable {
                                                    viewModel.setManualActiveStatus(status)
                                                    Toast.makeText(context, "Context updated to: $status", Toast.LENGTH_SHORT).show()
                                                }
                                                .testTag("status_chip_${status.replace(" ", "_").lowercase()}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = status,
                                                color = if (isSelected) Color.White else textSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // PART 3: NATIVE CONTACT PICKER
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(glassCardBg)
                            .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "TRUSTED CONTACT PHONEBOOK PICKER",
                            color = neonAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )

                        Text(
                            text = "Add whitelisted contacts securely from your device's address book. Prahari will automatically capture the name and phone number.",
                            color = textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )

                        Button(
                            onClick = {
                                val hasContactsPermission = context.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
                                if (hasContactsPermission) {
                                    val intent = Intent(Intent.ACTION_PICK, android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                                    contactPickerLauncher.launch(intent)
                                } else {
                                    contactPermissionLauncher.launch(android.Manifest.permission.READ_CONTACTS)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = neonAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("select_from_phonebook_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContactPhone,
                                contentDescription = "Select from Phonebook",
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                "SELECT FROM PHONEBOOK",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                }

                // PART 4: TRUSTED CONTACTS LIST
                item {
                    Text(
                        text = "TRUSTED WHITELISTED CONTACTS (${trustedContacts.size})",
                        color = textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }

                if (trustedContacts.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(glassCardBg)
                                .border(1.dp, glassCardBorder, RoundedCornerShape(16.dp)),
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContactPhone,
                                    contentDescription = "No contacts",
                                    tint = textSecondary,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "No Trusted Contacts",
                                    color = textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Whitelisted calls from contacts added here will be handled by the Intelligent Assistant when you drive.",
                                    color = textSecondary,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                } else {
                    items(trustedContacts) { contact ->
                        ContactItemRow(
                            contact = contact,
                            onDelete = {
                                viewModel.deleteTrustedContact(contact.phoneNumber)
                                Toast.makeText(context, "Removed ${contact.name}", Toast.LENGTH_SHORT).show()
                            },
                            onUpdate = { updated ->
                                viewModel.updateTrustedContact(updated)
                            },
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            glassCardBg = glassCardBg,
                            glassCardBorder = glassCardBorder,
                            neonAccent = neonAccent
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionStatusRow(
    title: String,
    description: String,
    isGranted: Boolean,
    onGrantClick: () -> Unit,
    textPrimary: Color,
    textSecondary: Color,
    neonAccent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = if (isGranted) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = if (isGranted) "Granted" else "Requires setup",
                    tint = if (isGranted) Color(0xFF00FF66) else Color(0xFFFF9900),
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = description,
                color = textSecondary,
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Button(
            onClick = onGrantClick,
            enabled = !isGranted,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0x1AFFFFFF),
                disabledContainerColor = Color(0x05FFFFFF),
                contentColor = textPrimary,
                disabledContentColor = Color(0xFF00FF66)
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.height(36.dp),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            Text(
                text = if (isGranted) "ACTIVE" else "CONFIGURE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ContactItemRow(
    contact: TrustedContactEntity,
    onDelete: () -> Unit,
    onUpdate: (TrustedContactEntity) -> Unit,
    textPrimary: Color,
    textSecondary: Color,
    glassCardBg: Color,
    glassCardBorder: Color,
    neonAccent: Color
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(glassCardBg)
            .border(1.dp, glassCardBorder, RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header Row (Name, Info, Delete)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0x12FFFFFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (contact.isVip) Icons.Default.Stars else Icons.Default.Person,
                            contentDescription = null,
                            tint = if (contact.isVip) Color(0xFFFFD700) else textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = contact.name,
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            if (contact.isVip) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0x20FFD700))
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "VIP",
                                        color = Color(0xFFFFD700),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Text(
                            text = contact.phoneNumber,
                            color = textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x0AFFFFFF))
                        .size(36.dp)
                        .testTag("delete_${contact.phoneNumber}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete contact",
                        tint = Color(0xFFFF3366),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Divider(color = Color(0x10FFFFFF), thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            // Subtitle: Communication Channels
            Text(
                text = "COMMUNICATION CHANNELS",
                color = neonAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // Switch: Allow WhatsApp Replies
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Allow WhatsApp Replies",
                        color = textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Enable AI auto-replies over WhatsApp.",
                        color = textSecondary,
                        fontSize = 10.sp
                    )
                }
                Switch(
                    checked = contact.allowWhatsApp,
                    onCheckedChange = { checked ->
                        onUpdate(contact.copy(allowWhatsApp = checked))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = neonAccent,
                        uncheckedThumbColor = textSecondary,
                        uncheckedTrackColor = Color(0x20FFFFFF)
                    ),
                    modifier = Modifier.scale(0.85f).testTag("whatsapp_switch_${contact.phoneNumber}")
                )
            }

            // Switch: Allow SMS Replies
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Allow SMS Replies",
                        color = textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Enable AI auto-replies over standard SMS.",
                        color = textSecondary,
                        fontSize = 10.sp
                    )
                }
                Switch(
                    checked = contact.allowSms,
                    onCheckedChange = { checked ->
                        onUpdate(contact.copy(allowSms = checked))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = neonAccent,
                        uncheckedThumbColor = textSecondary,
                        uncheckedTrackColor = Color(0x20FFFFFF)
                    ),
                    modifier = Modifier.scale(0.85f).testTag("sms_switch_${contact.phoneNumber}")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Divider(color = Color(0x10FFFFFF), thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            // Subtitle: Access Policy Controls
            Text(
                text = "GRANULAR ACCESS POLICY",
                color = neonAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // Switch 1: VIP Status
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VIP Status",
                        color = textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Enable respectful VIP & Family protocol.",
                        color = textSecondary,
                        fontSize = 10.sp
                    )
                }
                Switch(
                    checked = contact.isVip,
                    onCheckedChange = { checked ->
                        onUpdate(contact.copy(isVip = checked))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = neonAccent,
                        uncheckedThumbColor = textSecondary,
                        uncheckedTrackColor = Color(0x20FFFFFF)
                    ),
                    modifier = Modifier.scale(0.85f).testTag("vip_switch_${contact.phoneNumber}")
                )
            }

            // Switch 2: Share Live Location
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Share Live Location",
                        color = textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Allow Prahari to share exact Google Maps link.",
                        color = textSecondary,
                        fontSize = 10.sp
                    )
                }
                Switch(
                    checked = contact.canSeeLocation,
                    onCheckedChange = { checked ->
                        onUpdate(contact.copy(canSeeLocation = checked))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = neonAccent,
                        uncheckedThumbColor = textSecondary,
                        uncheckedTrackColor = Color(0x20FFFFFF)
                    ),
                    modifier = Modifier.scale(0.85f).testTag("location_switch_${contact.phoneNumber}")
                )
            }

            // Switch 3: Share Device Status
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Share Device Status",
                        color = textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Allow sharing battery and power states.",
                        color = textSecondary,
                        fontSize = 10.sp
                    )
                }
                Switch(
                    checked = contact.canSeeDeviceStatus,
                    onCheckedChange = { checked ->
                        onUpdate(contact.copy(canSeeDeviceStatus = checked))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = neonAccent,
                        uncheckedThumbColor = textSecondary,
                        uncheckedTrackColor = Color(0x20FFFFFF)
                    ),
                    modifier = Modifier.scale(0.85f).testTag("device_switch_${contact.phoneNumber}")
                )
            }

            // Switch 4: Ghost Hand Remote Commands
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ghost Hand Remote Controls",
                        color = textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Allow executing offline hardware commands.",
                        color = textSecondary,
                        fontSize = 10.sp
                    )
                }
                Switch(
                    checked = contact.allowRemoteCommands,
                    onCheckedChange = { checked ->
                        onUpdate(contact.copy(allowRemoteCommands = checked))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = neonAccent,
                        uncheckedThumbColor = textSecondary,
                        uncheckedTrackColor = Color(0x20FFFFFF)
                    ),
                    modifier = Modifier.scale(0.85f).testTag("ghost_hand_switch_${contact.phoneNumber}")
                )
            }
            
            // Sub-permissions for Ghost Hand (conditionally visible)
            androidx.compose.animation.AnimatedVisibility(visible = contact.allowRemoteCommands) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    // Flashlight
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "🔦 Allow Flashlight Controls", color = textSecondary, fontSize = 12.sp)
                        Switch(
                            checked = contact.allowFlashlight,
                            onCheckedChange = { checked -> onUpdate(contact.copy(allowFlashlight = checked)) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White, checkedTrackColor = neonAccent,
                                uncheckedThumbColor = textSecondary, uncheckedTrackColor = Color(0x20FFFFFF)
                            ),
                            modifier = Modifier.scale(0.7f).testTag("ghost_hand_flash_${contact.phoneNumber}")
                        )
                    }
                    // Volume
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "🔊 Allow Volume Controls", color = textSecondary, fontSize = 12.sp)
                        Switch(
                            checked = contact.allowVolume,
                            onCheckedChange = { checked -> onUpdate(contact.copy(allowVolume = checked)) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White, checkedTrackColor = neonAccent,
                                uncheckedThumbColor = textSecondary, uncheckedTrackColor = Color(0x20FFFFFF)
                            ),
                            modifier = Modifier.scale(0.7f).testTag("ghost_hand_vol_${contact.phoneNumber}")
                        )
                    }
                    // Network
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "🌐 Allow Network Toggles (Data/BT)", color = textSecondary, fontSize = 12.sp)
                        Switch(
                            checked = contact.allowNetworkToggles,
                            onCheckedChange = { checked -> onUpdate(contact.copy(allowNetworkToggles = checked)) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White, checkedTrackColor = neonAccent,
                                uncheckedThumbColor = textSecondary, uncheckedTrackColor = Color(0x20FFFFFF)
                            ),
                            modifier = Modifier.scale(0.7f).testTag("ghost_hand_net_${contact.phoneNumber}")
                        )
                    }
                    
                    // Camera
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "📷 Allow Camera Assistance (Opt-In)", color = textSecondary, fontSize = 12.sp)
                        Switch(
                            checked = contact.isCameraConsentGranted,
                            onCheckedChange = { checked -> onUpdate(contact.copy(isCameraConsentGranted = checked)) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White, checkedTrackColor = neonAccent,
                                uncheckedThumbColor = textSecondary, uncheckedTrackColor = Color(0x20FFFFFF)
                            ),
                            modifier = Modifier.scale(0.7f).testTag("ghost_hand_camera_${contact.phoneNumber}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Divider(color = Color(0x10FFFFFF), thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            // Custom AI Instructions Input
            val context = LocalContext.current
            val keyboardController = LocalSoftwareKeyboardController.current
            val focusManager = LocalFocusManager.current

            var localContextText by remember(contact.phoneNumber) { mutableStateOf(contact.customContext) }
            val isModified = localContextText != contact.customContext

            var showSavedFeedback by remember { mutableStateOf(false) }

            LaunchedEffect(showSavedFeedback) {
                if (showSavedFeedback) {
                    kotlinx.coroutines.delay(2000)
                    showSavedFeedback = false
                }
            }

            OutlinedTextField(
                value = localContextText,
                onValueChange = { 
                    localContextText = it
                },
                label = {
                    Text(
                        text = "Custom AI Instructions / Relationship (Optional)",
                        fontSize = 11.sp
                    )
                },
                placeholder = {
                    Text(
                        text = "He is my childhood friend, talk to him casually...",
                        color = textSecondary,
                        fontSize = 11.sp
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_context_input_${contact.phoneNumber}"),
                maxLines = 3,
                singleLine = false,
                textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, color = textPrimary),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedBorderColor = neonAccent,
                    unfocusedBorderColor = if (isModified) neonAccent.copy(alpha = 0.5f) else Color(0x30FFFFFF),
                    focusedLabelColor = neonAccent,
                    unfocusedLabelColor = textSecondary,
                    cursorColor = neonAccent
                ),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                            onUpdate(contact.copy(customContext = localContextText))
                            showSavedFeedback = true
                            Toast.makeText(context, "Instructions Saved Successfully!", Toast.LENGTH_SHORT).show()
                        },
                        enabled = isModified || showSavedFeedback,
                        modifier = Modifier.testTag("save_context_button_${contact.phoneNumber}")
                    ) {
                        Icon(
                            imageVector = if (showSavedFeedback) Icons.Default.Check else Icons.Default.Save,
                            contentDescription = "Save custom context",
                            tint = if (showSavedFeedback) Color(0xFF00FF66) else if (isModified) neonAccent else textSecondary.copy(alpha = 0.4f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )
        }
    }
}
