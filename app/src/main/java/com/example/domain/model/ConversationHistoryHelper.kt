package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class HistoryTimeBucket(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    THIS_WEEK("Earlier This Week"),
    OLDER("Older")
}

data class ConversationHistoryGroup(
    val bucket: HistoryTimeBucket,
    val conversations: List<Conversation>
)

object ConversationHistoryHelper {

    fun conversationTimestampMs(conversation: Conversation): Long =
        conversation.updatedAt?.toDate()?.time
            ?: conversation.createdAt?.toDate()?.time
            ?: 0L

    fun resolveTimeBucket(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): HistoryTimeBucket {
        if (timestampMs <= 0L) return HistoryTimeBucket.OLDER

        val todayStart = startOfDayMs(nowMs)
        val yesterdayStart = addDaysMs(todayStart, -1)
        val weekStart = addDaysMs(todayStart, -6)

        return when {
            timestampMs >= todayStart -> HistoryTimeBucket.TODAY
            timestampMs >= yesterdayStart -> HistoryTimeBucket.YESTERDAY
            timestampMs >= weekStart -> HistoryTimeBucket.THIS_WEEK
            else -> HistoryTimeBucket.OLDER
        }
    }

    fun filterAndGroup(
        conversations: List<Conversation>,
        assistantFilter: AssistantId? = null,
        folderFilter: String = ChatFolderDefaults.ALL_FILTER,
        nowMs: Long = System.currentTimeMillis()
    ): List<ConversationHistoryGroup> {
        val filtered = conversations.filter { conv ->
            val matchesAssistant = assistantFilter == null ||
                AssistantId.fromRaw(conv.activeAssistant) == assistantFilter
            val matchesFolder = folderFilter.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) ||
                ChatFolderDefaults.normalize(conv.folder).equals(
                    ChatFolderDefaults.normalize(folderFilter),
                    ignoreCase = true
                )
            matchesAssistant && matchesFolder
        }.sortedByDescending { conversationTimestampMs(it) }

        if (filtered.isEmpty()) return emptyList()

        val grouped = linkedMapOf<HistoryTimeBucket, MutableList<Conversation>>()
        HistoryTimeBucket.entries.forEach { bucket -> grouped[bucket] = mutableListOf() }

        filtered.forEach { conv ->
            val bucket = resolveTimeBucket(conversationTimestampMs(conv), nowMs)
            grouped.getValue(bucket).add(conv)
        }

        return HistoryTimeBucket.entries.mapNotNull { bucket ->
            val list = grouped[bucket].orEmpty()
            if (list.isEmpty()) null else ConversationHistoryGroup(bucket = bucket, conversations = list)
        }
    }

    fun formatSessionTimestamp(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        if (timestampMs <= 0L) return ""
        val timeFormat = SimpleDateFormat("h:mm a", Locale.US)
        val dateFormat = SimpleDateFormat("MMM d", Locale.US)
        val dateTime = Date(timestampMs)
        return when (resolveTimeBucket(timestampMs, nowMs)) {
            HistoryTimeBucket.TODAY -> timeFormat.format(dateTime)
            HistoryTimeBucket.YESTERDAY -> "Yesterday · ${timeFormat.format(dateTime)}"
            HistoryTimeBucket.THIS_WEEK,
            HistoryTimeBucket.OLDER -> "${dateFormat.format(dateTime)} · ${timeFormat.format(dateTime)}"
        }
    }

    private fun startOfDayMs(timeMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun addDaysMs(baseDayStartMs: Long, deltaDays: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = baseDayStartMs
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }
        return cal.timeInMillis
    }
}
