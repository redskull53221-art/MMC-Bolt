package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.CodeArtifact
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.LocalMmcColors
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownCodeBlock
import com.mikepenz.markdown.compose.elements.MarkdownCodeFence
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.markdownPadding

enum class MarkdownColumnAlignment {
    START,
    CENTER,
    END
}

data class MarkdownListItem(
    val text: String,
    val ordered: Boolean,
    val number: Int,
    val indentLevel: Int = 0,
    val checked: Boolean? = null
)

sealed interface MarkdownBlock {
    data class Paragraph(val text: String) : MarkdownBlock
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class ListBlock(val items: List<MarkdownListItem>) : MarkdownBlock
    data class Table(
        val headers: List<String>,
        val alignments: List<MarkdownColumnAlignment>,
        val rows: List<List<String>>
    ) : MarkdownBlock
    data class Blockquote(val text: String) : MarkdownBlock
    data object HorizontalRule : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
}

sealed interface InlineMarkdownSpan {
    data class Plain(val text: String) : InlineMarkdownSpan
    data class Bold(val children: List<InlineMarkdownSpan>) : InlineMarkdownSpan
    data class Italic(val children: List<InlineMarkdownSpan>) : InlineMarkdownSpan
    data class BoldItalic(val children: List<InlineMarkdownSpan>) : InlineMarkdownSpan
    data class Strikethrough(val children: List<InlineMarkdownSpan>) : InlineMarkdownSpan
    data class InlineCode(val code: String) : InlineMarkdownSpan
    data class Link(val label: List<InlineMarkdownSpan>, val url: String) : InlineMarkdownSpan
}

private val ORDERED_LIST_REGEX = Regex("^(\\d+)[.)]\\s+(.*)$")
private val UNORDERED_LIST_REGEX = Regex("^[-*+]\\s+(.*)$")
private val TASK_PREFIX_REGEX = Regex("^\\[([ xX])]\\s+(.*)$")
private val HR_REGEX = Regex("^([-*_])(\\s*\\1){2,}\\s*$")
private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.*)$")
private val TABLE_SEPARATOR_CELL_REGEX = Regex("^:?-{3,}:?$")

fun parseMarkdownBlocks(text: String): List<MarkdownBlock> {
    if (text.isEmpty()) return emptyList()
    val blocks = mutableListOf<MarkdownBlock>()
    val lines = text.replace("\r\n", "\n").lines()
    var i = 0
    val paragraphBuffer = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphBuffer.isNotEmpty()) {
            blocks.add(MarkdownBlock.Paragraph(paragraphBuffer.joinToString("\n")))
            paragraphBuffer.clear()
        }
    }

    while (i < lines.size) {
        val rawLine = lines[i]
        val trimmed = rawLine.trim()

        // 1. Fenced code block
        if (trimmed.startsWith("```")) {
            flushParagraph()
            val lang = trimmed.removePrefix("```").trim().ifBlank { "code" }
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            blocks.add(MarkdownBlock.CodeBlock(lang, codeLines.joinToString("\n")))
            i++
            continue
        }

        // 2. GFM Pipe Table (header line + separator line)
        if (i + 1 < lines.size && looksLikeTableRow(trimmed) && isTableSeparatorRow(lines[i + 1].trim())) {
            flushParagraph()
            val headers = splitTableRow(trimmed)
            val separatorCells = splitTableRow(lines[i + 1].trim())
            val colCount = maxOf(headers.size, separatorCells.size)
            val alignments = List(colCount) { colIdx ->
                parseColumnAlignment(separatorCells.getOrNull(colIdx).orEmpty())
            }
            val normalizedHeaders = normalizeRowCells(headers, colCount)
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size) {
                val rowTrimmed = lines[i].trim()
                if (rowTrimmed.isEmpty() || !looksLikeTableRow(rowTrimmed) || isTableSeparatorRow(rowTrimmed)) {
                    break
                }
                rows.add(normalizeRowCells(splitTableRow(rowTrimmed), colCount))
                i++
            }
            blocks.add(MarkdownBlock.Table(normalizedHeaders, alignments, rows))
            continue
        }

        // 3. Heading (# ... ######)
        val headingMatch = HEADING_REGEX.matchEntire(trimmed)
        if (headingMatch != null) {
            flushParagraph()
            blocks.add(
                MarkdownBlock.Heading(
                    level = headingMatch.groupValues[1].length.coerceIn(1, 6),
                    text = headingMatch.groupValues[2].trim()
                )
            )
            i++
            continue
        }

        // 4. Horizontal rule (---, ***, ___)
        if (HR_REGEX.matches(trimmed)) {
            flushParagraph()
            blocks.add(MarkdownBlock.HorizontalRule)
            i++
            continue
        }

        // 5. Blockquote (> ...)
        if (trimmed.startsWith(">")) {
            flushParagraph()
            val quoteLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                quoteLines.add(lines[i].trim().removePrefix(">").removePrefix(" "))
                i++
            }
            blocks.add(MarkdownBlock.Blockquote(quoteLines.joinToString("\n")))
            continue
        }

        // 6. Ordered, unordered, nested, or task list
        if (parseListItemLine(rawLine) != null) {
            flushParagraph()
            val items = mutableListOf<MarkdownListItem>()
            while (i < lines.size) {
                val parsed = parseListItemLine(lines[i]) ?: break
                items.add(parsed)
                i++
            }
            blocks.add(MarkdownBlock.ListBlock(items))
            continue
        }

        // 7. Blank line
        if (trimmed.isEmpty()) {
            flushParagraph()
            i++
            continue
        }

        // 8. Prose paragraph line
        paragraphBuffer.add(rawLine)
        i++
    }

    flushParagraph()
    return blocks
}

private fun parseListItemLine(rawLine: String): MarkdownListItem? {
    var spaces = 0
    for (ch in rawLine) {
        when (ch) {
            ' ' -> spaces++
            '\t' -> spaces += 2
            else -> break
        }
    }
    val indentLevel = (spaces / 2).coerceIn(0, 4)
    val contentPart = rawLine.trimStart()

    UNORDERED_LIST_REGEX.matchEntire(contentPart)?.let { m ->
        val rawBody = m.groupValues[1].trim()
        val taskMatch = TASK_PREFIX_REGEX.matchEntire(rawBody)
        return if (taskMatch != null) {
            MarkdownListItem(
                text = taskMatch.groupValues[2].trim(),
                ordered = false,
                number = 0,
                indentLevel = indentLevel,
                checked = taskMatch.groupValues[1].equals("x", ignoreCase = true)
            )
        } else {
            MarkdownListItem(
                text = rawBody,
                ordered = false,
                number = 0,
                indentLevel = indentLevel
            )
        }
    }

    ORDERED_LIST_REGEX.matchEntire(contentPart)?.let { m ->
        val num = m.groupValues[1].toIntOrNull() ?: 1
        return MarkdownListItem(
            text = m.groupValues[2].trim(),
            ordered = true,
            number = num,
            indentLevel = indentLevel
        )
    }

    return null
}

private fun looksLikeTableRow(trimmedLine: String): Boolean {
    if (!trimmedLine.contains("|")) return false
    val unescapedPipeCount = countUnescapedPipes(trimmedLine)
    return unescapedPipeCount >= 2 || (trimmedLine.startsWith("|") && unescapedPipeCount >= 1)
}

private fun countUnescapedPipes(line: String): Int {
    var count = 0
    var escaped = false
    for (ch in line) {
        if (escaped) {
            escaped = false
        } else if (ch == '\\') {
            escaped = true
        } else if (ch == '|') {
            count++
        }
    }
    return count
}

private fun isTableSeparatorRow(trimmedLine: String): Boolean {
    if (!trimmedLine.contains("-")) return false
    val cells = splitTableRow(trimmedLine)
    return cells.isNotEmpty() && cells.all { cell ->
        TABLE_SEPARATOR_CELL_REGEX.matches(cell.trim())
    }
}

private fun splitTableRow(trimmedLine: String): List<String> {
    var work = trimmedLine.trim()
    if (work.startsWith("|")) work = work.drop(1)
    if (work.endsWith("|") && !work.endsWith("\\|")) work = work.dropLast(1)

    val cells = mutableListOf<String>()
    val current = StringBuilder()
    var i = 0
    while (i < work.length) {
        val ch = work[i]
        if (ch == '\\' && i + 1 < work.length && work[i + 1] == '|') {
            current.append('|')
            i += 2
        } else if (ch == '|') {
            cells.add(current.toString().trim())
            current.setLength(0)
            i++
        } else {
            current.append(ch)
            i++
        }
    }
    cells.add(current.toString().trim())
    return cells
}

private fun normalizeRowCells(cells: List<String>, colCount: Int): List<String> =
    List(colCount) { idx -> cells.getOrNull(idx).orEmpty() }

private fun parseColumnAlignment(cell: String): MarkdownColumnAlignment {
    val trimmed = cell.trim()
    val starts = trimmed.startsWith(":")
    val ends = trimmed.endsWith(":")
    return when {
        starts && ends -> MarkdownColumnAlignment.CENTER
        ends -> MarkdownColumnAlignment.END
        else -> MarkdownColumnAlignment.START
    }
}

fun parseInlineMarkdownTokens(input: String): List<InlineMarkdownSpan> {
    if (input.isEmpty()) return emptyList()
    val result = mutableListOf<InlineMarkdownSpan>()
    val plainBuffer = StringBuilder()

    fun flushPlain() {
        if (plainBuffer.isNotEmpty()) {
            val text = plainBuffer.toString()
            val last = result.lastOrNull()
            if (last is InlineMarkdownSpan.Plain) {
                result[result.lastIndex] = InlineMarkdownSpan.Plain(last.text + text)
            } else {
                result.add(InlineMarkdownSpan.Plain(text))
            }
            plainBuffer.setLength(0)
        }
    }

    var i = 0
    while (i < input.length) {
        val ch = input[i]

        // 1. Backslash escape
        if (ch == '\\' && i + 1 < input.length && input[i + 1] in setOf('\\', '*', '_', '`', '~', '[', ']', '|')) {
            plainBuffer.append(input[i + 1])
            i += 2
            continue
        }

        // 2. Inline code (`...`)
        if (ch == '`') {
            val closeIdx = input.indexOf('`', startIndex = i + 1)
            if (closeIdx > i + 1) {
                flushPlain()
                result.add(InlineMarkdownSpan.InlineCode(input.substring(i + 1, closeIdx)))
                i = closeIdx + 1
                continue
            }
        }

        // 3. Links [label](url)
        if (ch == '[') {
            val closeBracket = findClosingBracket(input, i)
            if (closeBracket > i + 1 && closeBracket + 1 < input.length && input[closeBracket + 1] == '(') {
                val closeParen = input.indexOf(')', startIndex = closeBracket + 2)
                if (closeParen > closeBracket + 2) {
                    val labelText = input.substring(i + 1, closeBracket)
                    val urlText = input.substring(closeBracket + 2, closeParen).trim()
                    if (urlText.startsWith("http://") || urlText.startsWith("https://") || urlText.startsWith("mailto:")) {
                        flushPlain()
                        result.add(InlineMarkdownSpan.Link(parseInlineMarkdownTokens(labelText), urlText))
                        i = closeParen + 1
                        continue
                    }
                }
            }
        }

        // 4. Strikethrough ~~...~~
        if (input.startsWith("~~", i)) {
            val closeIdx = input.indexOf("~~", startIndex = i + 2)
            if (closeIdx > i + 2) {
                flushPlain()
                result.add(InlineMarkdownSpan.Strikethrough(parseInlineMarkdownTokens(input.substring(i + 2, closeIdx))))
                i = closeIdx + 2
                continue
            }
        }

        // 5. Bold + Italic (*** or ___)
        if (input.startsWith("***", i) || input.startsWith("___", i)) {
            val delim = input.substring(i, i + 3)
            val wordBoundaryOk = delim == "***" || i == 0 || !input[i - 1].isLetterOrDigit()
            if (wordBoundaryOk) {
                val closeIdx = findClosingDelimiter(input, delim, startIndex = i + 3, requireWordBoundary = delim == "___")
                if (closeIdx > i + 3) {
                    flushPlain()
                    result.add(InlineMarkdownSpan.BoldItalic(parseInlineMarkdownTokens(input.substring(i + 3, closeIdx))))
                    i = closeIdx + 3
                    continue
                }
            }
        }

        // 6. Bold (** or __)
        if (input.startsWith("**", i) || input.startsWith("__", i)) {
            val delim = input.substring(i, i + 2)
            val wordBoundaryOk = delim == "**" || i == 0 || !input[i - 1].isLetterOrDigit()
            if (wordBoundaryOk) {
                val closeIdx = findClosingDelimiter(input, delim, startIndex = i + 2, requireWordBoundary = delim == "__")
                if (closeIdx > i + 2) {
                    flushPlain()
                    result.add(InlineMarkdownSpan.Bold(parseInlineMarkdownTokens(input.substring(i + 2, closeIdx))))
                    i = closeIdx + 2
                    continue
                }
            }
        }

        // 7. Italic (* or _)
        if (ch == '*' || ch == '_') {
            val delim = ch.toString()
            val prevAlnum = i > 0 && input[i - 1].isLetterOrDigit()
            val nextNotSpace = i + 1 < input.length && !input[i + 1].isWhitespace()
            val canOpen = nextNotSpace && (ch == '*' || !prevAlnum)
            if (canOpen) {
                val closeIdx = findClosingDelimiter(input, delim, startIndex = i + 1, requireWordBoundary = ch == '_')
                if (closeIdx > i + 1) {
                    flushPlain()
                    result.add(InlineMarkdownSpan.Italic(parseInlineMarkdownTokens(input.substring(i + 1, closeIdx))))
                    i = closeIdx + 1
                    continue
                }
            }
        }

        plainBuffer.append(ch)
        i++
    }

    flushPlain()
    return result
}

private fun findClosingBracket(input: String, openIdx: Int): Int {
    var depth = 0
    var i = openIdx
    while (i < input.length) {
        when (input[i]) {
            '\\' -> i += 2
            '[' -> {
                depth++
                i++
            }
            ']' -> {
                depth--
                if (depth == 0) return i
                i++
            }
            else -> i++
        }
    }
    return -1
}

private fun findClosingDelimiter(
    input: String,
    delimiter: String,
    startIndex: Int,
    requireWordBoundary: Boolean
): Int {
    var i = startIndex
    while (i <= input.length - delimiter.length) {
        if (input[i] == '\\') {
            i += 2
            continue
        }
        if (input.startsWith(delimiter, i)) {
            val charBefore = if (i > startIndex) input[i - 1] else ' '
            val afterIdx = i + delimiter.length
            val nextIsAlnum = afterIdx < input.length && input[afterIdx].isLetterOrDigit()
            val notPrecededByWhitespace = !charBefore.isWhitespace()
            val singleAsteriskGuard = !(delimiter == "*" && afterIdx < input.length && input[afterIdx] == '*')
            if (notPrecededByWhitespace && (!requireWordBoundary || !nextIsAlnum) && singleAsteriskGuard) {
                return i
            }
        }
        i++
    }
    return -1
}

@Composable
fun MarkdownMessageContent(
    content: String,
    modifier: Modifier = Modifier,
    onOpenInCodderWorkspace: ((List<CodeArtifact>) -> Unit)? = null
) {
    if (content.isEmpty()) return
    val palette = LocalMmcColors.current
    val artifacts = remember(content) { CodeArtifactParser.extractArtifacts(content) }

    val colors = markdownColor(
        text = palette.textPrimary,
        codeText = palette.textPrimary,
        inlineCodeText = AccentBlue,
        linkText = AccentBlue,
        codeBackground = palette.codeBackground,
        inlineCodeBackground = palette.codeBackground,
        dividerColor = palette.border,
        tableText = palette.textPrimary,
        tableBackground = palette.secondaryBg
    )

    val typography = markdownTypography(
        h1 = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        ),
        h2 = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        ),
        h3 = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        ),
        h4 = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        ),
        h5 = MaterialTheme.typography.bodyLarge.copy(
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        ),
        h6 = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.SemiBold,
            color = palette.textSecondary
        ),
        text = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
        paragraph = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
        ordered = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
        bullet = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
        list = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
        quote = MaterialTheme.typography.bodyMedium.copy(
            fontStyle = FontStyle.Italic,
            color = palette.textSecondary
        ),
        code = MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
            color = palette.textPrimary
        ),
        inlineCode = MaterialTheme.typography.bodyMedium.copy(
            fontFamily = FontFamily.Monospace,
            color = AccentBlue
        ),
        link = MaterialTheme.typography.bodyLarge.copy(
            color = AccentBlue,
            fontWeight = FontWeight.Medium,
            textDecoration = TextDecoration.Underline
        )
    )

    val openStudioCallback = remember(onOpenInCodderWorkspace, artifacts) {
        if (onOpenInCodderWorkspace != null && artifacts.isNotEmpty()) {
            { onOpenInCodderWorkspace(artifacts) }
        } else {
            null
        }
    }

    val components = remember(openStudioCallback) {
        markdownComponents(
            codeFence = { model ->
                MarkdownCodeFence(model.content, model.node) { code, language ->
                    CodeBlockCard(
                        language = language?.takeIf { it.isNotBlank() } ?: "code",
                        code = code,
                        onOpenStudio = openStudioCallback
                    )
                }
            },
            codeBlock = { model ->
                MarkdownCodeBlock(model.content, model.node) { code, language ->
                    CodeBlockCard(
                        language = language?.takeIf { it.isNotBlank() } ?: "code",
                        code = code,
                        onOpenStudio = openStudioCallback
                    )
                }
            }
        )
    }

    SelectionContainer(modifier = modifier.fillMaxWidth()) {
        Markdown(
            content = content,
            colors = colors,
            typography = typography,
            padding = markdownPadding(block = 8.dp, list = 4.dp),
            components = components,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("markdown_message_content")
        )
    }
}

fun buildInlineFormattedText(
    input: String,
    textColor: Color,
    codeBg: Color,
    baseWeight: FontWeight? = null
): AnnotatedString {
    val spans = parseInlineMarkdownTokens(input)
    return buildAnnotatedString {
        appendInlineSpans(spans, textColor, codeBg, baseWeight)
    }
}

private fun AnnotatedString.Builder.appendInlineSpans(
    spans: List<InlineMarkdownSpan>,
    textColor: Color,
    codeBg: Color,
    baseWeight: FontWeight? = null
) {
    spans.forEach { span ->
        when (span) {
            is InlineMarkdownSpan.Plain -> {
                withStyle(SpanStyle(color = textColor, fontWeight = baseWeight)) {
                    append(span.text)
                }
            }

            is InlineMarkdownSpan.Bold -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = textColor)) {
                    appendInlineSpans(span.children, textColor, codeBg, FontWeight.Bold)
                }
            }

            is InlineMarkdownSpan.Italic -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = textColor, fontWeight = baseWeight)) {
                    appendInlineSpans(span.children, textColor, codeBg, baseWeight)
                }
            }

            is InlineMarkdownSpan.BoldItalic -> {
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        color = textColor
                    )
                ) {
                    appendInlineSpans(span.children, textColor, codeBg, FontWeight.Bold)
                }
            }

            is InlineMarkdownSpan.Strikethrough -> {
                withStyle(
                    SpanStyle(
                        textDecoration = TextDecoration.LineThrough,
                        color = textColor.copy(alpha = 0.72f),
                        fontWeight = baseWeight
                    )
                ) {
                    appendInlineSpans(span.children, textColor.copy(alpha = 0.72f), codeBg, baseWeight)
                }
            }

            is InlineMarkdownSpan.InlineCode -> {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = codeBg,
                        color = AccentBlue
                    )
                ) {
                    append(" ${span.code} ")
                }
            }

            is InlineMarkdownSpan.Link -> {
                withLink(
                    LinkAnnotation.Url(
                        url = span.url,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = AccentBlue,
                                textDecoration = TextDecoration.Underline,
                                fontWeight = baseWeight ?: FontWeight.Medium
                            )
                        )
                    )
                ) {
                    appendInlineSpans(span.label, AccentBlue, codeBg, baseWeight ?: FontWeight.Medium)
                }
            }
        }
    }
}
