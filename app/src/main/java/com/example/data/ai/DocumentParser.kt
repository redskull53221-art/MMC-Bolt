package com.example.data.ai

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

data class ParsedDocumentAttachment(
    val fileName: String,
    val mimeType: String,
    val extractedText: String?,
    val rawBytes: ByteArray?,
    val fileSizeBytes: Long,
    val summaryLabel: String
)

object DocumentParser {

    const val MAX_ATTACHMENT_BYTES: Long = 15L * 1024L * 1024L // 15 MB
    const val MAX_EXTRACTED_CHARS: Int = 24_000

    val SUPPORTED_PICKER_MIMES: Array<String> = arrayOf(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "text/*",
        "application/json",
        "application/javascript",
        "application/csv",
        "text/csv"
    )

    fun resolveMimeType(fileName: String, resolverMimeType: String?): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val cleanResolver = resolverMimeType?.trim()?.lowercase(Locale.US)
            ?.takeIf { it.isNotBlank() && it != "application/octet-stream" }

        return when (ext) {
            "pdf" -> "application/pdf"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "csv" -> "text/csv"
            "tsv" -> "text/tab-separated-values"
            "md", "markdown" -> "text/markdown"
            "json" -> "application/json"
            "xml" -> "text/xml"
            "html", "htm" -> "text/html"
            "kt", "java", "py", "js", "ts", "tsx", "jsx", "sql", "yaml", "yml", "sh", "txt", "log", "c", "cpp", "h" -> "text/plain"
            else -> cleanResolver ?: "text/plain"
        }
    }

    fun formatFileSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "${safe} B"
            safe < 1024L * 1024L -> "${(safe / 1024L).coerceAtLeast(1L)} KB"
            else -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
        }
    }

    fun parseBytes(
        fileName: String,
        resolverMimeType: String?,
        bytes: ByteArray
    ): Result<ParsedDocumentAttachment> {
        if (bytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("The selected file \"$fileName\" is empty."))
        }
        if (bytes.size.toLong() > MAX_ATTACHMENT_BYTES) {
            return Result.failure(
                IllegalArgumentException(
                    "\"$fileName\" (${formatFileSize(bytes.size.toLong())}) exceeds the 15 MB attachment limit."
                )
            )
        }

        val mime = resolveMimeType(fileName, resolverMimeType)
        val sizeBytes = bytes.size.toLong()
        val sizeLabel = formatFileSize(sizeBytes)

        return when (mime) {
            "application/pdf" -> {
                Result.success(
                    ParsedDocumentAttachment(
                        fileName = fileName,
                        mimeType = mime,
                        extractedText = null,
                        rawBytes = bytes,
                        fileSizeBytes = sizeBytes,
                        summaryLabel = "PDF • $sizeLabel"
                    )
                )
            }

            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> {
                val text = runCatching { extractDocxText(bytes) }.getOrNull()
                if (text.isNullOrBlank()) {
                    return Result.failure(IllegalStateException("Could not extract readable text from \"$fileName\"."))
                }
                Result.success(
                    ParsedDocumentAttachment(
                        fileName = fileName,
                        mimeType = mime,
                        extractedText = text.take(MAX_EXTRACTED_CHARS),
                        rawBytes = null,
                        fileSizeBytes = sizeBytes,
                        summaryLabel = "DOCX • $sizeLabel"
                    )
                )
            }

            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> {
                val text = runCatching { extractXlsxText(bytes) }.getOrNull()
                if (text.isNullOrBlank()) {
                    return Result.failure(IllegalStateException("Could not extract spreadsheet cells from \"$fileName\"."))
                }
                Result.success(
                    ParsedDocumentAttachment(
                        fileName = fileName,
                        mimeType = mime,
                        extractedText = text.take(MAX_EXTRACTED_CHARS),
                        rawBytes = null,
                        fileSizeBytes = sizeBytes,
                        summaryLabel = "XLSX • $sizeLabel"
                    )
                )
            }

            "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> {
                val text = runCatching { extractPptxText(bytes) }.getOrNull()
                if (text.isNullOrBlank()) {
                    return Result.failure(IllegalStateException("Could not extract slide content from \"$fileName\"."))
                }
                Result.success(
                    ParsedDocumentAttachment(
                        fileName = fileName,
                        mimeType = mime,
                        extractedText = text.take(MAX_EXTRACTED_CHARS),
                        rawBytes = null,
                        fileSizeBytes = sizeBytes,
                        summaryLabel = "PPTX • $sizeLabel"
                    )
                )
            }

            else -> {
                val extLabel = fileName.substringAfterLast('.', "").uppercase(Locale.US)
                    .takeIf { it.isNotBlank() && it.length <= 6 } ?: "TEXT"
                val decoded = bytes.toString(Charsets.UTF_8)
                    .replace("\u0000", "")
                    .trim()
                    .take(MAX_EXTRACTED_CHARS)
                if (decoded.isBlank()) {
                    return Result.failure(IllegalStateException("No readable text found in \"$fileName\"."))
                }
                Result.success(
                    ParsedDocumentAttachment(
                        fileName = fileName,
                        mimeType = mime,
                        extractedText = decoded,
                        rawBytes = null,
                        fileSizeBytes = sizeBytes,
                        summaryLabel = "$extLabel • $sizeLabel"
                    )
                )
            }
        }
    }

    internal fun extractDocxText(bytes: ByteArray): String {
        val entries = readZipXmlEntries(bytes) { name ->
            name == "word/document.xml" ||
                name.startsWith("word/header") ||
                name.startsWith("word/footer")
        }
        val sb = StringBuilder()
        val orderedNames = entries.keys.sortedWith(
            compareBy<String>(
                { if (it == "word/document.xml") 0 else 1 },
                { it }
            )
        )
        orderedNames.forEach { entryName ->
            val xmlBytes = entries[entryName] ?: return@forEach
            val doc = parseXml(xmlBytes) ?: return@forEach
            val paragraphs = doc.getElementsByTagName("*")
            for (i in 0 until paragraphs.length) {
                val node = paragraphs.item(i)
                if (localTagName(node) == "p") {
                    val line = collectTextByLocalNames(node, setOf("t", "tab", "br"))
                    if (line.isNotBlank()) {
                        sb.append(line.trim()).append('\n')
                    }
                }
            }
        }
        return sb.toString().trim()
    }

    internal fun extractXlsxText(bytes: ByteArray): String {
        val entries = readZipXmlEntries(bytes) { name ->
            name == "xl/sharedStrings.xml" ||
                (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml"))
        }

        val sharedStrings = mutableListOf<String>()
        entries["xl/sharedStrings.xml"]?.let { ssBytes ->
            val ssDoc = parseXml(ssBytes)
            if (ssDoc != null) {
                val siNodes = ssDoc.getElementsByTagName("*")
                for (i in 0 until siNodes.length) {
                    val node = siNodes.item(i)
                    if (localTagName(node) == "si") {
                        sharedStrings.add(collectDescendantText(node, "t"))
                    }
                }
            }
        }

        val sheetNames = entries.keys
            .filter { it.startsWith("xl/worksheets/sheet") }
            .sortedBy { extractTrailingNumber(it) }

        val sb = StringBuilder()
        sheetNames.forEachIndexed { sheetIdx, sheetPath ->
            val doc = parseXml(entries[sheetPath] ?: return@forEachIndexed) ?: return@forEachIndexed
            sb.append("## Sheet ${sheetIdx + 1}\n")
            val allNodes = doc.getElementsByTagName("*")
            for (i in 0 until allNodes.length) {
                val rowNode = allNodes.item(i)
                if (localTagName(rowNode) == "row" && rowNode is Element) {
                    val cells = mutableListOf<String>()
                    val childNodes = rowNode.childNodes
                    for (j in 0 until childNodes.length) {
                        val cell = childNodes.item(j)
                        if (cell is Element && localTagName(cell) == "c") {
                            val cellType = cell.getAttribute("t")
                            val cellText = when (cellType) {
                                "s" -> {
                                    val idx = findDirectChildText(cell, "v")?.toIntOrNull()
                                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                                }
                                "inlineStr" -> collectDescendantText(cell, "t")
                                else -> findDirectChildText(cell, "v").orEmpty()
                            }.replace('\n', ' ').trim()
                            cells.add(cellText)
                        }
                    }
                    if (cells.any { it.isNotBlank() }) {
                        sb.append(cells.joinToString(" | ")).append('\n')
                    }
                }
            }
            sb.append('\n')
        }
        return sb.toString().trim()
    }

    internal fun extractPptxText(bytes: ByteArray): String {
        val entries = readZipXmlEntries(bytes) { name ->
            name.startsWith("ppt/slides/slide") && name.endsWith(".xml")
        }
        val slideNames = entries.keys.sortedBy { extractTrailingNumber(it) }
        val sb = StringBuilder()
        slideNames.forEachIndexed { idx, slidePath ->
            val doc = parseXml(entries[slidePath] ?: return@forEachIndexed) ?: return@forEachIndexed
            val slideLines = mutableListOf<String>()
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val node = nodes.item(i)
                if (localTagName(node) == "p") {
                    val line = collectDescendantText(node, "t").trim()
                    if (line.isNotBlank()) {
                        slideLines.add(line)
                    }
                }
            }
            if (slideLines.isNotEmpty()) {
                sb.append("## Slide ${idx + 1}\n")
                slideLines.forEach { sb.append("- ").append(it).append('\n') }
                sb.append('\n')
            }
        }
        return sb.toString().trim()
    }

    private fun readZipXmlEntries(
        bytes: ByteArray,
        predicate: (String) -> Boolean
    ): Map<String, ByteArray> {
        val result = linkedMapOf<String, ByteArray>()
        val maxTotalBytes = 20L * 1024L * 1024L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            var totalBytes = 0L
            while (entry != null) {
                if (!entry.isDirectory && predicate(entry.name)) {
                    val remainingBudget = (maxTotalBytes - totalBytes).coerceAtLeast(0L)
                    if (remainingBudget == 0L) break
                    val content = readBoundedBytesOrNull(zis, remainingBudget)
                    if (content != null) {
                        totalBytes += content.size
                        result[entry.name] = content
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return result
    }

    fun readStreamBounded(
        stream: InputStream,
        maxBytes: Long = MAX_ATTACHMENT_BYTES
    ): ByteArray {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        val out = ByteArrayOutputStream()
        var total = 0L
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            if (read == 0) continue
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException(
                    "File exceeds the ${formatFileSize(maxBytes)} attachment limit."
                )
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun readBoundedBytesOrNull(
        stream: InputStream,
        maxBytes: Long
    ): ByteArray? {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var total = 0L
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            if (read == 0) continue
            total += read
            if (total > maxBytes) {
                return null
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun parseXml(bytes: ByteArray): org.w3c.dom.Document? {
        return runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
        }.getOrNull()
    }

    private fun localTagName(node: Node): String =
        node.localName ?: node.nodeName.substringAfter(':')

    private fun collectTextByLocalNames(root: Node, targetTextNames: Set<String>): String {
        val sb = StringBuilder()
        fun visit(node: Node) {
            val name = localTagName(node)
            when (name) {
                "t" -> sb.append(node.textContent.orEmpty())
                "tab" -> sb.append(" ")
                "br" -> sb.append(" ")
                else -> {
                    val children = node.childNodes
                    for (i in 0 until children.length) {
                        visit(children.item(i))
                    }
                }
            }
        }
        visit(root)
        return sb.toString()
    }

    private fun collectDescendantText(root: Node, targetLocalName: String): String {
        val sb = StringBuilder()
        fun visit(node: Node) {
            if (localTagName(node) == targetLocalName) {
                sb.append(node.textContent.orEmpty())
            } else {
                val children = node.childNodes
                for (i in 0 until children.length) {
                    visit(children.item(i))
                }
            }
        }
        visit(root)
        return sb.toString()
    }

    private fun findDirectChildText(element: Element, childLocalName: String): String? {
        val children = element.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (localTagName(child) == childLocalName) {
                return child.textContent?.trim()
            }
        }
        return null
    }

    private fun extractTrailingNumber(path: String): Int {
        val digits = Regex("(\\d+)\\.xml$").find(path)?.groupValues?.getOrNull(1)
        return digits?.toIntOrNull() ?: Int.MAX_VALUE
    }
}
