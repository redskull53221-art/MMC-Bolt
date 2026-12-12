package com.example

import com.example.data.stats.UsageStatsCalculator
import com.example.domain.model.AssistantId
import com.example.domain.model.BoltPointsLedger
import com.example.domain.model.ChatMessage
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class UsageStatsCalculatorTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun utcDayMs(year: Int, monthZeroBased: Int, day: Int, hour: Int = 12): Long {
        return Calendar.getInstance(utc).apply {
            set(year, monthZeroBased, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `buildDashboardState aggregates daily questions bolt points streak and assistants`() {
        val todayMs = utcDayMs(2026, Calendar.NOVEMBER, 28, 15)
        val yesterdayMs = utcDayMs(2026, Calendar.NOVEMBER, 27, 10)
        val twoDaysAgoMs = utcDayMs(2026, Calendar.NOVEMBER, 26, 9)
        val olderMs = utcDayMs(2026, Calendar.NOVEMBER, 10, 9)

        val messages = listOf(
            ChatMessage(
                id = "m_old",
                role = "user",
                assistantId = AssistantId.MMC_BOLT.name,
                content = "Old prompt",
                createdAt = Timestamp(Date(olderMs))
            ),
            ChatMessage(
                id = "m1",
                role = "user",
                assistantId = AssistantId.FRIDAY.name,
                content = "Homework Q1",
                createdAt = Timestamp(Date(twoDaysAgoMs))
            ),
            ChatMessage(
                id = "m2",
                role = "user",
                assistantId = AssistantId.CODDER.name,
                content = "Kotlin Q2",
                createdAt = Timestamp(Date(yesterdayMs))
            ),
            ChatMessage(
                id = "m3",
                role = "assistant",
                assistantId = AssistantId.CODDER.name,
                content = "Assistant reply should not count as user question",
                createdAt = Timestamp(Date(yesterdayMs + 1000L))
            ),
            ChatMessage(
                id = "m4",
                role = "user",
                assistantId = AssistantId.CODDER.name,
                content = "Compose Q3",
                createdAt = Timestamp(Date(todayMs))
            ),
            ChatMessage(
                id = "m5",
                role = "user",
                assistantId = AssistantId.BIGAPPLE.name,
                content = "Poster Q4",
                createdAt = Timestamp(Date(todayMs))
            )
        )

        val ledger = BoltPointsLedger(
            totalPoints = 40,
            totalActiveMinutes = 5,
            dailyPoints = mapOf(
                "2026-11-10" to 8,
                "2026-11-27" to 16,
                "2026-11-28" to 16
            ),
            dailyActiveMinutes = mapOf(
                "2026-11-10" to 1,
                "2026-11-27" to 2,
                "2026-11-28" to 2
            )
        )

        val state = UsageStatsCalculator.buildDashboardState(
            userMessages = messages,
            ledger = ledger,
            rangeDays = 7,
            currentActiveSecondsProgress = 35,
            todayMs = todayMs,
            timeZone = utc
        )

        assertEquals(7, state.dailySeries.size)
        assertEquals(5, state.totalQuestionsAllTime)
        assertEquals(4, state.questionsInRange)
        assertEquals(2, state.questionsToday)
        assertEquals(40, state.boltPointsBalance)
        assertEquals(32, state.boltPointsInRange)
        assertEquals(16, state.boltPointsToday)
        assertEquals(5, state.totalActiveMinutes)
        assertEquals(4, state.activeMinutesInRange)
        assertEquals(35, state.currentActiveSecondsProgress)
        assertEquals(3, state.activeDaysStreak)
        assertEquals(3, state.bestStreak)
        assertEquals(3, state.streakSummary.currentStreak)
        assertEquals(3, state.streakSummary.bestStreak)
        assertEquals(true, state.streakSummary.isActiveToday)
        assertEquals(7, state.streakSummary.nextMilestoneDays)
        assertEquals(7, state.streakSummary.recentSevenDays.size)
        assertTrue(state.streakSummary.recentSevenDays.last().isToday)
        assertTrue(state.streakSummary.recentSevenDays.last().isActive)

        val todayPoint = state.dailySeries.last()
        assertEquals("2026-11-28", todayPoint.dateKey)
        assertEquals(2, todayPoint.questionsCount)
        assertEquals(16, todayPoint.boltPointsEarned)
        assertEquals(40, todayPoint.cumulativeBoltPoints)

        assertEquals(AssistantId.CODDER, state.assistantBreakdown.first().assistant)
        assertEquals(2, state.assistantBreakdown.first().count)
        assertEquals(0.5f, state.assistantBreakdown.first().shareFraction, 0.001f)
    }

    @Test
    fun `streakSummary tracks yesterday active streak at risk today and preserves persisted best`() {
        val todayMs = utcDayMs(2026, Calendar.NOVEMBER, 28, 12)
        val yesterdayMs = utcDayMs(2026, Calendar.NOVEMBER, 27, 12)
        val twoDaysAgoMs = utcDayMs(2026, Calendar.NOVEMBER, 26, 12)

        val messages = listOf(
            ChatMessage(
                id = "m1",
                role = "user",
                assistantId = AssistantId.FRIDAY.name,
                content = "Day 1",
                createdAt = Timestamp(Date(twoDaysAgoMs))
            ),
            ChatMessage(
                id = "m2",
                role = "user",
                assistantId = AssistantId.FRIDAY.name,
                content = "Day 2",
                createdAt = Timestamp(Date(yesterdayMs))
            )
        )

        val state = UsageStatsCalculator.buildDashboardState(
            userMessages = messages,
            ledger = BoltPointsLedger(),
            rangeDays = 7,
            persistedBestStreak = 9,
            todayMs = todayMs,
            timeZone = utc
        )

        assertEquals(2, state.streakSummary.currentStreak)
        assertEquals(false, state.streakSummary.isActiveToday)
        assertEquals(9, state.streakSummary.bestStreak)
        assertEquals(3, state.streakSummary.nextMilestoneDays)
    }

    @Test
    fun `buildDashboardState handles empty history with zeroed contiguous days`() {
        val todayMs = utcDayMs(2026, Calendar.NOVEMBER, 28, 12)
        val state = UsageStatsCalculator.buildDashboardState(
            userMessages = emptyList(),
            ledger = BoltPointsLedger(),
            rangeDays = 14,
            todayMs = todayMs,
            timeZone = utc
        )

        assertEquals(14, state.dailySeries.size)
        assertEquals(0, state.totalQuestionsAllTime)
        assertEquals(0, state.boltPointsBalance)
        assertEquals(0, state.activeDaysStreak)
        assertEquals(0, state.bestStreak)
        assertEquals(false, state.streakSummary.isActiveToday)
        assertTrue(state.assistantBreakdown.isEmpty())
    }

    @Test
    fun `pointsPerMinuteForPlan awards 16 BP on MMC Plus Ultra, 10 BP on Bolt Pro, and 8 BP otherwise`() {
        assertEquals(16, UsageStatsCalculator.pointsPerMinuteForPlan("mmc_plus"))
        assertEquals(10, UsageStatsCalculator.pointsPerMinuteForPlan("pro"))
        assertEquals(8, UsageStatsCalculator.pointsPerMinuteForPlan("free"))
        assertEquals(8, UsageStatsCalculator.pointsPerMinuteForPlan(null))
    }
}
