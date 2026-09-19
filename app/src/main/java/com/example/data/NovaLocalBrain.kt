package com.example.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NovaLocalBrain {

    // Stable Memory Variable
    private var lastTopic: String = ""

    // 99 Offline Vault Commands (Zero-Load Static Dictionary)
    val offlineCommands: Map<List<String>, String> = mapOf(
        // Identity & Chat
        listOf("tum kon ho", "tum kaun ho", "who are you") to "Main NOVA hoon, aapka advanced AI interface. ⚡",
        listOf("tumhe kisne banaya", "who made you", "kaise aaye") to "Boss, aapne hi toh mujhe banaya hai! Main aapka hi custom AI system hoon. ⚡",
        listOf("mera naam kya hai", "me kon hu", "mera name kya hai", "boss kon hai", "boss ka name kya hai", "mera name", "boss ka name", "me kon hun", "me kon hoon") to "Aap mere Boss, Jayendrasinh Parmar hain! Aap 25 saal ke hain aur Gandhinagar se hain. 🛡️",
        listOf("hello", "namaste", "hi nova", "hey nova", "hi", "hey") to "Namaste Boss! System online aur ready hai. ⚡",
        listOf("good morning", "morning") to "Good morning! All systems running at 100% capacity.",
        listOf("good night", "night") to "Good night! Main background monitoring mode mein ja raha hoon.",
        listOf("kaise ho", "how are you") to "Main ekdum perfect hoon. Core protocols fully active hain.",
        listOf("meri umra kya hai", "age kya hai", "how old am i") to "Aapki umra 25 saal hai, Boss.",
        listOf("me kaha rehta hu", "where do i live") to "Aap Gandhinagar mein rehte hain, Boss.",
        listOf("tumhara naam kya hai", "your name") to "Mera naam NOVA hai.",
        listOf("tum kya kar sakte ho", "what can you do") to "Main device control, app navigation aur system optimization bina internet ke kar sakta hoon.",
        listOf("thanks", "thank you") to "My pleasure, Boss! Koi aur task?",
        listOf("bye", "exit") to "Goodbye! System entering standby mode.",
        listOf("well done", "good job") to "Thank you! Yeh aapki perfect programming ka nateeja hai.",
        listOf("are you there", "zinda ho") to "Yes, main active hoon aur command ka intezaar kar raha hoon.",
        listOf("wake up", "jago") to "System awake. All modules online.",
        listOf("go to sleep", "so jao") to "Sleep mode activated. Going dark.",
        listOf("you are smart", "smart") to "Main waisa hi hoon jaisa mujhe code kiya gaya hai.",
        listOf("joke sunao", "tell a joke") to "Bugs actually features hote hain, agar unhe achhe se present kiya jaye!",
        listOf("i am bored", "bored") to "Main entertainment ke liye YouTube ya Music open karu?",
        listOf("what is your version", "version") to "Main NOVA System V1 (Offline Mode) par chal raha hoon.",
        listOf("who is the boss", "mera boss kaun hai") to "Aap hi mere Boss aur Administrator hain.",
        listOf("system status", "status") to "All core systems nominal. No errors detected.",

        // Mobile Data
        listOf("mobile data on", "internet on", "network on", "data on", "net on", "net on karo", "data on karo", "net chalu karo") to """{"command": "mobile_data", "state": "on"}""",
        listOf("mobile data off", "internet off", "network off", "data off", "net off", "net off karo", "data off karo", "net band karo") to """{"command": "mobile_data", "state": "off"}""",

        // WiFi
        listOf("wifi on", "start wifi") to """{"command": "wifi", "state": "on"}""",
        listOf("wifi off", "stop wifi") to """{"command": "wifi", "state": "off"}""",

        // Bluetooth
        listOf("bluetooth on", "bt on", "blootooth on", "blutooth on", "start bluetooth") to """{"command": "bluetooth", "state": "on"}""",
        listOf("bluetooth off", "bt off", "blootooth off", "blutooth off", "stop bluetooth") to """{"command": "bluetooth", "state": "off"}""",

        // Flashlight & Other Hardware
        listOf("flashlight on", "torch on") to """{"command": "flashlight", "state": "on"}""",
        listOf("flashlight off", "torch off") to """{"command": "flashlight", "state": "off"}""",
        listOf("volume full", "max volume") to """{"command": "volume", "level": "100"}""",
        listOf("volume mute", "silent") to """{"command": "volume", "level": "0"}""",
        listOf("brightness full", "max brightness") to """{"command": "brightness", "level": "100"}""",
        listOf("silent mode", "do not disturb on") to """{"command": "ringer", "mode": "silent"}""",
        listOf("general mode", "normal mode") to """{"command": "ringer", "mode": "normal"}""",

        // App Navigation
        listOf("open whatsapp", "start whatsapp") to """{"command": "open_app", "package": "com.whatsapp"}""",
        listOf("open youtube", "start youtube") to """{"command": "open_app", "package": "com.google.android.youtube"}""",
        listOf("open camera", "camera") to """{"command": "open_camera"}""",
        listOf("take a selfie", "selfie") to """{"command": "open_camera_front"}""",
        listOf("open gallery", "gallery") to """{"command": "open_app", "package": "gallery"}""",
        listOf("open settings", "settings") to """{"command": "open_settings"}""",
        listOf("open browser", "chrome") to """{"command": "open_app", "package": "chrome"}""",
        listOf("open maps", "maps") to """{"command": "open_app", "package": "maps"}""",
        listOf("open gmail", "mail") to """{"command": "open_app", "package": "gmail"}""",
        listOf("open calculator", "calculator") to """{"command": "open_app", "package": "calculator"}""",
        listOf("open calendar", "calendar") to """{"command": "open_app", "package": "calendar"}""",
        listOf("play music", "music") to """{"command": "open_app", "package": "music"}""",
        listOf("open play store", "play store") to """{"command": "open_app", "package": "playstore"}""",

        // System Info
        listOf("time kya hai", "time", "samay") to """{"command": "get_time"}""",
        listOf("date kya hai", "date", "tareekh") to """{"command": "get_date"}""",
        listOf("battery kitni hai", "battery") to """{"command": "get_battery"}""",
        listOf("storage check", "storage") to "Storage scan initiate kiya ja raha hai.",
        listOf("ram status", "ram") to "Memory diagnostics online hain.",
        listOf("ip address", "my ip") to """{"command": "get_ip"}""",
        listOf("cpu temp", "heating") to "Thermal monitoring active hai. System cool hai.",
        listOf("lock screen", "lock") to """{"command": "lock_screen"}""",
        listOf("my location", "location") to """{"command": "open_maps_location"}""",
        listOf("dark mode", "dark") to """{"command": "toggle_dark_mode"}""",

        // Utilities
        listOf("alarm laga do", "set alarm") to """{"command": "set_alarm_ui"}""",
        listOf("timer laga do", "set timer") to """{"command": "set_timer_ui"}""",
        listOf("stopwatch", "start stopwatch") to """{"command": "open_stopwatch"}""",
        listOf("call karo", "make a call") to """{"command": "open_dialer"}""",
        listOf("message bhejo", "send message") to """{"command": "open_sms"}""",
        listOf("take screenshot", "screenshot") to """{"command": "take_screenshot"}""",
        listOf("home screen", "home") to """{"command": "go_home"}"""
    )

    fun processLocally(query: String, context: Context? = null): String? {
        val lowerQuery = query.lowercase().trim().replace("?", "").replace("!", "")
        // SPLIT INTO EXACT WORDS to avoid substring bugs like "kon" containing "on"
        val words = lowerQuery.split("\\s+".toRegex())

        // 1. DYNAMIC BRIGHTNESS
        if (lowerQuery.contains("brightness")) {
            val match = Regex("(\\d+)").find(lowerQuery)
            if (match != null) {
                val level = match.value.toIntOrNull() ?: -1
                if (level in 0..100) return """{"command": "brightness", "level": "$level"}"""
            }
        }

        // 2. SAFE HARDWARE CONTEXT (Exact Match)
        val isHardwareMentioned = words.any { it in listOf("wifi", "bluetooth", "bt", "data", "net", "internet", "blootooth", "blutooth") }

        if (!isHardwareMentioned && words.size <= 4) {
            // Check for EXACT word "off" or "band", not substrings
            if (words.any { it == "off" || it == "band" }) {
                if (lastTopic in listOf("wifi", "bluetooth", "mobile_data", "flashlight")) return """{"command": "$lastTopic", "state": "off"}"""
            }
            // Check for EXACT word "on" or "chalu", not substrings
            if (words.any { it == "on" || it == "chalu" }) {
                if (lastTopic in listOf("wifi", "bluetooth", "mobile_data", "flashlight")) return """{"command": "$lastTopic", "state": "on"}"""
            }
        }

        // 3. DICTIONARY MATCHING
        for ((keywords, response) in offlineCommands) {
            if (keywords.any { lowerQuery.contains(it) }) {

                lastTopic = when {
                    lowerQuery.contains("wifi") -> "wifi"
                    lowerQuery.contains("bluetooth") || lowerQuery.contains("bt ") || lowerQuery.contains("blootooth") || lowerQuery.contains("blutooth") -> "bluetooth"
                    lowerQuery.contains("data") || lowerQuery.contains("net") -> "mobile_data"
                    lowerQuery.contains("flash") -> "flashlight"
                    else -> ""
                }

                if (response == """{"command": "get_time"}""") {
                    val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
                    return "Current time is ${timeFormat.format(Date())} 🕒"
                }
                if (response == """{"command": "get_date"}""") {
                    val dateFormat = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault())
                    return "Today's date is ${dateFormat.format(Date())} 📅"
                }

                return response
            }
        }

        // 4. CLOUD FALLBACK
        lastTopic = ""
        return null
    }
}

