package com.example.service

import java.security.MessageDigest
import java.text.Normalizer

internal object PrahariReplySafety {
    private val phoneSyntax = Regex("""\+?[0-9][0-9 ()-]{7,24}""")
    private val otp = Regex("""(?<![0-9])[0-9]{4,8}(?![0-9])""")
    private val longNumber = Regex("""(?<![0-9])[0-9](?:[ -]?[0-9]){11,18}(?![0-9])""")
    private val pan = Regex("""\b[A-Z]{5}[0-9]{4}[A-Z]\b""", RegexOption.IGNORE_CASE)
    private val sensitive = Regex(
        """\b(?:otp|passcode|password|verification\s+code|security\s+code|one[- ]time|pin|upi|cvv|netbanking|login|bank|account|aadhaar|aadhar|khata|paise|rupee|confidential|secret|private|personal|abuse|slang|bastard|idiot)\b|ओटीपी|पासवर्ड|सत्यापन कोड|गुप्त कोड|ઓટીપી|પાસવર્ડ""",
        RegexOption.IGNORE_CASE
    )
    private val location = Regex(
        """(?:^(?:(?:live|exact|current)\s+)?location[?.! ]*$)|\b(?:where\s+(?:are|r)\s+(?:you|u)|ka(?:ha|han|haa)n?\s+ho|kidhar\s+ho)\b|कहाँ हो|कहां हो|अपनी लोकेशन|लोकेशन भेजो|ક્યાં છો|તમારું લોકેશન""",
        RegexOption.IGNORE_CASE
    )
    private val directLocationRequest = Regex(
        """^(?:(?:please|pls)\s+)?(?:(?:can|could)\s+you\s+)?(?:share|send|text)\s+(?:me\s+)?(?:your\s+)?(?:(?:live|exact|current)\s+)?location(?:\s+(?:please|pls|bhejo|do))?[?.! ]*$|^(?:(?:live|exact|current)\s+)?location\s+(?:bhejo|send karo|share karo|do)[?.! ]*$""",
        RegexOption.IGNORE_CASE
    )

    /** Only accept identity evidence from the messaging app's structured sender Person, never its title. */
    fun phoneFromPersonUri(uri: String?): String? {
        if (uri == null || !uri.startsWith("tel:", ignoreCase = true)) return null
        val raw = uri.substring(4)
        return if (raw.startsWith("+") || raw.startsWith("00")) canonicalPhone(raw) else null
    }

    fun canonicalPhone(raw: String): String? {
        val input = raw.trim()
        if (!phoneSyntax.matches(input)) return null
        val digits = input.filter { it in '0'..'9' }
        val international = when {
            input.startsWith("+") -> digits
            digits.startsWith("00") -> digits.drop(2)
            digits.length == 10 && digits.first() in '6'..'9' -> "91$digits"
            digits.length == 11 && digits[0] == '0' && digits[1] in '6'..'9' -> "91" + digits.drop(1)
            digits.length == 12 && digits.startsWith("91") -> digits
            else -> return null
        }
        return international.takeIf { it.length in 8..15 && it[0] != '0' }?.let { "+$it" }
    }

    fun safeToProcess(vararg fields: String): Boolean = fields.none { raw ->
        val value = Normalizer.normalize(raw, Normalizer.Form.NFKC)
            .filterNot { Character.getType(it) == Character.FORMAT.toInt() }
            .map { c -> Character.digit(c, 10).let { if (it >= 0) ('0' + it) else c } }
            .joinToString("")
        otp.containsMatchIn(value) || longNumber.containsMatchIn(value) ||
            pan.containsMatchIn(value) || sensitive.containsMatchIn(value)
    }

    fun asksForLocation(message: String) =
        location.containsMatchIn(message.trim()) || directLocationRequest.matches(message.trim())
    fun shouldReadLocation(explicitConsent: Boolean, message: String) =
        explicitConsent && asksForLocation(message)

    // Skip old notification history, invalid timestamps and clocks far in the future.
    fun isFresh(timestampMs: Long, nowMs: Long) =
        timestampMs > 0 && timestampMs in (nowMs - 5 * 60_000L)..(nowMs + 30_000L)

    fun eventKey(packageName: String, sender: String, timestampMs: Long, body: String): String {
        val material = listOf(packageName, sender, timestampMs.toString(), body)
            .joinToString(separator = "") { "${it.length}:$it" }
        return MessageDigest.getInstance("SHA-256").digest(material.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
