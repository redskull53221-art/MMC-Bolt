package com.example.ui.components

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.R
import com.example.domain.model.ChatMessage
import java.util.Locale
import java.util.UUID

object TtsTextSanitizer {
    private val FENCED_CODE_REGEX = Regex("```([a-zA-Z0-9_+-]*)\\s*[\\s\\S]*?```")
    private val INLINE_CODE_REGEX = Regex("`([^`]+)`")
    private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\(([^)]+)\\)")
    private val IMAGE_LINK_REGEX = Regex("!\\[([^\\]]*)]\\(([^)]+)\\)")
    private val HEADING_PREFIX_REGEX = Regex("(?m)^\\s{0,3}#{1,6}\\s+")
    private val BLOCKQUOTE_PREFIX_REGEX = Regex("(?m)^\\s*>+\\s?")
    private val HR_LINE_REGEX = Regex("(?m)^\\s*([-*_])(\\s*\\1){2,}\\s*$")
    private val UNORDERED_BULLET_REGEX = Regex("(?m)^\\s*[-*+]\\s+(?:\\[[ xX]]\\s+)?")
    private val TABLE_SEPARATOR_LINE_REGEX = Regex("(?m)^\\s*\\|?(?:\\s*:?-{3,}:?\\s*\\|)+\\s*:?-{3,}:?\\s*\\|?\\s*$")

    fun sanitizeMarkdownForSpeech(rawMarkdown: String): String {
        if (rawMarkdown.isBlank()) return ""

        var text = rawMarkdown.replace("\r\n", "\n")

        // Replace verbose fenced code blocks with a concise spoken cue.
        text = FENCED_CODE_REGEX.replace(text) { match ->
            val lang = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (lang.isNotEmpty()) {
                " $lang code snippet. "
            } else {
                " Code snippet. "
            }
        }

        // Remove markdown image syntax while keeping alt text if meaningful.
        text = IMAGE_LINK_REGEX.replace(text) { match ->
            match.groupValues.getOrNull(1)?.trim().orEmpty()
        }

        // Unwrap links [label](url) -> label.
        text = MARKDOWN_LINK_REGEX.replace(text) { match ->
            match.groupValues[1].trim()
        }

        // Unwrap inline code backticks.
        text = INLINE_CODE_REGEX.replace(text) { match ->
            match.groupValues[1]
        }

        // Strip markdown structural tokens cleanly.
        text = TABLE_SEPARATOR_LINE_REGEX.replace(text, "\n")
        text = HEADING_PREFIX_REGEX.replace(text, "")
        text = BLOCKQUOTE_PREFIX_REGEX.replace(text, "")
        text = HR_LINE_REGEX.replace(text, "\n")
        text = UNORDERED_BULLET_REGEX.replace(text, "")

        // Unwrap emphasis/strikethrough delimiters cleanly.
        text = text
            .replace("***", "")
            .replace("___", "")
            .replace("**", "")
            .replace("__", "")
            .replace("~~", "")
            .replace("*", "")
            .replace("|", ", ")

        // Normalize blank lines and excess whitespace.
        val cleanedLines = text.lines()
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() }

        return cleanedLines.joinToString("\n").trim()
    }

    fun chunkForSpeech(
        text: String,
        maxChunkLength: Int = 3500
    ): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()
        val limit = maxChunkLength.coerceAtLeast(200)
        if (clean.length <= limit) return listOf(clean)

        val chunks = mutableListOf<String>()
        var cursor = 0
        while (cursor < clean.length) {
            val remaining = clean.length - cursor
            if (remaining <= limit) {
                val tail = clean.substring(cursor).trim()
                if (tail.isNotEmpty()) chunks.add(tail)
                break
            }

            val windowEnd = cursor + limit
            val window = clean.substring(cursor, windowEnd)

            val breakOffset = findNaturalBreakOffset(window)
            val splitIndex = if (breakOffset > limit / 3) {
                cursor + breakOffset
            } else {
                windowEnd
            }

            val slice = clean.substring(cursor, splitIndex).trim()
            if (slice.isNotEmpty()) {
                chunks.add(slice)
            }
            cursor = splitIndex
            while (cursor < clean.length && clean[cursor].isWhitespace()) {
                cursor++
            }
        }
        return chunks
    }

    private fun findNaturalBreakOffset(window: String): Int {
        val newlineIdx = window.lastIndexOf('\n')
        if (newlineIdx > 0) return newlineIdx + 1

        val sentenceDelims = charArrayOf('.', '!', '?', '۔')
        var bestSentence = -1
        for (delim in sentenceDelims) {
            val idx = window.lastIndexOf(delim)
            if (idx > bestSentence) {
                bestSentence = idx + 1
            }
        }
        if (bestSentence > 0) return bestSentence

        val spaceIdx = window.lastIndexOf(' ')
        if (spaceIdx > 0) return spaceIdx + 1

        return window.length
    }
}

class SpeechSynthesisManager(
    private val context: Context,
    private val onErrorMessage: (String) -> Unit = {}
) {
    var activeMessageId by mutableStateOf<String?>(null)
        private set

    var isSpeaking by mutableStateOf(false)
        private set

    var isInitialized by mutableStateOf(false)
        private set

    private data class PendingSpeechRequest(
        val messageId: String,
        val rawMarkdown: String,
        val preferredLanguage: String,
        val speechRate: Float
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private var textToSpeech: TextToSpeech? = null
    private var isInitializing = false
    private var engineUnavailable = false
    private var pendingRequest: PendingSpeechRequest? = null
    private var activeSessionPrefix: String? = null
    private var activeSessionFinalUtteranceId: String? = null

    fun toggleSpeakMessage(
        messageId: String,
        rawMarkdown: String,
        preferredLanguage: String,
        speechRate: Float = 1.0f
    ) {
        if (activeMessageId == messageId && (isSpeaking || pendingRequest?.messageId == messageId)) {
            stop()
            return
        }
        speakMessage(
            messageId = messageId,
            rawMarkdown = rawMarkdown,
            preferredLanguage = preferredLanguage,
            speechRate = speechRate
        )
    }

    fun speakMessage(
        messageId: String,
        rawMarkdown: String,
        preferredLanguage: String,
        speechRate: Float = 1.0f
    ) {
        val spokenText = TtsTextSanitizer.sanitizeMarkdownForSpeech(rawMarkdown)
        if (spokenText.isBlank()) {
            onErrorMessage(context.getString(R.string.tts_empty_content))
            return
        }

        if (engineUnavailable) {
            onErrorMessage(context.getString(R.string.tts_unavailable))
            return
        }

        val tts = textToSpeech
        if (tts == null || !isInitialized) {
            pendingRequest = PendingSpeechRequest(
                messageId = messageId,
                rawMarkdown = spokenText,
                preferredLanguage = preferredLanguage,
                speechRate = speechRate
            )
            activeMessageId = messageId
            isSpeaking = true
            ensureInitialized()
            return
        }

        enqueueSpokenText(
            tts = tts,
            messageId = messageId,
            spokenText = spokenText,
            preferredLanguage = preferredLanguage,
            speechRate = speechRate
        )
    }

    fun stop() {
        pendingRequest = null
        activeSessionPrefix = null
        activeSessionFinalUtteranceId = null
        activeMessageId = null
        isSpeaking = false
        runCatching { textToSpeech?.stop() }
    }

    fun destroy() {
        pendingRequest = null
        activeSessionPrefix = null
        activeSessionFinalUtteranceId = null
        activeMessageId = null
        isSpeaking = false
        isInitialized = false
        isInitializing = false
        runCatching {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        }
        textToSpeech = null
    }

    private fun ensureInitialized() {
        if (isInitialized || isInitializing || engineUnavailable) return
        isInitializing = true
        runCatching {
            textToSpeech = TextToSpeech(context.applicationContext) { status ->
                mainHandler.post {
                    isInitializing = false
                    if (status == TextToSpeech.SUCCESS) {
                        val engine = textToSpeech ?: return@post
                        isInitialized = true
                        engine.setOnUtteranceProgressListener(utteranceListener)
                        val queued = pendingRequest
                        pendingRequest = null
                        if (queued != null) {
                            enqueueSpokenText(
                                tts = engine,
                                messageId = queued.messageId,
                                spokenText = queued.rawMarkdown,
                                preferredLanguage = queued.preferredLanguage,
                                speechRate = queued.speechRate
                            )
                        }
                    } else {
                        engineUnavailable = true
                        isInitialized = false
                        pendingRequest = null
                        activeMessageId = null
                        isSpeaking = false
                        onErrorMessage(context.getString(R.string.tts_unavailable))
                    }
                }
            }
        }.onFailure {
            isInitializing = false
            engineUnavailable = true
            pendingRequest = null
            activeMessageId = null
            isSpeaking = false
            onErrorMessage(context.getString(R.string.tts_unavailable))
        }
    }

    private fun enqueueSpokenText(
        tts: TextToSpeech,
        messageId: String,
        spokenText: String,
        preferredLanguage: String,
        speechRate: Float
    ) {
        val targetLocale = resolveTtsLocale(preferredLanguage)
        val langSupport = runCatching { tts.setLanguage(targetLocale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (langSupport == TextToSpeech.LANG_MISSING_DATA || langSupport == TextToSpeech.LANG_NOT_SUPPORTED) {
            runCatching { tts.setLanguage(Locale.getDefault()) }
        }
        runCatching { tts.setSpeechRate(speechRate.coerceIn(0.75f, 1.5f)) }

        val maxLen = runCatching { TextToSpeech.getMaxSpeechInputLength() }
            .getOrDefault(3500)
            .coerceIn(500, 3800)
        val chunks = TtsTextSanitizer.chunkForSpeech(spokenText, maxChunkLength = maxLen)
        if (chunks.isEmpty()) {
            stop()
            return
        }

        val sessionPrefix = "tts_${messageId}_${UUID.randomUUID().toString().take(8)}"
        val lastIndex = chunks.lastIndex
        val finalUtteranceId = "${sessionPrefix}_$lastIndex"
        activeSessionPrefix = sessionPrefix
        activeSessionFinalUtteranceId = finalUtteranceId
        activeMessageId = messageId
        isSpeaking = true

        var allQueued = true
        chunks.forEachIndexed { idx, chunk ->
            val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val utteranceId = "${sessionPrefix}_$idx"
            val result = tts.speak(chunk, queueMode, null, utteranceId)
            if (result == TextToSpeech.ERROR) {
                allQueued = false
            }
        }

        if (!allQueued) {
            activeSessionPrefix = null
            activeSessionFinalUtteranceId = null
            activeMessageId = null
            isSpeaking = false
            onErrorMessage("Unable to speak response with the current TTS engine.")
        }
    }

    private fun belongsToActiveSession(utteranceId: String?): Boolean {
        val prefix = activeSessionPrefix ?: return false
        return utteranceId == null || utteranceId.startsWith(prefix)
    }

    private val utteranceListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            mainHandler.post {
                if (activeMessageId != null && belongsToActiveSession(utteranceId)) {
                    isSpeaking = true
                }
            }
        }

        override fun onDone(utteranceId: String?) {
            mainHandler.post {
                if (utteranceId == null || utteranceId == activeSessionFinalUtteranceId) {
                    activeSessionPrefix = null
                    activeSessionFinalUtteranceId = null
                    activeMessageId = null
                    isSpeaking = false
                }
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            mainHandler.post {
                if (belongsToActiveSession(utteranceId)) {
                    activeSessionPrefix = null
                    activeSessionFinalUtteranceId = null
                    activeMessageId = null
                    isSpeaking = false
                }
            }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            mainHandler.post {
                if (belongsToActiveSession(utteranceId)) {
                    activeSessionPrefix = null
                    activeSessionFinalUtteranceId = null
                    activeMessageId = null
                    isSpeaking = false
                }
            }
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            mainHandler.post {
                if ((!interrupted && belongsToActiveSession(utteranceId)) || utteranceId == activeSessionFinalUtteranceId) {
                    activeSessionPrefix = null
                    activeSessionFinalUtteranceId = null
                    activeMessageId = null
                    isSpeaking = false
                }
            }
        }
    }

    companion object {
        fun resolveTtsLocale(preferredLanguage: String): Locale =
            when (preferredLanguage.lowercase(Locale.US)) {
                "ur" -> Locale.forLanguageTag("ur-PK")
                "en" -> Locale.US
                else -> Locale.getDefault()
            }
    }
}

class AutoReadAloudTracker {
    private val knownAssistantIds = mutableSetOf<String>()
    private var awaitGeneratedReply = false

    val isAwaitingReply: Boolean
        get() = awaitGeneratedReply

    fun onStateChanged(
        autoReadAloud: Boolean,
        isGenerating: Boolean,
        messages: List<ChatMessage>
    ): ChatMessage? {
        val assistantMessages = messages.filter { it.role == "assistant" }
        if (isGenerating) {
            if (!awaitGeneratedReply) {
                assistantMessages.forEach { knownAssistantIds.add(it.id) }
            }
            if (autoReadAloud) {
                awaitGeneratedReply = true
            }
            return null
        }

        if (!autoReadAloud) {
            awaitGeneratedReply = false
            assistantMessages.forEach { knownAssistantIds.add(it.id) }
            return null
        }

        if (!awaitGeneratedReply) {
            assistantMessages.forEach { knownAssistantIds.add(it.id) }
            return null
        }

        val latestAssistant = assistantMessages.lastOrNull()
        if (latestAssistant != null && latestAssistant.id !in knownAssistantIds) {
            assistantMessages.forEach { knownAssistantIds.add(it.id) }
            awaitGeneratedReply = false
            return if (TtsTextSanitizer.sanitizeMarkdownForSpeech(latestAssistant.content).isNotBlank()) {
                latestAssistant
            } else {
                null
            }
        }

        return null
    }

    fun expirePendingReply(messages: List<ChatMessage>) {
        if (!awaitGeneratedReply) return
        messages.filter { it.role == "assistant" }.forEach { knownAssistantIds.add(it.id) }
        awaitGeneratedReply = false
    }
}
