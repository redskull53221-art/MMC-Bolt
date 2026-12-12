package com.example

import com.example.data.ai.DocumentParser
import com.example.data.firebase.MmcBoltRepository
import com.example.data.local.db.LocalChatRepository
import com.example.domain.model.ChatMessage
import com.example.ui.components.AutoReadAloudTracker
import com.example.ui.components.calculateSampleSize
import com.example.ui.components.shouldDrawAxisLabel
import com.example.ui.viewmodel.MmcBoltViewModel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream

class BugFixRegressionTest {

    @Test
    fun `escapeLikeQuery escapes wildcards and backslashes`() {
        assertEquals("", LocalChatRepository.escapeLikeQuery(""))
        assertEquals("kotlin compose", LocalChatRepository.escapeLikeQuery("kotlin compose"))
        assertEquals("100\\% pass", LocalChatRepository.escapeLikeQuery("100% pass"))
        assertEquals("user\\_id", LocalChatRepository.escapeLikeQuery("user_id"))
        assertEquals("C:\\\\dir\\\\\\%\\_test", LocalChatRepository.escapeLikeQuery("C:\\dir\\%_test"))
    }

    @Test
    fun `calculateSampleSize handles invalid, small, and oversized bounds`() {
        assertEquals(1, calculateSampleSize(0, 1080))
        assertEquals(1, calculateSampleSize(-200, 500))
        assertEquals(1, calculateSampleSize(1024, 768, maxDimension = 1536))
        assertEquals(1, calculateSampleSize(1536, 1536, maxDimension = 1536))
        assertEquals(2, calculateSampleSize(2048, 1024, maxDimension = 1536))
        assertEquals(4, calculateSampleSize(4000, 3000, maxDimension = 1536))
    }

    @Test
    fun `shouldDrawAxisLabel suppresses adjacent penultimate label collisions`() {
        assertFalse(shouldDrawAxisLabel(0, 0, 1))
        assertFalse(shouldDrawAxisLabel(-1, 7, 1))
        assertFalse(shouldDrawAxisLabel(7, 7, 1))

        for (i in 0 until 7) {
            assertTrue("Expected label at $i for 7d range", shouldDrawAxisLabel(i, 7, 1))
        }

        val drawn14d = (0 until 14).filter { shouldDrawAxisLabel(it, 14, 2) }
        assertEquals(listOf(0, 2, 4, 6, 8, 10, 13), drawn14d)

        val drawn30d = (0 until 30).filter { shouldDrawAxisLabel(it, 30, 5) }
        assertEquals(listOf(0, 5, 10, 15, 20, 25, 29), drawn30d)

        val drawn27d = (0 until 27).filter { shouldDrawAxisLabel(it, 27, 5) }
        assertEquals(listOf(0, 5, 10, 15, 20, 26), drawn27d)
    }

    @Test
    fun `feedbackDocId is deterministic, rule-safe, and scoped to user conversation and message`() {
        val id1 = MmcBoltRepository.feedbackDocId("user_a", "conv_1", "msg_1")
        val id2 = MmcBoltRepository.feedbackDocId("user_a", "conv_1", "msg_1")
        val idDiffUser = MmcBoltRepository.feedbackDocId("user_b", "conv_1", "msg_1")
        val idDiffMsg = MmcBoltRepository.feedbackDocId("user_a", "conv_1", "msg_2")

        assertEquals(id1, id2)
        assertNotEquals(id1, idDiffUser)
        assertNotEquals(id1, idDiffMsg)
        assertTrue(id1.startsWith("fb_"))
        assertTrue(id1.length <= 128)
        assertTrue(id1.matches(Regex("^[a-zA-Z0-9_\\-]+$")))
    }

    @Test
    fun `resolveNextFeedbackRating toggles existing rating and switches between up and down`() {
        assertEquals("up", MmcBoltRepository.resolveNextFeedbackRating("none", "up"))
        assertEquals("none", MmcBoltRepository.resolveNextFeedbackRating("up", "up"))
        assertEquals("down", MmcBoltRepository.resolveNextFeedbackRating("up", "down"))
        assertEquals("up", MmcBoltRepository.resolveNextFeedbackRating("down", "up"))
        assertEquals("none", MmcBoltRepository.resolveNextFeedbackRating("down", "down"))
        assertEquals("none", MmcBoltRepository.resolveNextFeedbackRating("up", "none"))
        assertEquals("up", MmcBoltRepository.resolveNextFeedbackRating("up", "invalid"))
    }

    @Test
    fun `autoReadAloudTracker never speaks historical messages on load or toggle`() {
        val tracker = AutoReadAloudTracker()
        val oldReply = ChatMessage(id = "a1", role = "assistant", content = "Saved historical reply")
        val userMsg = ChatMessage(id = "u1", role = "user", content = "Hello")

        // Frame 1: conversation opens before Room emits messages
        assertNull(tracker.onStateChanged(autoReadAloud = true, isGenerating = false, messages = emptyList()))
        // Frame 2: Room asynchronously delivers historical messages -> must NOT speak
        assertNull(tracker.onStateChanged(autoReadAloud = true, isGenerating = false, messages = listOf(userMsg, oldReply)))

        // Toggling autoReadAloud off and back on while idle must NOT re-speak old messages
        assertNull(tracker.onStateChanged(autoReadAloud = false, isGenerating = false, messages = listOf(userMsg, oldReply)))
        assertNull(tracker.onStateChanged(autoReadAloud = true, isGenerating = false, messages = listOf(userMsg, oldReply)))

        // Start generating a new reply
        val userMsg2 = ChatMessage(id = "u2", role = "user", content = "Explain gravity")
        assertNull(
            tracker.onStateChanged(
                autoReadAloud = true,
                isGenerating = true,
                messages = listOf(userMsg, oldReply, userMsg2)
            )
        )
        // Brief Room delay right as generation finishes before new reply emits
        assertNull(
            tracker.onStateChanged(
                autoReadAloud = true,
                isGenerating = false,
                messages = listOf(userMsg, oldReply, userMsg2)
            )
        )
        assertTrue(tracker.isAwaitingReply)

        // New assistant reply arrives -> SHOULD speak once
        val newReply = ChatMessage(id = "a2", role = "assistant", content = "Gravity attracts objects with mass.")
        val spoken = tracker.onStateChanged(
            autoReadAloud = true,
            isGenerating = false,
            messages = listOf(userMsg, oldReply, userMsg2, newReply)
        )
        assertEquals("a2", spoken?.id)
        assertFalse(tracker.isAwaitingReply)

        // Subsequent recompositions must NOT repeat
        assertNull(
            tracker.onStateChanged(
                autoReadAloud = true,
                isGenerating = false,
                messages = listOf(userMsg, oldReply, userMsg2, newReply)
            )
        )
    }

    @Test
    fun `computeGuestUsageSummary keeps image quota consistent with shared 100 hourly pool`() {
        val fresh = MmcBoltViewModel.computeGuestUsageSummary(0)
        assertEquals(0L, fresh.questionsUsed)
        assertEquals(100L, fresh.questionsLimit)
        assertEquals(0L, fresh.imagesUsed)
        assertEquals(100L, fresh.imagesLimit)
        assertFalse(fresh.isQuestionLimitReached)
        assertFalse(fresh.isImageLimitReached)

        val partial = MmcBoltViewModel.computeGuestUsageSummary(12)
        assertEquals(12L, partial.imagesUsed)
        assertEquals(100L, partial.imagesLimit)
        assertEquals("88 / 100 hr left", partial.imagesRemainingLabel)
        assertFalse(partial.isImageLimitReached)

        val exhausted = MmcBoltViewModel.computeGuestUsageSummary(100)
        assertTrue(exhausted.isQuestionLimitReached)
        assertTrue(exhausted.isImageLimitReached)
        assertEquals("0 / 100 hr left", exhausted.imagesRemainingLabel)
    }

    @Test
    fun `repository validation helpers reject invalid Firestore ids and feedback ratings`() {
        assertTrue(MmcBoltRepository.isValidFirestoreId("shr_abc123-XYZ"))
        assertFalse(MmcBoltRepository.isValidFirestoreId(""))
        assertFalse(MmcBoltRepository.isValidFirestoreId("bad/path"))
        assertFalse(MmcBoltRepository.isValidFirestoreId("space id"))
        assertFalse(MmcBoltRepository.isValidFirestoreId("a".repeat(129)))

        assertTrue(MmcBoltRepository.isValidFeedbackRating("up"))
        assertTrue(MmcBoltRepository.isValidFeedbackRating("down"))
        assertTrue(MmcBoltRepository.isValidFeedbackRating("none"))
        assertFalse(MmcBoltRepository.isValidFeedbackRating("neutral"))

        assertEquals(
            MmcBoltRepository.feedbackDocId("user1", "conv_a_b", "msg_1_2"),
            MmcBoltRepository.feedbackDocId("user1", "conv/a.b", "msg/1.2")
        )
    }

    @Test
    fun `readStreamBounded reads within limit and fails fast past maxBytes`() {
        val sample = ByteArray(1024) { (it % 127).toByte() }
        val readOk = DocumentParser.readStreamBounded(ByteArrayInputStream(sample), maxBytes = 1024L)
        assertArrayEquals(sample, readOk)

        val oversized = ByteArray(2048) { 7 }
        try {
            DocumentParser.readStreamBounded(ByteArrayInputStream(oversized), maxBytes = 1024L)
            fail("Expected IllegalArgumentException for oversized stream")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("attachment limit"))
        }
    }
}
