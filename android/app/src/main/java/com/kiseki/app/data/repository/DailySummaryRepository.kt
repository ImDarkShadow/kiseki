package com.kiseki.app.data.repository

import android.database.Cursor
import com.kiseki.app.data.db.DatabaseManager
import com.kiseki.app.domain.model.DailySummary
import com.kiseki.app.domain.model.DayPixel
import com.kiseki.app.domain.model.MoodLevel
import com.kiseki.app.domain.model.StreakStats
import com.kiseki.app.domain.model.VaultStats
import com.kiseki.app.util.StreakHelper
import net.zetetic.database.sqlcipher.SQLiteDatabase

class DailySummaryRepository(private val dbManager: DatabaseManager) {

    fun findByDate(date: String): DailySummary? {
        val db = dbManager.getDb()
        val cursor = db.rawQuery(
            "SELECT * FROM daily_summary WHERE date = ? LIMIT 1",
            arrayOf(date)
        )

        return cursor.use {
            if (it.moveToFirst()) cursorToSummary(it) else null
        }
    }

    fun findByYear(year: String): List<DailySummary> {
        val db = dbManager.getDb()
        val cursor = db.rawQuery(
            "SELECT * FROM daily_summary WHERE substr(date,1,4) = ? ORDER BY date ASC",
            arrayOf(year)
        )

        val list = mutableListOf<DailySummary>()
        cursor.use {
            while (it.moveToNext()) {
                list.add(cursorToSummary(it))
            }
        }
        return list
    }

    fun refresh(date: String) {
        val db = dbManager.getDb()
        val sql = """
            INSERT INTO daily_summary (date, mood, color, entryCount, mediaCount, wordCount, updatedAt)
            SELECT
              ? AS date,
              (SELECT mood FROM moods WHERE date = ? AND deletedAt IS NULL LIMIT 1),
              (SELECT color FROM moods WHERE date = ? AND deletedAt IS NULL LIMIT 1),
              (SELECT COUNT(*) FROM entries WHERE date = ? AND deletedAt IS NULL),
              (SELECT COUNT(*) FROM media JOIN entries e ON media.entryId = e.id WHERE e.date = ? AND media.deletedAt IS NULL AND e.deletedAt IS NULL),
              (SELECT COALESCE(SUM(wordCount), 0) FROM entries WHERE date = ? AND deletedAt IS NULL),
              datetime('now')
            ON CONFLICT(date) DO UPDATE SET
              mood = excluded.mood,
              color = excluded.color,
              entryCount = excluded.entryCount,
              mediaCount = excluded.mediaCount,
              wordCount = excluded.wordCount,
              updatedAt = excluded.updatedAt;
        """.trimIndent()

        db.execSQL(sql, arrayOf(date, date, date, date, date, date))
    }

    fun bulkRefresh(dates: List<String>) {
        val db = dbManager.getDb()
        db.beginTransaction()
        try {
            for (date in dates) {
                refresh(date)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getYearPixelMap(year: String): Map<String, DayPixel> {
        val summaries = findByYear(year)
        val map = mutableMapOf<String, DayPixel>()
        for (s in summaries) {
            map[s.date] = DayPixel(
                date = s.date,
                mood = s.mood,
                color = s.color,
                entryCount = s.entryCount,
                wordCount = s.wordCount,
                mediaCount = s.mediaCount
            )
        }
        return map
    }

    fun getStreakStats(referenceDate: String): StreakStats {
        val db = dbManager.getDb()
        val cursor = db.rawQuery(
            "SELECT date FROM daily_summary WHERE entryCount > 0 ORDER BY date DESC",
            null
        )

        val dates = mutableListOf<String>()
        cursor.use {
            while (it.moveToNext()) {
                dates.add(it.getString(0))
            }
        }

        return StreakHelper.calculateStreakStats(dates, referenceDate)
    }

    fun getVaultStats(referenceDate: String): VaultStats {
        val streak = getStreakStats(referenceDate)
        val db = dbManager.getDb()
        val cursor = db.rawQuery(
            """
                SELECT 
                  COUNT(DISTINCT date) as totalDays,
                  COALESCE(SUM(entryCount), 0) as totalEntries,
                  COALESCE(SUM(wordCount), 0) as totalWords
                FROM daily_summary 
                WHERE entryCount > 0
            """.trimIndent(),
            null
        )

        var totalDays = 0
        var totalEntries = 0
        var totalWords = 0L

        cursor.use {
            if (it.moveToFirst()) {
                totalDays = it.getInt(0)
                totalEntries = it.getInt(1)
                totalWords = it.getLong(2)
            }
        }

        return VaultStats(
            currentStreak = streak.currentStreak,
            longestStreak = streak.longestStreak,
            totalDays = totalDays,
            totalEntries = totalEntries,
            totalWords = totalWords
        )
    }

    private fun cursorToSummary(cursor: android.database.Cursor): DailySummary {
        val date = cursor.getString(cursor.getColumnIndexOrThrow("date"))
        val moodIdx = cursor.getColumnIndex("mood")
        val moodVal = if (moodIdx >= 0 && !cursor.isNull(moodIdx)) cursor.getInt(moodIdx) else null
        val colorIdx = cursor.getColumnIndex("color")
        val color = if (colorIdx >= 0 && !cursor.isNull(colorIdx)) cursor.getString(colorIdx) else null
        val entryCount = cursor.getInt(cursor.getColumnIndexOrThrow("entryCount"))
        val mediaCount = cursor.getInt(cursor.getColumnIndexOrThrow("mediaCount"))
        val wordCount = cursor.getInt(cursor.getColumnIndexOrThrow("wordCount"))
        val updatedAt = cursor.getString(cursor.getColumnIndexOrThrow("updatedAt"))

        return DailySummary(
            date = date,
            mood = MoodLevel.fromInt(moodVal),
            color = color,
            entryCount = entryCount,
            mediaCount = mediaCount,
            wordCount = wordCount,
            updatedAt = updatedAt
        )
    }
}
