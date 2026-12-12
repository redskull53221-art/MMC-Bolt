package com.example

import com.example.data.ai.DocumentParser
import com.example.data.ai.GroundingMarkdownFormatter
import com.example.domain.model.GroundingSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocumentParserAndGroundingTest {

    @Test
    fun `parseBytes extracts paragraphs from valid docx archive`() {
        val docxXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>Quarterly Engineering Review</w:t></w:r></w:p>
                <w:p><w:r><w:t>Latency improved by 38 percent.</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        val bytes = buildZipBytes(
            mapOf("word/document.xml" to docxXml.toByteArray(Charsets.UTF_8))
        )
        val parsed = DocumentParser.parseBytes("review.docx", null, bytes).getOrThrow()

        assertEquals("application/vnd.openxmlformats-officedocument.wordprocessingml.document", parsed.mimeType)
        assertNull(parsed.rawBytes)
        assertTrue(parsed.summaryLabel.startsWith("DOCX"))
        assertTrue(parsed.extractedText!!.contains("Quarterly Engineering Review"))
        assertTrue(parsed.extractedText.contains("Latency improved by 38 percent."))
    }

    @Test
    fun `parseBytes extracts shared strings and numeric cells from valid xlsx workbook`() {
        val sharedStringsXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="2" uniqueCount="2">
              <si><t>Department</t></si>
              <si><t>Budget</t></si>
            </sst>
        """.trimIndent()
        val sheet1Xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetData>
                <row r="1">
                  <c r="A1" t="s"><v>0</v></c>
                  <c r="B1" t="s"><v>1</v></c>
                </row>
                <row r="2">
                  <c r="A2" t="inlineStr"><is><t>R&amp;D</t></is></c>
                  <c r="B2"><v>425000</v></c>
                </row>
              </sheetData>
            </worksheet>
        """.trimIndent()

        val bytes = buildZipBytes(
            mapOf(
                "xl/sharedStrings.xml" to sharedStringsXml.toByteArray(Charsets.UTF_8),
                "xl/worksheets/sheet1.xml" to sheet1Xml.toByteArray(Charsets.UTF_8)
            )
        )
        val parsed = DocumentParser.parseBytes("budget_q4.xlsx", null, bytes).getOrThrow()

        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", parsed.mimeType)
        assertTrue(parsed.summaryLabel.startsWith("XLSX"))
        val extracted = parsed.extractedText!!
        assertTrue(extracted.contains("Department | Budget"))
        assertTrue(extracted.contains("R&D | 425000"))
    }

    @Test
    fun `parseBytes extracts ordered slides from valid pptx presentation`() {
        val slide1 = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                   xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
              <p:cSld><p:spTree><p:sp><p:txBody>
                <a:p><a:r><a:t>MMC BOLT Architecture</a:t></a:r></a:p>
              </p:txBody></p:sp></p:spTree></p:cSld>
            </p:sld>
        """.trimIndent()
        val slide2 = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                   xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
              <p:cSld><p:spTree><p:sp><p:txBody>
                <a:p><a:r><a:t>Gemini 4 Benchmarks</a:t></a:r></a:p>
              </p:txBody></p:sp></p:spTree></p:cSld>
            </p:sld>
        """.trimIndent()

        val bytes = buildZipBytes(
            mapOf(
                "ppt/slides/slide2.xml" to slide2.toByteArray(Charsets.UTF_8),
                "ppt/slides/slide1.xml" to slide1.toByteArray(Charsets.UTF_8)
            )
        )
        val parsed = DocumentParser.parseBytes("roadmap.pptx", null, bytes).getOrThrow()

        assertEquals("application/vnd.openxmlformats-officedocument.presentationml.presentation", parsed.mimeType)
        assertTrue(parsed.summaryLabel.startsWith("PPTX"))
        val text = parsed.extractedText!!
        val slide1Pos = text.indexOf("MMC BOLT Architecture")
        val slide2Pos = text.indexOf("Gemini 4 Benchmarks")
        assertTrue(slide1Pos >= 0)
        assertTrue(slide2Pos > slide1Pos)
    }

    @Test
    fun `parseBytes preserves raw pdf bytes and rejects oversized files`() {
        val fakePdf = "%PDF-1.7\n1 0 obj\n<<>>\nendobj".toByteArray(Charsets.UTF_8)
        val pdfResult = DocumentParser.parseBytes("paper.pdf", "application/octet-stream", fakePdf).getOrThrow()
        assertEquals("application/pdf", pdfResult.mimeType)
        assertNotNull(pdfResult.rawBytes)
        assertNull(pdfResult.extractedText)
        assertTrue(pdfResult.summaryLabel.startsWith("PDF"))

        val hugeBytes = ByteArray(DocumentParser.MAX_ATTACHMENT_BYTES.toInt() + 64) { 1 }
        val hugeResult = DocumentParser.parseBytes("huge.pdf", "application/pdf", hugeBytes)
        assertTrue(hugeResult.isFailure)
        assertTrue(hugeResult.exceptionOrNull()!!.message!!.contains("15 MB"))
    }

    @Test
    fun `parseBytes reads csv and kotlin source files as utf8 text`() {
        val csvContent = "name,score\nAli,98\nSara,99"
        val csvParsed = DocumentParser.parseBytes("scores.csv", null, csvContent.toByteArray()).getOrThrow()
        assertEquals("text/csv", csvParsed.mimeType)
        assertTrue(csvParsed.summaryLabel.startsWith("CSV"))
        assertTrue(csvParsed.extractedText!!.contains("Ali,98"))

        val ktCode = "fun greet(name: String) = \"Hello, \$name\""
        val ktParsed = DocumentParser.parseBytes("Main.kt", null, ktCode.toByteArray()).getOrThrow()
        assertEquals("text/plain", ktParsed.mimeType)
        assertTrue(ktParsed.extractedText!!.contains("fun greet"))
    }

    @Test
    fun `grounding formatter deduplicates appends extracts and strips sources cleanly`() {
        val sources = listOf(
            GroundingSource(title = "Android Developers", uri = "https://www.developer.android.com/jetpack", domain = ""),
            GroundingSource(title = "Duplicate", uri = "https://www.developer.android.com/jetpack", domain = "developer.android.com"),
            GroundingSource(title = "Invalid", uri = "ftp://example.com/file", domain = ""),
            GroundingSource(title = "Kotlin Docs", uri = "https://kotlinlang.org/docs/coroutines-overview.html", domain = "")
        )

        val deduped = GroundingMarkdownFormatter.deduplicateSources(sources)
        assertEquals(2, deduped.size)
        assertEquals("developer.android.com", deduped[0].domain)
        assertEquals("kotlinlang.org", deduped[1].domain)

        val withSources = GroundingMarkdownFormatter.appendSourcesIfNeeded("## Findings\nCompose uses snapshots.", deduped)
        assertTrue(withSources.contains("### Sources"))
        assertTrue(withSources.contains("[Android Developers](https://www.developer.android.com/jetpack)"))

        // Calling again must not duplicate ### Sources
        val onceMore = GroundingMarkdownFormatter.appendSourcesIfNeeded(withSources, deduped)
        assertEquals(withSources, onceMore)

        val extracted = GroundingMarkdownFormatter.extractSourcesFromMarkdown(withSources)
        assertEquals(2, extracted.size)
        assertEquals("Kotlin Docs", extracted[1].title)

        val stripped = GroundingMarkdownFormatter.stripSourcesFooter(withSources)
        assertEquals("## Findings\nCompose uses snapshots.", stripped)
        assertFalse(stripped.contains("### Sources"))
    }

    private fun buildZipBytes(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            entries.forEach { (path, data) ->
                zos.putNextEntry(ZipEntry(path))
                zos.write(data)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
