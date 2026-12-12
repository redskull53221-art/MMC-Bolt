package com.example.domain.model

import java.util.Locale
import kotlin.math.ln
import kotlin.math.roundToInt

object SmartConversationMatcher {

    private val STOP_WORDS = setOf(
        "a", "an", "and", "are", "as", "at", "be", "by", "can", "do", "for", "from",
        "how", "i", "in", "is", "it", "me", "my", "of", "on", "or", "that", "the",
        "this", "to", "was", "what", "when", "where", "which", "who", "why", "with", "you"
    )

    private val CONCEPT_SYNONYMS: Map<String, Set<String>> = mapOf(
        "code" to setOf("coding", "kotlin", "python", "java", "javascript", "typescript", "html", "css", "sql", "api", "debug", "bug", "error", "script", "codder"),
        "bug" to setOf("error", "crash", "exception", "fix", "debug", "issue", "stacktrace"),
        "doc" to setOf("document", "pdf", "docx", "xlsx", "pptx", "file", "report", "slides", "spreadsheet", "excel", "word"),
        "pdf" to setOf("document", "file", "report", "paper"),
        "excel" to setOf("xlsx", "spreadsheet", "csv", "sheet", "table", "data"),
        "slides" to setOf("pptx", "presentation", "deck", "powerpoint"),
        "image" to setOf("photo", "picture", "art", "artwork", "logo", "poster", "render", "bigapple", "draw"),
        "study" to setOf("homework", "exam", "quiz", "notes", "math", "science", "essay", "friday", "learn"),
        "math" to setOf("equation", "algebra", "calculus", "geometry", "formula", "solve"),
        "search" to setOf("web", "google", "research", "news", "latest", "source"),
        "voice" to setOf("audio", "mic", "speak", "speech", "talk", "tts")
    )

    fun rankConversations(
        query: String,
        conversations: List<Conversation>,
        messagesByConversation: Map<String, List<ChatMessage>>,
        assistantFilter: AssistantId? = null,
        folderFilter: String = ChatFolderDefaults.ALL_FILTER
    ): List<MatchedConversationResult> {
        val cleanQuery = query.trim().lowercase(Locale.US)
        val filtered = conversations.filter { conv ->
            val matchesAssistant = assistantFilter == null ||
                AssistantId.fromRaw(conv.activeAssistant) == assistantFilter
            val matchesFolder = folderFilter.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) ||
                ChatFolderDefaults.normalize(conv.folder).equals(
                    ChatFolderDefaults.normalize(folderFilter),
                    ignoreCase = true
                )
            matchesAssistant && matchesFolder
        }
        if (filtered.isEmpty()) return emptyList()
        if (cleanQuery.isBlank()) {
            return filtered.sortedByDescending { ConversationHistoryHelper.conversationTimestampMs(it) }
                .map { conv ->
                    MatchedConversationResult(
                        conversation = conv,
                        score = 0f,
                        matchPercent = 0
                    )
                }
        }

        val rawTokens = tokenize(cleanQuery)
        val queryTokens = rawTokens.filterNot { it in STOP_WORDS }.ifEmpty { rawTokens }
        val expandedTokens = expandTokens(queryTokens)
        val queryTrigrams = trigrams(cleanQuery)

        // Compute inverse document frequency across conversation corpus
        val docCount = filtered.size.coerceAtLeast(1)
        val docTexts = filtered.associate { conv ->
            val msgs = messagesByConversation[conv.id].orEmpty()
            val attachmentJoined = msgs.mapNotNull { it.attachmentName }.joinToString(" ")
            val msgJoined = msgs.joinToString(" ") { it.content.take(1200) }
            val assistantLabel = AssistantId.fromRaw(conv.activeAssistant).displayName
            conv.id to "${conv.title} ${conv.folder} $assistantLabel ${conv.lastMessagePreview} $attachmentJoined $msgJoined"
                .lowercase(Locale.US)
        }

        val tokenDf = expandedTokens.associateWith { token ->
            docTexts.values.count { body -> body.contains(token) }.coerceAtLeast(1)
        }

        val scored = filtered.mapNotNull { conv ->
            val titleLower = conv.title.lowercase(Locale.US)
            val folderLower = conv.folder.lowercase(Locale.US)
            val previewLower = conv.lastMessagePreview.lowercase(Locale.US)
            val msgs = messagesByConversation[conv.id].orEmpty()
            val attachments = msgs.mapNotNull { it.attachmentName?.trim()?.takeIf(String::isNotBlank) }.distinct()
            val fullBodyLower = docTexts[conv.id].orEmpty()

            var score = 0f
            var reason = ""

            // 1. Direct phrase match bonuses
            if (titleLower.contains(cleanQuery)) {
                score += if (titleLower == cleanQuery) 4.2f else 3.2f
                reason = "Title match"
            }
            val matchedAttachment = attachments.firstOrNull { it.lowercase(Locale.US).contains(cleanQuery) }
            if (matchedAttachment != null) {
                score += 2.6f
                if (reason.isEmpty()) reason = "File: $matchedAttachment"
            }
            if (folderLower.contains(cleanQuery)) {
                score += 1.6f
                if (reason.isEmpty()) reason = "Folder: ${conv.folder}"
            }
            if (previewLower.contains(cleanQuery)) {
                score += 1.8f
                if (reason.isEmpty()) reason = "Message match"
            }

            // 2. Direct token + IDF weighted matches
            var matchedPrimaryCount = 0
            queryTokens.forEach { qt ->
                val idf = (ln((docCount + 1.0) / (tokenDf[qt] ?: 1)) + 1.0).toFloat()
                when {
                    titleLower.contains(qt) -> {
                        score += 1.45f * idf
                        matchedPrimaryCount++
                        if (reason.isEmpty()) reason = "Title keyword"
                    }
                    attachments.any { it.lowercase(Locale.US).contains(qt) } -> {
                        score += 1.3f * idf
                        matchedPrimaryCount++
                        if (reason.isEmpty()) {
                            val hitFile = attachments.first { it.lowercase(Locale.US).contains(qt) }
                            reason = "File: $hitFile"
                        }
                    }
                    fullBodyLower.contains(qt) -> {
                        score += 0.95f * idf
                        matchedPrimaryCount++
                        if (reason.isEmpty()) reason = "Message content"
                    }
                }
            }

            // 3. Semantic synonym expansion matches (so related concepts match even without exact words)
            var semanticHits = 0
            expandedTokens.filterNot { it in queryTokens }.forEach { syn ->
                if (titleLower.contains(syn)) {
                    score += 0.55f
                    semanticHits++
                } else if (fullBodyLower.contains(syn)) {
                    score += 0.35f
                    semanticHits++
                }
            }
            if (semanticHits > 0 && reason.isEmpty()) {
                reason = "Smart concept match"
            }

            // 4. Fuzzy character trigram Dice similarity against title + preview (catches typos!)
            if (queryTrigrams.isNotEmpty()) {
                val candidateText = "$titleLower $previewLower ${attachments.joinToString(" ").lowercase(Locale.US)}"
                val fuzzy = trigramDice(queryTrigrams, trigrams(candidateText))
                if (fuzzy >= 0.18f) {
                    score += fuzzy * 2.2f
                    if (reason.isEmpty()) reason = "Fuzzy similarity"
                }
            }

            if (score < 0.34f) {
                return@mapNotNull null
            }

            val maxTheoretical = (queryTokens.size * 2.1f + 3.2f).coerceAtLeast(3.5f)
            val pct = ((score / maxTheoretical) * 100f).roundToInt().coerceIn(25, 99)

            val excerpt = findBestExcerpt(
                queryTokens = queryTokens,
                rawQuery = cleanQuery,
                preview = conv.lastMessagePreview,
                messages = msgs
            )

            MatchedConversationResult(
                conversation = conv,
                score = score,
                matchPercent = pct,
                matchedExcerpt = excerpt,
                matchReason = reason.ifBlank { "Smart match" }
            )
        }.sortedWith(
            compareByDescending<MatchedConversationResult> { it.score }
                .thenByDescending { ConversationHistoryHelper.conversationTimestampMs(it.conversation) }
        )

        return scored
    }

    internal fun tokenize(text: String): List<String> =
        Regex("[\\p{L}\\p{N}_]+")
            .findAll(text.lowercase(Locale.US))
            .map { it.value }
            .filter { it.length >= 2 }
            .distinct()
            .toList()

    private fun expandTokens(tokens: List<String>): Set<String> {
        val out = linkedSetOf<String>()
        tokens.forEach { t ->
            out.add(t)
            CONCEPT_SYNONYMS[t]?.let { out.addAll(it) }
            CONCEPT_SYNONYMS.forEach { (key, related) ->
                if (t in related) {
                    out.add(key)
                    out.addAll(related)
                }
            }
        }
        return out
    }

    private fun trigrams(text: String): Set<String> {
        val padded = "  ${text.trim()}  "
        if (padded.length < 3) return emptySet()
        val set = hashSetOf<String>()
        for (i in 0..(padded.length - 3)) {
            val gram = padded.substring(i, i + 3)
            if (gram.isNotBlank()) set.add(gram)
        }
        return set
    }

    private fun trigramDice(a: Set<String>, b: Set<String>): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        var overlap = 0
        for (item in a) {
            if (item in b) overlap++
        }
        return (2f * overlap) / (a.size + b.size).toFloat()
    }

    private fun findBestExcerpt(
        queryTokens: List<String>,
        rawQuery: String,
        preview: String,
        messages: List<ChatMessage>
    ): String? {
        val candidates = messages.asReversed().map { it.content } + listOf(preview)
        for (body in candidates) {
            if (body.isBlank()) continue
            val lower = body.lowercase(Locale.US)
            var hitIdx = lower.indexOf(rawQuery)
            if (hitIdx < 0) {
                hitIdx = queryTokens.firstNotNullOfOrNull { token ->
                    val idx = lower.indexOf(token)
                    if (idx >= 0) idx else null
                } ?: -1
            }
            if (hitIdx >= 0) {
                val start = (hitIdx - 32).coerceAtLeast(0)
                val end = (hitIdx + 108).coerceAtMost(body.length)
                val snippet = body.substring(start, end)
                    .replace('\n', ' ')
                    .replace(Regex("\\s+"), " ")
                    .trim()
                val prefix = if (start > 0) "…" else ""
                val suffix = if (end < body.length) "…" else ""
                return "$prefix$snippet$suffix"
            }
        }
        return null
    }
}
