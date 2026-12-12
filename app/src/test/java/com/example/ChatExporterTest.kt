package com.example

import com.example.data.export.ChatExporter
import com.example.domain.model.AssistantId
import com.example.domain.model.ChatMessage
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Date

class ChatExporterTest {

    @Test
    fun `suggestedFilename sanitizes title and preserves extension`() {
        val filename = ChatExporter.suggestedFilename(
            title = "Kotlin Coroutines & Room DB!",
            extension = "pdf",
            exportedAtMs = 1_700_000_000_000L
        )
        assertTrue(filename.startsWith("kotlin_coroutines_room_db_"))
        assertTrue(filename.endsWith(".pdf"))
    }

    @Test
    fun `suggestedFilename falls back when title is blank`() {
        val filename = ChatExporter.suggestedFilename(
            title = "   ",
            extension = ".txt",
            exportedAtMs = 1_700_000_000_000L
        )
        assertTrue(filename.startsWith("mmc_bolt_chat_"))
        assertTrue(filename.endsWith(".txt"))
    }

    @Test
    fun `formatAsText includes metadata speakers attachments and message text`() {
        val messages = listOf(
            ChatMessage(
                id = "m1",
                role = "user",
                assistantId = AssistantId.FRIDAY.name,
                content = "Solve x + 3 = 7",
                attachmentName = "worksheet.jpg",
                attachmentType = "image",
                edited = true,
                createdAt = Timestamp(Date(1_700_000_000_000L))
            ),
            ChatMessage(
                id = "m2",
                role = "assistant",
                assistantId = AssistantId.FRIDAY.name,
                content = "Subtract 3 from both sides to get x = 4.",
                createdAt = Timestamp(Date(1_700_000_060_000L))
            )
        )

        val text = ChatExporter.formatAsText(
            title = "Math Help",
            folder = "Homework",
            messages = messages,
            exportedAtMs = 1_700_000_120_000L
        )

        assertTrue(text.contains("MMC BOLT - Chat History Export"))
        assertTrue(text.contains("Conversation: Math Help"))
        assertTrue(text.contains("Folder: Homework"))
        assertTrue(text.contains("Messages: 2"))
        assertTrue(text.contains("YOU (edited):"))
        assertTrue(text.contains("Attachment: worksheet.jpg (image)"))
        assertTrue(text.contains("Solve x + 3 = 7"))
        assertTrue(text.contains("FRIDAY:"))
        assertTrue(text.contains("Subtract 3 from both sides to get x = 4."))
    }

    @Test
    fun `formatAsText handles empty history gracefully`() {
        val text = ChatExporter.formatAsText("Empty", "General", emptyList(), 1_700_000_000_000L)
        assertEquals(true, text.contains("(No messages in this conversation)"))
    }

    @Test
    fun `writeTextExportFile writes formatted chat inside exports subdirectory`() {
        val tempCache = Files.createTempDirectory("chat_export_cache_").toFile()
        try {
            val messages = listOf(
                ChatMessage(
                    id = "m1",
                    role = "user",
                    assistantId = AssistantId.MMC_BOLT.name,
                    content = "Summarize clean architecture."
                ),
                ChatMessage(
                    id = "m2",
                    role = "assistant",
                    assistantId = AssistantId.MMC_BOLT.name,
                    content = "Separate UI, domain, and data layers."
                )
            )
            val file = ChatExporter.writeTextExportFile(
                cacheDir = tempCache,
                title = "Architecture Notes",
                folder = "Work",
                messages = messages,
                exportedAtMs = 1_700_000_000_000L
            )
            assertTrue(file.exists())
            assertEquals(ChatExporter.EXPORT_SUBDIR, file.parentFile?.name)
            assertTrue(file.name.endsWith(".txt"))
            val contents = file.readText(Charsets.UTF_8)
            assertTrue(contents.contains("Conversation: Architecture Notes"))
            assertTrue(contents.contains("Separate UI, domain, and data layers."))
        } finally {
            tempCache.deleteRecursively()
        }
    }

    @Test
    fun `prepareExportDirectory prunes stale exports and retains recent files`() {
        val tempCache = Files.createTempDirectory("chat_export_prune_").toFile()
        try {
            val exportDir = File(tempCache, ChatExporter.EXPORT_SUBDIR).apply { mkdirs() }
            val nowMs = 1_700_100_000_000L
            val staleFile = File(exportDir, "old_export.pdf").apply {
                writeText("old")
                setLastModified(nowMs - ChatExporter.DEFAULT_MAX_CACHE_AGE_MS - 5_000L)
            }
            val recentFile = File(exportDir, "recent_export.txt").apply {
                writeText("recent")
                setLastModified(nowMs - 60_000L)
            }

            ChatExporter.prepareExportDirectory(tempCache, nowMs = nowMs)

            assertFalse(staleFile.exists())
            assertTrue(recentFile.exists())
        } finally {
            tempCache.deleteRecursively()
        }
    }
}
