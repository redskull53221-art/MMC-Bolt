package com.example.data.export

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.withTranslation
import com.example.domain.model.AssistantId
import com.example.domain.model.ChatMessage
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ChatExporter {

    const val EXPORT_SUBDIR = "exports"
    const val DEFAULT_MAX_CACHE_AGE_MS = 24L * 60L * 60L * 1000L

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 44f
    private const val MARGIN_TOP = 46f
    private const val MARGIN_BOTTOM = 48f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_H.toInt() * 2)

    fun suggestedFilename(
        title: String,
        extension: String,
        exportedAtMs: Long = System.currentTimeMillis()
    ): String {
        val safeBase = title
            .trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "mmc_bolt_chat" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(exportedAtMs))
        val cleanExt = extension.trimStart('.')
        return "${safeBase}_$stamp.$cleanExt"
    }

    fun formatAsText(
        title: String,
        folder: String,
        messages: List<ChatMessage>,
        exportedAtMs: Long = System.currentTimeMillis()
    ): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val cleanTitle = title.trim().ifBlank { "MMC BOLT Conversation" }
        val cleanFolder = folder.trim().ifBlank { "General" }

        return buildString {
            appendLine("MMC BOLT - Chat History Export")
            appendLine("Conversation: $cleanTitle")
            appendLine("Folder: $cleanFolder")
            appendLine("Exported: ${dateFmt.format(Date(exportedAtMs))}")
            appendLine("Messages: ${messages.size}")
            appendLine("==================================================")
            appendLine()

            if (messages.isEmpty()) {
                appendLine("(No messages in this conversation)")
            } else {
                messages.forEachIndexed { index, msg ->
                    val timeStr = msg.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Session"
                    val speaker = if (msg.role == "user") {
                        "YOU"
                    } else {
                        AssistantId.fromRaw(msg.assistantId).displayName
                    }
                    val editedSuffix = if (msg.edited) " (edited)" else ""
                    appendLine("[$timeStr] $speaker$editedSuffix:")
                    if (!msg.attachmentName.isNullOrBlank()) {
                        val attKind = msg.attachmentType ?: "file"
                        appendLine("Attachment: ${msg.attachmentName} ($attKind)")
                    }
                    appendLine(msg.content.trimEnd())
                    if (index < messages.lastIndex) {
                        appendLine()
                        appendLine("--------------------------------------------------")
                        appendLine()
                    }
                }
            }
        }
    }

    fun prepareExportDirectory(
        cacheDir: File,
        nowMs: Long = System.currentTimeMillis(),
        maxAgeMs: Long = DEFAULT_MAX_CACHE_AGE_MS
    ): File {
        val exportDir = File(cacheDir, EXPORT_SUBDIR)
        if (!exportDir.exists()) {
            exportDir.mkdirs()
        }
        val cutoffMs = nowMs - maxAgeMs
        exportDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoffMs) {
                file.delete()
            }
        }
        return exportDir
    }

    fun writeTextExportFile(
        cacheDir: File,
        title: String,
        folder: String,
        messages: List<ChatMessage>,
        exportedAtMs: Long = System.currentTimeMillis()
    ): File {
        val exportDir = prepareExportDirectory(cacheDir, nowMs = exportedAtMs)
        val outFile = File(exportDir, suggestedFilename(title, "txt", exportedAtMs))
        val textContent = formatAsText(title, folder, messages, exportedAtMs)
        outFile.writeText(textContent, Charsets.UTF_8)
        return outFile
    }

    fun writePdfExportFile(
        cacheDir: File,
        title: String,
        folder: String,
        messages: List<ChatMessage>,
        exportedAtMs: Long = System.currentTimeMillis()
    ): File {
        val exportDir = prepareExportDirectory(cacheDir, nowMs = exportedAtMs)
        val outFile = File(exportDir, suggestedFilename(title, "pdf", exportedAtMs))
        FileOutputStream(outFile).use { stream ->
            writePdfToStream(stream, title, folder, messages, exportedAtMs)
        }
        return outFile
    }

    fun writePdfToStream(
        outputStream: OutputStream,
        title: String,
        folder: String,
        messages: List<ChatMessage>,
        exportedAtMs: Long = System.currentTimeMillis()
    ) {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val msgTimeFmt = SimpleDateFormat("HH:mm", Locale.US)
        val cleanTitle = title.trim().ifBlank { "MMC BOLT Conversation" }
        val cleanFolder = folder.trim().ifBlank { "General" }

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF397BFF.toInt()
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF111827.toInt()
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF6B7280.toInt()
            textSize = 10f
        }
        val userRolePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF2563EB.toInt()
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val assistantRolePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF7C3AED.toInt()
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1F2937.toInt()
            textSize = 11f
        }
        val attachmentPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF4B5563.toInt()
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE5E7EB.toInt()
            strokeWidth = 1f
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF9CA3AF.toInt()
            textSize = 9f
        }

        val document = PdfDocument()
        try {
            var pageNumber = 1
            var currentPage = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            var canvas = currentPage.canvas
            var cursorY = MARGIN_TOP
            val maxY = PAGE_HEIGHT - MARGIN_BOTTOM

            fun finishCurrentPage() {
                drawFooter(canvas, footerPaint, pageNumber)
                document.finishPage(currentPage)
            }

            fun startNewPage() {
                finishCurrentPage()
                pageNumber += 1
                currentPage = document.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                )
                canvas = currentPage.canvas
                cursorY = MARGIN_TOP
            }

            // Cover / Document Header on Page 1
            canvas.drawText("MMC BOLT", MARGIN_H, cursorY + 10f, brandPaint)
            cursorY += 20f

            val titleLayout = buildStaticLayout(cleanTitle, titlePaint, CONTENT_WIDTH)
            canvas.withTranslation(MARGIN_H, cursorY) {
                titleLayout.draw(this)
            }
            cursorY += titleLayout.height + 6f

            val metaLine = "Folder: $cleanFolder  •  Exported: ${dateFmt.format(Date(exportedAtMs))}  •  ${messages.size} messages"
            val metaLayout = buildStaticLayout(metaLine, metaPaint, CONTENT_WIDTH)
            canvas.withTranslation(MARGIN_H, cursorY) {
                metaLayout.draw(this)
            }
            cursorY += metaLayout.height + 12f

            canvas.drawLine(MARGIN_H, cursorY, PAGE_WIDTH - MARGIN_H, cursorY, dividerPaint)
            cursorY += 16f

            if (messages.isEmpty()) {
                canvas.drawText("No messages in this conversation.", MARGIN_H, cursorY + 12f, metaPaint)
            } else {
                messages.forEachIndexed { index, msg ->
                    val isUser = msg.role == "user"
                    val roleTitle = if (isUser) "YOU" else AssistantId.fromRaw(msg.assistantId).displayName
                    val timeLabel = msg.createdAt?.toDate()?.let { msgTimeFmt.format(it) } ?: ""
                    val editedLabel = if (msg.edited) " • edited" else ""
                    val headerText = if (timeLabel.isNotBlank()) "$roleTitle  ($timeLabel$editedLabel)" else "$roleTitle$editedLabel"

                    // Ensure role header + at least two lines fit before starting on current page
                    if (cursorY + 42f > maxY) {
                        startNewPage()
                    }

                    canvas.drawText(
                        headerText,
                        MARGIN_H,
                        cursorY + 11f,
                        if (isUser) userRolePaint else assistantRolePaint
                    )
                    cursorY += 18f

                    if (!msg.attachmentName.isNullOrBlank()) {
                        val attLine = "Attachment: ${msg.attachmentName} (${msg.attachmentType ?: "file"})"
                        val attLayout = buildStaticLayout(attLine, attachmentPaint, CONTENT_WIDTH)
                        if (cursorY + attLayout.height > maxY) {
                            startNewPage()
                        }
                        canvas.withTranslation(MARGIN_H, cursorY) {
                            attLayout.draw(this)
                        }
                        cursorY += attLayout.height + 4f
                    }

                    val bodyText = msg.content.trim().ifBlank { "(Empty message)" }
                    val bodyLayout = buildStaticLayout(bodyText, bodyPaint, CONTENT_WIDTH)

                    // Draw line-by-line so arbitrarily long responses paginate smoothly across pages
                    for (lineIdx in 0 until bodyLayout.lineCount) {
                        val lineTop = bodyLayout.getLineTop(lineIdx)
                        val lineBottom = bodyLayout.getLineBottom(lineIdx)
                        val lineHeight = (lineBottom - lineTop).toFloat()

                        if (cursorY + lineHeight > maxY) {
                            startNewPage()
                        }

                        val startChar = bodyLayout.getLineStart(lineIdx)
                        val endChar = bodyLayout.getLineEnd(lineIdx)
                        val lineSlice = bodyText.substring(startChar, endChar).trimEnd('\n', '\r')
                        val baselineOffset = (bodyLayout.getLineBaseline(lineIdx) - lineTop).toFloat()
                        canvas.drawText(lineSlice, MARGIN_H, cursorY + baselineOffset, bodyPaint)
                        cursorY += lineHeight
                    }

                    cursorY += 10f
                    if (index < messages.lastIndex) {
                        if (cursorY + 12f <= maxY) {
                            canvas.drawLine(MARGIN_H, cursorY, PAGE_WIDTH - MARGIN_H, cursorY, dividerPaint)
                            cursorY += 14f
                        } else {
                            startNewPage()
                        }
                    }
                }
            }

            finishCurrentPage()
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    private fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.12f)
            .setIncludePad(false)
            .build()
    }

    private fun drawFooter(canvas: Canvas, footerPaint: TextPaint, pageNumber: Int) {
        canvas.drawText(
            "MMC BOLT  •  Page $pageNumber",
            MARGIN_H,
            PAGE_HEIGHT - 22f,
            footerPaint
        )
    }
}
