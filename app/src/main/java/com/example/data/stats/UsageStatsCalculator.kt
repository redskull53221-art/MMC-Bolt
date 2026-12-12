package com.example.data.stats

import com.example.domain.model.AssistantId
import com.example.domain.model.AssistantUsageSlice
import com.example.domain.model.BoltPointsLedger
import com.example.domain.model.ChatMessage
import com.example.domain.model.DailyUsagePoint
import com.example.domain.model.PlanTier
import com.example.domain.model.StreakDayStatus
import com.example.domain.model.StreakSummary
import com.example.domain.model.UsageDashboardState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object UsageStatsCalculator {

    const val BOLT_POINTS_PER_ACTIVE_MINUTE = 8
    const val PRO_POINTS_PER_ACTIVE_MINUTE = 10
    const val MMC_PLUS_POINTS_PER_ACTIVE_MINUTE = 16
    private val STREAK_MILESTONES = listOf(3, 7, 14, 30, 60, 100, 365)

    fun pointsPerMinuteForPlan(planId: String?): Int = when (planId) {
        PlanTier.MMC_PLUS.id -> MMC_PLUS_POINTS_PER_ACTIVE_MINUTE
        PlanTier.PRO.id -> PRO_POINTS_PER_ACTIVE_MINUTE
        else -> BOLT_POINTS_PER_ACTIVE_MINUTE
    }

    fun dateKeyForMs(
        timeMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            this.timeZone = timeZone
        }
        return fmt.format(Date(timeMs))
    }

    fun buildDashboardState(
        userMessages: List<ChatMessage>,
        ledger: BoltPointsLedger,
        rangeDays: Int = 7,
        currentActiveSecondsProgress: Int = 0,
        persistedBestStreak: Int = 0,
        todayMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): UsageDashboardState {
        val sanitizedRange = rangeDays.coerceIn(7, 30)
        val dateKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        val shortFmt = SimpleDateFormat(
            if (sanitizedRange <= 7) "EEE" else "M/d",
            Locale.US
        ).apply { this.timeZone = timeZone }
        val weekdayInitialFmt = SimpleDateFormat("EEEEE", Locale.US).apply { this.timeZone = timeZone }
        val fullFmt = SimpleDateFormat("EEE, MMM d", Locale.US).apply { this.timeZone = timeZone }

        val questionMessages = userMessages.filter { it.role == "user" }
        val messagesByDay = mutableMapOf<String, MutableList<ChatMessage>>()
        questionMessages.forEach { msg ->
            val msgMs = msg.createdAt?.toDate()?.time ?: todayMs
            val key = dateKeyFmt.format(Date(msgMs))
            messagesByDay.getOrPut(key) { mutableListOf() }.add(msg)
        }

        val todayCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = todayMs
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val dayKeys = mutableListOf<Pair<String, Date>>()
        for (offset in (sanitizedRange - 1) downTo 0) {
            val dayCal = (todayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val date = dayCal.time
            dayKeys.add(dateKeyFmt.format(date) to date)
        }

        val firstKeyInWindow = dayKeys.first().first
        val baselineBoltPoints = ledger.dailyPoints.entries
            .filter { (key, _) -> key < firstKeyInWindow }
            .sumOf { it.value }
            .coerceAtLeast(0)

        var runningBoltPoints = baselineBoltPoints
        val rangeAssistantTotals = mutableMapOf<AssistantId, Int>()
        val series = dayKeys.map { (key, date) ->
            val dayMsgs = messagesByDay[key].orEmpty()
            val assistantCounts = mutableMapOf<AssistantId, Int>()
            dayMsgs.forEach { msg ->
                val assistant = AssistantId.fromRaw(msg.assistantId)
                assistantCounts[assistant] = (assistantCounts[assistant] ?: 0) + 1
                rangeAssistantTotals[assistant] = (rangeAssistantTotals[assistant] ?: 0) + 1
            }

            val dayBp = ledger.dailyPoints[key] ?: 0
            val dayMin = ledger.dailyActiveMinutes[key] ?: 0
            runningBoltPoints += dayBp

            DailyUsagePoint(
                dateKey = key,
                shortLabel = shortFmt.format(date),
                fullLabel = fullFmt.format(date),
                questionsCount = dayMsgs.size,
                boltPointsEarned = dayBp,
                cumulativeBoltPoints = runningBoltPoints,
                activeMinutes = dayMin,
                assistantCounts = assistantCounts
            )
        }

        val todayKey = dateKeyFmt.format(todayCal.time)
        val questionsToday = messagesByDay[todayKey]?.size ?: 0
        val boltPointsToday = ledger.dailyPoints[todayKey] ?: 0
        val questionsInRange = series.sumOf { it.questionsCount }
        val boltPointsInRange = series.sumOf { it.boltPointsEarned }
        val activeMinutesInRange = series.sumOf { it.activeMinutes }

        val breakdown = if (questionsInRange <= 0) {
            emptyList()
        } else {
            AssistantId.entries.mapNotNull { assistant ->
                val count = rangeAssistantTotals[assistant] ?: 0
                if (count > 0) {
                    AssistantUsageSlice(
                        assistant = assistant,
                        count = count,
                        shareFraction = count.toFloat() / questionsInRange.toFloat()
                    )
                } else {
                    null
                }
            }.sortedByDescending { it.count }
        }

        val activeDayKeys = (messagesByDay.keys + ledger.dailyPoints.filterValues { it > 0 }.keys).toSet()
        val streak = calculateStreak(activeDayKeys, todayCal, dateKeyFmt)
        val bestStreak = maxOf(
            persistedBestStreak,
            streak,
            calculateBestStreak(activeDayKeys, dateKeyFmt, timeZone)
        )
        val isActiveToday = todayKey in activeDayKeys
        val recentSevenDays = (6 downTo 0).map { offset ->
            val dayCal = (todayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val key = dateKeyFmt.format(dayCal.time)
            StreakDayStatus(
                dateKey = key,
                shortLabel = weekdayInitialFmt.format(dayCal.time),
                isActive = key in activeDayKeys,
                isToday = offset == 0
            )
        }
        val streakSummary = StreakSummary(
            currentStreak = streak,
            bestStreak = bestStreak,
            isActiveToday = isActiveToday,
            nextMilestoneDays = nextMilestoneForStreak(streak),
            recentSevenDays = recentSevenDays
        )

        return UsageDashboardState(
            rangeDays = sanitizedRange,
            dailySeries = series,
            totalQuestionsAllTime = questionMessages.size,
            questionsInRange = questionsInRange,
            questionsToday = questionsToday,
            boltPointsBalance = ledger.totalPoints,
            boltPointsInRange = boltPointsInRange,
            boltPointsToday = boltPointsToday,
            totalActiveMinutes = ledger.totalActiveMinutes,
            activeMinutesInRange = activeMinutesInRange,
            currentActiveSecondsProgress = currentActiveSecondsProgress.coerceIn(0, 59),
            activeDaysStreak = streak,
            bestStreak = bestStreak,
            streakSummary = streakSummary,
            assistantBreakdown = breakdown
        )
    }

    fun nextMilestoneForStreak(streak: Int): Int {
        return STREAK_MILESTONES.firstOrNull { it > streak } ?: (((streak / 100) + 1) * 100)
    }

    private fun calculateStreak(
        activeKeys: Set<String>,
        todayCal: Calendar,
        dateKeyFmt: SimpleDateFormat
    ): Int {
        if (activeKeys.isEmpty()) return 0
        val cursor = todayCal.clone() as Calendar
        val todayKey = dateKeyFmt.format(cursor.time)
        if (todayKey !in activeKeys) {
            cursor.add(Calendar.DAY_OF_YEAR, -1)
            val yesterdayKey = dateKeyFmt.format(cursor.time)
            if (yesterdayKey !in activeKeys) return 0
        }
        var streak = 0
        while (dateKeyFmt.format(cursor.time) in activeKeys) {
            streak += 1
            cursor.add(Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    private fun calculateBestStreak(
        activeKeys: Set<String>,
        dateKeyFmt: SimpleDateFormat,
        timeZone: TimeZone
    ): Int {
        if (activeKeys.isEmpty()) return 0
        val sortedDates = activeKeys.sorted()
        val cal = Calendar.getInstance(timeZone)
        var best = 0
        var current = 0
        var prevKey: String? = null

        for (key in sortedDates) {
            val parsed = runCatching { dateKeyFmt.parse(key) }.getOrNull() ?: continue
            if (prevKey == null) {
                current = 1
            } else {
                val prevParsed = runCatching { dateKeyFmt.parse(prevKey) }.getOrNull()
                if (prevParsed != null) {
                    cal.time = prevParsed
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                    val expectedNextKey = dateKeyFmt.format(cal.time)
                    current = if (expectedNextKey == key) current + 1 else 1
                } else {
                    current = 1
                }
            }
            if (current > best) best = current
            prevKey = key
        }
        return best
    }
}
