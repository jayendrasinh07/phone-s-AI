package com.example.service

import org.junit.Assert.*
import org.junit.Test

class PrahariReplySafetyTest {
    @Test fun structuredInternationalNumberRequired() {
        assertNull(PrahariReplySafety.phoneFromPersonUri(null))
        assertNull(PrahariReplySafety.phoneFromPersonUri("Jay"))
        assertNull(PrahariReplySafety.phoneFromPersonUri("tel:9876543210"))
        assertNull(PrahariReplySafety.phoneFromPersonUri("tel:+919876543210;ext=1"))
        assertNull(PrahariReplySafety.phoneFromPersonUri("content://contacts/123"))
        assertEquals("+919876543210", PrahariReplySafety.phoneFromPersonUri("tel:+91 98765-43210"))
        assertEquals("+919876543210", PrahariReplySafety.phoneFromPersonUri("tel:00919876543210"))
    }

    @Test fun exactCanonicalIdentityAvoidsSameNameAndSuffixMatching() {
        assertNull(PrahariReplySafety.canonicalPhone("Jay +91 9876543210"))
        assertEquals("+919876543210", PrahariReplySafety.canonicalPhone("09876543210"))
        assertEquals("+919876543210", PrahariReplySafety.canonicalPhone("9876543210"))
        assertNotEquals(PrahariReplySafety.canonicalPhone("+919876543210"), PrahariReplySafety.canonicalPhone("+19876543210"))
    }

    @Test fun storageGateChecksAllFieldsAndUnicodeCodes() {
        assertFalse(PrahariReplySafety.safeToProcess("Chat", "Hi", "OTP arrives"))
        assertFalse(PrahariReplySafety.safeToProcess("Chat", "१२३४५६"))
        assertFalse(PrahariReplySafety.safeToProcess("Chat", "१२३\u200B४५६"))
        assertFalse(PrahariReplySafety.safeToProcess("Chat", "ABCTY1234D"))
        assertFalse(PrahariReplySafety.safeToProcess("Chat", "1234 5678 9012"))
        assertFalse(PrahariReplySafety.safeToProcess("Chat", "ओटीपी कभी साझा मत करो"))
        assertTrue(PrahariReplySafety.safeToProcess("Chat", "Hello, can we meet at 5?"))
    }

    @Test fun preciseLocationNeedsConsentAndExplicitRequest() {
        assertFalse(PrahariReplySafety.shouldReadLocation(false, "Where are you?"))
        assertFalse(PrahariReplySafety.shouldReadLocation(true, "How is the weather?"))
        assertFalse(PrahariReplySafety.shouldReadLocation(true, "Where can I book?"))
        assertFalse(PrahariReplySafety.shouldReadLocation(true, "Can you send the location of my hotel?"))
        assertFalse(PrahariReplySafety.shouldReadLocation(true, "What is the location of the nearest café?"))
        assertTrue(PrahariReplySafety.shouldReadLocation(true, "Send your live location please"))
        assertTrue(PrahariReplySafety.shouldReadLocation(true, "Kahan ho?"))
        assertTrue(PrahariReplySafety.shouldReadLocation(true, "लोकेशन भेजो"))
    }

    @Test fun freshnessAndFingerprintContainMessageTimeNotNotificationPostTime() {
        val now = 2_000_000L
        assertTrue(PrahariReplySafety.isFresh(now - 5_000L, now))
        assertFalse(PrahariReplySafety.isFresh(0, now))
        assertFalse(PrahariReplySafety.isFresh(now - 310_000L, now))
        assertFalse(PrahariReplySafety.isFresh(now + 45_000L, now))
        val id = PrahariReplySafety.eventKey("com.whatsapp", "+919876543210", now, "Hello")
        assertEquals(id, PrahariReplySafety.eventKey("com.whatsapp", "+919876543210", now, "Hello"))
        assertNotEquals(id, PrahariReplySafety.eventKey("com.whatsapp", "+919876543210", now + 1, "Hello"))
        assertNotEquals(id, PrahariReplySafety.eventKey("com.whatsapp", "+919876543211", now, "Hello"))
        assertFalse(id.contains("Hello"))
    }
}
