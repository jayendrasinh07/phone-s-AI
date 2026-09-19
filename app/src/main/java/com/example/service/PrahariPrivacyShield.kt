package com.example.service

import android.content.Context
import com.example.data.DebugLogManager
import java.util.regex.Pattern

object PrahariPrivacyShield {
    
    // Highly optimized compiled regex patterns for local scanning
    private val OTP_PIN_PATTERN = Pattern.compile("\\b\\d{4,6}\\b")
    private val CARD_AADHAR_PATTERN = Pattern.compile("\\b\\d{12,16}\\b")
    private val PAN_CARD_PATTERN = Pattern.compile("\\b[A-Z]{5}\\d{4}[A-Z]\\b", Pattern.CASE_INSENSITIVE)

    // Predefined security and financial keywords
    private val FINANCIAL_KEYWORDS = setOf(
        "password", "otp", "login", "bank", "account", "pin", 
        "upi", "cvv", "netbanking", "khata", "paise", "rupee"
    )

    // Highly private and abusive slang indicator terms
    private val PRIVATE_SLANG_INDICATORS = setOf(
        "abuse", "slang", "confidential", "secret", "private", "personal", "bastard", "idiot"
    )

    /**
     * Inspects the incoming message locally on the device before transmitting it to external AI models.
     * Returns true if the message is safe, or false if any sensitive pattern or keyword matches.
     */
    fun isMessageSafe(context: Context, message: String): Boolean {
        if (message.isBlank()) {
            DebugLogManager.log(context, "[SYS-TRACE] 3. Privacy Shield evaluation: Passed = true")
            return true
        }

        // 1. Perform Regex checks for OTPs, Credit Cards, Aadhar Cards, and PAN Cards
        if (OTP_PIN_PATTERN.matcher(message).find()) {
            DebugLogManager.log(context, "[SYS-TRACE] 3. Privacy Shield evaluation: Passed = false")
            return false
        }
        if (CARD_AADHAR_PATTERN.matcher(message).find()) {
            DebugLogManager.log(context, "[SYS-TRACE] 3. Privacy Shield evaluation: Passed = false")
            return false
        }
        if (PAN_CARD_PATTERN.matcher(message).find()) {
            DebugLogManager.log(context, "[SYS-TRACE] 3. Privacy Shield evaluation: Passed = false")
            return false
        }

        // 2. Perform Keyword checks for Financial/Security and Private/Abusive content
        val lowercaseMsg = message.lowercase()
        
        // Check financial keywords
        for (keyword in FINANCIAL_KEYWORDS) {
            if (lowercaseMsg.contains(keyword)) {
                DebugLogManager.log(context, "[SYS-TRACE] 3. Privacy Shield evaluation: Passed = false")
                return false
            }
        }

        // Check private/abusive indicators
        for (indicator in PRIVATE_SLANG_INDICATORS) {
            if (lowercaseMsg.contains(indicator)) {
                DebugLogManager.log(context, "[SYS-TRACE] 3. Privacy Shield evaluation: Passed = false")
                return false
            }
        }

        DebugLogManager.log(context, "[SYS-TRACE] 3. Privacy Shield evaluation: Passed = true")
        return true
    }
}
