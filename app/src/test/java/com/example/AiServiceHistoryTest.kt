package com.example

import com.example.data.ai.AiService
import com.example.domain.model.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiServiceHistoryTest {

    private fun msg(id: String, role: String, content: String) = ChatMessage(
        id = id,
        role = role,
        content = content
    )

    @Test
    fun sanitizeHistory_emptyOrAllBlank_returnsEmpty() {
        assertTrue(AiService.sanitizeHistoryForChat(emptyList()).isEmpty())
        assertTrue(
            AiService.sanitizeHistoryForChat(listOf(msg("1", "user", "   "))).isEmpty()
        )
    }

    @Test
    fun sanitizeHistory_dropsLeadingModelAndTrailingUnansweredUser() {
        val raw = listOf(
            msg("1", "assistant", "Welcome!"),
            msg("2", "user", "What is 2+2?"),
            msg("3", "assistant", "4"),
            msg("4", "user", "Failed prompt without reply")
        )

        val sanitized = AiService.sanitizeHistoryForChat(raw)
        assertEquals(
            listOf(
                "user" to "What is 2+2?",
                "model" to "4"
            ),
            sanitized
        )
    }

    @Test
    fun sanitizeHistory_coalescesConsecutiveSameRoleMessages() {
        val raw = listOf(
            msg("1", "user", "First attempt"),
            msg("2", "user", "Second attempt"),
            msg("3", "assistant", "Here is the answer")
        )

        val sanitized = AiService.sanitizeHistoryForChat(raw)
        assertEquals(
            listOf(
                "user" to "First attempt\n\nSecond attempt",
                "model" to "Here is the answer"
            ),
            sanitized
        )
    }
}
