package com.jarvis.assistant

import com.jarvis.assistant.automation.AutoReplyEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoReplySafetyTest {

    @Test
    fun sensitiveMessages_blockOtpPasswordMoneyAndPersonalInfo() {
        assertTrue(AutoReplyEngine.isSensitiveMessage("Your OTP is 482910"))
        assertTrue(AutoReplyEngine.isSensitiveMessage("আমার বিকাশে টাকা পাঠাও"))
        assertTrue(AutoReplyEngine.isSensitiveMessage("Send me your password please"))
        assertTrue(AutoReplyEngine.isSensitiveMessage("তোমার এনআইডি নম্বর দাও"))
        assertTrue(AutoReplyEngine.isSensitiveMessage("What is your home address?"))
        assertTrue(AutoReplyEngine.isSensitiveMessage("Send money via Nagad 5000 tk"))
        assertFalse(AutoReplyEngine.isSensitiveMessage("কেমন আছো ভাই? আজ দেখা হবে?"))
        assertFalse(AutoReplyEngine.isSensitiveMessage("Hey, are you free tonight?"))
    }

    @Test
    fun allowlist_emptyMatchesNoOne_selectedMatchesProperly() {
        assertFalse(AutoReplyEngine.matchesAllowlist(emptySet(), "Rahim", "+8801711111111"))
        val allowed = setOf("Rahim", "01812345678")
        assertTrue(AutoReplyEngine.matchesAllowlist(allowed, "Rahim Ahmed", null))
        assertTrue(AutoReplyEngine.matchesAllowlist(allowed, "Unknown", "+8801812345678"))
        assertFalse(AutoReplyEngine.matchesAllowlist(allowed, "Karim", "+8801999999999"))
    }

    @Test
    fun aiDisclosure_prefixedOnlyOnFirstReply() {
        val firstBn = AutoReplyEngine.ensureAiDisclosure("তিনি এখন ব্যস্ত।", isFirstReplyInChat = true, isBengali = true)
        assertTrue(firstBn.contains("Jarvis"))
        assertTrue(firstBn.contains("AI"))

        val secondBn = AutoReplyEngine.ensureAiDisclosure("ঠিক আছে, পরে জানাবো।", isFirstReplyInChat = false, isBengali = true)
        assertFalse(secondBn.contains("Jarvis"))

        val firstEn = AutoReplyEngine.ensureAiDisclosure("He is busy right now.", isFirstReplyInChat = true, isBengali = false)
        assertTrue(firstEn.startsWith(AutoReplyEngine.AI_DISCLOSURE_EN))
    }

    @Test
    fun rateLimit_strictlyEnforcesOneReplyPerMinute() {
        val key = "test.pkg:sender_${System.nanoTime()}"
        val t0 = 1_000_000L
        assertTrue(AutoReplyEngine.canAutoReplySender(key, continuousMode = false, nowMs = t0))
        // 30s later -> blocked
        assertFalse(AutoReplyEngine.canAutoReplySender(key, continuousMode = false, nowMs = t0 + 30_000L))
        // 59s later even in continuous mode -> blocked
        assertFalse(AutoReplyEngine.canAutoReplySender(key, continuousMode = true, nowMs = t0 + 59_000L))
        // 60s later -> allowed
        assertTrue(AutoReplyEngine.canAutoReplySender(key, continuousMode = false, nowMs = t0 + 60_000L))
    }
}
