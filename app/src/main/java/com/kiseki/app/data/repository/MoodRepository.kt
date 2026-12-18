package com.kiseki.app.data.repository

import android.content.ContentValues
import android.database.Cursor
import com.kiseki.app.data.db.DatabaseManager
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.MoodLevel
import com.kiseki.app.domain.model.MoodRecord
import com.kiseki.app.util.DateUtils
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.util.UUID

class MoodRepository(private val dbManager: DatabaseManager) {

    fun setMood(date: String, level: MoodLevel, note: String? = null): MoodRecord {
        val db = dbManager.getDb()
        val existing = findByDate(date)
        val now = DateUtils.nowISO()
        val id = existing?.id ?: UUID.randomUUID().toString()
        val color = Constants.getMoodColor(level)
        val resolvedNote = note ?: existing?.note

        // Validate entryId to prevent foreign key violation (code 787) if entry does not exist
        val validEntryId = existing?.entryId?.let { eId ->
            val cur = db.rawQuery("SELECT 1 FROM entries WHERE id = ? LIMIT 1", arrayOf(eId))
            val exists = cur.use { it.moveToFirst() }
            if (exists) eId else null
        }

        val values = ContentValues().apply {
            put("id", id)
            put("date", date)
            put("mood", level.value)
            put("color", color)
            put("note", resolvedNote)
            put("entryId", validEntryId)
            put("createdAt", existing?.createdAt ?: now)
            put("updatedAt", now)
            putNull("deletedAt")
        }

        db.insertWithOnConflict("moods", null, values, SQLiteDatabase.CONFLICT_REPLACE)

        return MoodRecord(
            id = id,
            date = date,
            mood = level,
            color = color,
            note = resolvedNote,
            entryId = existing?.entryId,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            deletedAt = null
        )
    }

    fun deleteMood(date: String) {
        val db = dbManager.getDb()
        db.delete("moods", "date = ?", arrayOf(date))
    }

    fun findByDate(date: String): MoodRecord? {
        val db = dbManager.getDb()
        val cursor = db.rawQuery(
            "SELECT * FROM moods WHERE date = ? AND deletedAt IS NULL LIMIT 1",
            arrayOf(date)
        )

        return cursor.use {
            if (it.moveToFirst()) {
                cursorToMood(it)
            } else {
                null
            }
        }
    }

    fun findByYear(year: String): List<MoodRecord> {
        val db = dbManager.getDb()
        val cursor = db.rawQuery(
            "SELECT * FROM moods WHERE substr(date,1,4) = ? AND deletedAt IS NULL ORDER BY date ASC",
            arrayOf(year)
        )

        val list = mutableListOf<MoodRecord>()
        cursor.use {
            while (it.moveToNext()) {
                list.add(cursorToMood(it))
            }
        }
        return list
    }

    private fun cursorToMood(cursor: android.database.Cursor): MoodRecord {
        val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
        val date = cursor.getString(cursor.getColumnIndexOrThrow("date"))
        val moodVal = cursor.getInt(cursor.getColumnIndexOrThrow("mood"))
        val color = cursor.getString(cursor.getColumnIndexOrThrow("color"))
        val noteIdx = cursor.getColumnIndex("note")
        val note = if (noteIdx >= 0 && !cursor.isNull(noteIdx)) cursor.getString(noteIdx) else null
        val entryIdIdx = cursor.getColumnIndex("entryId")
        val entryId = if (entryIdIdx >= 0 && !cursor.isNull(entryIdIdx)) cursor.getString(entryIdIdx) else null
        val createdAt = cursor.getString(cursor.getColumnIndexOrThrow("createdAt"))
        val updatedAt = cursor.getString(cursor.getColumnIndexOrThrow("updatedAt"))
        val deletedAtIdx = cursor.getColumnIndex("deletedAt")
        val deletedAt = if (deletedAtIdx >= 0 && !cursor.isNull(deletedAtIdx)) cursor.getString(deletedAtIdx) else null

        return MoodRecord(
            id = id,
            date = date,
            mood = MoodLevel.fromInt(moodVal) ?: MoodLevel.NEUTRAL,
            color = color,
            note = note,
            entryId = entryId,
            createdAt = createdAt,
            updatedAt = updatedAt,
            deletedAt = deletedAt
        )
    }
}
