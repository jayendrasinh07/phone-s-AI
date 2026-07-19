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

        // Load config on startup
        viewModelScope.launch {
            _intruderGuardEnabled.value = repository.getSetting("intruder_guard_enabled", "true") == "true"
            _bedtimeAlertEnabled.value = repository.getSetting("bedtime_enabled", "true") == "true"
            _bedtimeTime.value = repository.getSetting("bedtime_time", "23:00")
            _bedtimePhrase.value = repository.getSetting("bedtime_phrase", "Boss, sone ka time ho gaya hai. Kal ke liye energy bacha ke rakho.")
            _confidenceThreshold.value = repository.getSetting("confidence_threshold", "0.75").toFloatOrNull() ?: 0.75f
            _voiceMfaEnabled.value = repository.getSetting("voice_mfa_enabled", "true") == "true"
            _voiceMfaPassphrase.value = repository.getSetting("voice_mfa_passphrase", "prahari shield unlock")
            
            val enrolledEmbeddings = repository.getEmbeddings("owner")
            _isFaceEnrolled.value = enrolledEmbeddings.isNotEmpty()

            val savedGuard = repository.getSetting("is_guard_armed", "true") == "true"
            val savedRobot = repository.getSetting("is_robot_enabled", "true") == "true"
            GuardianForegroundService.setGuardArmed(context, savedGuard)
            GuardianForegroundService.setRobotEnabled(context, savedRobot)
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
}
