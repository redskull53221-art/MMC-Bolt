package com.example.data.share

object ShareLinkHelper {
    private const val PUBLIC_BASE_URL = "https://mmcbolt.app/share/"
    private val VALID_SHARE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

    fun buildPublicUrl(shareId: String): String {
        val clean = shareId.trim()
        require(VALID_SHARE_ID_REGEX.matches(clean)) { "Invalid share ID" }
        return "$PUBLIC_BASE_URL$clean"
    }

    fun extractShareId(rawInput: String?): String? {
        val trimmed = rawInput?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val withoutQuery = trimmed.substringBefore("?").substringBefore("#").trimEnd('/')
        val candidate = when {
            withoutQuery.contains("/share/") -> withoutQuery.substringAfterLast("/share/")
            withoutQuery.startsWith("mmcbolt://share/") -> withoutQuery.removePrefix("mmcbolt://share/")
            !withoutQuery.contains("://") && !withoutQuery.contains("/") -> withoutQuery
            else -> return null
        }
        return candidate.takeIf { VALID_SHARE_ID_REGEX.matches(it) }
    }
}
