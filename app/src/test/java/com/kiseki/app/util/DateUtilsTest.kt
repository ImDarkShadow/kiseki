package com.kiseki.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DateUtilsTest {

    @Test
    fun testWordCount() {
        assertEquals(0, DateUtils.countWords(""))
        assertEquals(0, DateUtils.countWords("   "))
        assertEquals(1, DateUtils.countWords("Hello"))
        assertEquals(2, DateUtils.countWords("Hello world"))
        assertEquals(4, DateUtils.countWords("  The   quick brown fox  "))
        assertEquals(3, DateUtils.countWords("Line1\nLine2\tLine3"))
    }

    @Test
    fun testYearAndMonthParsing() {
        assertEquals("2026", DateUtils.yearOf("2026-11-18"))
        assertEquals("2026-11", DateUtils.monthOf("2026-11-18"))
        assertEquals(2026, DateUtils.yearNumber("2026-11-18"))
        assertEquals(11, DateUtils.monthNumber("2026-11-18"))
        assertEquals("November", DateUtils.monthName("2026-11-18"))
    }

    @Test
    fun testAddDays() {
        assertEquals("2026-11-19", DateUtils.addDays("2026-11-18", 1))
        assertEquals("2026-11-17", DateUtils.addDays("2026-11-18", -1))
        // Month boundary
        assertEquals("2026-12-01", DateUtils.addDays("2026-11-30", 1))
        // Leap year rollover
        assertEquals("2024-02-29", DateUtils.addDays("2024-02-28", 1))
        assertEquals("2024-03-01", DateUtils.addDays("2024-02-29", 1))
    }

    @Test
    fun testDateStringToDays() {
        val day1 = DateUtils.dateStringToDays("2026-11-18")
        val day2 = DateUtils.dateStringToDays("2026-11-19")
        assertEquals(1L, day2 - day1)
    }

    @Test
    fun testReadingTimeEstimation() {
        assertEquals(1, DateUtils.estimateReadingTime(0))
        assertEquals(1, DateUtils.estimateReadingTime(50))
        assertEquals(1, DateUtils.estimateReadingTime(200))
        assertEquals(2, DateUtils.estimateReadingTime(201))
        assertEquals(5, DateUtils.estimateReadingTime(1000))
    }

    @Test
    fun testFormatDate() {
        val formatted = DateUtils.formatDate("2026-11-18")
        assertEquals("November 18, 2026", formatted)
    }
}
