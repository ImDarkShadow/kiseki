package com.kiseki.app.data.repository

import android.content.ContentValues
import android.database.Cursor
import com.kiseki.app.data.db.DatabaseManager
import com.kiseki.app.domain.model.MediaAttachment
import com.kiseki.app.domain.model.MediaType
import com.kiseki.app.util.DateUtils
import net.zetetic.database.sqlcipher.SQLiteDatabase

class MediaRepository(private val dbManager: DatabaseManager) {

    fun save(media: MediaAttachment) {
        val db = dbManager.getDb()
        val values = ContentValues().apply {
            put("id", media.id)
            put("entryId", media.entryId)
            put("mediaType", media.mediaType.value)
            put("mimeType", media.mimeType)
            put("fileName", media.fileName)
            put("fileSizeBytes", media.fileSizeBytes)
            put("originalSizeBytes", media.originalSizeBytes)
            put("width", media.width)
            put("height", media.height)
            put("durationMs", media.durationMs)
            put("thumbnailId", media.thumbnailId)
            put("sortOrder", media.sortOrder)
            put("createdAt", media.createdAt)
            put("updatedAt", media.updatedAt)
            put("deletedAt", media.deletedAt)
        }

        db.insertWithOnConflict("media", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun findByEntryId(entryId: String): List<MediaAttachment> {
        val db = dbManager.getDb()
        val cursor = db.rawQuery(
            "SELECT * FROM media WHERE entryId = ? AND deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC",
            arrayOf(entryId)
        )

        val list = mutableListOf<MediaAttachment>()
        cursor.use {
            val idIdx = it.getColumnIndexOrThrow("id")
            val eIdIdx = it.getColumnIndexOrThrow("entryId")
            val typeIdx = it.getColumnIndexOrThrow("mediaType")
            val mimeIdx = it.getColumnIndexOrThrow("mimeType")
            val fileIdx = it.getColumnIndexOrThrow("fileName")
            val sizeIdx = it.getColumnIndexOrThrow("fileSizeBytes")
            val origSizeIdx = it.getColumnIndexOrThrow("originalSizeBytes")
            val wIdx = it.getColumnIndex("width")
            val hIdx = it.getColumnIndex("height")
            val durIdx = it.getColumnIndex("durationMs")
            val thumbIdx = it.getColumnIndex("thumbnailId")
            val sortIdx = it.getColumnIndexOrThrow("sortOrder")
            val cIdx = it.getColumnIndexOrThrow("createdAt")
            val uIdx = it.getColumnIndexOrThrow("updatedAt")
            val dIdx = it.getColumnIndex("deletedAt")

            while (it.moveToNext()) {
                list.add(
                    MediaAttachment(
                        id = it.getString(idIdx),
                        entryId = it.getString(eIdIdx),
                        mediaType = MediaType.fromString(it.getString(typeIdx)),
                        mimeType = it.getString(mimeIdx),
                        fileName = it.getString(fileIdx),
                        fileSizeBytes = it.getLong(sizeIdx),
                        originalSizeBytes = it.getLong(origSizeIdx),
                        width = if (wIdx >= 0 && !it.isNull(wIdx)) it.getInt(wIdx) else null,
                        height = if (hIdx >= 0 && !it.isNull(hIdx)) it.getInt(hIdx) else null,
                        durationMs = if (durIdx >= 0 && !it.isNull(durIdx)) it.getLong(durIdx) else null,
                        thumbnailId = if (thumbIdx >= 0) it.getString(thumbIdx) else null,
                        sortOrder = it.getInt(sortIdx),
                        createdAt = it.getString(cIdx),
                        updatedAt = it.getString(uIdx),
                        deletedAt = if (dIdx >= 0 && !it.isNull(dIdx)) it.getString(dIdx) else null
                    )
                )
            }
        }
        return list
    }

    fun delete(id: String) {
        val db = dbManager.getDb()
        db.delete("media", "id = ?", arrayOf(id))
    }
}
