package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.db.FaceEmbeddingEntity
import com.example.data.db.IntruderEntity
import com.example.data.db.NotificationEntity
import com.example.data.db.FaceAuthLogEntity
import com.example.data.db.TrustedContactEntity
import com.example.data.repository.PrahariRepository
import com.example.service.GuardianForegroundService
import com.example.voice.BedtimeScheduler
import com.example.voice.TtsManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File

class PrahariViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: PrahariRepository
    private val context: Context get() = getApplication()

    val allNotifications: StateFlow<List<NotificationEntity>>
    val intruderLogs: StateFlow<List<IntruderEntity>>
    val faceAuthLogs: StateFlow<List<FaceAuthLogEntity>>
    val allTrustedContacts: StateFlow<List<TrustedContactEntity>>
    val aiEngineStatus: StateFlow<String> = com.example.service.LlmRouter.activeEngineStatus
    
    private val _groqKeys = MutableStateFlow<List<String>>(emptyList())
    val groqKeys: StateFlow<List<String>> = _groqKeys

    private val _geminiKeys = MutableStateFlow<List<String>>(emptyList())
    val geminiKeys: StateFlow<List<String>> = _geminiKeys

    private val _llmEnginePreference = MutableStateFlow("AUTO")
    val llmEnginePreference: StateFlow<String> = _llmEnginePreference

    private val _isUserDriving = MutableStateFlow(false)
    val isUserDriving: StateFlow<Boolean> = _isUserDriving

    private val _currentActiveStatus = MutableStateFlow("Active 🛡️")
    val currentActiveStatus: StateFlow<String> = _currentActiveStatus

    private val _smartAutoDetectEnabled = MutableStateFlow(true)
    val smartAutoDetectEnabled: StateFlow<Boolean> = _smartAutoDetectEnabled

    val isServiceActive: StateFlow<Boolean> = GuardianForegroundService.serviceRunning
    val isGuardArmed: StateFlow<Boolean> = GuardianForegroundService.isGuardArmed
    val isRobotEnabled: StateFlow<Boolean> = GuardianForegroundService.isRobotEnabled

    // Real-time security status (Active, Locked, Monitoring)
    private val _simulatedSecurityState = MutableStateFlow("Active")
    val simulatedSecurityState: StateFlow<String> = _simulatedSecurityState

    fun setSecurityState(state: String) {
        _simulatedSecurityState.value = state
    }

    // Configuration states
    private val _intruderGuardEnabled = MutableStateFlow(true)
    val intruderGuardEnabled: StateFlow<Boolean> = _intruderGuardEnabled

    private val _bedtimeAlertEnabled = MutableStateFlow(true)
    val bedtimeAlertEnabled: StateFlow<Boolean> = _bedtimeAlertEnabled

    private val _bedtimeTime = MutableStateFlow("23:00")
    val bedtimeTime: StateFlow<String> = _bedtimeTime

    private val _bedtimePhrase = MutableStateFlow("Boss, sone ka time ho gaya hai. Kal ke liye energy bacha ke rakho.")
    val bedtimePhrase: StateFlow<String> = _bedtimePhrase

    val isBedtimeTriggered: StateFlow<Boolean> = com.example.voice.BedtimeAlertManager.isBedtimeTriggered
    val triggeredBedtimePhrase: StateFlow<String> = com.example.voice.BedtimeAlertManager.triggeredPhrase

    // Calming Mode and Robot Customizations
    private val _isCalmingModeActive = MutableStateFlow(false)
    val isCalmingModeActive: StateFlow<Boolean> = _isCalmingModeActive

    private val _robotThemeColor = MutableStateFlow("#2D7FF9")
    val robotThemeColor: StateFlow<String> = _robotThemeColor

    private val _robotVoicePitch = MutableStateFlow(1.0f)
    val robotVoicePitch: StateFlow<Float> = _robotVoicePitch

    private val _robotVoiceSpeed = MutableStateFlow(1.0f)
    val robotVoiceSpeed: StateFlow<Float> = _robotVoiceSpeed

    // Interactive AI Security Robot State flows
    private val _robotMood = MutableStateFlow<com.example.ui.components.RobotState>(com.example.ui.components.RobotState.HAPPY)
    val robotMood: StateFlow<com.example.ui.components.RobotState> = _robotMood

    private val _aiRobotReply = MutableStateFlow<String>("Namaste Boss! 🛡️ Main active hoon aur aapki suraksha monitor kar raha hoon.")
    val aiRobotReply: StateFlow<String> = _aiRobotReply

    private val _isAiLoading = MutableStateFlow<Boolean>(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading

    fun queryPrahariBot(userQuery: String) {
        if (userQuery.isBlank()) return
        _isAiLoading.value = true
        _robotMood.value = com.example.ui.components.RobotState.TALKING
        _aiRobotReply.value = "Thinking, Boss... ⚡"

        viewModelScope.launch {
            try {
                val response = com.example.ai.GeminiManager.getSmartReply(userQuery)
                _aiRobotReply.value = response
                
                // Smartly determine facial mood based on content!
                val respLower = response.lowercase()
                _robotMood.value = when {
                    respLower.contains("danger") || respLower.contains("alert") || respLower.contains("intruder") || respLower.contains("siren") || respLower.contains("warning") || respLower.contains("police") -> {
                        com.example.ui.components.RobotState.WARNING
                    }
                    respLower.contains("scan") || respLower.contains("monitor") || respLower.contains("verify") || respLower.contains("detect") || respLower.contains("track") -> {
                        com.example.ui.components.RobotState.ALERT
                    }
                    respLower.contains("sleep") || respLower.contains("bedtime") || respLower.contains("shubh") || respLower.contains("night") || respLower.contains("relax") || respLower.contains("dim") || respLower.contains("sone") -> {
                        com.example.ui.components.RobotState.SLEEPING
                    }
                    else -> {
                        com.example.ui.components.RobotState.HAPPY
                    }
                }
                
                // Automatically speak the response using our customizable TTS pitch & speed
                com.example.voice.TtsManager.getInstance(context).speak(
                    response.replace("🛡️", "").replace("😴", "").replace("🚨", "").replace("📊", "").replace("🙏", "").replace("✨", "").replace("🔐", "").replace("👁️", "").replace("🤖", "").replace("🦾", "").replace("⚡", "")
                )
            } catch (e: Exception) {
                _aiRobotReply.value = "Sorry Boss, connect nahi ho pa raha hai. But main aapki protection me active hoon!"
                _robotMood.value = com.example.ui.components.RobotState.HAPPY
            } finally {
                _isAiLoading.value = false
            }
        }
    }

    fun setRobotMood(mood: com.example.ui.components.RobotState) {
        _robotMood.value = mood
    }

    fun setRobotReply(text: String) {
        _aiRobotReply.value = text
    }

    fun triggerBedtimeAlert(phrase: String) {
        com.example.voice.BedtimeAlertManager.triggerAlert(phrase)
    }

    fun dismissBedtimeAlert() {
        com.example.voice.BedtimeAlertManager.dismissAlert()
    }

    private val _confidenceThreshold = MutableStateFlow(0.75f)
    val confidenceThreshold: StateFlow<Float> = _confidenceThreshold

    private val _voiceMfaEnabled = MutableStateFlow(true)
    val voiceMfaEnabled: StateFlow<Boolean> = _voiceMfaEnabled

    private val _voiceMfaPassphrase = MutableStateFlow("prahari shield unlock")
    val voiceMfaPassphrase: StateFlow<String> = _voiceMfaPassphrase

    private val _isFaceEnrolled = MutableStateFlow(false)
    val isFaceEnrolled: StateFlow<Boolean> = _isFaceEnrolled

    init {
        val database = AppDatabase.getDatabase(application)
        repository = PrahariRepository(database)

        allNotifications = repository.allNotifications
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        intruderLogs = repository.allIntruderLogs
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        faceAuthLogs = repository.allFaceAuthLogs
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allTrustedContacts = repository.allTrustedContacts
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Load config on startup and bind reactive flows
        viewModelScope.launch {
            repository.getSettingFlow("current_active_status", "Active 🛡️").collect { status ->
                _currentActiveStatus.value = status
            }
        }
        viewModelScope.launch {
            repository.getSettingFlow("smart_auto_detect_enabled", "true").collect { enabledStr ->
                _smartAutoDetectEnabled.value = enabledStr == "true"
            }
        }
        viewModelScope.launch {
            repository.getSettingFlow("is_user_driving", "false").collect { drivingStr ->
                _isUserDriving.value = drivingStr == "true"
            }
        }

        viewModelScope.launch {
            _intruderGuardEnabled.value = repository.getSetting("intruder_guard_enabled", "true") == "true"
            _bedtimeAlertEnabled.value = repository.getSetting("bedtime_enabled", "true") == "true"
            _bedtimeTime.value = repository.getSetting("bedtime_time", "23:00")
            _bedtimePhrase.value = repository.getSetting("bedtime_phrase", "Boss, sone ka time ho gaya hai. Kal ke liye energy bacha ke rakho.")
            _confidenceThreshold.value = repository.getSetting("confidence_threshold", "0.75").toFloatOrNull() ?: 0.75f
            _voiceMfaEnabled.value = repository.getSetting("voice_mfa_enabled", "true") == "true"
            _voiceMfaPassphrase.value = repository.getSetting("voice_mfa_passphrase", "prahari shield unlock")
            
            _isCalmingModeActive.value = repository.getSetting("calming_mode_active", "false") == "true"
            _robotThemeColor.value = repository.getSetting("robot_theme_color", "#2D7FF9")
            _robotVoicePitch.value = repository.getSetting("robot_voice_pitch", "1.0").toFloatOrNull() ?: 1.0f
            _robotVoiceSpeed.value = repository.getSetting("robot_voice_speed", "1.0").toFloatOrNull() ?: 1.0f

            val prefs = context.getSharedPreferences("prahari_prefs", Context.MODE_PRIVATE)
            _groqKeys.value = com.example.service.LlmRouter.getKeys(context, "GROQ")
            _geminiKeys.value = com.example.service.LlmRouter.getKeys(context, "GEMINI")
            _llmEnginePreference.value = prefs.getString("LLM_ENGINE_PREFERENCE", "AUTO") ?: "AUTO"

            val enrolledEmbeddings = repository.getEmbeddings("owner")
            _isFaceEnrolled.value = enrolledEmbeddings.isNotEmpty()

            val savedGuard = repository.getSetting("is_guard_armed", "true") == "true"
            val savedRobot = repository.getSetting("is_robot_enabled", "true") == "true"
            GuardianForegroundService.setGuardArmed(context, savedGuard)
            GuardianForegroundService.setRobotEnabled(context, savedRobot)

            // Dynamic initial greeting based on actual system states
            val logs = repository.allIntruderLogs.firstOrNull() ?: emptyList()
            _aiRobotReply.value = if (logs.isNotEmpty()) {
                "Boss! 🚨 Alarming news! Maine ${logs.size} suspicious intrusion attempts detect kiye hain! Ek baar records check kijiye aur alert rahiye!"
            } else if (savedGuard) {
                "Namaste Boss! 🛡️ Main active hoon aur aapki privacy ko background se secure rakh raha hoon. Sab safe hai!"
            } else {
                "Aapki custom active protection abhi off hai, Boss! 😴 Koshish karein ki mujhe jald se jald activate karein taaki aapka phone aur data secure rahe!"
            }

            _robotMood.value = if (logs.isNotEmpty()) {
                com.example.ui.components.RobotState.WARNING
            } else if (savedGuard) {
                com.example.ui.components.RobotState.HAPPY
            } else {
                com.example.ui.components.RobotState.SLEEPING
            }
        }
    }

    fun saveCalmingModeActive(enabled: Boolean) {
        _isCalmingModeActive.value = enabled
        viewModelScope.launch {
            repository.saveSetting("calming_mode_active", enabled.toString())
        }
    }

    fun saveRobotThemeColor(colorHex: String) {
        _robotThemeColor.value = colorHex
        viewModelScope.launch {
            repository.saveSetting("robot_theme_color", colorHex)
            val sharedPrefs = context.getSharedPreferences("prahari_prefs", Context.MODE_PRIVATE)
            sharedPrefs.edit().putString("robot_theme_color", colorHex).apply()
        }
    }

    fun saveRobotVoicePitch(pitch: Float) {
        _robotVoicePitch.value = pitch
        viewModelScope.launch {
            repository.saveSetting("robot_voice_pitch", pitch.toString())
            val sharedPrefs = context.getSharedPreferences("prahari_prefs", Context.MODE_PRIVATE)
            sharedPrefs.edit().putFloat("robot_voice_pitch", pitch).apply()
        }
    }

    fun saveRobotVoiceSpeed(speed: Float) {
        _robotVoiceSpeed.value = speed
        viewModelScope.launch {
            repository.saveSetting("robot_voice_speed", speed.toString())
            val sharedPrefs = context.getSharedPreferences("prahari_prefs", Context.MODE_PRIVATE)
            sharedPrefs.edit().putFloat("robot_voice_speed", speed).apply()
        }
    }

    fun saveGuardArmed(enabled: Boolean) {
        viewModelScope.launch {
            repository.saveSetting("is_guard_armed", enabled.toString())
            GuardianForegroundService.setGuardArmed(context, enabled)
        }
    }

    fun saveRobotEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.saveSetting("is_robot_enabled", enabled.toString())
            GuardianForegroundService.setRobotEnabled(context, enabled)
        }
    }

    fun toggleService(enable: Boolean) {
        val intent = Intent(context, GuardianForegroundService::class.java)
        if (enable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } else {
            context.stopService(intent)
        }
    }

    fun previewOverlay() {
        val intent = Intent(context, GuardianForegroundService::class.java).apply {
            action = GuardianForegroundService.ACTION_PREVIEW_OVERLAY
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun saveIntruderToggle(enabled: Boolean) {
        _intruderGuardEnabled.value = enabled
        viewModelScope.launch {
            repository.saveSetting("intruder_guard_enabled", enabled.toString())
        }
    }

    fun saveBedtimeToggle(enabled: Boolean) {
        _bedtimeAlertEnabled.value = enabled
        viewModelScope.launch {
            repository.saveSetting("bedtime_enabled", enabled.toString())
            if (enabled) {
                BedtimeScheduler.scheduleBedtime(context)
            } else {
                BedtimeScheduler.cancelBedtime(context)
            }
        }
    }

    fun saveBedtimeTime(time: String) {
        _bedtimeTime.value = time
        viewModelScope.launch {
            repository.saveSetting("bedtime_time", time)
            if (_bedtimeAlertEnabled.value) {
                BedtimeScheduler.scheduleBedtime(context, reschedule = true)
            }
        }
    }

    fun saveBedtimePhrase(phrase: String) {
        _bedtimePhrase.value = phrase
        viewModelScope.launch {
            repository.saveSetting("bedtime_phrase", phrase)
        }
    }

    fun saveConfidenceThreshold(threshold: Float) {
        _confidenceThreshold.value = threshold
        viewModelScope.launch {
            repository.saveSetting("confidence_threshold", threshold.toString())
        }
    }

    fun saveVoiceMfaEnabled(enable: Boolean) {
        _voiceMfaEnabled.value = enable
        viewModelScope.launch {
            repository.saveSetting("voice_mfa_enabled", enable.toString())
        }
    }

    fun saveVoiceMfaPassphrase(passphrase: String) {
        _voiceMfaPassphrase.value = passphrase
        viewModelScope.launch {
            repository.saveSetting("voice_mfa_passphrase", passphrase)
        }
    }

    fun addGroqKey(key: String) {
        if (key.isBlank()) return
        com.example.service.LlmRouter.addKey(context, "GROQ", key)
        _groqKeys.value = com.example.service.LlmRouter.getKeys(context, "GROQ")
    }

    fun removeGroqKey(key: String) {
        com.example.service.LlmRouter.removeKey(context, "GROQ", key)
        _groqKeys.value = com.example.service.LlmRouter.getKeys(context, "GROQ")
    }

    fun addGeminiKey(key: String) {
        if (key.isBlank()) return
        com.example.service.LlmRouter.addKey(context, "GEMINI", key)
        _geminiKeys.value = com.example.service.LlmRouter.getKeys(context, "GEMINI")
    }

    fun removeGeminiKey(key: String) {
        com.example.service.LlmRouter.removeKey(context, "GEMINI", key)
        _geminiKeys.value = com.example.service.LlmRouter.getKeys(context, "GEMINI")
    }

    fun saveLlmEnginePreference(pref: String) {
        _llmEnginePreference.value = pref
        viewModelScope.launch {
            context.getSharedPreferences("prahari_prefs", Context.MODE_PRIVATE).edit().putString("LLM_ENGINE_PREFERENCE", pref).apply()
        }
    }

    /**
     * Enrolls owner face into room database
     */
    fun enrollOwnerFace(embedding: FloatArray) {
        viewModelScope.launch {
            val embeddingString = embedding.joinToString(",")
            val entity = FaceEmbeddingEntity(
                label = "owner",
                embeddingString = embeddingString
            )
            repository.insertFaceEmbedding(entity)
            _isFaceEnrolled.value = true
        }
    }

    fun clearOwnerFace() {
        viewModelScope.launch {
            repository.clearFaceEmbeddings("owner")
            _isFaceEnrolled.value = false
        }
    }

    /**
     * Inserts simulated notifications for direct previewing in the emulator
     */
    fun simulateNotification(packageName: String, sender: String, text: String, isPrivate: Boolean) {
        viewModelScope.launch {
            val entity = NotificationEntity(
                packageName = packageName,
                title = sender,
                text = text,
                timestamp = System.currentTimeMillis(),
                isPrivate = isPrivate,
                isImportant = text.lowercase().contains("otp") || text.lowercase().contains("critical") || text.lowercase().contains("urgent"),
                sender = sender
            )
            repository.insertNotification(entity)
        }
    }

    /**
     * Simulates an intruder lock attempt and triggers voice alarm
     */
    fun simulateIntruder() {
        viewModelScope.launch {
            val timestamp = System.currentTimeMillis()
            val file = File(context.cacheDir, "simulated_intruder_$timestamp.jpg")
            try {
                file.writeText("simulated_intruder_payload_data_preview")
            } catch (e: Exception) {
                // Ignore
            }

            val log = IntruderEntity(
                timestamp = timestamp,
                photoPath = file.absolutePath
            )
            repository.insertIntruderLog(log)

            val tts = TtsManager.getInstance(context)
            tts.speak("Aap mere boss nahi ho, is phone ko aap open nahi kar sakte.")
        }
    }

    fun confirmIntruderNotOwner(id: Long, confirmed: Boolean) {
        viewModelScope.launch {
            val logs = intruderLogs.value
            val target = logs.find { it.id == id }
            if (target != null) {
                repository.updateIntruderLog(target.copy(isConfirmedNotYou = confirmed))
            }
        }
    }

    fun deleteIntruderLog(id: Long) {
        viewModelScope.launch {
            repository.deleteIntruderLogById(id)
        }
    }

    fun logFaceAuthAttempt(status: String, details: String, isOwnerMatched: Boolean) {
        viewModelScope.launch {
            val log = FaceAuthLogEntity(
                timestamp = System.currentTimeMillis(),
                status = status,
                details = details,
                isOwnerMatched = isOwnerMatched
            )
            repository.insertFaceAuthLog(log)
        }
    }

    fun deleteFaceAuthLog(id: Long) {
        viewModelScope.launch {
            repository.deleteFaceAuthLogById(id)
        }
    }

    fun clearAllFaceAuthLogs() {
        viewModelScope.launch {
            repository.clearAllFaceAuthLogs()
        }
    }

    fun clearAllNotifications() {
        viewModelScope.launch {
            repository.clearAllNotifications()
        }
    }

    fun addTrustedContact(name: String, phoneNumber: String) {
        viewModelScope.launch {
            repository.insertTrustedContact(
                TrustedContactEntity(
                    name = name,
                    phoneNumber = phoneNumber
                )
            )
        }
    }

    fun deleteTrustedContact(phoneNumber: String) {
        viewModelScope.launch {
            repository.deleteTrustedContactByNumber(phoneNumber)
        }
    }

    fun updateTrustedContact(contact: TrustedContactEntity) {
        viewModelScope.launch {
            repository.insertTrustedContact(contact)
        }
    }

    fun clearAllTrustedContacts() {
        viewModelScope.launch {
            repository.clearAllTrustedContacts()
        }
    }

    fun setUserDriving(driving: Boolean) {
        _isUserDriving.value = driving
        val status = if (driving) "Driving 🚗" else "Active 🛡️"
        _currentActiveStatus.value = status
        viewModelScope.launch {
            repository.saveSetting("is_user_driving", driving.toString())
            repository.saveSetting("current_active_status", status)
        }
    }

    fun setSmartAutoDetectEnabled(enabled: Boolean) {
        _smartAutoDetectEnabled.value = enabled
        if (enabled) {
            _currentActiveStatus.value = "Detecting Context... 🔍"
        }
        viewModelScope.launch {
            repository.saveSetting("smart_auto_detect_enabled", enabled.toString())
            if (enabled) {
                repository.saveSetting("current_active_status", "Detecting Context... 🔍")
                com.example.data.DebugLogManager.log(context, "[SYS-AI] Smart Auto-Detect set to true. Re-registering background sensors and setting state to: Detecting Context... 🔍")
            } else {
                com.example.data.DebugLogManager.log(context, "[SYS-AI] Smart Auto-Detect set to false. Manual override mode active. Unregistering sensors.")
            }
            try {
                val intent = Intent(context, GuardianForegroundService::class.java).apply {
                    action = GuardianForegroundService.ACTION_RESTART_ACTIVITY_TRACKING
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                com.example.data.DebugLogManager.log(context, "Error sending restart activity tracking action: ${e.message}")
            }
        }
    }

    fun setManualActiveStatus(status: String) {
        val isDriving = status.contains("Driving") || status.contains("driving")
        _currentActiveStatus.value = status
        _isUserDriving.value = isDriving
        viewModelScope.launch {
            repository.saveSetting("current_active_status", status)
            repository.saveSetting("is_user_driving", isDriving.toString())
            com.example.data.DebugLogManager.log(context, "[SYS-AI] Manual Override Context Set: $status")
        }
    }

    fun refreshActiveStatus() {
        viewModelScope.launch {
            _currentActiveStatus.value = repository.getSetting("current_active_status", "Active 🛡️")
            _isUserDriving.value = repository.getSetting("is_user_driving", "false") == "true"
            _smartAutoDetectEnabled.value = repository.getSetting("smart_auto_detect_enabled", "true") == "true"
        }
    }
}
