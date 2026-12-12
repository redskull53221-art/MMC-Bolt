package com.example

import com.example.domain.model.AssistantId
import com.example.domain.model.PresetPromptLibrary
import com.example.domain.model.PromptLibraryCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetPromptLibraryTest {

    @Test
    fun `catalog has unique ids and both homework and coding templates`() {
        val all = PresetPromptLibrary.allTemplates
        assertEquals(16, all.size)
        assertEquals(all.size, all.map { it.id }.distinct().size)

        val homework = PresetPromptLibrary.filterTemplates(category = PromptLibraryCategory.HOMEWORK)
        val coding = PresetPromptLibrary.filterTemplates(category = PromptLibraryCategory.CODING)
        assertEquals(8, homework.size)
        assertEquals(8, coding.size)
        assertTrue(all.all { it.title.isNotBlank() && it.subtitle.isNotBlank() && it.promptTemplate.isNotBlank() })
    }

    @Test
    fun `filterTemplates filters by category query and subject tag`() {
        val sqlHits = PresetPromptLibrary.filterTemplates(
            category = PromptLibraryCategory.CODING,
            query = "Room"
        )
        assertEquals(1, sqlHits.size)
        assertEquals("code_sql_optimizer", sqlHits.first().id)

        val mathHits = PresetPromptLibrary.filterTemplates(
            category = PromptLibraryCategory.HOMEWORK,
            subjectTag = "Math"
        )
        assertEquals(1, mathHits.size)
        assertEquals("hw_math_solver", mathHits.first().id)
        assertTrue(mathHits.first().recommendedThinking)

        val historyHits = PresetPromptLibrary.filterTemplates(
            category = PromptLibraryCategory.HOMEWORK,
            subjectTag = "History"
        )
        assertEquals(1, historyHits.size)
        assertTrue(historyHits.first().recommendedWebSearch)
    }

    @Test
    fun `subjectTagsFor returns category-specific distinct tags`() {
        val homeworkTags = PresetPromptLibrary.subjectTagsFor(PromptLibraryCategory.HOMEWORK)
        val codingTags = PresetPromptLibrary.subjectTagsFor(PromptLibraryCategory.CODING)

        assertTrue("Math" in homeworkTags)
        assertFalse("Kotlin" in homeworkTags)
        assertTrue("Kotlin" in codingTags)
        assertTrue("Debug" in codingTags)
        assertFalse("Math" in codingTags)
    }

    @Test
    fun `resolveAssistantForTemplate uses CODDER when unlocked and falls back to FRIDAY when locked`() {
        val codingTemplate = PresetPromptLibrary.filterTemplates(category = PromptLibraryCategory.CODING).first()

        val proResolved = PresetPromptLibrary.resolveAssistantForTemplate(codingTemplate) { true }
        assertEquals(AssistantId.CODDER, proResolved)

        val guestResolved = PresetPromptLibrary.resolveAssistantForTemplate(codingTemplate) {
            it == AssistantId.FRIDAY || it == AssistantId.BIGAPPLE
        }
        assertEquals(AssistantId.FRIDAY, guestResolved)
    }

    @Test
    fun `composeFinalPrompt injects optional custom input cleanly`() {
        val template = PresetPromptLibrary.allTemplates.first { it.id == "hw_math_solver" }

        val withoutInput = PresetPromptLibrary.composeFinalPrompt(template, "   ")
        assertTrue(withoutInput.contains(template.title))
        assertFalse(withoutInput.contains("Task Input / Context:"))

        val withInput = PresetPromptLibrary.composeFinalPrompt(template, "2x^2 - 7x + 3 = 0")
        assertTrue(withInput.contains("Task Input / Context:"))
        assertTrue(withInput.contains("2x^2 - 7x + 3 = 0"))
    }
}
