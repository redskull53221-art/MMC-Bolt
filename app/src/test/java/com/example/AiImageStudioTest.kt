package com.example

import com.example.data.ai.AiImageStudioCommandParser
import com.example.domain.model.AssistantId
import com.example.domain.model.BigAppleAspectRatio
import com.example.domain.model.BigAppleStyle
import com.example.ui.components.MessageEntranceTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiImageStudioTest {

    @Test
    fun slashCommandsParseAcrossAnyAssistant() {
        val cmd = AiImageStudioCommandParser.extractChatImageCommand(
            rawInput = "/image Neon cyberpunk motorcycle in rain --16:9 --3d",
            activeAssistant = AssistantId.FRIDAY
        )
        assertNotNull(cmd)
        assertEquals("Neon cyberpunk motorcycle in rain", cmd!!.prompt)
        assertEquals(BigAppleAspectRatio.LANDSCAPE_16_9, cmd.aspectRatio)
        assertEquals(BigAppleStyle.THREE_D, cmd.style)
        assertTrue(cmd.viaSlashCommand)
    }

    @Test
    fun imagineAliasAndAnimePortraitFlagsParseCleanly() {
        val cmd = AiImageStudioCommandParser.extractChatImageCommand(
            rawInput = "/imagine --anime --portrait samurai standing under sakura",
            activeAssistant = AssistantId.MMC_BOLT
        )
        assertNotNull(cmd)
        assertEquals("samurai standing under sakura", cmd!!.prompt)
        assertEquals(BigAppleStyle.ANIME, cmd.style)
        assertEquals(BigAppleAspectRatio.PORTRAIT_9_16, cmd.aspectRatio)
        assertTrue(cmd.viaSlashCommand)
    }

    @Test
    fun activeBigAppleAssistantRoutesPlainPromptDirectly() {
        val bigAppleCmd = AiImageStudioCommandParser.extractChatImageCommand(
            rawInput = "Minimalist obsidian smartwatch product shot --product --4:3",
            activeAssistant = AssistantId.BIGAPPLE
        )
        assertNotNull(bigAppleCmd)
        assertEquals("Minimalist obsidian smartwatch product shot", bigAppleCmd!!.prompt)
        assertEquals(BigAppleStyle.PRODUCT, bigAppleCmd.style)
        assertEquals(BigAppleAspectRatio.CLASSIC_4_3, bigAppleCmd.aspectRatio)
        assertFalse(bigAppleCmd.viaSlashCommand)

        val fridayPlain = AiImageStudioCommandParser.extractChatImageCommand(
            rawInput = "Explain Newton's second law",
            activeAssistant = AssistantId.FRIDAY
        )
        assertNull(fridayPlain)
    }

    @Test
    fun bareSlashImageCommandDetectsIncompletePrefix() {
        assertTrue(AiImageStudioCommandParser.isIncompleteSlashImagePrefix("/image"))
        assertTrue(AiImageStudioCommandParser.isIncompleteSlashImagePrefix("/studio   "))
        assertFalse(AiImageStudioCommandParser.isIncompleteSlashImagePrefix("/image red sports car"))
        assertNull(AiImageStudioCommandParser.extractChatImageCommand("/image --16:9", AssistantId.FRIDAY))
    }

    @Test
    fun formatAssistantImageCaptionBuildsDescriptiveMarkdown() {
        val generated = AiImageStudioCommandParser.formatAssistantImageCaption(
            prompt = "Sunset canyon",
            styleLabel = "Realistic",
            aspectRatioLabel = "16:9 Landscape",
            isEdited = false
        )
        assertTrue(generated.startsWith("Generated **Realistic** (16:9 Landscape)"))
        assertTrue(generated.contains("Sunset canyon"))

        val edited = AiImageStudioCommandParser.formatAssistantImageCaption(
            prompt = "Add mist",
            styleLabel = "Poster",
            aspectRatioLabel = "3:4 Portrait",
            isEdited = true
        )
        assertTrue(edited.startsWith("Edited **Poster** (3:4 Portrait)"))
    }

    @Test
    fun messageEntranceTrackerSeedsHistoryAndTriggersOnceForNewMessages() {
        val freshSeen = mutableSetOf<String>()
        assertFalse(
            MessageEntranceTracker.seedExistingConversationHistory(
                messageIds = listOf("msg_1"),
                seenIds = freshSeen
            )
        )
        assertTrue(MessageEntranceTracker.consumeAnimationEligibility("msg_1", freshSeen))
        assertFalse(MessageEntranceTracker.consumeAnimationEligibility("msg_1", freshSeen))

        val historySeen = mutableSetOf<String>()
        assertTrue(
            MessageEntranceTracker.seedExistingConversationHistory(
                messageIds = listOf("old_1", "old_2"),
                seenIds = historySeen
            )
        )
        assertFalse(MessageEntranceTracker.consumeAnimationEligibility("old_1", historySeen))
        assertFalse(MessageEntranceTracker.consumeAnimationEligibility("old_2", historySeen))
        assertTrue(MessageEntranceTracker.consumeAnimationEligibility("new_3", historySeen))
        assertFalse(MessageEntranceTracker.consumeAnimationEligibility("new_3", historySeen))
    }
}
