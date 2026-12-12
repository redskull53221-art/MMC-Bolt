package com.example

import com.example.data.ai.AiImageStudioCommandParser
import com.example.domain.model.AssistantId
import com.example.domain.model.SuggestedPromptCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestedPromptsTest {

    @Test
    fun catalog_coversAllAiPersonasWithUniqueIdsAndNonEmptyPrompts() {
        val prompts = SuggestedPromptCatalog.allPrompts
        assertTrue(prompts.size >= 8)
        assertEquals(prompts.size, prompts.map { it.id }.distinct().size)
        assertTrue(prompts.all { it.title.isNotBlank() && it.prompt.isNotBlank() })
        assertEquals(
            AssistantId.entries.toSet(),
            prompts.map { it.targetAssistant }.toSet()
        )
    }

    @Test
    fun buildOrderedPrompts_prioritizesSelectedAccessiblePersonaAndPlacesLockedLast() {
        val guestAccess: (AssistantId) -> Boolean = {
            it == AssistantId.FRIDAY || it == AssistantId.BIGAPPLE
        }

        val ordered = SuggestedPromptCatalog.buildOrderedPrompts(
            selectedAssistant = AssistantId.BIGAPPLE,
            isAssistantAccessible = guestAccess
        )

        assertEquals(AssistantId.BIGAPPLE, ordered.first().targetAssistant)
        val firstLockedIdx = ordered.indexOfFirst { !guestAccess(it.targetAssistant) }
        val lastAccessibleIdx = ordered.indexOfLast { guestAccess(it.targetAssistant) }
        assertTrue(firstLockedIdx > lastAccessibleIdx)
    }

    @Test
    fun bigAppleSuggestedPrompts_parseIntoValidImageStudioCommands() {
        val imagePrompts = SuggestedPromptCatalog.allPrompts
            .filter { it.targetAssistant == AssistantId.BIGAPPLE }

        assertTrue(imagePrompts.isNotEmpty())
        imagePrompts.forEach { item ->
            val parsed = AiImageStudioCommandParser.extractChatImageCommand(
                rawInput = item.prompt,
                activeAssistant = item.targetAssistant
            )
            assertNotNull("Expected image command for ${item.id}", parsed)
        }
    }
}
