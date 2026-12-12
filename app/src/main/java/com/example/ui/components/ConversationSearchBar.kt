package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ChatMessage
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors

enum class ConversationSearchMode {
    FIND,
    FILTER
}

object ConversationSearchHelper {
    fun tokenizeQuery(rawQuery: String): List<String> =
        rawQuery.trim()
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }

    fun messageMatches(message: ChatMessage, rawQuery: String): Boolean {
        val terms = tokenizeQuery(rawQuery)
        if (terms.isEmpty()) return true
        val searchable = buildString {
            append(message.content)
            if (!message.attachmentName.isNullOrBlank()) {
                append('\n')
                append(message.attachmentName)
            }
        }
        return terms.all { term -> searchable.contains(term, ignoreCase = true) }
    }

    fun findMatchingMessageIds(messages: List<ChatMessage>, rawQuery: String): List<String> {
        val terms = tokenizeQuery(rawQuery)
        if (terms.isEmpty()) return emptyList()
        return messages.filter { messageMatches(it, rawQuery) }.map { it.id }
    }

    fun filterMessages(messages: List<ChatMessage>, rawQuery: String): List<ChatMessage> {
        val terms = tokenizeQuery(rawQuery)
        if (terms.isEmpty()) return messages
        return messages.filter { messageMatches(it, rawQuery) }
    }

    fun extractMatchSnippets(
        content: String,
        rawQuery: String,
        maxSnippets: Int = 2,
        contextChars: Int = 36
    ): List<String> {
        val trimmedQuery = rawQuery.trim()
        val terms = tokenizeQuery(rawQuery)
        if (content.isBlank() || terms.isEmpty()) return emptyList()

        val normalized = content.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        val matchRanges = findHighlightRanges(normalized, trimmedQuery, terms)
        if (matchRanges.isEmpty()) return emptyList()

        val snippets = mutableListOf<String>()
        var lastCoveredEnd = -1
        for (range in matchRanges) {
            if (snippets.size >= maxSnippets) break
            if (range.first < lastCoveredEnd) continue
            val start = (range.first - contextChars).coerceAtLeast(0)
            val end = (range.last + 1 + contextChars).coerceAtMost(normalized.length)
            lastCoveredEnd = end
            val prefix = if (start > 0) "…" else ""
            val suffix = if (end < normalized.length) "…" else ""
            snippets.add(prefix + normalized.substring(start, end).trim() + suffix)
        }
        return snippets
    }

    fun buildHighlightedText(
        text: String,
        rawQuery: String,
        highlightBg: Color,
        highlightTextColor: Color
    ): AnnotatedString {
        val trimmedQuery = rawQuery.trim()
        val terms = tokenizeQuery(rawQuery)
        if (text.isEmpty() || terms.isEmpty()) return AnnotatedString(text)

        val ranges = findHighlightRanges(text, trimmedQuery, terms)
        if (ranges.isEmpty()) return AnnotatedString(text)

        return buildAnnotatedString {
            var cursor = 0
            for (range in ranges) {
                if (range.first > cursor) {
                    append(text.substring(cursor, range.first))
                }
                val matchStart = range.first.coerceAtLeast(cursor)
                val matchEnd = (range.last + 1).coerceAtMost(text.length)
                if (matchStart < matchEnd) {
                    pushStyle(
                        SpanStyle(
                            background = highlightBg,
                            color = highlightTextColor,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    append(text.substring(matchStart, matchEnd))
                    pop()
                    cursor = matchEnd
                }
            }
            if (cursor < text.length) {
                append(text.substring(cursor))
            }
        }
    }

    private fun findHighlightRanges(
        text: String,
        trimmedQuery: String,
        terms: List<String>
    ): List<IntRange> {
        val collected = mutableListOf<IntRange>()
        if (trimmedQuery.length >= 2 && text.contains(trimmedQuery, ignoreCase = true)) {
            collectOccurrences(text, trimmedQuery, collected)
        }
        if (collected.isEmpty()) {
            terms.forEach { term ->
                collectOccurrences(text, term, collected)
            }
        }
        if (collected.isEmpty()) return emptyList()

        // Sort & merge overlapping ranges so AnnotatedString never overlaps.
        val sorted = collected.sortedBy { it.first }
        val merged = mutableListOf<IntRange>()
        var current = sorted.first()
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            current = if (next.first <= current.last + 1) {
                current.first..maxOf(current.last, next.last)
            } else {
                merged.add(current)
                next
            }
        }
        merged.add(current)
        return merged
    }

    private fun collectOccurrences(
        haystack: String,
        needle: String,
        out: MutableList<IntRange>
    ) {
        if (needle.isEmpty()) return
        var index = haystack.indexOf(needle, startIndex = 0, ignoreCase = true)
        while (index >= 0) {
            out.add(index until (index + needle.length))
            index = haystack.indexOf(needle, startIndex = index + needle.length, ignoreCase = true)
        }
    }
}

@Composable
fun ConversationSearchBar(
    query: String,
    searchMode: ConversationSearchMode,
    totalMatches: Int,
    activeMatchIndex: Int,
    onQueryChange: (String) -> Unit,
    onToggleMode: () -> Unit,
    onPreviousMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isActive = query.isNotBlank()
    val hasMatches = totalMatches > 0

    val borderColor by animateColorAsState(
        targetValue = when {
            isActive && !hasMatches -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
            isActive -> AccentBlue.copy(alpha = 0.65f)
            else -> palette.border
        },
        animationSpec = tween(durationMillis = 180),
        label = "chatSearchBorder"
    )

    val isFilterMode = searchMode == ConversationSearchMode.FILTER
    val modeBg by animateColorAsState(
        targetValue = if (isFilterMode) AccentPurple.copy(alpha = 0.18f) else palette.elevatedBg,
        animationSpec = tween(durationMillis = 180),
        label = "chatSearchModeBg"
    )
    val modeTint by animateColorAsState(
        targetValue = if (isFilterMode) AccentPurple else palette.textSecondary,
        animationSpec = tween(durationMillis = 180),
        label = "chatSearchModeTint"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("chat_search_bar")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = if (isActive) AccentBlue else palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.chat_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                        cursorBrush = SolidColor(AccentBlue),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                if (!isFilterMode && hasMatches) {
                                    onNextMatch()
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_search_input")
                    )
                }

                AnimatedVisibility(
                    visible = isActive,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val counterText = when {
                            !hasMatches -> "0"
                            isFilterMode -> "$totalMatches"
                            else -> "${activeMatchIndex + 1}/$totalMatches"
                        }
                        Text(
                            text = counterText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasMatches) AccentBlue else MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .testTag("chat_search_match_count")
                        )

                        if (!isFilterMode) {
                            IconButton(
                                onClick = onPreviousMatch,
                                enabled = hasMatches,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("chat_search_prev_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = stringResource(R.string.chat_search_prev_cd),
                                    tint = if (hasMatches) palette.textPrimary else palette.textSecondary.copy(alpha = 0.4f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onNextMatch,
                                enabled = hasMatches,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("chat_search_next_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.chat_search_next_cd),
                                    tint = if (hasMatches) palette.textPrimary else palette.textSecondary.copy(alpha = 0.4f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = modeBg,
                            border = BorderStroke(
                                1.dp,
                                if (isFilterMode) AccentPurple.copy(alpha = 0.5f) else palette.border
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(9.dp))
                                .clickable(onClick = onToggleMode)
                                .testTag("chat_search_mode_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FilterList,
                                    contentDescription = null,
                                    tint = modeTint,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (isFilterMode) R.string.chat_search_mode_filter
                                        else R.string.chat_search_mode_find
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = modeTint,
                                    maxLines = 1
                                )
                            }
                        }

                        IconButton(
                            onClick = onClear,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_search_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.chat_search_clear_cd),
                                tint = palette.textSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchMatchedSnippetsStrip(
    snippets: List<String>,
    query: String,
    isActiveMatch: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    AnimatedVisibility(
        visible = snippets.isNotEmpty() && query.isNotBlank(),
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isActiveMatch) AccentBlue.copy(alpha = 0.12f) else palette.elevatedBg.copy(alpha = 0.72f),
            border = BorderStroke(
                1.dp,
                if (isActiveMatch) AccentBlue.copy(alpha = 0.45f) else palette.border
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                snippets.forEach { snippet ->
                    Text(
                        text = ConversationSearchHelper.buildHighlightedText(
                            text = snippet,
                            rawQuery = query,
                            highlightBg = AccentBlue.copy(alpha = 0.30f),
                            highlightTextColor = palette.textPrimary
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
