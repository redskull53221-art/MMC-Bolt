package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import androidx.core.graphics.scale
import com.example.domain.model.AssistantId
import com.example.domain.model.BigAppleAspectRatio
import com.example.domain.model.BigAppleStyle
import com.example.domain.model.ChatMessage
import com.example.domain.model.DeepResearchProgress
import com.example.domain.model.DeepResearchStage
import com.example.domain.model.GroundingSource
import com.example.domain.model.PendingAttachment
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "AiService"
private const val DEFAULT_CHAT_MODEL = "gemini-4-hydrogen"
private const val CODDER_CHAT_MODEL = "gemini-4-argon"
private const val FALLBACK_CHAT_MODEL = "gemini-3.5-flash-lite"
private const val DEFAULT_IMAGE_MODEL = "gemini-nano-banana-2.1"
private const val FIRST_TOKEN_TIMEOUT_MS = 30_000L
private const val TOTAL_STREAM_TIMEOUT_MS = 90_000L
private const val FALLBACK_UNARY_TIMEOUT_MS = 25_000L

data class AiStreamUpdate(
    val text: String,
    val thoughtSummary: String = "",
    val groundingSources: List<GroundingSource> = emptyList(),
    val searchQueries: List<String> = emptyList()
)

class AiService {

    private val aiBackend by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    private val fastGenerationConfig by lazy {
        generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = ThinkingLevel.LOW
            }
        }
    }

    private val deepThinkingConfig by lazy {
        generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = ThinkingLevel.HIGH
                includeThoughts = true
            }
        }
    }

    private val fallbackLiteConfig by lazy {
        generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = ThinkingLevel.MINIMAL
            }
        }
    }

    private val defaultGeneralModel: GenerativeModel by lazy {
        aiBackend.generativeModel(
            modelName = DEFAULT_CHAT_MODEL,
            generationConfig = fastGenerationConfig,
            systemInstruction = content { text(AssistantPrompts.systemPromptFor(AssistantId.MMC_BOLT)) }
        )
    }

    private val defaultFridayModel: GenerativeModel by lazy {
        aiBackend.generativeModel(
            modelName = DEFAULT_CHAT_MODEL,
            generationConfig = fastGenerationConfig,
            systemInstruction = content { text(AssistantPrompts.systemPromptFor(AssistantId.FRIDAY)) }
        )
    }

    private val defaultCodderModel: GenerativeModel by lazy {
        aiBackend.generativeModel(
            modelName = DEFAULT_CHAT_MODEL,
            generationConfig = fastGenerationConfig,
            systemInstruction = content { text(AssistantPrompts.systemPromptFor(AssistantId.CODDER)) }
        )
    }

    private fun resolveChatModel(
        assistant: AssistantId,
        configuredModelId: String?,
        preferredLanguage: String,
        thinkingEnabled: Boolean,
        useGoogleSearch: Boolean
    ): GenerativeModel {
        val targetModel = configuredModelId?.takeIf { it.isNotBlank() }
        val shouldUseDefaults = targetModel == null &&
            preferredLanguage == "en" &&
            !thinkingEnabled &&
            !useGoogleSearch

        if (shouldUseDefaults) {
            return when (assistant) {
                AssistantId.MMC_BOLT -> defaultGeneralModel
                AssistantId.FRIDAY -> defaultFridayModel
                AssistantId.CODDER -> defaultCodderModel
                AssistantId.BIGAPPLE -> defaultGeneralModel
            }
        }

        val resolvedModelName = targetModel ?: when {
            assistant == AssistantId.CODDER && thinkingEnabled -> CODDER_CHAT_MODEL
            else -> DEFAULT_CHAT_MODEL
        }

        val tools = if (useGoogleSearch && assistant != AssistantId.BIGAPPLE) {
            listOf(Tool.googleSearch())
        } else {
            emptyList()
        }

        val searchInstruction = if (useGoogleSearch && assistant != AssistantId.BIGAPPLE) {
            "\nGoogle Search Grounding is active: Use live web search to verify current facts, statistics, release versions, and news, and integrate verifiable citations cleanly."
        } else {
            ""
        }

        val sysPrompt = AssistantPrompts.systemPromptFor(
            assistant = assistant,
            preferredLanguage = preferredLanguage,
            thinkingEnabled = thinkingEnabled
        ) + searchInstruction

        return aiBackend.generativeModel(
            modelName = resolvedModelName,
            generationConfig = if (thinkingEnabled) deepThinkingConfig else fastGenerationConfig,
            tools = tools,
            systemInstruction = content { text(sysPrompt) }
        )
    }

    private fun resolveFallbackModel(
        assistant: AssistantId,
        preferredLanguage: String,
        thinkingEnabled: Boolean,
        useGoogleSearch: Boolean
    ): GenerativeModel {
        val tools = if (useGoogleSearch && assistant != AssistantId.BIGAPPLE) {
            listOf(Tool.googleSearch())
        } else {
            emptyList()
        }

        return aiBackend.generativeModel(
            modelName = FALLBACK_CHAT_MODEL,
            generationConfig = if (thinkingEnabled) {
                generationConfig {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = ThinkingLevel.MEDIUM
                        includeThoughts = true
                    }
                }
            } else {
                fallbackLiteConfig
            },
            tools = tools,
            systemInstruction = content {
                text(
                    AssistantPrompts.systemPromptFor(
                        assistant = assistant,
                        preferredLanguage = preferredLanguage,
                        thinkingEnabled = thinkingEnabled
                    )
                )
            }
        )
    }

    private fun buildUserContent(
        userPrompt: String,
        attachments: List<PendingAttachment>
    ): Content {
        val extractedDocsContext = attachments
            .filter { it.type == "document" }
            .mapNotNull { att ->
                when {
                    !att.documentText.isNullOrBlank() -> {
                        val header = att.summaryLabel?.takeIf { it.isNotBlank() } ?: (att.mimeType ?: "document")
                        "Attached file (${att.name} • $header):\n${att.documentText.take(DocumentParser.MAX_EXTRACTED_CHARS)}"
                    }
                    att.mimeType == "application/pdf" && att.fileBytes != null -> {
                        "Attached PDF document: ${att.name} (${DocumentParser.formatFileSize(att.fileSizeBytes)}). Analyze all pages, tables, headings, and key facts carefully."
                    }
                    else -> null
                }
            }
            .joinToString("\n\n")

        val fullPrompt = buildString {
            if (extractedDocsContext.isNotBlank()) {
                append(extractedDocsContext)
                append("\n\n")
            }
            append(userPrompt)
        }

        return content("user") {
            attachments.mapNotNull { it.bitmap }.forEach { bmp ->
                image(downscaleBitmapIfNeeded(bmp))
            }
            attachments
                .filter { it.type == "document" && it.mimeType == "application/pdf" && it.fileBytes != null }
                .forEach { pdfAtt ->
                    pdfAtt.fileBytes?.let { bytes ->
                        inlineData(bytes, "application/pdf")
                    }
                }
            text(fullPrompt)
        }
    }

    fun streamAssistantReply(
        assistant: AssistantId,
        userPrompt: String,
        history: List<ChatMessage>,
        attachments: List<PendingAttachment>,
        configuredModelId: String? = null,
        preferredLanguage: String = "en",
        thinkingEnabled: Boolean = false,
        useGoogleSearch: Boolean = false
    ): Flow<AiStreamUpdate> = channelFlow {
        val model = resolveChatModel(
            assistant = assistant,
            configuredModelId = configuredModelId,
            preferredLanguage = preferredLanguage,
            thinkingEnabled = thinkingEnabled,
            useGoogleSearch = useGoogleSearch
        )

        val historyContents: List<Content> = sanitizeHistoryForChat(history)
            .map { (role, msgText) -> content(role) { text(msgText) } }

        val userContent = buildUserContent(userPrompt, attachments)

        val accumulatedText = StringBuilder()
        val accumulatedThoughts = StringBuilder()
        val accumulatedSources = mutableListOf<GroundingSource>()
        val accumulatedQueries = linkedSetOf<String>()
        var receivedAnyOutput = false
        val firstTokenTimedOut = AtomicBoolean(false)

        val responseFlow = if (historyContents.isEmpty()) {
            model.generateContentStream(userContent)
        } else {
            model.startChat(history = historyContents).sendMessageStream(userContent)
        }

        try {
            withTimeout(TOTAL_STREAM_TIMEOUT_MS) {
                coroutineScope {
                    val streamJob = launch {
                        responseFlow.collect { chunk ->
                            val thoughtPart = chunk.thoughtSummary.orEmpty()
                            val textPart = chunk.text.orEmpty()
                            collectGroundingMetadata(chunk, accumulatedSources, accumulatedQueries)
                            val dedupSources = GroundingMarkdownFormatter.deduplicateSources(accumulatedSources)

                            if (thoughtPart.isNotEmpty() || textPart.isNotEmpty() || dedupSources.isNotEmpty()) {
                                receivedAnyOutput = true
                                if (thoughtPart.isNotEmpty()) {
                                    accumulatedThoughts.append(thoughtPart)
                                }
                                if (textPart.isNotEmpty()) {
                                    accumulatedText.append(textPart)
                                }
                                send(
                                    AiStreamUpdate(
                                        text = accumulatedText.toString(),
                                        thoughtSummary = accumulatedThoughts.toString(),
                                        groundingSources = dedupSources,
                                        searchQueries = accumulatedQueries.toList()
                                    )
                                )
                            }
                        }
                    }

                    val firstTokenTimeoutMs = when {
                        thinkingEnabled || useGoogleSearch -> 45_000L
                        else -> FIRST_TOKEN_TIMEOUT_MS
                    }
                    val watchdogJob = launch {
                        delay(firstTokenTimeoutMs)
                        if (!receivedAnyOutput && streamJob.isActive) {
                            firstTokenTimedOut.set(true)
                            streamJob.cancel(
                                CancellationException("No response chunk arrived within ${firstTokenTimeoutMs / 1000}s")
                            )
                        }
                    }

                    try {
                        streamJob.join()
                    } finally {
                        watchdogJob.cancel()
                    }
                }
            }
        } catch (timeout: TimeoutCancellationException) {
            if (accumulatedText.isNotBlank()) {
                Log.w(TAG, "Stream hit total timeout after partial output; returning collected text.")
                val dedupSources = GroundingMarkdownFormatter.deduplicateSources(accumulatedSources)
                send(
                    AiStreamUpdate(
                        text = GroundingMarkdownFormatter.appendSourcesIfNeeded(
                            accumulatedText.toString(),
                            dedupSources
                        ),
                        thoughtSummary = accumulatedThoughts.toString(),
                        groundingSources = dedupSources,
                        searchQueries = accumulatedQueries.toList()
                    )
                )
                return@channelFlow
            }
            Log.w(TAG, "Primary stream timed out before generating text; trying fast fallback", timeout)
            firstTokenTimedOut.set(true)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (accumulatedText.isNotBlank()) {
                Log.w(TAG, "Primary stream failed after partial output; returning collected text.", error)
                val dedupSources = GroundingMarkdownFormatter.deduplicateSources(accumulatedSources)
                send(
                    AiStreamUpdate(
                        text = GroundingMarkdownFormatter.appendSourcesIfNeeded(
                            accumulatedText.toString(),
                            dedupSources
                        ),
                        thoughtSummary = accumulatedThoughts.toString(),
                        groundingSources = dedupSources,
                        searchQueries = accumulatedQueries.toList()
                    )
                )
                return@channelFlow
            }
            Log.w(TAG, "Primary stream failed before generating text; trying fast fallback", error)
            firstTokenTimedOut.set(true)
        }

        if (accumulatedText.isNotBlank()) {
            val dedupSources = GroundingMarkdownFormatter.deduplicateSources(accumulatedSources)
            if (dedupSources.isNotEmpty()) {
                val withSources = GroundingMarkdownFormatter.appendSourcesIfNeeded(
                    accumulatedText.toString(),
                    dedupSources
                )
                send(
                    AiStreamUpdate(
                        text = withSources,
                        thoughtSummary = accumulatedThoughts.toString(),
                        groundingSources = dedupSources,
                        searchQueries = accumulatedQueries.toList()
                    )
                )
            }
            return@channelFlow
        }

        // If primary stream stalled or errored before output, rescue with unary fallback.
        if (firstTokenTimedOut.get() || accumulatedText.isBlank()) {
            Log.w(TAG, "Executing unary fallback with $FALLBACK_CHAT_MODEL")
            val fallbackModel = resolveFallbackModel(
                assistant = assistant,
                preferredLanguage = preferredLanguage,
                thinkingEnabled = thinkingEnabled,
                useGoogleSearch = useGoogleSearch
            )
            val fallbackResponse = withTimeout(FALLBACK_UNARY_TIMEOUT_MS) {
                if (historyContents.isEmpty()) {
                    fallbackModel.generateContent(userContent)
                } else {
                    fallbackModel.startChat(history = historyContents).sendMessage(userContent)
                }
            }
            collectGroundingMetadata(fallbackResponse, accumulatedSources, accumulatedQueries)
            val dedupSources = GroundingMarkdownFormatter.deduplicateSources(accumulatedSources)
            val fallbackText = fallbackResponse.text.orEmpty()
            val fallbackThought = fallbackResponse.thoughtSummary.orEmpty()
            if (fallbackThought.isNotBlank() && accumulatedThoughts.isBlank()) {
                accumulatedThoughts.append(fallbackThought)
            }
            if (fallbackText.isNotBlank()) {
                send(
                    AiStreamUpdate(
                        text = GroundingMarkdownFormatter.appendSourcesIfNeeded(fallbackText, dedupSources),
                        thoughtSummary = accumulatedThoughts.toString(),
                        groundingSources = dedupSources,
                        searchQueries = accumulatedQueries.toList()
                    )
                )
                return@channelFlow
            }
        }

        throw IllegalStateException("The assistant returned an empty response. Please try again.")
    }.catch { error ->
        when (error) {
            is TimeoutCancellationException -> {
                Log.e(TAG, "Assistant stream timed out", error)
                throw IllegalStateException("Response timed out. Please check your internet connection and try again.")
            }
            is CancellationException -> throw error
            else -> {
                Log.e(TAG, "Assistant generation failed", error)
                throw IllegalStateException(formatFriendlyError(error), error)
            }
        }
    }.flowOn(Dispatchers.IO)

    fun streamDeepResearch(
        topic: String,
        assistant: AssistantId,
        attachments: List<PendingAttachment>,
        preferredLanguage: String = "en"
    ): Flow<DeepResearchProgress> = flow {
        val cleanTopic = topic.trim()
        emit(DeepResearchProgress(stage = DeepResearchStage.PLANNING))

        val plannedQueries = planResearchQueries(cleanTopic, preferredLanguage)
        emit(
            DeepResearchProgress(
                stage = DeepResearchStage.SEARCHING,
                queries = plannedQueries
            )
        )

        val discoveredSources = mutableListOf<GroundingSource>()
        val executedQueries = linkedSetOf<String>().apply { addAll(plannedQueries) }

        val searchFindings = runGroundedResearchPass(
            topic = cleanTopic,
            plannedQueries = plannedQueries,
            preferredLanguage = preferredLanguage,
            discoveredSources = discoveredSources,
            executedQueries = executedQueries
        )

        val dedupSources = GroundingMarkdownFormatter.deduplicateSources(discoveredSources)
        emit(
            DeepResearchProgress(
                stage = DeepResearchStage.SYNTHESIZING,
                queries = executedQueries.toList(),
                sources = dedupSources
            )
        )

        val synthesisModel = aiBackend.generativeModel(
            modelName = DEFAULT_CHAT_MODEL,
            generationConfig = deepThinkingConfig,
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content {
                text(
                    AssistantPrompts.systemPromptFor(
                        assistant = if (assistant == AssistantId.BIGAPPLE) AssistantId.MMC_BOLT else assistant,
                        preferredLanguage = preferredLanguage,
                        thinkingEnabled = true
                    ) + "\nYou are producing a thorough Deep Research Report with clear Markdown sections (Executive Summary, Detailed Findings, Key Comparisons/Table if relevant, Risks & Caveats, Actionable Takeaways) grounded in verifiable web sources."
                )
            }
        )

        val sourceListForPrompt = if (dedupSources.isNotEmpty()) {
            dedupSources.take(10).joinToString("\n") { "- ${it.title} (${it.uri})" }
        } else {
            "Use Google Search grounding tools to gather and cite primary web sources."
        }

        val synthesisPrompt = buildString {
            append("Research Topic:\n$cleanTopic\n\n")
            if (searchFindings.isNotBlank()) {
                append("Preliminary Grounded Web Notes:\n$searchFindings\n\n")
            }
            append("Verified Web Sources Discovered:\n$sourceListForPrompt\n\n")
            append("Write a comprehensive, accurate, cleanly structured Markdown Deep Research Report with inline citations [Title](url) where relevant.")
        }

        val synthesisContent = buildUserContent(synthesisPrompt, attachments)
        val reportBuffer = StringBuilder()

        try {
            withTimeout(95_000L) {
                synthesisModel.generateContentStream(synthesisContent).collect { chunk ->
                    collectGroundingMetadata(chunk, discoveredSources, executedQueries)
                    val delta = chunk.text.orEmpty()
                    if (delta.isNotEmpty()) {
                        reportBuffer.append(delta)
                        val latestSources = GroundingMarkdownFormatter.deduplicateSources(discoveredSources)
                        emit(
                            DeepResearchProgress(
                                stage = DeepResearchStage.SYNTHESIZING,
                                queries = executedQueries.toList(),
                                sources = latestSources,
                                draftReport = reportBuffer.toString()
                            )
                        )
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: Exception) {
            Log.w(TAG, "Deep research synthesis stream hit fallback condition", err)
            if (reportBuffer.isBlank()) {
                val fallbackModel = aiBackend.generativeModel(
                    modelName = FALLBACK_CHAT_MODEL,
                    generationConfig = fallbackLiteConfig,
                    tools = listOf(Tool.googleSearch())
                )
                val rescue = withTimeout(30_000L) { fallbackModel.generateContent(synthesisContent) }
                collectGroundingMetadata(rescue, discoveredSources, executedQueries)
                reportBuffer.append(rescue.text.orEmpty().ifBlank { searchFindings })
            }
        }

        val finalSources = GroundingMarkdownFormatter.deduplicateSources(discoveredSources)
        val finalReport = GroundingMarkdownFormatter.appendSourcesIfNeeded(
            bodyMarkdown = reportBuffer.toString().ifBlank { searchFindings },
            sources = finalSources
        )
        if (finalReport.isBlank()) {
            throw IllegalStateException("Deep Research could not compile findings. Please refine your query.")
        }

        emit(
            DeepResearchProgress(
                stage = DeepResearchStage.COMPLETE,
                queries = executedQueries.toList(),
                sources = finalSources,
                draftReport = finalReport
            )
        )
    }.catch { error ->
        when (error) {
            is CancellationException -> throw error
            else -> throw IllegalStateException(formatFriendlyError(error), error)
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun planResearchQueries(
        topic: String,
        preferredLanguage: String
    ): List<String> {
        val fallbackQueries = listOf(
            topic.take(90),
            "${topic.take(70)} latest facts statistics analysis",
            "${topic.take(70)} comparison benefits limitations"
        )
        return try {
            val planner = aiBackend.generativeModel(
                modelName = FALLBACK_CHAT_MODEL,
                generationConfig = fallbackLiteConfig
            )
            val langInstruction = if (preferredLanguage == "ur") " Prefer English or Urdu search keywords as appropriate." else ""
            val response = withTimeout(10_000L) {
                planner.generateContent(
                    "Break this research request into 3 concise Google search queries (one per line, no numbering or commentary): $topic$langInstruction"
                )
            }
            val parsed = response.text.orEmpty()
                .lineSequence()
                .map { it.trim().removePrefix("-").removePrefix("*").replace(Regex("^\\d+[.)]\\s*"), "").trim() }
                .filter { it.length >= 4 }
                .distinct()
                .take(3)
                .toList()
            parsed.ifEmpty { fallbackQueries }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            fallbackQueries
        }
    }

    private suspend fun runGroundedResearchPass(
        topic: String,
        plannedQueries: List<String>,
        preferredLanguage: String,
        discoveredSources: MutableList<GroundingSource>,
        executedQueries: MutableSet<String>
    ): String {
        val searchPrompt = buildString {
            append("Gather factual, up-to-date evidence using Google Search for the topic: \"$topic\".\n")
            append("Investigate these angles:\n")
            plannedQueries.forEach { q -> append("- $q\n") }
            if (preferredLanguage == "ur") {
                append("Summarize findings accurately.")
            }
            append("\nProvide dense bulleted research notes with dates, metrics, and comparisons.")
        }

        return try {
            val searchModel = aiBackend.generativeModel(
                modelName = DEFAULT_CHAT_MODEL,
                generationConfig = fastGenerationConfig,
                tools = listOf(Tool.googleSearch())
            )
            val response = withTimeout(25_000L) {
                searchModel.generateContent(searchPrompt)
            }
            collectGroundingMetadata(response, discoveredSources, executedQueries)
            response.text.orEmpty()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: Exception) {
            Log.w(TAG, "Primary research pass fell back to $FALLBACK_CHAT_MODEL", err)
            try {
                val fallback = aiBackend.generativeModel(
                    modelName = FALLBACK_CHAT_MODEL,
                    generationConfig = fallbackLiteConfig,
                    tools = listOf(Tool.googleSearch())
                )
                val rescue = withTimeout(20_000L) { fallback.generateContent(searchPrompt) }
                collectGroundingMetadata(rescue, discoveredSources, executedQueries)
                rescue.text.orEmpty()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ""
            }
        }
    }

    private fun collectGroundingMetadata(
        response: GenerateContentResponse,
        sourcesOut: MutableList<GroundingSource>,
        queriesOut: MutableSet<String>
    ) {
        val metadata = response.candidates.firstOrNull()?.groundingMetadata ?: return
        metadata.webSearchQueries.forEach { q ->
            if (q.isNotBlank()) queriesOut.add(q.trim())
        }
        metadata.groundingChunks.forEach { chunk ->
            val web = chunk.web ?: return@forEach
            val uri = web.uri?.trim().orEmpty()
            if (uri.startsWith("http://") || uri.startsWith("https://")) {
                val domain = web.domain?.takeIf { it.isNotBlank() }
                    ?: GroundingMarkdownFormatter.extractDomain(uri)
                val title = web.title?.takeIf { it.isNotBlank() }
                    ?: domain.ifBlank { uri }
                sourcesOut.add(
                    GroundingSource(
                        title = title,
                        uri = uri,
                        domain = domain
                    )
                )
            }
        }
    }

    suspend fun generateOrEditImage(
        prompt: String,
        style: BigAppleStyle,
        aspectRatio: BigAppleAspectRatio,
        referenceBitmap: Bitmap? = null,
        configuredImageModelId: String? = null
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val mappedRatio = when (aspectRatio) {
                BigAppleAspectRatio.SQUARE_1_1 -> AspectRatio.SQUARE_1x1
                BigAppleAspectRatio.LANDSCAPE_16_9 -> AspectRatio.LANDSCAPE_16x9
                BigAppleAspectRatio.PORTRAIT_9_16 -> AspectRatio.PORTRAIT_9x16
                BigAppleAspectRatio.CLASSIC_4_3 -> AspectRatio.LANDSCAPE_4x3
                BigAppleAspectRatio.PORTRAIT_3_4 -> AspectRatio.PORTRAIT_3x4
            }

            val config = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(mappedRatio)
                    .build()
            }

            val modelName = configuredImageModelId?.takeIf { it.isNotBlank() }
                ?: DEFAULT_IMAGE_MODEL

            val imageModel = aiBackend.generativeModel(
                modelName = modelName,
                generationConfig = config
            )

            val styledPrompt = "${prompt.trim()}. Style direction: ${style.promptDirective}."

            val bitmap = withTimeout(60_000L) {
                val response = if (referenceBitmap != null) {
                    imageModel.generateContent(
                        content {
                            image(downscaleBitmapIfNeeded(referenceBitmap))
                            text(styledPrompt)
                        }
                    )
                } else {
                    imageModel.generateContent(styledPrompt)
                }
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                    ?.image
            }

            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(IllegalStateException("BIGAPPLE could not synthesize an image for this prompt."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "BIGAPPLE image generation timed out", e)
            Result.failure(IllegalStateException("Image generation timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "BIGAPPLE image generation failed", e)
            Result.failure(IllegalStateException(formatFriendlyError(e), e))
        }
    }

    suspend fun transcribeSpeechAudio(
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        preferredLanguage: String = "en"
    ): Result<String> = withContext(Dispatchers.IO) {
        if (audioBytes.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("No audio was recorded."))
        }
        if (audioBytes.size > MAX_AUDIO_TRANSCRIPTION_BYTES) {
            return@withContext Result.failure(
                IllegalStateException("Recorded audio clip is too long. Please keep voice notes concise.")
            )
        }

        val languageHint = when (preferredLanguage.lowercase()) {
            "ur" -> "Urdu or English (transcribe in the spoken script naturally, keeping English technical or math terms intact)"
            else -> "English (US)"
        }
        val transcriptionPrompt = buildString {
            append("Transcribe the spoken audio accurately verbatim for an AI chat or homework query.\n")
            append("Preferred language hint: $languageHint.\n")
            append("Formatting rules:\n")
            append("- Format spoken math expressions cleanly (e.g., x^2 + 5x - 6 = 0, fractions like 3/4, sin(x), H2O, CO2, degrees).\n")
            append("- Preserve programming identifiers, SQL keywords, and technical terms accurately.\n")
            append("- Output ONLY the transcribed text with natural capitalization and punctuation.\n")
            append("- Do not add explanations, labels, speaker prefixes, or surrounding quotation marks.\n")
            append("- If no speech is audible, return an empty string.")
        }

        val audioContent = content("user") {
            inlineData(audioBytes, mimeType)
            text(transcriptionPrompt)
        }

        try {
            val fastSttModel = aiBackend.generativeModel(
                modelName = FALLBACK_CHAT_MODEL,
                generationConfig = fallbackLiteConfig
            )
            val response = withTimeout(18_000L) {
                fastSttModel.generateContent(audioContent)
            }
            Result.success(cleanTranscriptResponse(response.text.orEmpty()))
        } catch (cancelled: CancellationException) {
            if (cancelled is TimeoutCancellationException) {
                Log.w(TAG, "Fast STT model timed out; retrying with $DEFAULT_CHAT_MODEL", cancelled)
                tryFallbackAudioTranscription(audioContent)
            } else {
                throw cancelled
            }
        } catch (err: Exception) {
            if (isTransientAiFailure(err)) {
                Log.w(TAG, "Fast STT model failed transiently; retrying with $DEFAULT_CHAT_MODEL", err)
                tryFallbackAudioTranscription(audioContent)
            } else {
                Log.e(TAG, "Audio transcription rejected with non-transient error", err)
                Result.failure(IllegalStateException(formatFriendlyError(err), err))
            }
        }
    }

    private suspend fun tryFallbackAudioTranscription(audioContent: Content): Result<String> {
        return try {
            val primaryFallbackModel = aiBackend.generativeModel(
                modelName = DEFAULT_CHAT_MODEL,
                generationConfig = fastGenerationConfig
            )
            val response = withTimeout(22_000L) {
                primaryFallbackModel.generateContent(audioContent)
            }
            Result.success(cleanTranscriptResponse(response.text.orEmpty()))
        } catch (cancelled: CancellationException) {
            if (cancelled is TimeoutCancellationException) {
                Log.e(TAG, "Fallback audio transcription timed out", cancelled)
                Result.failure(IllegalStateException("Voice transcription timed out. Please try again."))
            } else {
                throw cancelled
            }
        } catch (err: Exception) {
            Log.e(TAG, "Audio transcription failed", err)
            Result.failure(IllegalStateException(formatFriendlyError(err), err))
        }
    }

    companion object {
        const val MAX_AUDIO_TRANSCRIPTION_BYTES = 18 * 1024 * 1024

        private val EMPTY_TRANSCRIPT_MARKERS = setOf(
            "[silence]",
            "(silence)",
            "[no speech]",
            "(no speech)",
            "[inaudible]",
            "(inaudible)",
            "[no audio]",
            "(no audio)",
            "silence"
        )

        fun isTransientAiFailure(error: Throwable): Boolean {
            if (error is TimeoutCancellationException) return true
            val msg = error.localizedMessage?.lowercase().orEmpty()
            val nonTransientMarkers = listOf(
                "403",
                "400",
                "401",
                "app check",
                "permission denied",
                "api key",
                "quota exceeded",
                "billing"
            )
            return nonTransientMarkers.none { msg.contains(it) }
        }

        fun cleanTranscriptResponse(rawText: String): String {
            var cleaned = rawText
                .replace("\r\n", "\n")
                .trim()
            if (cleaned.startsWith("```") && cleaned.endsWith("```") && cleaned.length >= 6) {
                cleaned = cleaned.removePrefix("```").removeSuffix("```").trim()
            }
            if ((cleaned.startsWith("\"") && cleaned.endsWith("\"")) ||
                (cleaned.startsWith("'") && cleaned.endsWith("'"))
            ) {
                if (cleaned.length >= 2) {
                    cleaned = cleaned.substring(1, cleaned.length - 1).trim()
                }
            }
            cleaned = cleaned.replace(Regex("\\s+"), " ").trim()
            return if (cleaned.lowercase() in EMPTY_TRANSCRIPT_MARKERS) "" else cleaned
        }

        fun formatFriendlyError(error: Throwable): String {
            val raw = error.localizedMessage?.trim().orEmpty()
            return when {
                raw.isBlank() -> "AI request could not be completed. Please check your connection and try again."
                raw.contains("App Check", ignoreCase = true) || raw.contains("403") ->
                    "App verification check failed ($raw). Please restart the app or check your network."
                else -> raw
            }
        }

        fun sanitizeHistoryForChat(
            history: List<ChatMessage>,
            maxMessages: Int = 14
        ): List<Pair<String, String>> {
            val filtered = history
                .filter { it.content.isNotBlank() }
                .takeLast(maxMessages)

            val coalesced = mutableListOf<Pair<String, String>>()
            for (msg in filtered) {
                val role = if (msg.role == "user") "user" else "model"
                val text = msg.content.trim()
                if (text.isEmpty()) continue
                if (coalesced.isEmpty()) {
                    if (role == "user") {
                        coalesced.add(role to text)
                    }
                } else if (coalesced.last().first == role) {
                    val prev = coalesced.removeAt(coalesced.lastIndex)
                    coalesced.add(role to "${prev.second}\n\n$text")
                } else {
                    coalesced.add(role to text)
                }
            }

            // Gemini startChat history must end with a "model" turn before sendMessageStream(userContent).
            if (coalesced.isNotEmpty() && coalesced.last().first == "user") {
                coalesced.removeAt(coalesced.lastIndex)
            }
            return coalesced
        }

        fun downscaleBitmapIfNeeded(bitmap: Bitmap, maxDimension: Int = 1536): Bitmap {
            if (bitmap.isRecycled) return bitmap
            val width = bitmap.width
            val height = bitmap.height
            if (width <= 0 || height <= 0) return bitmap
            val largest = maxOf(width, height)
            if (largest <= maxDimension) return bitmap
            val scale = maxDimension.toFloat() / largest.toFloat()
            val targetW = (width * scale).toInt().coerceAtLeast(1)
            val targetH = (height * scale).toInt().coerceAtLeast(1)
            return bitmap.scale(targetW, targetH)
        }
    }
}
