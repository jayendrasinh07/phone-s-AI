package com.example.service

import android.content.Context
import com.example.data.DebugLogManager

object PrahariPrivacyShield {
    fun isMessageSafe(context: Context, message: String): Boolean {
        return PrahariReplySafety.safeToProcess(message).also { safe ->
            if (!safe) DebugLogManager.log(context, "Privacy Shield: blocked sensitive content.")
        }
    }
}
