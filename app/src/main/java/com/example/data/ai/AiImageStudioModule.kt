package com.example.data.ai

import android.graphics.Bitmap
import com.example.domain.model.AssistantId
import com.example.domain.model.BigAppleAspectRatio
import com.example.domain.model.BigAppleStyle

data class ChatImageCommand(
    val prompt: String,
    val style: BigAppleStyle = BigAppleStyle.REALISTIC,
    val aspectRatio: BigAppleAspectRatio = BigAppleAspectRatio.SQUARE_1_1,
    val viaSlashCommand: Boolean = false
)

object AiImageStudioCommandParser {
    private val SLASH_COMMAND_REGEX = Regex(
        pattern = "^/(image|imagine|img|draw|studio|generate-image)\\b[:\\s]*(.*)$",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val ASPECT_TOKENS = mapOf(
        "--1:1" to BigAppleAspectRatio.SQUARE_1_1,
        "--square" to BigAppleAspectRatio.SQUARE_1_1,
        "--16:9" to BigAppleAspectRatio.LANDSCAPE_16_9,
        "--wide" to BigAppleAspectRatio.LANDSCAPE_16_9,
        "--landscape" to BigAppleAspectRatio.LANDSCAPE_16_9,
        "--9:16" to BigAppleAspectRatio.PORTRAIT_9_16,
        "--tall" to BigAppleAspectRatio.PORTRAIT_9_16,
        "--portrait" to BigAppleAspectRatio.PORTRAIT_9_16,
        "--4:3" to BigAppleAspectRatio.CLASSIC_4_3,
        "--3:4" to BigAppleAspectRatio.PORTRAIT_3_4
    )

    private val STYLE_TOKENS = mapOf(
        "--realistic" to BigAppleStyle.REALISTIC,
        "--photo" to BigAppleStyle.REALISTIC,
        "--anime" to BigAppleStyle.ANIME,
        "--3d" to BigAppleStyle.THREE_D,
        "--logo" to BigAppleStyle.LOGO,
        "--poster" to BigAppleStyle.POSTER,
        "--thumbnail" to BigAppleStyle.THUMBNAIL,
        "--product" to BigAppleStyle.PRODUCT
    )

    fun extractChatImageCommand(rawInput: String, activeAssistant: AssistantId): ChatImageCommand? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val slashMatch = SLASH_COMMAND_REGEX.matchEntire(trimmed)
        if (slashMatch != null) {
            val body = slashMatch.groupValues[2].trim()
            if (body.isEmpty()) return null
            return parseFlagsAndPrompt(body, viaSlashCommand = true)
        }

        if (activeAssistant == AssistantId.BIGAPPLE) {
            return parseFlagsAndPrompt(trimmed, viaSlashCommand = false)
        }

        return null
    }

    fun isIncompleteSlashImagePrefix(rawInput: String): Boolean {
        val trimmed = rawInput.trim()
        return SLASH_COMMAND_REGEX.matchEntire(trimmed)?.groupValues?.getOrNull(2)?.isBlank() == true
    }

    fun parseFlagsAndPrompt(
        rawBody: String,
        viaSlashCommand: Boolean = false
    ): ChatImageCommand? {
        var working = rawBody.trim()
        if (working.isEmpty()) return null

        var style = BigAppleStyle.REALISTIC
        var aspectRatio = BigAppleAspectRatio.SQUARE_1_1

        ASPECT_TOKENS.forEach { (token, ratio) ->
            val regex = Regex("(^|\\s)${Regex.escape(token)}(?=\\s|$)", RegexOption.IGNORE_CASE)
            if (regex.containsMatchIn(working)) {
                aspectRatio = ratio
                working = working.replace(regex, " ").trim()
            }
        }

        STYLE_TOKENS.forEach { (token, stylePreset) ->
            val regex = Regex("(^|\\s)${Regex.escape(token)}(?=\\s|$)", RegexOption.IGNORE_CASE)
            if (regex.containsMatchIn(working)) {
                style = stylePreset
                working = working.replace(regex, " ").trim()
            }
        }

        val cleanPrompt = working.replace(Regex("\\s+"), " ").trim()
        if (cleanPrompt.isEmpty()) return null

        return ChatImageCommand(
            prompt = cleanPrompt,
            style = style,
            aspectRatio = aspectRatio,
            viaSlashCommand = viaSlashCommand
        )
    }

    fun formatAssistantImageCaption(
        prompt: String,
        styleLabel: String,
        aspectRatioLabel: String,
        isEdited: Boolean = false
    ): String {
        val verb = if (isEdited) "Edited" else "Generated"
        return "$verb **$styleLabel** ($aspectRatioLabel) artwork for: \"${prompt.trim()}\""
    }
}

class AiImageStudioEngine(
    private val aiService: AiService
) {
    suspend fun synthesizeImage(
        prompt: String,
        style: BigAppleStyle,
        aspectRatio: BigAppleAspectRatio,
        referenceBitmap: Bitmap? = null,
        configuredImageModelId: String? = null
    ): Result<Bitmap> = aiService.generateOrEditImage(
        prompt = prompt,
        style = style,
        aspectRatio = aspectRatio,
        referenceBitmap = referenceBitmap,
        configuredImageModelId = configuredImageModelId
    )
}
