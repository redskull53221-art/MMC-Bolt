package com.example

import com.example.ui.components.SpeechSynthesisManager
import com.example.ui.components.TtsTextSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class SpeechSynthesisTest {

    @Test
    fun sanitizeMarkdownStripsFormattingLinksAndCodeBlocksCleanly() {
        val markdown = """
            ### Quantum Computing Summary
            Here is **key** information with *emphasis* and ~~old notes~~.
            - First point with `inlineCode()`
            - Read [more details](https://example.com/docs)

            ```kotlin
            fun greet() = println("Hello")
            ```
        """.trimIndent()

        val spoken = TtsTextSanitizer.sanitizeMarkdownForSpeech(markdown)
        assertTrue(spoken.contains("Quantum Computing Summary"))
        assertTrue(spoken.contains("key information with emphasis and old notes"))
        assertTrue(spoken.contains("First point with inlineCode()"))
        assertTrue(spoken.contains("Read more details"))
        assertTrue(spoken.contains("kotlin code snippet."))
        assertFalse(spoken.contains("```"))
        assertFalse(spoken.contains("https://example.com"))
        assertFalse(spoken.contains("**"))
    }

    @Test
    fun sanitizeBlankReturnsEmpty() {
        assertEquals("", TtsTextSanitizer.sanitizeMarkdownForSpeech("   \n  "))
    }

    @Test
    fun chunkForSpeechSplitsLongTextAtNaturalBoundaries() {
        val sentence = "This is a clear sentence for testing speech chunking. "
        val longText = sentence.repeat(18) // ~972 chars
        val chunks = TtsTextSanitizer.chunkForSpeech(longText, maxChunkLength = 250)

        assertTrue(chunks.size >= 4)
        chunks.forEach { chunk ->
            assertTrue("Chunk exceeded max length: ${chunk.length}", chunk.length <= 250)
            assertTrue(chunk.isNotBlank())
        }
        assertTrue(chunks.first().endsWith("."))
    }

    @Test
    fun resolveTtsLocaleMapsSupportedLanguages() {
        assertEquals(Locale.US, SpeechSynthesisManager.resolveTtsLocale("en"))
        assertEquals("ur", SpeechSynthesisManager.resolveTtsLocale("ur").language)
    }
}
