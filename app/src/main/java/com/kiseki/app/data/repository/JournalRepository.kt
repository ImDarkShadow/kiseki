package com.kiseki.app.data.repository

import android.content.ContentValues
import android.database.Cursor
import com.kiseki.app.data.db.DatabaseManager
import com.kiseki.app.domain.model.EntryType
import com.kiseki.app.domain.model.JournalEntry
import com.kiseki.app.domain.model.MediaAttachment
import com.kiseki.app.domain.model.MediaType
import com.kiseki.app.domain.model.SearchResult
import com.kiseki.app.domain.model.Tag
import com.kiseki.app.util.DateUtils
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.util.UUID

class JournalRepository(private val dbManager: DatabaseManager) {

    fun createEntry(
        date: String,
        title: String?,
        body: String,
        entryType: EntryType = EntryType.JOURNAL,
        tags: List<String> = emptyList(),
        customId: String? = null
    ): JournalEntry {
        val db = dbManager.getDb()
        val id = customId ?: UUID.randomUUID().toString()
        val now = DateUtils.nowISO()
        val wordCount = DateUtils.countWords(body)
        val cleanTitle = title?.trim()?.ifEmpty { null }

        val values = ContentValues().apply {
            put("id", id)
            put("date", date)
            put("title", cleanTitle)
            put("body", body)
            put("wordCount", wordCount)
            put("entryType", entryType.value)
            put("createdAt", now)
            put("updatedAt", now)
            put("localDate", DateUtils.todayLocalDate())
            putNull("deletedAt")
        }

        db.beginTransaction()
        try {
            db.insertWithOnConflict("entries", null, values, SQLiteDatabase.CONFLICT_REPLACE)

            if (tags.isNotEmpty()) {
                saveTagsForEntry(id, tags)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        val entry = JournalEntry(
            id = id,
            date = date,
            title = cleanTitle,
            body = body,
            wordCount = wordCount,
            entryType = entryType,
            localDate = DateUtils.todayLocalDate(),
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            media = emptyList(),
            tags = tags.map { Tag(id = UUID.randomUUID().toString(), name = it, createdAt = now, updatedAt = now) }
        )

        return entry
    }

    fun updateEntry(
        id: String,
        title: String?,
        body: String,
        entryType: EntryType? = null,
        tags: List<String>? = null
    ): JournalEntry? {
        val db = dbManager.getDb()
        val existing = findById(id) ?: return null
        val now = DateUtils.nowISO()
        val wordCount = DateUtils.countWords(body)
        val cleanTitle = title?.trim()?.ifEmpty { null }
        val updatedType = entryType ?: existing.entryType

        val values = ContentValues().apply {
            put("title", cleanTitle)
            put("body", body)
            put("wordCount", wordCount)
            put("entryType", updatedType.value)
            put("updatedAt", now)
        }

        db.beginTransaction()
        try {
            db.update("entries", values, "id = ?", arrayOf(id))

            if (tags != null) {
                saveTagsForEntry(id, tags)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        return findById(id)
    }

    fun deleteEntry(id: String) {
        val db = dbManager.getDb()
        val now = DateUtils.nowISO()
        val values = ContentValues().apply {
            put("deletedAt", now)
            put("updatedAt", now)
        }
        db.update("entries", values, "id = ?", arrayOf(id))
    }

    fun permanentDelete(id: String) {
        val db = dbManager.getDb()
        db.beginTransaction()
        try {
            // Delete dependent child rows first to satisfy foreign key constraints
            db.delete("media", "entryId = ?", arrayOf(id))
            db.delete("entry_tags", "entryId = ?", arrayOf(id))
            db.execSQL("DELETE FROM fts_entries WHERE entryId = ?", arrayOf(id))
            db.delete("entries", "id = ?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun findById(id: String): JournalEntry? {
        val db = dbManager.getDb()
        val cursor = db.rawQuery(
            "SELECT * FROM entries WHERE id = ? AND deletedAt IS NULL LIMIT 1",
            arrayOf(id)
        )

        return cursor.use {
            if (it.moveToFirst()) {
                val entry = cursorToEntry(it)
                attachRelations(listOf(entry)).firstOrNull()
            } else {
                null
            }
        }
    }

    fun findByDate(date: String): List<JournalEntry> {
        val db = dbManager.getDb()
        val cursor = db.rawQuery(
            "SELECT * FROM entries WHERE date = ? AND deletedAt IS NULL ORDER BY createdAt ASC",
            arrayOf(date)
        )

        val list = mutableListOf<JournalEntry>()
        cursor.use {
            while (it.moveToNext()) {
                list.add(cursorToEntry(it))
            }
        }
        return attachRelations(list)
    }

    fun findPage(cursorDate: String?, limit: Int, cursorCreatedAt: String? = null): List<JournalEntry> {
        val db = dbManager.getDb()
        val (sql, args) = when {
            cursorDate != null && cursorCreatedAt != null -> {
                "SELECT * FROM entries WHERE deletedAt IS NULL AND (date < ? OR (date = ? AND createdAt < ?)) ORDER BY date DESC, createdAt DESC LIMIT ?" to
                    arrayOf(cursorDate, cursorDate, cursorCreatedAt, limit.toString())
            }
            cursorDate != null -> {
                "SELECT * FROM entries WHERE deletedAt IS NULL AND date < ? ORDER BY date DESC, createdAt DESC LIMIT ?" to
                    arrayOf(cursorDate, limit.toString())
            }
            else -> {
                "SELECT * FROM entries WHERE deletedAt IS NULL ORDER BY date DESC, createdAt DESC LIMIT ?" to
                    arrayOf(limit.toString())
            }
        }

        val cursor = db.rawQuery(sql, args)
        val list = mutableListOf<JournalEntry>()
        cursor.use {
            while (it.moveToNext()) {
                list.add(cursorToEntry(it))
            }
        }
        return attachRelations(list)
    }

    fun search(queryText: String, limit: Int = 40): List<SearchResult> {
        val clean = queryText.trim()
        if (clean.length < 2) return emptyList()

        val db = dbManager.getDb()
        // Format for FTS5 prefix match: strip user trailing '*' and quotes so "term*" works cleanly
        val words = clean.split("\\s+".toRegex())
            .map { it.replace("\"", "").trimEnd('*').trim() }
            .filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()

        val ftsQuery = words.joinToString(" AND ") { "\"$it\"*" }

        val rawResults = mutableListOf<Pair<JournalEntry, Pair<String, Double>>>()
        val entries = mutableListOf<JournalEntry>()

        try {
            val sql = """
                SELECT e.*, snippet(fts_entries, 3, '<b>', '</b>', '…', 32) AS snippet, rank
                FROM fts_entries
                JOIN entries e ON fts_entries.entryId = e.id
                WHERE fts_entries MATCH ? AND e.deletedAt IS NULL
                ORDER BY rank
                LIMIT ?
            """.trimIndent()

            val cursor = db.rawQuery(sql, arrayOf(ftsQuery, limit.toString()))
            cursor.use {
                val snippetIdx = it.getColumnIndex("snippet")
                val rankIdx = it.getColumnIndex("rank")
                while (it.moveToNext()) {
                    val entry = cursorToEntry(it)
                    val snippet = if (snippetIdx >= 0) it.getString(snippetIdx) ?: "" else ""
                    val rank = if (rankIdx >= 0) it.getDouble(rankIdx) else 0.0
                    entries.add(entry)
                    rawResults.add(Pair(entry, Pair(snippet, rank)))
                }
            }
        } catch (_: Exception) {
            // Safe LIKE fallback for punctuation-only or malformed FTS queries
            val likeArg = "%$clean%"
            val fallbackSql = """
                SELECT * FROM entries
                WHERE deletedAt IS NULL AND (title LIKE ? OR body LIKE ?)
                ORDER BY date DESC, createdAt DESC
                LIMIT ?
            """.trimIndent()
            val cursor = db.rawQuery(fallbackSql, arrayOf(likeArg, likeArg, limit.toString()))
            cursor.use {
                while (it.moveToNext()) {
                    val entry = cursorToEntry(it)
                    entries.add(entry)
                    rawResults.add(Pair(entry, Pair(entry.body, 0.0)))
                }
            }
        }

        val enrichedMap = attachRelations(entries).associateBy { it.id }
        return rawResults.map { (entry, meta) ->
            val enriched = enrichedMap[entry.id] ?: entry
            SearchResult(entry = enriched, snippet = meta.first, rank = meta.second)
        }
    }

    fun getAllTags(): List<String> {
        val db = dbManager.getDb()
        val sql = """
            SELECT DISTINCT t.name
            FROM tags t
            JOIN entry_tags et ON et.tagId = t.id
            JOIN entries e ON e.id = et.entryId
            WHERE e.deletedAt IS NULL AND t.deletedAt IS NULL
            ORDER BY t.name ASC
        """.trimIndent()

        val cursor = db.rawQuery(sql, null)
        val list = mutableListOf<String>()
        cursor.use {
            while (it.moveToNext()) {
                list.add(it.getString(0))
            }
        }
        return list
    }

    fun findByTag(tag: String): List<JournalEntry> {
        val clean = tag.replace("^#+".toRegex(), "").trim().lowercase()
        if (clean.isEmpty()) return emptyList()

        val db = dbManager.getDb()
        val sql = """
            SELECT e.*
            FROM entries e
            JOIN entry_tags et ON et.entryId = e.id
            JOIN tags t ON t.id = et.tagId
            WHERE t.name = ? AND e.deletedAt IS NULL AND t.deletedAt IS NULL
            ORDER BY e.date DESC, e.createdAt DESC
        """.trimIndent()

        val cursor = db.rawQuery(sql, arrayOf(clean))
        val list = mutableListOf<JournalEntry>()
        cursor.use {
            while (it.moveToNext()) {
                list.add(cursorToEntry(it))
            }
        }
        return attachRelations(list)
    }

    fun rebuildFts() {
        val db = dbManager.getDb()
        db.execSQL("INSERT INTO fts_entries(fts_entries) VALUES('rebuild');")
    }

    private fun saveTagsForEntry(entryId: String, tagNames: List<String>) {
        val db = dbManager.getDb()
        val now = DateUtils.nowISO()

        db.delete("entry_tags", "entryId = ?", arrayOf(entryId))

        for (raw in tagNames) {
            val name = raw.replace("^#+".toRegex(), "").trim().lowercase()
            if (name.isEmpty()) continue

            val tagId = UUID.randomUUID().toString()
            val tagVals = ContentValues().apply {
                put("id", tagId)
                put("name", name)
                put("createdAt", now)
                put("updatedAt", now)
            }
            db.insertWithOnConflict("tags", null, tagVals, SQLiteDatabase.CONFLICT_IGNORE)

            // Query id of existing or inserted tag
            val cur = db.rawQuery("SELECT id FROM tags WHERE name = ? LIMIT 1", arrayOf(name))
            var resolvedId: String? = null
            if (cur.moveToFirst()) {
                resolvedId = cur.getString(0)
            }
            cur.close()

            if (resolvedId != null) {
                val etVals = ContentValues().apply {
                    put("entryId", entryId)
                    put("tagId", resolvedId)
                    put("createdAt", now)
                }
                db.insertWithOnConflict("entry_tags", null, etVals, SQLiteDatabase.CONFLICT_IGNORE)
            }
        }
    }

    private fun attachRelations(entries: List<JournalEntry>): List<JournalEntry> {
        if (entries.isEmpty()) return entries
        val db = dbManager.getDb()

        val entryIds = entries.map { it.id }
        val tagsByEntry = mutableMapOf<String, MutableList<Tag>>()
        val mediaByEntry = mutableMapOf<String, MutableList<MediaAttachment>>()

        // Chunk IDs cleanly below SQLite's 999 host-parameter limit
        for (chunk in entryIds.chunked(500)) {
            val placeholders = chunk.joinToString(",") { "?" }
            val chunkArgs = chunk.toTypedArray()

            // Attach tags
            val tagSql = """
                SELECT et.entryId, t.id, t.name, t.color, t.createdAt, t.updatedAt, t.deletedAt
                FROM entry_tags et
                JOIN tags t ON et.tagId = t.id
                WHERE et.entryId IN ($placeholders) AND t.deletedAt IS NULL
                ORDER BY t.name ASC
            """.trimIndent()

            db.rawQuery(tagSql, chunkArgs).use {
                val entryIdIdx = it.getColumnIndex("entryId")
                val idIdx = it.getColumnIndex("id")
                val nameIdx = it.getColumnIndex("name")
                val colorIdx = it.getColumnIndex("color")
                val cIdx = it.getColumnIndex("createdAt")
                val uIdx = it.getColumnIndex("updatedAt")
                val dIdx = it.getColumnIndex("deletedAt")

                while (it.moveToNext()) {
                    val eId = it.getString(entryIdIdx)
                    val tag = Tag(
                        id = it.getString(idIdx),
                        name = it.getString(nameIdx),
                        color = if (colorIdx >= 0) it.getString(colorIdx) else null,
                        createdAt = it.getString(cIdx),
                        updatedAt = it.getString(uIdx),
                        deletedAt = if (dIdx >= 0) it.getString(dIdx) else null
                    )
                    tagsByEntry.getOrPut(eId) { mutableListOf() }.add(tag)
                }
            }

            // Attach media
            val mediaSql = """
                SELECT * FROM media
                WHERE entryId IN ($placeholders) AND deletedAt IS NULL
                ORDER BY sortOrder ASC, createdAt ASC
            """.trimIndent()

            db.rawQuery(mediaSql, chunkArgs).use {
                val idIdx = it.getColumnIndex("id")
                val eIdIdx = it.getColumnIndex("entryId")
                val typeIdx = it.getColumnIndex("mediaType")
                val mimeIdx = it.getColumnIndex("mimeType")
                val fileIdx = it.getColumnIndex("fileName")
                val sizeIdx = it.getColumnIndex("fileSizeBytes")
                val origSizeIdx = it.getColumnIndex("originalSizeBytes")
                val wIdx = it.getColumnIndex("width")
                val hIdx = it.getColumnIndex("height")
                val durIdx = it.getColumnIndex("durationMs")
                val thumbIdx = it.getColumnIndex("thumbnailId")
                val sortIdx = it.getColumnIndex("sortOrder")
                val cIdx = it.getColumnIndex("createdAt")
                val uIdx = it.getColumnIndex("updatedAt")
                val dIdx = it.getColumnIndex("deletedAt")

                while (it.moveToNext()) {
                    val eId = it.getString(eIdIdx)
                    val attachment = MediaAttachment(
                        id = it.getString(idIdx),
                        entryId = eId,
                        mediaType = MediaType.fromString(it.getString(typeIdx)),
                        mimeType = it.getString(mimeIdx),
                        fileName = it.getString(fileIdx),
                        fileSizeBytes = it.getLong(sizeIdx),
                        originalSizeBytes = it.getLong(origSizeIdx),
                        width = if (wIdx >= 0 && !it.isNull(wIdx)) it.getInt(wIdx) else null,
                        height = if (hIdx >= 0 && !it.isNull(hIdx)) it.getInt(hIdx) else null,
                        durationMs = if (durIdx >= 0 && !it.isNull(durIdx)) it.getLong(durIdx) else null,
                        thumbnailId = if (thumbIdx >= 0) it.getString(thumbIdx) else null,
                        sortOrder = if (sortIdx >= 0) it.getInt(sortIdx) else 0,
                        createdAt = it.getString(cIdx),
                        updatedAt = it.getString(uIdx),
                        deletedAt = if (dIdx >= 0) it.getString(dIdx) else null
                    )
                    mediaByEntry.getOrPut(eId) { mutableListOf() }.add(attachment)
                }
            }
        }

        return entries.map { e ->
            val tags = tagsByEntry[e.id] ?: emptyList()
            val media = mediaByEntry[e.id] ?: emptyList()
            e.copy(tags = tags, media = media)
        }
    }

    private fun cursorToEntry(cursor: android.database.Cursor): JournalEntry {
        val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
        val date = cursor.getString(cursor.getColumnIndexOrThrow("date"))
        val titleIdx = cursor.getColumnIndex("title")
        val title = if (titleIdx >= 0 && !cursor.isNull(titleIdx)) cursor.getString(titleIdx) else null
        val body = cursor.getString(cursor.getColumnIndexOrThrow("body"))
        val wordCount = cursor.getInt(cursor.getColumnIndexOrThrow("wordCount"))
        val entryType = EntryType.fromString(cursor.getString(cursor.getColumnIndexOrThrow("entryType")))
        val localDateIdx = cursor.getColumnIndex("localDate")
        val localDate = if (localDateIdx >= 0 && !cursor.isNull(localDateIdx)) cursor.getString(localDateIdx) else date
        val createdAt = cursor.getString(cursor.getColumnIndexOrThrow("createdAt"))
        val updatedAt = cursor.getString(cursor.getColumnIndexOrThrow("updatedAt"))
        val deletedAtIdx = cursor.getColumnIndex("deletedAt")
        val deletedAt = if (deletedAtIdx >= 0 && !cursor.isNull(deletedAtIdx)) cursor.getString(deletedAtIdx) else null

        return JournalEntry(
            id = id,
            date = date,
            title = title,
            body = body,
            wordCount = wordCount,
            entryType = entryType,
            localDate = localDate,
            createdAt = createdAt,
            updatedAt = updatedAt,
            deletedAt = deletedAt
        )
    }
}
