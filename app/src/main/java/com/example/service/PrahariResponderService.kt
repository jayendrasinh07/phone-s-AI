package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.data.DebugLogManager
import com.example.data.repository.PrahariRepository
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Context-Aware Spatial Telemetry Engine (PrahariResponderService)
 * Zero-Drain Event-Driven Architecture for Location, Speed & AI Auto-Reply.
 */
object PrahariResponderService {

    // Regex patterns to identify location inquiry intent
    private val LOCATION_INTENT_REGEX = Regex(
        "(?i).*(where are you|location|where r u|kahan ho|kahan h|pos|position|where).*",
        RegexOption.IGNORE_CASE
    )

    /**
     * Step 1: The Event Interceptor & VIP Check
     */
    fun isLocationIntent(message: String): Boolean {
        return LOCATION_INTENT_REGEX.matches(message.trim())
    }

    suspend fun isVipContact(context: Context, sender: String, repository: PrahariRepository): Boolean {
        return withContext(Dispatchers.IO) {
            val contact = repository.getMatchingContact(sender)
            contact != null || repository.isSenderWhitelisted(sender)
        }
    }

    /**
     * Step 2: Single-Ping Fused Location (Zero-Drain Battery Saver)
     * Hits GPS hardware exactly once using PRIORITY_HIGH_ACCURACY and turns off immediately.
     */
    suspend fun fetchSingleLocationPing(fusedLocationClient: FusedLocationProviderClient): Location? {
        return withContext(Dispatchers.IO) {
            try {
                // Single-ping high accuracy location request, avoiding continuous GPS background polling
                fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await()
            } catch (e: Exception) {
                null
            }
        }
    }

    /**
     * Step 3: The Assembly Pipeline (Coroutines on Dispatchers.IO)
     */
    suspend fun executeContextAwareAutoReply(
        context: Context,
        sender: String,
        message: String,
        repository: PrahariRepository
    ): String = withContext(Dispatchers.IO) {
        // 1. Fetch Single Location Ping
        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        val location = fetchSingleLocationPing(fusedLocationClient)

        // 2. Calculate speed in km/h to determine physical activity state
        val speedKmh = if (location != null && location.hasSpeed()) {
            (location.speed * 3.6f).roundToInt()
        } else {
            0
        }

        val activityState = when {
            speedKmh > 20 -> "DRIVING ($speedKmh km/h)"
            speedKmh in 3..20 -> "WALKING/CYCLING ($speedKmh km/h)"
            else -> "STILL (0-2 km/h)"
        }

        // 3. Android Geocoder Reverse-Geocoding for Street / Area Name
        val streetAreaName = if (location != null) {
            getStreetAreaFromLocation(context, location.latitude, location.longitude)
        } else {
            "Unknown Area (GPS Unavailable)"
        }

        val locationUrl = if (location != null) {
            "https://maps.google.com/?q=${location.latitude},${location.longitude}"
        } else {
            "Location unavailable"
        }

        // 4. Construct Context Payload
        val spatialContext = "Location: $streetAreaName | Activity: $activityState | Map: $locationUrl"
        DebugLogManager.log(context, "[SPATIAL-TELEMETRY] $spatialContext")

        // 5. Query AI Engine with merged spatial context
        val aiReply = PrahariAIEngine.generateResponse(
            context = context,
            senderName = sender,
            incomingMessage = message,
            physicalStatus = activityState,
            locationUrl = locationUrl,
            channel = "WhatsApp"
        )

        aiReply
    }

    /**
     * Helper: Reverse Geocode coordinates to a human-readable street/area name using Android Geocoder
     */
    @Suppress("DEPRECATION")
    private suspend fun getStreetAreaFromLocation(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String = withContext(Dispatchers.IO) {
        try {
            if (!Geocoder.isPresent()) return@withContext "Lat: $latitude, Lng: $longitude"

            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                var areaResult = "Lat: $latitude, Lng: $longitude"
                geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                    if (addresses.isNotEmpty()) {
                        val addr = addresses[0]
                        areaResult = formatAddress(addr)
                    }
                }
                areaResult
            } else {
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                if (!addresses.isNullOrEmpty()) {
                    formatAddress(addresses[0])
                } else {
                    "Lat: $latitude, Lng: $longitude"
                }
            }
        } catch (e: Exception) {
            "Lat: $latitude, Lng: $longitude"
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun runLocationDiagnostics(context: Context, fusedClient: FusedLocationProviderClient): String {
        val report = StringBuilder("🛠️ PRAHARI FULL DEBUG:\n\n")

        try {
            // 1. Permission Checks
            val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val hasBg = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
            report.append("👉 P1 (Fine Loc): $hasFine\n")
            report.append("👉 P2 (BG Loc): $hasBg\n\n")

            // 2. Hardware Provider Checks
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val isGpsOn = lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
            val isNetOn = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            report.append("👉 H1 (GPS Radio): $isGpsOn\n")
            report.append("👉 H2 (Net Radio): $isNetOn\n\n")

            // 3. Last Known Cache Probe
            try {
                val lastLoc = fusedClient.lastLocation.await()
                report.append("👉 C1 (Cache): ${if (lastLoc != null) "EXISTS" else "NULL/EMPTY"}\n")
            } catch (e: Exception) {
                report.append("👉 C1 (Cache): ERROR - ${e.javaClass.simpleName}\n")
            }

            // 4. Active Ping Probe (with 5-second strict timeout)
            try {
                report.append("👉 A1 (Active Ping): ")
                val pingLoc = withTimeoutOrNull(5000L) {
                    fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).await()
                }
                report.append(if (pingLoc != null) "SUCCESS\n" else "TIMEOUT/NULL\n")
            } catch (e: Exception) {
                report.append("ERROR - ${e.javaClass.simpleName}\n")
            }

        } catch (e: Exception) {
            report.append("\nCRITICAL CRASH: ${e.message}")
        }

        return report.toString()
    }

    @SuppressLint("MissingPermission")
    suspend fun getBruteForceLocation(context: Context): Location? {
        return withTimeoutOrNull(10000L) { // 10-second hard limit
            suspendCancellableCoroutine { continuation ->
                val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

                val isNetworkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                val isGpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)

                // We FORCE the Network Provider first because it works instantly indoors via Wi-Fi/Cell Towers
                val provider = when {
                    isNetworkEnabled -> LocationManager.NETWORK_PROVIDER
                    isGpsEnabled -> LocationManager.GPS_PROVIDER
                    else -> {
                        continuation.resume(null)
                        return@suspendCancellableCoroutine
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    // API 30+ Modern Hardware Request (Bypasses most GMS throttling)
                    val cancellationSignal = android.os.CancellationSignal()
                    locationManager.getCurrentLocation(
                        provider,
                        cancellationSignal,
                        ContextCompat.getMainExecutor(context)
                    ) { location ->
                        if (continuation.isActive) continuation.resume(location)
                    }
                    continuation.invokeOnCancellation { cancellationSignal.cancel() }
                } else {
                    // Legacy Hard-Request for older devices
                    val listener = object : android.location.LocationListener {
                        override fun onLocationChanged(loc: Location) {
                            if (continuation.isActive) continuation.resume(loc)
                            locationManager.removeUpdates(this)
                        }
                        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                        override fun onProviderEnabled(provider: String) {}
                        override fun onProviderDisabled(provider: String) {}
                    }
                    locationManager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                    continuation.invokeOnCancellation { locationManager.removeUpdates(listener) }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getAbsoluteLocation(context: Context, fusedClient: FusedLocationProviderClient): Location? {
        // Attempt 1: Direct OS Hardware Location via LocationManager (Bypasses GMS Doze/Throttling)
        var location = getBruteForceLocation(context)

        // Attempt 2: If OS Hardware fetch fails, grab the Fused Client Last Known Cache
        if (location == null) {
            try {
                location = fusedClient.lastLocation.await()
            } catch (e: Exception) {
                location = null
            }
        }

        return location
    }

    /**
     * Step 1 to 5: generateSmartLocationReply Pipeline (Zero Battery Drain)
     */
    suspend fun generateSmartLocationReply(
        context: Context,
        fusedLocationClient: FusedLocationProviderClient,
        senderName: String = "VIP Contact",
        contactInstructions: String = "No special instructions provided.",
        isLiveLocationAllowed: Boolean = true
    ): String = withContext(Dispatchers.IO) {
        val location = getAbsoluteLocation(context, fusedLocationClient)

        // --- FALLBACK PROMPT UPDATE ---
        if (location == null) {
            val fallbackPrompt = """
                You are Prahari, the intelligent assistant for Jayendrasinh (referred to as 'Boss'). 
                Context: The user asked for Boss's location. Phone is in background deep sleep and GPS location is currently unavailable. 
                
                Task: Write a natural, respectful 1-line reply in Hindi/Hinglish stating Boss is currently busy or in transit.
                
                🚨 CRITICAL CONTACT INSTRUCTIONS (HIGHEST PRIORITY):
                $contactInstructions
                
                GENERAL RULES:
                1. You MUST explicitly use the word "Boss" (or "Jayendrasinh Sir") as the subject of your sentence so the user knows who you are talking about.
                2. Do NOT start the sentence with the sender's name unless the CRITICAL INSTRUCTIONS above explicitly tell you to (e.g., "Address as Ma'am").
                3. Correct Example: "Boss abhi safar mein hain." OR "Ma'am, Boss abhi safar mein hain."
                4. Incorrect Example: "Abhi safar mein hain." (Missing the subject!)
                5. No emojis. Always use 'Honorific Plural' form for respect.
            """.trimIndent()
            
            return@withContext fetchFromGroqAPI(context, fallbackPrompt)
        }

        // Step 2: Physics & Activity Math
        val speedMs = if (location.hasSpeed()) location.speed else 0f
        val speedKmh = speedMs * 3.6f

        val activity = when {
            speedKmh <= 2.5f -> "STILL"
            speedKmh <= 10.0f -> "WALKING"
            speedKmh <= 30.0f -> "SLOW_TRAFFIC"
            else -> "DRIVING"
        }

        // Step 3: Native OS Reverse Geocoding
        val geocoderName = getInternalAddress(context, location.latitude, location.longitude)

        // Handle background failure gracefully
        if (geocoderName == "SYSTEM_GEOCODER_FAILED" || geocoderName == "LOCATION_NOT_FOUND") {
            return@withContext "⚠️ Boss abhi safar mein hain ya network area se bahar hain. \n📍 Live: https://maps.google.com/?q=${location.latitude},${location.longitude}"
        }

        // Step 4: Conditional AI System Prompt Assembly
        val aiSystemPrompt = """
            You are Prahari, the intelligent assistant for Jayendrasinh (referred to as 'Boss'). 
            
            Live Telemetry:
            - Activity: $activity
            - EXACT PINPOINT LOCATION: $geocoderName
            
            🚨 CRITICAL CONTACT INSTRUCTIONS (HIGHEST PRIORITY):
            $contactInstructions
            
            Task: Write a natural 1-line reply in Hindi/Hinglish stating exactly where Boss is.
            
            GENERAL RULES:
            1. You MUST explicitly use the word "Boss" (or "Jayendrasinh Sir") as the subject of the sentence. Never drop the subject!
            2. You MUST include the EXACT PINPOINT LOCATION naturally. Do not alter the location text.
            3. Do NOT start the sentence with the sender's name unless explicitly demanded in the CRITICAL INSTRUCTIONS. 
            4. Correct Example: "Boss abhi [EXACT PINPOINT LOCATION] par ruke hue hain."
            5. Incorrect Example: "Abhi [EXACT PINPOINT LOCATION] par ruke hue hain." (Do not do this!)
            6. No emojis. Do not include the live link. Always use 'Honorific Plural' form (e.g., "kaise hain").
        """.trimIndent()

        // Step 5: Final String Assembly with Conditional Link Appending
        val aiGeneratedText = fetchFromGroqAPI(context, aiSystemPrompt)

        var finalReply = aiGeneratedText
        if (isLiveLocationAllowed) {
            val lat = location.latitude
            val lng = location.longitude
            finalReply += "\n📍 Live: https://maps.google.com/?q=$lat,$lng"
        }

        return@withContext finalReply
    }

    suspend fun generateGeneralChatReply(
        context: Context,
        messageText: String,
        senderName: String,
        contactInstructions: String,
        isGhostHandEnabled: Boolean,       // NEW: Pass this from DB
        isDeviceStatusEnabled: Boolean     // NEW: Pass this from DB
    ): String = withContext(Dispatchers.IO) {

        val hardwareStatus = if (isGhostHandEnabled) "GRANTED" else "DENIED (Do not attempt to turn on flashlight, volume, etc.)"
        val deviceStatus = if (isDeviceStatusEnabled) "GRANTED" else "DENIED (Do not attempt to read battery, network, etc.)"

        val aiSystemPrompt = """
            You are Prahari, the AI assistant on Jayendrasinh's (Boss) phone.
            Sender '$senderName' said: "$messageText"

            SYSTEM PERMISSIONS (CRITICAL):
            - Hardware Control (Flashlight, etc.): $hardwareStatus
            - Device Status (Battery, Network): $deviceStatus

            🚨 CONTACT INSTRUCTIONS: 
            $contactInstructions

            RULES:
            1. If the user asks for Hardware Control or Device Status but it is DENIED, reply naturally that you currently do not have system access or Boss has restricted this feature. 
            2. Example of Denial: "Abhi mere paas system ka access nahi hai." OR "Main phone ki battery/flashlight check nahi kar paa raha hoon."
            3. NEVER ask the sender for permission to access the phone. You only take orders from Boss.
            4. Keep replies short, professional, and ALWAYS use Honorific Plural Hindi/Hinglish (e.g., "Aap kaise hain"). No emojis.
        """.trimIndent()

        return@withContext fetchFromGroqAPI(context, aiSystemPrompt)
    }

    private suspend fun fetchFromGroqAPI(context: Context, prompt: String): String {
        return try {
            val key = com.example.BuildConfig.GROQ_API_KEY.trim('"', '\'')
            if (key.isNotBlank() && key != "null" && key != "MY_GROQ_API_KEY") {
                GroqApiClient.generateResponse(
                    context = context,
                    systemInstructionText = "You are Prahari AI, an automated executive assistant.",
                    userPrompt = prompt,
                    apiKey = key
                )
            } else {
                "Boss abhi raaste me (transit) hain."
            }
        } catch (e: Exception) {
            "Boss abhi raaste me (transit) hain."
        }
    }

    private fun formatAddress(address: Address): String {
        val feature = address.featureName ?: ""
        val subLocality = address.subLocality ?: address.locality ?: ""
        val city = address.adminArea ?: ""
        return listOfNotNull(feature.ifBlank { null }, subLocality.ifBlank { null }, city.ifBlank { null })
            .distinct()
            .joinToString(", ")
            .ifBlank { "Unknown Area" }
    }

    // Native OS Geocoder Engine
    suspend fun getInternalAddress(context: Context, lat: Double, lng: Double): String = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { continuation ->
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                
                // Helper function to format the address nicely
                fun processAddress(addresses: List<Address>?) {
                    if (!addresses.isNullOrEmpty()) {
                        val address = addresses[0]
                        val fullAddress = address.getAddressLine(0) ?: "LOCATION_NOT_FOUND"
                        
                        if (fullAddress != "LOCATION_NOT_FOUND") {
                            val parts = fullAddress.split(", ")
                            // Smart Truncation: Keep local details, remove State, Country, Pincode
                            if (parts.size >= 3) {
                                continuation.resume(parts.take(parts.size - 2).joinToString(", "))
                            } else {
                                continuation.resume(fullAddress)
                            }
                        } else {
                            continuation.resume("LOCATION_NOT_FOUND")
                        }
                    } else {
                        continuation.resume("LOCATION_NOT_FOUND")
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    // API 33+ Modern Listener Approach
                    geocoder.getFromLocation(lat, lng, 1) { addresses ->
                        if (continuation.isActive) processAddress(addresses)
                    }
                } else {
                    // Legacy Synchronous Approach
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(lat, lng, 1)
                    if (continuation.isActive) processAddress(addresses)
                }
                
            } catch (e: Exception) {
                if (continuation.isActive) continuation.resume("SYSTEM_GEOCODER_FAILED")
            }
        }
    }
}
