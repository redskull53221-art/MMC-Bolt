package com.example.ui.components

import com.example.domain.model.AssistantId
import com.example.domain.model.PromptLibraryCategory
import com.example.domain.model.ThemeMode
import java.util.Locale

sealed interface VoiceCommand {
    data object NewChat : VoiceCommand
    data class SwitchAssistant(val assistant: AssistantId) : VoiceCommand
    data class SetTheme(val themeMode: ThemeMode) : VoiceCommand
    data object OpenSettings : VoiceCommand
    data object OpenUsageDashboard : VoiceCommand
    data object OpenImageStudio : VoiceCommand
    data object OpenSidebar : VoiceCommand
    data class OpenPresetLibrary(val category: PromptLibraryCategory = PromptLibraryCategory.ALL) : VoiceCommand
    data class ToggleReadAloud(val enabled: Boolean) : VoiceCommand
    data object StartLiveVoice : VoiceCommand
    data class AskAssistantQuery(val assistant: AssistantId, val query: String) : VoiceCommand
    data object ClearInput : VoiceCommand
    data object SendExisting : VoiceCommand
}

object VoiceCommandParser {

    private val wakePrefixes = listOf(
        "hey mmc bolt ",
        "hey bolt ",
        "mmc bolt ",
        "voice command ",
        "command ",
        "bolt "
    )

    private val homeworkRoutePrefixes = listOf(
        "ask friday",
        "hey friday",
        "friday homework",
        "homework help",
        "homework tutor",
        "solve homework"
    )

    private val codingRoutePrefixes = listOf(
        "ask codder",
        "ask coder",
        "hey codder",
        "hey coder"
    )

    private val whitespaceRegex = Regex("\\s+")
    private val trailingPunctuationRegex = Regex("[.!?,;:…\"'\\s]+$")

    fun parse(spokenText: String, baseTextBeforeDictation: String = ""): VoiceCommand? {
        val rawClean = spokenText.trim().replace(whitespaceRegex, " ")
        val normalized = normalizeUtterance(spokenText)
        if (normalized.isEmpty()) return null

        val candidate = stripWakePrefix(normalized)
        val hasExistingDraft = baseTextBeforeDictation.isNotBlank()

        if (hasExistingDraft) {
            return when (candidate) {
                "clear", "clear input", "clear message", "clear text", "clear composer" ->
                    VoiceCommand.ClearInput
                "send", "send message", "send prompt", "send it" ->
                    VoiceCommand.SendExisting
                else -> null
            }
        }

        // Route explicit spoken homework or coding prefixes while preserving original casing/symbols in the query
        extractPrefixQuery(rawClean, homeworkRoutePrefixes)?.let { query ->
            return VoiceCommand.AskAssistantQuery(assistant = AssistantId.FRIDAY, query = query)
        }
        extractPrefixQuery(rawClean, codingRoutePrefixes)?.let { query ->
            return VoiceCommand.AskAssistantQuery(assistant = AssistantId.CODDER, query = query)
        }

        return when (candidate) {
            "new chat", "start new chat", "start a new chat", "create new chat", "fresh chat" ->
                VoiceCommand.NewChat

            "open settings", "show settings", "go to settings", "settings" ->
                VoiceCommand.OpenSettings

            "open usage", "show usage", "usage dashboard", "open usage dashboard",
            "bolt points", "show bolt points", "open bolt points" ->
                VoiceCommand.OpenUsageDashboard

            "open sidebar", "show sidebar", "open history", "show history",
            "chat history", "open folders" ->
                VoiceCommand.OpenSidebar

            "dark mode", "enable dark mode", "switch to dark mode", "turn on dark mode" ->
                VoiceCommand.SetTheme(ThemeMode.DARK)

            "light mode", "enable light mode", "switch to light mode", "turn on light mode" ->
                VoiceCommand.SetTheme(ThemeMode.LIGHT)

            "system theme", "system mode", "auto theme", "use system theme" ->
                VoiceCommand.SetTheme(ThemeMode.SYSTEM)

            "open image studio", "image studio", "open bigapple", "open big apple" ->
                VoiceCommand.OpenImageStudio

            "homework help", "open homework", "homework library", "homework templates",
            "open homework help", "study templates" ->
                VoiceCommand.OpenPresetLibrary(PromptLibraryCategory.HOMEWORK)

            "coding templates", "open coding templates", "code templates" ->
                VoiceCommand.OpenPresetLibrary(PromptLibraryCategory.CODING)

            "open templates", "open presets", "preset library", "prompt library" ->
                VoiceCommand.OpenPresetLibrary(PromptLibraryCategory.ALL)

            "read aloud on", "enable read aloud", "turn on read aloud", "auto read on", "speak replies" ->
                VoiceCommand.ToggleReadAloud(true)

            "read aloud off", "disable read aloud", "turn off read aloud", "auto read off", "stop reading", "mute replies" ->
                VoiceCommand.ToggleReadAloud(false)

            "live voice", "start live voice", "open live voice", "voice conversation" ->
                VoiceCommand.StartLiveVoice

            "switch to codder", "use codder", "open codder", "select codder",
            "switch to coder", "use coder", "open coder", "select coder" ->
                VoiceCommand.SwitchAssistant(AssistantId.CODDER)

            "switch to friday", "use friday", "open friday", "select friday", "homework mode" ->
                VoiceCommand.SwitchAssistant(AssistantId.FRIDAY)

            "switch to bigapple", "switch to big apple",
            "use bigapple", "use big apple",
            "select bigapple", "select big apple" ->
                VoiceCommand.SwitchAssistant(AssistantId.BIGAPPLE)

            "switch to mmc bolt", "switch to bolt",
            "use mmc bolt", "use bolt",
            "select mmc bolt", "select bolt" ->
                VoiceCommand.SwitchAssistant(AssistantId.MMC_BOLT)

            "clear input", "clear message", "clear text", "clear composer" ->
                VoiceCommand.ClearInput

            else -> null
        }
    }

    private fun extractPrefixQuery(rawClean: String, prefixes: List<String>): String? {
        val lower = rawClean.lowercase(Locale.US)
        val withoutWake = wakePrefixes.firstOrNull { lower.startsWith(it) }?.let { wake ->
            rawClean.substring(wake.length).trim()
        } ?: rawClean
        val candidateLower = withoutWake.lowercase(Locale.US)
        for (prefix in prefixes) {
            if (candidateLower.startsWith(prefix)) {
                val nextChar = candidateLower.getOrNull(prefix.length)
                if (nextChar == null || (!nextChar.isWhitespace() && nextChar != ':' && nextChar != ',' && nextChar != '-')) {
                    continue
                }
                val remainder = withoutWake.substring(prefix.length)
                    .trimStart(':', ',', '-', ' ')
                    .trim()
                if (remainder.isNotEmpty()) {
                    return remainder
                }
            }
        }
        return null
    }

    private fun normalizeUtterance(raw: String): String {
        return raw.trim()
            .lowercase(Locale.US)
            .replace(whitespaceRegex, " ")
            .replace(trailingPunctuationRegex, "")
            .trim()
    }

    private fun stripWakePrefix(normalized: String): String {
        for (prefix in wakePrefixes) {
            if (normalized.startsWith(prefix)) {
                val remainder = normalized.removePrefix(prefix).trim()
                if (remainder.isNotEmpty()) {
                    return remainder
                }
            }
        }
        return normalized
    }
}
