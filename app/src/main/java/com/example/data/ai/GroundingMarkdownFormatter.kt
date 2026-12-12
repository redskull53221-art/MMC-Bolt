package com.example.data.ai

import com.example.domain.model.GroundingSource
import java.net.URI

object GroundingMarkdownFormatter {

    private val SOURCES_SECTION_REGEX = Regex("(?is)\\n+###\\s+Sources\\b.*$")
    private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]{1,140})]\\((https?://[^\\s)]+)\\)")

    fun appendSourcesIfNeeded(
        bodyMarkdown: String,
        sources: List<GroundingSource>
    ): String {
        val cleanBody = bodyMarkdown.trimEnd()
        if (cleanBody.isBlank()) return ""
        val validSources = deduplicateSources(sources)
        if (validSources.isEmpty()) return cleanBody
        if (SOURCES_SECTION_REGEX.containsMatchIn(cleanBody)) return cleanBody

        val sourcesBlock = buildString {
            append("\n\n### Sources\n")
            validSources.take(8).forEach { source ->
                val safeTitle = source.title
                    .replace("[", "")
                    .replace("]", "")
                    .replace("\n", " ")
                    .trim()
                    .ifBlank { source.domain.ifBlank { extractDomain(source.uri) } }
                    .ifBlank { "Web Source" }
                append("- [$safeTitle](${source.uri})\n")
            }
        }.trimEnd()

        return "$cleanBody$sourcesBlock"
    }

    fun extractSourcesFromMarkdown(markdown: String): List<GroundingSource> {
        if (markdown.isBlank()) return emptyList()
        val sourcesSection = SOURCES_SECTION_REGEX.find(markdown)?.value
        val targetText = sourcesSection ?: markdown
        val rawMatches = MARKDOWN_LINK_REGEX.findAll(targetText).mapNotNull { match ->
            val title = match.groupValues[1].trim()
            val url = match.groupValues[2].trim()
            if (url.startsWith("http://") || url.startsWith("https://")) {
                GroundingSource(
                    title = title,
                    uri = url,
                    domain = extractDomain(url)
                )
            } else {
                null
            }
        }.toList()
        return deduplicateSources(rawMatches)
    }

    fun stripSourcesFooter(markdown: String): String {
        if (markdown.isBlank()) return markdown
        return markdown.replace(SOURCES_SECTION_REGEX, "").trimEnd()
    }

    fun deduplicateSources(sources: List<GroundingSource>): List<GroundingSource> {
        val seen = linkedSetOf<String>()
        val result = mutableListOf<GroundingSource>()
        for (src in sources) {
            val cleanUri = src.uri.trim()
            if (!cleanUri.startsWith("http://") && !cleanUri.startsWith("https://")) continue
            if (seen.add(cleanUri)) {
                val domain = src.domain.trim().ifBlank { extractDomain(cleanUri) }
                val title = src.title.trim().ifBlank { domain.ifBlank { cleanUri } }
                result.add(
                    GroundingSource(
                        title = title.take(100),
                        uri = cleanUri,
                        domain = domain.take(64)
                    )
                )
            }
        }
        return result
    }

    fun extractDomain(uri: String): String {
        return runCatching {
            val host = URI(uri).host?.trim().orEmpty()
            host.removePrefix("www.")
        }.getOrDefault("")
    }
}
