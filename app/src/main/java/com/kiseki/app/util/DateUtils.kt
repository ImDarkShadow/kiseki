package com.kiseki.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateUtils {

    fun todayLocalDate(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun nowISO(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    fun yearOf(dateStr: String): String =
        if (dateStr.length >= 4) dateStr.substring(0, 4) else dateStr

    fun monthOf(dateStr: String): String =
        if (dateStr.length >= 7) dateStr.substring(0, 7) else dateStr

    fun monthNumber(dateStr: String): Int {
        val parts = dateStr.split("-")
        return if (parts.size >= 2) parts[1].toIntOrNull() ?: 1 else 1
    }

    fun yearNumber(dateStr: String): Int {
        val parts = dateStr.split("-")
        return if (parts.isNotEmpty()) parts[0].toIntOrNull() ?: 2026 else 2026
    }

    fun addDays(isoDate: String, days: Int): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        val y = parts[0].toIntOrNull() ?: return isoDate
        val m = parts[1].toIntOrNull() ?: return isoDate
        val d = parts[2].toIntOrNull() ?: return isoDate

        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.set(y, m - 1, d)
        cal.add(Calendar.DAY_OF_MONTH, days)

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(cal.time)
    }

    fun formatDate(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        val y = parts[0].toIntOrNull() ?: return isoDate
        val m = parts[1].toIntOrNull() ?: return isoDate
        val d = parts[2].toIntOrNull() ?: return isoDate

        val cal = Calendar.getInstance()
        cal.set(y, m - 1, d)

        val sdf = SimpleDateFormat("MMMM d, yyyy", Locale.US)
        return sdf.format(cal.time)
    }

    fun formatFullDate(isoDate: String): String = formatDate(isoDate)

    fun monthName(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size < 2) return ""
        val m = parts[1].toIntOrNull() ?: return ""
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.MONTH, m - 1)
        val sdf = SimpleDateFormat("MMMM", Locale.US)
        return sdf.format(cal.time)
    }

    fun formatEntryTime(createdAt: String?): String {
        if (createdAt.isNullOrEmpty()) return ""
        return try {
            val sdfIn = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            sdfIn.timeZone = TimeZone.getTimeZone("UTC")
            val clean = createdAt.substringBefore(".")
            val d = sdfIn.parse(clean) ?: return ""
            val sdfOut = SimpleDateFormat("h:mm a", Locale.US)
            sdfOut.format(d)
        } catch (_: Exception) {
            ""
        }
    }

    fun formatEntryTimestamp(createdAt: String?, date: String): String {
        val timeStr = formatEntryTime(createdAt)
        val parts = date.split("-")
        if (parts.size != 3) return timeStr
        val y = parts[0].toIntOrNull() ?: return timeStr
        val m = parts[1].toIntOrNull() ?: return timeStr
        val d = parts[2].toIntOrNull() ?: return timeStr

        val cal = Calendar.getInstance()
        cal.set(y, m - 1, d)
        val sdfMonth = SimpleDateFormat("MMMM", Locale.US)
        val month = sdfMonth.format(cal.time)

        return if (timeStr.isNotEmpty()) "$timeStr • $month $d" else "$month $d"
    }

    fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split("\\s+".toRegex()).size
    }

    fun dateStringToDays(isoDate: String): Long {
        val parts = isoDate.split("-")
        if (parts.size != 3) return 0L
        val y = parts[0].toIntOrNull() ?: return 0L
        val m = parts[1].toIntOrNull() ?: return 0L
        val d = parts[2].toIntOrNull() ?: return 0L
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.set(y, m - 1, d, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis / 86_400_000L
    }

    fun getTodayGreeting(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            hour < 12 -> "Good Morning"
            hour < 17 -> "Good Afternoon"
            else -> "Good Evening"
        }
    }

    fun formatLongDate(isoDate: String): String = formatDate(isoDate)

    fun estimateReadingTime(words: Int): Int = kotlin.math.max(1, kotlin.math.ceil(words / 200.0).toInt())

    fun formatRelativeTime(isoDate: String): String {
        val today = todayLocalDate()
        val diff = dateStringToDays(today) - dateStringToDays(isoDate)
        return when {
            diff == 0L -> "Today"
            diff == 1L -> "Yesterday"
            diff in 2..6 -> "$diff days ago"
            else -> formatDate(isoDate)
        }
    }
}
