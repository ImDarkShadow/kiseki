package com.kiseki.app.util

import com.kiseki.app.domain.model.StreakStats

object StreakHelper {

    fun calculateStreakStats(
        activeDates: List<String>,
        referenceDate: String
    ): StreakStats {
        if (activeDates.isEmpty()) {
            return StreakStats(currentStreak = 0, longestStreak = 0)
        }

        val daySet = mutableSetOf<Long>()
        for (d in activeDates) {
            val days = DateUtils.dateStringToDays(d)
            if (days > 0) daySet.add(days)
        }

        if (daySet.isEmpty()) {
            return StreakStats(currentStreak = 0, longestStreak = 0)
        }

        val sortedDays = daySet.sorted()

        // 1. Calculate all-time longest streak
        var longestStreak = 1
        var currentRun = 1

        for (i in 1 until sortedDays.size) {
            val prev = sortedDays[i - 1]
            val curr = sortedDays[i]
            if (curr == prev + 1L) {
                currentRun++
                if (currentRun > longestStreak) {
                    longestStreak = currentRun
                }
            } else {
                currentRun = 1
            }
        }

        // 2. Calculate current active streak
        val refDays = DateUtils.dateStringToDays(referenceDate)
        val hasToday = daySet.contains(refDays)
        val hasYesterday = daySet.contains(refDays - 1L)

        var currentStreak = 0
        if (hasToday) {
            currentStreak = 1
            var checkDay = refDays - 1L
            while (daySet.contains(checkDay)) {
                currentStreak++
                checkDay--
            }
        } else if (hasYesterday) {
            currentStreak = 1
            var checkDay = refDays - 2L
            while (daySet.contains(checkDay)) {
                currentStreak++
                checkDay--
            }
        } else {
            currentStreak = 0
        }

        return StreakStats(
            currentStreak = currentStreak,
            longestStreak = maxOf(longestStreak, currentStreak)
        )
    }
}
