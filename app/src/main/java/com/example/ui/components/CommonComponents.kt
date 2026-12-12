package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AssistantId
import com.example.domain.model.CodeArtifact
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.CodeComment
import com.example.ui.theme.CodeFunction
import com.example.ui.theme.CodeKeyword
import com.example.ui.theme.CodeString
import com.example.ui.theme.LocalMmcColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun MmcBoltLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    showBadgeBackground: Boolean = true
) {
    val palette = LocalMmcColors.current
    val shape = RoundedCornerShape(size * 0.24f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color.Black)
            .then(
                if (showBadgeBackground) {
                    Modifier.border(
                        width = 1.dp,
                        color = palette.border,
                        shape = shape
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.mmc_bolt_logo),
            contentDescription = "MMC BOLT logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun AssistantBadgeIcon(
    assistant: AssistantId,
    size: Dp = 18.dp,
    tint: Color = assistantAccentColor(assistant)
) {
    if (assistant == AssistantId.MMC_BOLT) {
        MmcBoltLogoMark(size = size, showBadgeBackground = false)
    } else {
        Icon(
            imageVector = assistantIcon(assistant),
            contentDescription = assistant.displayName,
            tint = tint,
            modifier = Modifier.size(size)
        )
    }
}

fun assistantIcon(id: AssistantId): ImageVector = when (id) {
    AssistantId.MMC_BOLT -> Icons.Rounded.Bolt
    AssistantId.FRIDAY -> Icons.Outlined.School
    AssistantId.CODDER -> Icons.Outlined.Code
    AssistantId.BIGAPPLE -> Icons.Outlined.Image
}

fun assistantAccentColor(id: AssistantId): Color = when (id) {
    AssistantId.MMC_BOLT -> AccentBlue
    AssistantId.FRIDAY -> AccentEmerald
    AssistantId.CODDER -> AccentPurple
    AssistantId.BIGAPPLE -> Color(0xFFEC4899)
}

object CodeArtifactParser {
    private val fenceRegex = Regex("```([a-zA-Z0-9_+-]*)\\s*\\n([\\s\\S]*?)```")

    fun extractArtifacts(markdown: String): List<CodeArtifact> {
        return fenceRegex.findAll(markdown).mapIndexed { idx, match ->
            val rawLang = match.groupValues[1].trim().ifBlank { "text" }
            val body = match.groupValues[2].trimEnd()
            val firstLine = body.lineSequence().firstOrNull()?.trim().orEmpty()
            val parsedName = extractFilenameHint(firstLine)
            val ext = extensionFor(rawLang)
            val filename = parsedName ?: "snippet_${idx + 1}.$ext"
            CodeArtifact(
                id = "${filename}_$idx",
                filename = filename,
                language = rawLang.lowercase(),
                code = body
            )
        }.toList()
    }

    private fun extractFilenameHint(firstLine: String): String? {
        val regex = Regex("filename:\\s*([a-zA-Z0-9._/-]+)")
        return regex.find(firstLine)?.groupValues?.getOrNull(1)
    }

    private fun extensionFor(lang: String): String = when (lang.lowercase()) {
        "html", "htm" -> "html"
        "css" -> "css"
        "js", "javascript" -> "js"
        "ts", "typescript" -> "ts"
        "tsx" -> "tsx"
        "jsx" -> "jsx"
        "kt", "kotlin" -> "kt"
        "py", "python" -> "py"
        "java" -> "java"
        "cpp", "c++" -> "cpp"
        "php" -> "php"
        "sql" -> "sql"
        "json" -> "json"
        else -> "txt"
    }
}

@Composable
fun CodeBlockCard(
    language: String,
    code: String,
    modifier: Modifier = Modifier,
    onOpenStudio: (() -> Unit)? = null
) {
    val palette = LocalMmcColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.codeBackground,
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.border)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.elevatedBg.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = language.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    fontFamily = MonoFontFamily
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onOpenStudio != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AccentPurple.copy(alpha = 0.16f),
                            modifier = Modifier.clickable { onOpenStudio() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = "Open in CODDER Studio",
                                    tint = AccentPurple,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Studio",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentPurple
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                clipboard.setText(AnnotatedString(code))
                                copied = true
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                            contentDescription = "Copy code",
                            tint = if (copied) AccentEmerald else palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (copied) "Copied" else "Copy",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (copied) AccentEmerald else palette.textSecondary
                        )
                    }
                }
            }

            SelectionContainer {
                Text(
                    text = highlightSyntax(code, palette.textPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                    fontFamily = MonoFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }
    }
}

fun highlightSyntax(code: String, defaultColor: Color): AnnotatedString {
    val keywords = setOf(
        "fun", "val", "var", "class", "interface", "object", "return", "if", "else", "for",
        "while", "when", "import", "package", "const", "let", "function", "async", "await",
        "export", "default", "def", "from", "public", "private", "static", "void", "SELECT",
        "FROM", "WHERE", "CREATE", "TABLE", "INSERT", "INTO", "VALUES", "true", "false", "null"
    )
    return buildAnnotatedString {
        val lines = code.lines()
        lines.forEachIndexed { lineIdx, line ->
            val trimmed = line.trimStart()
            if (trimmed.startsWith("//") || trimmed.startsWith("#") || trimmed.startsWith("<!--")) {
                withStyle(SpanStyle(color = CodeComment, fontStyle = FontStyle.Italic)) {
                    append(line)
                }
            } else {
                val tokenRegex = Regex("(\"[^\"]*\"|'[^']*'|\\b[A-Za-z_][A-Za-z0-9_]*\\b|\\s+|.)")
                tokenRegex.findAll(line).forEach { m ->
                    val token = m.value
                    when {
                        (token.startsWith("\"") && token.endsWith("\"")) ||
                            (token.startsWith("'") && token.endsWith("'")) -> {
                            withStyle(SpanStyle(color = CodeString)) { append(token) }
                        }
                        token in keywords -> {
                            withStyle(SpanStyle(color = CodeKeyword, fontWeight = FontWeight.SemiBold)) {
                                append(token)
                            }
                        }
                        token.firstOrNull()?.isUpperCase() == true -> {
                            withStyle(SpanStyle(color = CodeFunction)) { append(token) }
                        }
                        else -> {
                            withStyle(SpanStyle(color = defaultColor)) { append(token) }
                        }
                    }
                }
            }
            if (lineIdx < lines.lastIndex) append("\n")
        }
    }
}

@Composable
fun ModalStatusBanner(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            kotlinx.coroutines.delay(3_200L)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.elevatedBg,
            border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss notification",
                    tint = palette.textSecondary,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onDismiss)
                )
            }
        }
    }
}

fun calculateSampleSize(width: Int, height: Int, maxDimension: Int = 1536): Int {
    if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
    var inSampleSize = 1
    while (maxOf(width / inSampleSize, height / inSampleSize) > maxDimension) {
        inSampleSize *= 2
    }
    return inSampleSize
}

fun decodeSampledBitmapFromUri(context: Context, uri: Uri, maxDimension: Int = 1536): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    } ?: return null

    val sampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
    }
}
