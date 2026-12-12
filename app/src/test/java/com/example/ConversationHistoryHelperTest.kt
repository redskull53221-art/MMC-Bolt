package com.example

import com.example.domain.model.AssistantId
import com.example.domain.model.Conversation
import com.example.domain.model.ConversationHistoryHelper
import com.example.domain.model.HistoryTimeBucket
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date

class ConversationHistoryHelperTest {

    private fun calAt(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun conv(
        id: String,
        title: String,
        assistant: AssistantId,
        folder: String,
        updatedAtMs: Long
    ) = Conversation(
        id = id,
        userId = "guest",
        title = title,
        folder = folder,
        activeAssistant = assistant.name,
        lastMessagePreview = "Preview for $title",
        messageCount = 4L,
        createdAt = Timestamp(Date(updatedAtMs)),
        updatedAt = Timestamp(Date(updatedAtMs))
    )

    @Test
    fun resolveTimeBucket_groupsByCalendarDayAccurately() {
        val now = calAt(2026, Calendar.NOVEMBER, 30, 15, 30)
        assertEquals(HistoryTimeBucket.TODAY, ConversationHistoryHelper.resolveTimeBucket(calAt(2026, Calendar.NOVEMBER, 30, 8, 0), now))
        assertEquals(HistoryTimeBucket.YESTERDAY, ConversationHistoryHelper.resolveTimeBucket(calAt(2026, Calendar.NOVEMBER, 29, 21, 45), now))
        assertEquals(HistoryTimeBucket.THIS_WEEK, ConversationHistoryHelper.resolveTimeBucket(calAt(2026, Calendar.NOVEMBER, 26, 12, 0), now))
        assertEquals(HistoryTimeBucket.OLDER, ConversationHistoryHelper.resolveTimeBucket(calAt(2026, Calendar.NOVEMBER, 10, 10, 0), now))
    }

    @Test
    fun filterAndGroup_filtersByPersonaAndFolderAndOrdersDescending() {
        val now = calAt(2026, Calendar.NOVEMBER, 30, 16, 0)
        val sessions = listOf(
            conv("c_old", "Old Code", AssistantId.CODDER, "Coding", calAt(2026, Calendar.NOVEMBER, 1, 9, 0)),
            conv("c_today_codder", "Room Setup", AssistantId.CODDER, "Coding", calAt(2026, Calendar.NOVEMBER, 30, 14, 0)),
            conv("c_today_friday", "Essay Draft", AssistantId.FRIDAY, "Homework", calAt(2026, Calendar.NOVEMBER, 30, 15, 0)),
            conv("c_yest_codder", "Bug Hunt", AssistantId.CODDER, "Work", calAt(2026, Calendar.NOVEMBER, 29, 18, 0))
        )

        val allGrouped = ConversationHistoryHelper.filterAndGroup(sessions, nowMs = now)
        assertEquals(listOf(HistoryTimeBucket.TODAY, HistoryTimeBucket.YESTERDAY, HistoryTimeBucket.OLDER), allGrouped.map { it.bucket })
        assertEquals(listOf("c_today_friday", "c_today_codder"), allGrouped.first().conversations.map { it.id })

        val codderCoding = ConversationHistoryHelper.filterAndGroup(
            conversations = sessions,
            assistantFilter = AssistantId.CODDER,
            folderFilter = "Coding",
            nowMs = now
        )
        assertEquals(2, codderCoding.size)
        assertEquals(listOf("c_today_codder"), codderCoding[0].conversations.map { it.id })
        assertEquals(listOf("c_old"), codderCoding[1].conversations.map { it.id })
    }

    @Test
    fun formatSessionTimestamp_includesReadableLabels() {
        val now = calAt(2026, Calendar.NOVEMBER, 30, 15, 30)
        val todayLabel = ConversationHistoryHelper.formatSessionTimestamp(calAt(2026, Calendar.NOVEMBER, 30, 9, 5), now)
        val yesterdayLabel = ConversationHistoryHelper.formatSessionTimestamp(calAt(2026, Calendar.NOVEMBER, 29, 19, 15), now)
        assertTrue(todayLabel.contains("9:05"))
        assertTrue(yesterdayLabel.startsWith("Yesterday"))
    }
}
