package com.example.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale
import com.example.data.DebugLogManager

class TtsManager private constructor(private val context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private val pendingSpeechQueue = mutableListOf<String>()

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            DebugLogManager.log(context, "TTS initialization constructor failed: ${e.message}")
            Log.e("TtsManager", "TTS initialization failed: ${e.message}")
        }
    }

    override fun onInit(status: Int) {
        try {
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale("hi", "IN"))
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    DebugLogManager.log(context, "TTS initialized but Hindi voice missing. Falling back to default locale.")
                    Log.e("TtsManager", "Hindi language is not supported or missing data, falling back to default locale.")
                    tts?.setLanguage(Locale.getDefault())
                } else {
                    DebugLogManager.log(context, "TTS Engine initialized successfully with Hindi (IN) locale.")
                }
                isInitialized = true
                Log.d("TtsManager", "TTS Engine initialized successfully!")
                
                // Speak any pending messages
                for (msg in pendingSpeechQueue) {
                    speakNow(msg)
                }
                pendingSpeechQueue.clear()
            } else {
                DebugLogManager.log(context, "TTS initialization callback failed with status: $status")
                Log.e("TtsManager", "TTS initialization returned failure status: $status")
            }
        } catch (e: Exception) {
            DebugLogManager.log(context, "Exception in TTS onInit handler: ${e.message}")
            Log.e("TtsManager", "Error in TTS onInit handler: ${e.message}", e)
        }
    }

    /**
     * Speaks the provided text out loud.
     */
    fun speak(text: String) {
        if (isInitialized) {
            speakNow(text)
        } else {
            pendingSpeechQueue.add(text)
        }
    }

    private fun speakNow(text: String) {
        try {
            val sharedPrefs = context.getSharedPreferences("prahari_prefs", Context.MODE_PRIVATE)
            val pitch = sharedPrefs.getFloat("robot_voice_pitch", 1.0f)
            val speed = sharedPrefs.getFloat("robot_voice_speed", 1.0f)
            
            tts?.setPitch(pitch)
            tts?.setSpeechRate(speed)
            
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "PrahariSpeechId")
            Log.d("TtsManager", "Speaking now: $text (pitch=$pitch, speed=$speed)")
        } catch (e: Exception) {
            Log.e("TtsManager", "Error in speaking text: ${e.message}", e)
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
            isInitialized = false
            INSTANCE = null
        } catch (e: Exception) {
            Log.e("TtsManager", "TTS shutdown error: ${e.message}", e)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: TtsManager? = null

        fun getInstance(context: Context): TtsManager {
            return INSTANCE ?: synchronized(this) {
                val instance = TtsManager(context)
                INSTANCE = instance
                instance
            }
        }
    }
}
