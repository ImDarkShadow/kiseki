package com.kiseki.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class StreakHelperTest {

    @Test
    fun testEmptyDatesReturnsZeroStreak() {
        val stats = StreakHelper.calculateStreakStats(emptyList(), "2026-11-18")
        assertEquals(0, stats.currentStreak)
        assertEquals(0, stats.longestStreak)
    }

    @Test
    fun testSingleDayStreakToday() {
        val stats = StreakHelper.calculateStreakStats(listOf("2026-11-18"), "2026-11-18")
        assertEquals(1, stats.currentStreak)
        assertEquals(1, stats.longestStreak)
    }

    @Test
    fun testSingleDayStreakYesterdayActive() {
        // If user logged yesterday but hasn't logged today yet, streak is still 1
        val stats = StreakHelper.calculateStreakStats(listOf("2026-11-17"), "2026-11-18")
        assertEquals(1, stats.currentStreak)
        assertEquals(1, stats.longestStreak)
    }

    @Test
    fun testBrokenStreakReturnsZeroCurrentStreak() {
        // 2 days ago without yesterday or today means broken streak
        val stats = StreakHelper.calculateStreakStats(listOf("2026-11-15"), "2026-11-18")
        assertEquals(0, stats.currentStreak)
        assertEquals(1, stats.longestStreak)
    }

    @Test
    fun testContiguousMultiDayStreak() {
        val dates = listOf("2026-11-14", "2026-11-15", "2026-11-16", "2026-11-17", "2026-11-18")
        val stats = StreakHelper.calculateStreakStats(dates, "2026-11-18")
        assertEquals(5, stats.currentStreak)
        assertEquals(5, stats.longestStreak)
    }

    @Test
    fun testLongestStreakPreservedWhenCurrentStreakIsShorter() {
        val dates = listOf(
            // Past 5-day streak
            "2026-10-01", "2026-10-02", "2026-10-03", "2026-10-04", "2026-10-05",
            // Current 2-day streak
            "2026-11-17", "2026-11-18"
        )
        val stats = StreakHelper.calculateStreakStats(dates, "2026-11-18")
        assertEquals(2, stats.currentStreak)
        assertEquals(5, stats.longestStreak)
    }

    @Test
    fun testMonthBoundaryAndLeapYear() {
        // Leap year: 2024 has Feb 29
        val leapDates = listOf("2024-02-28", "2024-02-29", "2024-03-01")
        val stats = StreakHelper.calculateStreakStats(leapDates, "2024-03-01")
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.longestStreak)
    }

    @Test
    fun testUnorderedAndDuplicateDatesHandledCorrectly() {
        val duplicates = listOf("2026-11-18", "2026-11-17", "2026-11-18", "2026-11-16", "2026-11-17")
        val stats = StreakHelper.calculateStreakStats(duplicates, "2026-11-18")
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.longestStreak)
    }
}
