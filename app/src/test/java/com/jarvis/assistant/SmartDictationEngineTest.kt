package com.jarvis.assistant

import com.jarvis.assistant.dictation.SmartDictationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartDictationEngineTest {

    @Test
    fun polishPrompt_includesSelfCorrectionExamplesWhenEnabled() {
        val prompt = SmartDictationEngine.buildPolishPrompt(
            rawTranscript = "আমার ক্লাস চারটায় না আমার ক্লাস তিনটায়",
            targetCode = SmartDictationEngine.TARGET_SAME,
            customLanguage = "",
            smartCorrect = true,
            tone = SmartDictationEngine.TONE_NATURAL
        )
        assertTrue(prompt.contains("SELF-CORRECTION"))
        assertTrue(prompt.contains("আমার ক্লাস চারটায় না আমার ক্লাস তিনটায়"))
        assertFalse(prompt.contains("TRANSLATION:"))
    }

    @Test
    fun polishPrompt_includesTranslationForSelectedAndCustomLanguage() {
        val enPrompt = SmartDictationEngine.buildPolishPrompt(
            rawTranscript = "আমি কালকে আসবো না পরশু আসবো",
            targetCode = "en",
            customLanguage = "",
            smartCorrect = true,
            tone = SmartDictationEngine.TONE_FORMAL
        )
        assertTrue(enPrompt.contains("TRANSLATION:"))
        assertTrue(enPrompt.contains("natural English"))
        assertTrue(enPrompt.contains("formal"))

        val customPrompt = SmartDictationEngine.buildPolishPrompt(
            rawTranscript = "ধন্যবাদ ভাই",
            targetCode = SmartDictationEngine.TARGET_CUSTOM,
            customLanguage = "Italian",
            smartCorrect = true,
            tone = SmartDictationEngine.TONE_CASUAL
        )
        assertTrue(customPrompt.contains("natural Italian"))
        assertTrue(customPrompt.contains("friendly"))
    }

    @Test
    fun offlineCleanup_removesExtraSpacesAndAdjacentDuplicates() {
        val cleaned = SmartDictationEngine.offlineQuickCleanup("  আমি   আমি  কালকে  যাবো ,   ধন্যবাদ । ")
        assertEquals("আমি কালকে যাবো, ধন্যবাদ।", cleaned)
    }

    @Test
    fun sanitizeModelOutput_stripsWrappingQuotesAndFences() {
        assertEquals("আমার ক্লাস তিনটায়।", SmartDictationEngine.sanitizeModelOutput("\"আমার ক্লাস তিনটায়।\""))
        assertEquals("I will come tomorrow.", SmartDictationEngine.sanitizeModelOutput("“I will come tomorrow.”"))
        assertEquals("Hello there.", SmartDictationEngine.sanitizeModelOutput("```Hello there.```"))
    }

    @Test
    fun badgeAndQuickCycle_workForBuiltInAndCustomLanguages() {
        assertEquals("বাং", SmartDictationEngine.badgeForTarget("bn", ""))
        assertEquals("EN", SmartDictationEngine.badgeForTarget("en", ""))
        assertEquals("ITA", SmartDictationEngine.badgeForTarget(SmartDictationEngine.TARGET_CUSTOM, "Italian"))
        assertEquals("bn", SmartDictationEngine.nextQuickTargetCode(SmartDictationEngine.TARGET_SAME))
        assertEquals("en", SmartDictationEngine.nextQuickTargetCode("bn"))
    }
}
