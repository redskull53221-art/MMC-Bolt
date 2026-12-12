package com.example

import com.example.domain.model.AssistantId
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.SmartConversationMatcher
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartConversationMatcherTest {

    private val conversations = listOf(
        Conversation(
            id = "c_kotlin",
            title = "Kotlin Coroutines Crash",
            folder = "Coding",
            activeAssistant = AssistantId.CODDER.name,
            lastMessagePreview = "Fix CancellationException in viewModelScope",
            updatedAt = Timestamp(3_000L, 0)
        ),
        Conversation(
            id = "c_budget",
            title = "Q4 Operations Sheet",
            folder = "General",
            activeAssistant = AssistantId.MMC_BOLT.name,
            lastMessagePreview = "Summarized regional expenses and projections.",
            updatedAt = Timestamp(2_000L, 0)
        ),
        Conversation(
            id = "c_physics",
            title = "Quantum Mechanics Notes",
            folder = "Homework",
            activeAssistant = AssistantId.FRIDAY.name,
            lastMessagePreview = "Wavefunction collapse and eigenvalues.",
            updatedAt = Timestamp(1_000L, 0)
        )
    )

    private val messagesByConversation = mapOf(
        "c_kotlin" to listOf(
            ChatMessage(
                id = "m1",
                conversationId = "c_kotlin",
                role = "user",
                content = "My app throws an IllegalStateException when collecting StateFlow."
            )
        ),
        "c_budget" to listOf(
            ChatMessage(
                id = "m2",
                conversationId = "c_budget",
                role = "user",
                content = "Please summarize the attached spreadsheet.",
                attachmentType = "document",
                attachmentName = "budget_q4.xlsx"
            ),
            ChatMessage(
                id = "m3",
                conversationId = "c_budget",
                role = "assistant",
                content = "Total Q4 R&D allocation is 425,000 across three cost centers."
            )
        ),
        "c_physics" to listOf(
            ChatMessage(
                id = "m4",
                conversationId = "c_physics",
                role = "user",
                content = "Explain Schrödinger's equation for exam revision."
            )
        )
    )

    @Test
    fun `rankConversations prioritizes exact title match and extracts snippet`() {
        val hits = SmartConversationMatcher.rankConversations(
            query = "Coroutines",
            conversations = conversations,
            messagesByConversation = messagesByConversation
        )

        assertTrue(hits.isNotEmpty())
        assertEquals("c_kotlin", hits.first().conversation.id)
        assertTrue(hits.first().matchPercent in 25..99)
        assertTrue(hits.first().matchReason.contains("Title", ignoreCase = true))
    }

    @Test
    fun `rankConversations matches attached filename and deep message text`() {
        val fileHits = SmartConversationMatcher.rankConversations(
            query = "budget_q4.xlsx",
            conversations = conversations,
            messagesByConversation = messagesByConversation
        )
        assertEquals("c_budget", fileHits.firstOrNull()?.conversation?.id)
        assertEquals("File: budget_q4.xlsx", fileHits.first().matchReason)

        val bodyHits = SmartConversationMatcher.rankConversations(
            query = "cost centers",
            conversations = conversations,
            messagesByConversation = messagesByConversation
        )
        assertEquals("c_budget", bodyHits.firstOrNull()?.conversation?.id)
        assertNotNull(bodyHits.first().matchedExcerpt)
        assertTrue(bodyHits.first().matchedExcerpt!!.contains("cost centers", ignoreCase = true))
    }

    @Test
    fun `rankConversations matches semantic synonyms and typos fuzzily`() {
        // Synonym expansion: "bug" -> matches "exception" / "crash" / "fix" / "codder"
        val bugHits = SmartConversationMatcher.rankConversations(
            query = "bug",
            conversations = conversations,
            messagesByConversation = messagesByConversation
        )
        assertEquals("c_kotlin", bugHits.firstOrNull()?.conversation?.id)

        // Typo fuzzy match: "quantm mechanix" -> matches "Quantum Mechanics"
        val typoHits = SmartConversationMatcher.rankConversations(
            query = "quantm mechanix",
            conversations = conversations,
            messagesByConversation = messagesByConversation
        )
        assertEquals("c_physics", typoHits.firstOrNull()?.conversation?.id)
    }

    @Test
    fun `rankConversations respects assistant and folder filters`() {
        val homeworkOnly = SmartConversationMatcher.rankConversations(
            query = "",
            conversations = conversations,
            messagesByConversation = messagesByConversation,
            assistantFilter = AssistantId.FRIDAY,
            folderFilter = "Homework"
        )
        assertEquals(1, homeworkOnly.size)
        assertEquals("c_physics", homeworkOnly.first().conversation.id)
    }
}
