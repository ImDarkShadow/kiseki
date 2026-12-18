package com.kiseki.app.data.backup

import android.content.Context
import android.database.Cursor
import android.util.Base64
import com.kiseki.app.data.crypto.CryptoEngine
import com.kiseki.app.data.crypto.SessionKeyHolder
import com.kiseki.app.data.db.DatabaseManager
import com.kiseki.app.data.repository.DailySummaryRepository
import com.kiseki.app.data.repository.JournalRepository
import com.kiseki.app.data.storage.VaultStorage
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.util.DateUtils
import net.zetetic.database.sqlcipher.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class BackupMetadata(
    val isEncrypted: Boolean,
    val exportedAt: String? = null,
    val entryCount: Int = 0,
    val moodCount: Int = 0,
    val mediaCount: Int = 0,
    val canAutoDecryptWithSessionKey: Boolean = false,
    val payload: JSONObject? = null
)

data class ImportResult(
    val entriesImported: Int,
    val moodsImported: Int,
    val mediaImported: Int
)

class ExportImportService(
    private val context: Context,
    private val dbManager: DatabaseManager,
    private val storage: VaultStorage,
    private val sessionKeyHolder: SessionKeyHolder,
    private val summaryRepo: DailySummaryRepository,
    private val journalRepo: JournalRepository
) {

    fun exportEncryptedVault(password: String? = null): File {
        val db = dbManager.getDb()
        val today = DateUtils.todayLocalDate()

        // 1. Gather all data
        val dataPayload = JSONObject().apply {
            put("format", "kiseki_vault_backup")
            put("version", 1)
            put("exportedAt", DateUtils.nowISO())

            // entries
            val entriesArr = JSONArray()
            val entriesCur = db.rawQuery("SELECT * FROM entries WHERE deletedAt IS NULL ORDER BY date ASC, createdAt ASC", null)
            entriesCur.use {
                while (it.moveToNext()) {
                    val obj = JSONObject()
                    for (i in 0 until it.columnCount) {
                        val name = it.getColumnName(i)
                        if (!it.isNull(i)) obj.put(name, it.getString(i))
                    }
                    entriesArr.put(obj)
                }
            }
            put("entries", entriesArr)

            // moods
            val moodsArr = JSONArray()
            val moodsCur = db.rawQuery("SELECT * FROM moods WHERE deletedAt IS NULL ORDER BY date ASC", null)
            moodsCur.use {
                while (it.moveToNext()) {
                    val obj = JSONObject()
                    for (i in 0 until it.columnCount) {
                        val name = it.getColumnName(i)
                        if (!it.isNull(i)) obj.put(name, it.getString(i))
                    }
                    moodsArr.put(obj)
                }
            }
            put("moods", moodsArr)

            // tags
            val tagsArr = JSONArray()
            val tagsCur = db.rawQuery("SELECT * FROM tags WHERE deletedAt IS NULL", null)
            tagsCur.use {
                while (it.moveToNext()) {
                    val obj = JSONObject()
                    for (i in 0 until it.columnCount) {
                        val name = it.getColumnName(i)
                        if (!it.isNull(i)) obj.put(name, it.getString(i))
                    }
                    tagsArr.put(obj)
                }
            }
            put("tags", tagsArr)

            // entry_tags
            val etArr = JSONArray()
            val etCur = db.rawQuery("SELECT * FROM entry_tags", null)
            etCur.use {
                while (it.moveToNext()) {
                    val obj = JSONObject()
                    for (i in 0 until it.columnCount) {
                        val name = it.getColumnName(i)
                        if (!it.isNull(i)) obj.put(name, it.getString(i))
                    }
                    etArr.put(obj)
                }
            }
            put("entryTags", etArr)

            // media with base64 files
            val mediaArr = JSONArray()
            val mediaCur = db.rawQuery("SELECT * FROM media WHERE deletedAt IS NULL", null)
            mediaCur.use {
                while (it.moveToNext()) {
                    val obj = JSONObject()
                    for (i in 0 until it.columnCount) {
                        val name = it.getColumnName(i)
                        if (!it.isNull(i)) obj.put(name, it.getString(i))
                    }
                    val fileName = obj.optString("fileName")
                    if (fileName.isNotEmpty()) {
                        val mediaFile = storage.getMediaFile(fileName)
                        if (mediaFile.exists()) {
                            val bytes = mediaFile.readBytes()
                            obj.put("fileBase64", Base64.encodeToString(bytes, Base64.NO_WRAP))
                        }
                    }
                    mediaArr.put(obj)
                }
            }
            put("media", mediaArr)
        }

        val jsonBytes = dataPayload.toString().toByteArray(Charsets.UTF_8)

        val (key, saltHex, isCustomPassword) = if (!password.isNullOrBlank()) {
            val salt = CryptoEngine.randomBytes(32)
            val derived = CryptoEngine.argon2id(
                password = password,
                salt = salt,
                memoryCostKB = Constants.ARGON2_MEMORY_KB,
                timeCost = Constants.ARGON2_TIME_COST,
                parallelism = Constants.ARGON2_PARALLELISM,
                outputLengthBytes = Constants.ARGON2_KEY_LEN_BYTES
            )
            Triple(derived, CryptoEngine.bytesToHex(salt), true)
        } else {
            val currentSaltHex = try {
                if (storage.metaFile.exists()) {
                    JSONObject(storage.metaFile.readText(Charsets.UTF_8))
                        .optJSONObject("kdf")
                        ?.optString("saltHex")
                        ?.takeIf { it.isNotEmpty() }
                } else null
            } catch (_: Exception) {
                null
            }
            Triple(sessionKeyHolder.masterKey, currentSaltHex, false)
        }

        val encryptedBlob = try {
            CryptoEngine.encryptBytes(jsonBytes, key)
        } finally {
            if (isCustomPassword) key.fill(0)
        }

        val envelope = JSONObject().apply {
            put("format", "kiseki_vault_backup")
            put("version", 1)
            put("exportedAt", dataPayload.getString("exportedAt"))
            if (saltHex != null) put("saltHex", saltHex)
            put("usesMasterKey", !isCustomPassword)
            put("encryptedPayloadBase64", Base64.encodeToString(encryptedBlob, Base64.NO_WRAP))
        }

        val destFile = File(context.cacheDir, "kiseki_backup_$today.kvault")
        destFile.writeText(envelope.toString(2), Charsets.UTF_8)
        return destFile
    }

    fun exportMarkdown(): File {
        val db = dbManager.getDb()
        val today = DateUtils.todayLocalDate()

        val entriesCur = db.rawQuery("SELECT * FROM entries WHERE deletedAt IS NULL ORDER BY date ASC, createdAt ASC", null)
        val moodsCur = db.rawQuery("SELECT date, mood FROM moods WHERE deletedAt IS NULL", null)
        val moodMap = mutableMapOf<String, Int>()
        moodsCur.use {
            while (it.moveToNext()) {
                moodMap[it.getString(0)] = it.getInt(1)
            }
        }

        val sb = StringBuilder()
        sb.append("# KISEKI JOURNAL EXPORT\n")
        sb.append("*Exported on ${DateUtils.formatDate(today)}*\n\n")
        sb.append("---\n\n")

        var count = 0
        var currentDate = ""

        entriesCur.use {
            val dateIdx = it.getColumnIndexOrThrow("date")
            val titleIdx = it.getColumnIndex("title")
            val bodyIdx = it.getColumnIndexOrThrow("body")

            while (it.moveToNext()) {
                count++
                val date = it.getString(dateIdx)
                val title = if (titleIdx >= 0 && !it.isNull(titleIdx)) it.getString(titleIdx) else null
                val body = it.getString(bodyIdx)

                if (date != currentDate) {
                    currentDate = date
                    val moodLevel = moodMap[currentDate]
                    val moodLabel = moodLevel?.let { Constants.MOOD_LABELS[com.kiseki.app.domain.model.MoodLevel.fromInt(it)] }

                    sb.append("## 📅 $currentDate\n")
                    if (moodLabel != null) {
                        sb.append("**Mood**: $moodLabel\n\n")
                    }
                }

                if (!title.isNullOrBlank()) {
                    sb.append("### ${title.trim()}\n\n")
                }
                sb.append("$body\n\n")
                sb.append("---\n\n")
            }
        }

        if (count == 0) {
            sb.append("*No journal entries recorded.*\n")
        }

        val destFile = File(context.cacheDir, "kiseki_journal_$today.md")
        destFile.writeText(sb.toString(), Charsets.UTF_8)
        return destFile
    }

    fun exportJson(): File {
        val db = dbManager.getDb()
        val today = DateUtils.todayLocalDate()

        val dataPayload = JSONObject().apply {
            put("format", "kiseki_plain_export")
            put("version", 1)
            put("exportedAt", DateUtils.nowISO())

            val activeQueries = mapOf(
                "entries" to "SELECT * FROM entries WHERE deletedAt IS NULL ORDER BY date ASC, createdAt ASC",
                "moods" to "SELECT * FROM moods WHERE deletedAt IS NULL ORDER BY date ASC",
                "tags" to "SELECT * FROM tags WHERE deletedAt IS NULL",
                "entry_tags" to "SELECT et.* FROM entry_tags et JOIN entries e ON e.id = et.entryId JOIN tags t ON t.id = et.tagId WHERE e.deletedAt IS NULL AND t.deletedAt IS NULL",
                "media" to "SELECT m.* FROM media m JOIN entries e ON e.id = m.entryId WHERE m.deletedAt IS NULL AND e.deletedAt IS NULL"
            )
            for ((table, sql) in activeQueries) {
                val arr = JSONArray()
                val cur = db.rawQuery(sql, null)
                cur.use {
                    while (it.moveToNext()) {
                        val obj = JSONObject()
                        for (i in 0 until it.columnCount) {
                            val name = it.getColumnName(i)
                            if (!it.isNull(i)) obj.put(name, it.getString(i))
                        }
                        arr.put(obj)
                    }
                }
                put(table, arr)
            }
        }

        val destFile = File(context.cacheDir, "kiseki_export_$today.json")
        destFile.writeText(dataPayload.toString(2), Charsets.UTF_8)
        return destFile
    }

    fun inspectBackupFile(file: File): BackupMetadata {
        val content = file.readText(Charsets.UTF_8)
        val json = JSONObject(content)

        if (json.optString("format") == "kiseki_vault_backup" && json.has("encryptedPayloadBase64")) {
            val saltHex = json.optString("saltHex", "")
            val usesMasterKey = json.optBoolean("usesMasterKey", saltHex.isEmpty())
            return BackupMetadata(
                isEncrypted = true,
                exportedAt = if (json.has("exportedAt")) json.getString("exportedAt") else null,
                canAutoDecryptWithSessionKey = usesMasterKey || saltHex.isEmpty()
            )
        }

        if (json.has("entries")) {
            val entriesArr = json.optJSONArray("entries")
            val moodsArr = json.optJSONArray("moods")
            val mediaArr = json.optJSONArray("media")
            return BackupMetadata(
                isEncrypted = false,
                exportedAt = if (json.has("exportedAt")) json.getString("exportedAt") else null,
                entryCount = entriesArr?.length() ?: 0,
                moodCount = moodsArr?.length() ?: 0,
                mediaCount = mediaArr?.length() ?: 0,
                payload = json
            )
        }

        throw IllegalArgumentException("Unrecognized backup file format. Expected .kvault or .json backup.")
    }

    fun decryptEncryptedBackup(file: File, password: String?): BackupMetadata {
        val content = file.readText(Charsets.UTF_8)
        val json = JSONObject(content)
        val encryptedB64 = json.optString("encryptedPayloadBase64")
        if (encryptedB64.isEmpty()) throw IllegalArgumentException("Invalid encrypted backup structure.")

        val encryptedBlob = Base64.decode(encryptedB64, Base64.NO_WRAP)
        val saltHex = json.optString("saltHex", "")

        var derivedTemporary = false
        val key: ByteArray = if (saltHex.isNotEmpty() && !password.isNullOrBlank()) {
            val salt = CryptoEngine.hexToBytes(saltHex)
            derivedTemporary = true
            CryptoEngine.argon2id(
                password = password,
                salt = salt,
                memoryCostKB = Constants.ARGON2_MEMORY_KB,
                timeCost = Constants.ARGON2_TIME_COST,
                parallelism = Constants.ARGON2_PARALLELISM,
                outputLengthBytes = Constants.ARGON2_KEY_LEN_BYTES
            )
        } else if (saltHex.isEmpty() && !password.isNullOrBlank()) {
            derivedTemporary = true
            CryptoEngine.argon2id(
                password = password,
                salt = ByteArray(0),
                memoryCostKB = Constants.ARGON2_MEMORY_KB,
                timeCost = Constants.ARGON2_TIME_COST,
                parallelism = Constants.ARGON2_PARALLELISM,
                outputLengthBytes = Constants.ARGON2_KEY_LEN_BYTES
            )
        } else {
            sessionKeyHolder.masterKey
        }

        val decryptedBytes = try {
            CryptoEngine.decryptBytes(encryptedBlob, key)
        } finally {
            if (derivedTemporary) key.fill(0)
        }
        val decryptedJson = JSONObject(String(decryptedBytes, Charsets.UTF_8))
        val entriesArr = decryptedJson.optJSONArray("entries")
        val moodsArr = decryptedJson.optJSONArray("moods")
        val mediaArr = decryptedJson.optJSONArray("media")

        return BackupMetadata(
            isEncrypted = false,
            exportedAt = if (decryptedJson.has("exportedAt")) decryptedJson.getString("exportedAt") else null,
            entryCount = entriesArr?.length() ?: 0,
            moodCount = moodsArr?.length() ?: 0,
            mediaCount = mediaArr?.length() ?: 0,
            payload = decryptedJson
        )
    }

    fun restorePayload(payload: JSONObject): ImportResult {
        val db = dbManager.getDb()
        val entries = payload.optJSONArray("entries") ?: JSONArray()
        val moods = payload.optJSONArray("moods") ?: JSONArray()
        val tags = payload.optJSONArray("tags") ?: JSONArray()
        val entryTags = payload.optJSONArray("entryTags")
            ?: payload.optJSONArray("entry_tags")
            ?: JSONArray()
        val media = payload.optJSONArray("media") ?: JSONArray()

        val affectedDates = mutableSetOf<String>()
        val knownEntryIds = mutableSetOf<String>()
        val knownTagIds = mutableSetOf<String>()
        val tagIdRemap = mutableMapOf<String, String>()
        var importedEntriesCount = 0
        var importedMoodsCount = 0
        var importedMediaCount = 0

        db.beginTransaction()
        try {
            // Seed known IDs with existing entries and tags in DB
            db.rawQuery("SELECT id FROM entries", null).use { cur ->
                while (cur.moveToNext()) {
                    knownEntryIds.add(cur.getString(0))
                }
            }
            db.rawQuery("SELECT id FROM tags", null).use { cur ->
                while (cur.moveToNext()) {
                    knownTagIds.add(cur.getString(0))
                }
            }

            // 1. entries
            for (i in 0 until entries.length()) {
                val e = entries.getJSONObject(i)
                val id = e.optString("id")
                val date = e.optString("date")
                if (id.isEmpty() || date.isEmpty()) continue
                affectedDates.add(date)
                knownEntryIds.add(id)

                val values = android.content.ContentValues().apply {
                    put("id", id)
                    put("date", date)
                    put("title", if (e.has("title") && !e.isNull("title")) e.getString("title") else null)
                    put("body", e.optString("body", ""))
                    put("wordCount", e.optInt("wordCount", 0))
                    put("entryType", e.optString("entryType", "journal"))
                    put("createdAt", e.optString("createdAt", DateUtils.nowISO()))
                    put("updatedAt", e.optString("updatedAt", DateUtils.nowISO()))
                    put("localDate", e.optString("localDate", date))
                    if (e.has("deletedAt") && !e.isNull("deletedAt")) {
                        put("deletedAt", e.getString("deletedAt"))
                    } else {
                        putNull("deletedAt")
                    }
                }
                db.insertWithOnConflict("entries", null, values, SQLiteDatabase.CONFLICT_REPLACE)
                importedEntriesCount++
            }

            // 2. moods
            for (i in 0 until moods.length()) {
                val m = moods.getJSONObject(i)
                val id = m.optString("id")
                val date = m.optString("date")
                val mood = m.optInt("mood", 0)
                if (id.isEmpty() || date.isEmpty() || mood !in 1..5) continue
                affectedDates.add(date)

                val rawEntryId = if (m.has("entryId") && !m.isNull("entryId")) m.getString("entryId") else null
                val validEntryId = rawEntryId?.takeIf { knownEntryIds.contains(it) }

                val values = android.content.ContentValues().apply {
                    put("id", id)
                    put("date", date)
                    put("mood", mood)
                    put("color", m.optString("color", "#22C55E"))
                    put("note", if (m.has("note") && !m.isNull("note")) m.getString("note") else null)
                    put("entryId", validEntryId)
                    put("createdAt", m.optString("createdAt", DateUtils.nowISO()))
                    put("updatedAt", m.optString("updatedAt", DateUtils.nowISO()))
                    if (m.has("deletedAt") && !m.isNull("deletedAt")) {
                        put("deletedAt", m.getString("deletedAt"))
                    } else {
                        putNull("deletedAt")
                    }
                }
                db.insertWithOnConflict("moods", null, values, SQLiteDatabase.CONFLICT_REPLACE)
                importedMoodsCount++
            }

            // 3. tags (resolve existing tag ID by unique name to prevent FK errors in entry_tags)
            for (i in 0 until tags.length()) {
                val t = tags.getJSONObject(i)
                val id = t.optString("id")
                val name = t.optString("name").trim().lowercase()
                if (id.isEmpty() || name.isEmpty()) continue

                val values = android.content.ContentValues().apply {
                    put("id", id)
                    put("name", name)
                    put("color", if (t.has("color") && !t.isNull("color")) t.getString("color") else null)
                    put("createdAt", t.optString("createdAt", DateUtils.nowISO()))
                    put("updatedAt", t.optString("updatedAt", DateUtils.nowISO()))
                    if (t.has("deletedAt") && !t.isNull("deletedAt")) {
                        put("deletedAt", t.getString("deletedAt"))
                    } else {
                        putNull("deletedAt")
                    }
                }
                db.insertWithOnConflict("tags", null, values, SQLiteDatabase.CONFLICT_IGNORE)

                db.rawQuery("SELECT id FROM tags WHERE name = ? LIMIT 1", arrayOf(name)).use { cur ->
                    if (cur.moveToFirst()) {
                        val resolvedId = cur.getString(0)
                        tagIdRemap[id] = resolvedId
                        knownTagIds.add(resolvedId)
                    }
                }
            }

            // 4. entry_tags
            for (i in 0 until entryTags.length()) {
                val et = entryTags.getJSONObject(i)
                val entryId = et.optString("entryId")
                val backupTagId = et.optString("tagId")
                val resolvedTagId = tagIdRemap[backupTagId] ?: backupTagId
                if (entryId.isEmpty() || resolvedTagId.isEmpty() ||
                    !knownEntryIds.contains(entryId) || !knownTagIds.contains(resolvedTagId)
                ) continue

                val values = android.content.ContentValues().apply {
                    put("entryId", entryId)
                    put("tagId", resolvedTagId)
                    put("createdAt", et.optString("createdAt", DateUtils.nowISO()))
                }
                db.insertWithOnConflict("entry_tags", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }

            // 5. media records & files
            for (i in 0 until media.length()) {
                val med = media.getJSONObject(i)
                val id = med.optString("id")
                val entryId = med.optString("entryId")
                val fileName = med.optString("fileName")
                if (id.isEmpty() || entryId.isEmpty() || fileName.isEmpty() || !knownEntryIds.contains(entryId)) continue

                val destMediaFile = try {
                    storage.getMediaFile(fileName)
                } catch (_: SecurityException) {
                    continue
                }

                val values = android.content.ContentValues().apply {
                    put("id", id)
                    put("entryId", entryId)
                    put("mediaType", med.optString("mediaType", "photo"))
                    put("mimeType", med.optString("mimeType", "image/jpeg"))
                    put("fileName", fileName)
                    put("fileSizeBytes", med.optLong("fileSizeBytes", 0L))
                    put("originalSizeBytes", med.optLong("originalSizeBytes", 0L))
                    if (med.has("width") && !med.isNull("width")) put("width", med.getInt("width")) else putNull("width")
                    if (med.has("height") && !med.isNull("height")) put("height", med.getInt("height")) else putNull("height")
                    if (med.has("durationMs") && !med.isNull("durationMs")) put("durationMs", med.getLong("durationMs")) else putNull("durationMs")
                    if (med.has("thumbnailId") && !med.isNull("thumbnailId")) put("thumbnailId", med.getString("thumbnailId")) else putNull("thumbnailId")
                    put("sortOrder", med.optInt("sortOrder", 0))
                    put("createdAt", med.optString("createdAt", DateUtils.nowISO()))
                    put("updatedAt", med.optString("updatedAt", DateUtils.nowISO()))
                    if (med.has("deletedAt") && !med.isNull("deletedAt")) {
                        put("deletedAt", med.getString("deletedAt"))
                    } else {
                        putNull("deletedAt")
                    }
                }
                db.insertWithOnConflict("media", null, values, SQLiteDatabase.CONFLICT_REPLACE)
                importedMediaCount++

                val fileBase64 = med.optString("fileBase64")
                if (fileBase64.isNotEmpty()) {
                    try {
                        val bytes = Base64.decode(fileBase64, Base64.NO_WRAP)
                        destMediaFile.writeBytes(bytes)
                    } catch (_: Exception) {}
                }
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        // 6. Refresh summaries and rebuild FTS
        if (affectedDates.isNotEmpty()) {
            try {
                summaryRepo.bulkRefresh(affectedDates.toList())
            } catch (_: Exception) {}
        }
        try {
            journalRepo.rebuildFts()
        } catch (_: Exception) {}

        return ImportResult(
            entriesImported = importedEntriesCount,
            moodsImported = importedMoodsCount,
            mediaImported = importedMediaCount
        )
    }

    fun inspectBackup(file: File): BackupMetadata = inspectBackupFile(file)

    fun importBackup(file: File, password: String? = null): ImportResult {
        val meta = inspectBackupFile(file)
        val payload = if (meta.isEncrypted) {
            val decrypted = decryptEncryptedBackup(file, password)
            decrypted.payload ?: throw IllegalArgumentException("Failed to decrypt payload")
        } else {
            meta.payload ?: throw IllegalArgumentException("Invalid backup payload")
        }
        return restorePayload(payload)
    }
}
