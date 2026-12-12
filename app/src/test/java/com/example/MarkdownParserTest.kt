package com.example

import com.example.ui.components.InlineMarkdownSpan
import com.example.ui.components.MarkdownBlock
import com.example.ui.components.MarkdownColumnAlignment
import com.example.ui.components.parseInlineMarkdownTokens
import com.example.ui.components.parseMarkdownBlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun parseInlineMarkdownTokens_handlesBoldItalicsCodeLinksAndStrikethrough() {
        val spans = parseInlineMarkdownTokens(
            "Use **bold**, *italics*, _underscores_, ***both***, `val x = 1`, ~~old~~, and [Docs](https://example.com)."
        )

        assertTrue(spans.any { it is InlineMarkdownSpan.Bold && it.children == listOf(InlineMarkdownSpan.Plain("bold")) })
        assertTrue(spans.any { it is InlineMarkdownSpan.Italic && it.children == listOf(InlineMarkdownSpan.Plain("italics")) })
        assertTrue(spans.any { it is InlineMarkdownSpan.Italic && it.children == listOf(InlineMarkdownSpan.Plain("underscores")) })
        assertTrue(spans.any { it is InlineMarkdownSpan.BoldItalic && it.children == listOf(InlineMarkdownSpan.Plain("both")) })
        assertTrue(spans.any { it == InlineMarkdownSpan.InlineCode("val x = 1") })
        assertTrue(spans.any { it is InlineMarkdownSpan.Strikethrough && it.children == listOf(InlineMarkdownSpan.Plain("old")) })
        assertTrue(spans.any { it is InlineMarkdownSpan.Link && it.url == "https://example.com" })
    }

    @Test
    fun parseInlineMarkdownTokens_preservesSnakeCaseIdentifiers() {
        val spans = parseInlineMarkdownTokens("Variable user_profile_name stays literal.")
        assertEquals(listOf(InlineMarkdownSpan.Plain("Variable user_profile_name stays literal.")), spans)
    }

    @Test
    fun parseMarkdownBlocks_parsesUnorderedOrderedNestedAndTaskLists() {
        val md = """
            # Release Notes
            - Top bullet with **bold**
              - Nested bullet with *italic*
            1. First step
            2. Second step
            - [x] Shipped
            - [ ] Pending
        """.trimIndent()

        val blocks = parseMarkdownBlocks(md)
        assertEquals(2, blocks.size)
        val heading = blocks[0] as MarkdownBlock.Heading
        assertEquals(1, heading.level)
        assertEquals("Release Notes", heading.text)

        val list = blocks[1] as MarkdownBlock.ListBlock
        assertEquals(6, list.items.size)
        assertEquals(false, list.items[0].ordered)
        assertEquals(0, list.items[0].indentLevel)
        assertEquals(1, list.items[1].indentLevel)
        assertEquals(true, list.items[2].ordered)
        assertEquals(1, list.items[2].number)
        assertEquals(2, list.items[3].number)
        assertEquals(true, list.items[4].checked)
        assertEquals(false, list.items[5].checked)
    }

    @Test
    fun parseMarkdownBlocks_parsesPipeTableWithAlignmentsAndEscapedPipes() {
        val md = """
            | Model | Speed | Price |
            | :--- | :---: | ---: |
            | **MMC BOLT** | *Fast* | `$0` |
            | CODDER \| Pro | Medium | `$10` |
        """.trimIndent()

        val blocks = parseMarkdownBlocks(md)
        assertEquals(1, blocks.size)
        val table = blocks.single() as MarkdownBlock.Table
        assertEquals(listOf("Model", "Speed", "Price"), table.headers)
        assertEquals(
            listOf(
                MarkdownColumnAlignment.START,
                MarkdownColumnAlignment.CENTER,
                MarkdownColumnAlignment.END
            ),
            table.alignments
        )
        assertEquals(2, table.rows.size)
        assertEquals(listOf("**MMC BOLT**", "*Fast*", "`$0`"), table.rows[0])
        assertEquals(listOf("CODDER | Pro", "Medium", "`$10`"), table.rows[1])
    }

    @Test
    fun parseMarkdownBlocks_parsesBlockquoteRuleAndCodeBlock() {
        val md = """
            > Always check edge cases.
            ---
            ```kotlin
            fun greet() = println("Hello")
            ```
        """.trimIndent()

        val blocks = parseMarkdownBlocks(md)
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Blockquote)
        assertEquals(MarkdownBlock.HorizontalRule, blocks[1])
        val code = blocks[2] as MarkdownBlock.CodeBlock
        assertEquals("kotlin", code.language)
        assertEquals("fun greet() = println(\"Hello\")", code.code)
    }
}
