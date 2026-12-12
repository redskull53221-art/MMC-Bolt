package com.example

import com.example.data.ai.AiService
import com.example.data.ai.AiStreamUpdate
import com.example.data.ai.AssistantPrompts
import com.example.domain.model.AssistantId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiServiceAndThinkingTest {

    @Test
    fun systemPromptFor_includesDeepThinkingInstructionsOnlyWhenEnabledAndSupported() {
        val standardPrompt = AssistantPrompts.systemPromptFor(
            assistant = AssistantId.MMC_BOLT,
            preferredLanguage = "en",
            thinkingEnabled = false
        )
        assertFalse(standardPrompt.contains("Deep Thinking Mode is active"))

        val deepPrompt = AssistantPrompts.systemPromptFor(
            assistant = AssistantId.MMC_BOLT,
            preferredLanguage = "en",
            thinkingEnabled = true
        )
        assertTrue(deepPrompt.contains("Deep Thinking Mode is active"))
        assertTrue(deepPrompt.contains("step by step"))

        val codderDeep = AssistantPrompts.systemPromptFor(
            assistant = AssistantId.CODDER,
            preferredLanguage = "ur",
            thinkingEnabled = true
        )
        assertTrue(codderDeep.contains("Urdu"))
        assertTrue(codderDeep.contains("Deep Thinking Mode is active"))

        val bigApplePrompt = AssistantPrompts.systemPromptFor(
            assistant = AssistantId.BIGAPPLE,
            preferredLanguage = "en",
            thinkingEnabled = true
        )
        assertFalse(bigApplePrompt.contains("Deep Thinking Mode is active"))
    }

    @Test
    fun formatFriendlyError_handlesBlankAndAppCheckErrorsCleanly() {
        val blankError = IllegalStateException("")
        assertEquals(
            "AI request could not be completed. Please check your connection and try again.",
            AiService.formatFriendlyError(blankError)
        )

        val appCheckError = IllegalStateException("HTTP 403 App Check token rejected")
        assertTrue(AiService.formatFriendlyError(appCheckError).contains("App verification check failed"))

        val genericError = IllegalStateException("Quota exceeded for window")
        assertEquals("Quota exceeded for window", AiService.formatFriendlyError(genericError))
    }

    @Test
    fun aiStreamUpdate_defaultsThoughtSummaryToEmpty() {
        val fastUpdate = AiStreamUpdate(text = "Hello!")
        assertEquals("Hello!", fastUpdate.text)
        assertEquals("", fastUpdate.thoughtSummary)

        val deepUpdate = AiStreamUpdate(text = "Answer", thoughtSummary = "Checked constraints first.")
        assertEquals("Answer", deepUpdate.text)
        assertEquals("Checked constraints first.", deepUpdate.thoughtSummary)
    }
}
