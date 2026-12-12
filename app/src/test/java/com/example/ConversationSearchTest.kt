package com.example

import androidx.compose.ui.graphics.Color
import com.example.domain.model.ChatMessage
import com.example.ui.components.ConversationSearchHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationSearchTest {

    private fun message(
        id: String,
        role: String,
        content: String,
        attachmentName: String? = null
    ) = ChatMessage(
        id = id,
        conversationId = "conv-1",
        role = role,
        content = content,
        attachmentName = attachmentName
    )

    @Test
    fun tokenizeQuery_trimsSplitsAndDeduplicatesCaseInsensitively() {
        val tokens = ConversationSearchHelper.tokenizeQuery("  Kotlin   compose   KOTLIN  flows  ")
        assertEquals(listOf("Kotlin", "compose", "flows"), tokens)
    }

    @Test
    fun messageMatches_performsCaseInsensitiveMultiTermAndAttachmentMatching() {
        val msg = message(
            id = "m1",
            role = "user",
            content = "How do I use Jetpack Compose StateFlow in Android?",
            attachmentName = "architecture_notes.pdf"
        )

        assertTrue(ConversationSearchHelper.messageMatches(msg, "stateflow android"))
        assertTrue(ConversationSearchHelper.messageMatches(msg, "NOTES.PDF compose"))
        assertFalse(ConversationSearchHelper.messageMatches(msg, "stateflow ios"))
        assertTrue(ConversationSearchHelper.messageMatches(msg, "   "))
    }

    @Test
    fun findMatchingMessageIds_and_filterMessages_returnOrderedMatches() {
        val messages = listOf(
            message("1", "user", "Tell me about Room migrations"),
            message("2", "assistant", "Room uses Schema versions and Migration objects."),
            message("3", "user", "What about Compose theming?"),
            message("4", "assistant", "Material 3 ColorScheme integrates cleanly with Room state.")
        )

        assertEquals(
            listOf("1", "2", "4"),
            ConversationSearchHelper.findMatchingMessageIds(messages, "room")
        )
        assertEquals(
            emptyList<String>(),
            ConversationSearchHelper.findMatchingMessageIds(messages, "   ")
        )

        val filtered = ConversationSearchHelper.filterMessages(messages, "ROOM")
        assertEquals(listOf("1", "2", "4"), filtered.map { it.id })
        assertTrue(ConversationSearchHelper.filterMessages(messages, "nonexistent").isEmpty())
    }

    @Test
    fun extractMatchSnippets_returnsContextualExcerptsUpToLimit() {
        val markdown = """
            Introductory paragraph explaining the setup.
            First hit: Kotlin Coroutines simplify asynchronous work across ViewModels cleanly.
            Middle filler section with lots of unrelated prose to keep snippets distinct from each other.
            Second hit: Always collect Kotlin Coroutines flows with collectAsStateWithLifecycle in Compose.
            Third hit: Kotlin Coroutines structured concurrency prevents leaks.
        """.trimIndent()

        val snippets = ConversationSearchHelper.extractMatchSnippets(
            content = markdown,
            rawQuery = "Kotlin Coroutines",
            maxSnippets = 2,
            contextChars = 18
        )

        assertEquals(2, snippets.size)
        assertTrue(snippets[0].contains("Kotlin Coroutines", ignoreCase = true))
        assertTrue(snippets[1].contains("Kotlin Coroutines", ignoreCase = true))
    }

    @Test
    fun buildHighlightedText_appliesNonOverlappingSpanStyles() {
        val text = "Search Kotlin and Compose with kotlin helpers"
        val highlightBg = Color(0xFF3B82F6)
        val highlightText = Color(0xFFFFFFFF)

        val annotated = ConversationSearchHelper.buildHighlightedText(
            text = text,
            rawQuery = "kotlin",
            highlightBg = highlightBg,
            highlightTextColor = highlightText
        )

        assertEquals(text, annotated.text)
        assertEquals(2, annotated.spanStyles.size)
        val first = annotated.spanStyles[0]
        val second = annotated.spanStyles[1]
        assertEquals("Kotlin", text.substring(first.start, first.end))
        assertEquals("kotlin", text.substring(second.start, second.end))
        assertEquals(highlightBg, first.item.background)
        assertEquals(highlightText, first.item.color)
    }
}
