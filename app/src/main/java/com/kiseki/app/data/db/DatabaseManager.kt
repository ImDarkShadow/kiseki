package com.kiseki.app.data.db

import android.content.Context
import com.kiseki.app.data.crypto.CryptoEngine
import com.kiseki.app.data.storage.VaultStorage
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File

class DatabaseManager(
    private val context: Context,
    private val storage: VaultStorage
) {
    private var db: SQLiteDatabase? = null

    init {
        // Initialize native SQLCipher binaries
        System.loadLibrary("sqlcipher")
    }

    val isOpen: Boolean
        get() = db?.isOpen == true

    fun getDb(): SQLiteDatabase {
        val active = db
        if (active == null || !active.isOpen) {
            throw IllegalStateException("Database is not open. Unlock the vault first.")
        }
        return active
    }

    /**
     * Opens (or creates) the SQLCipher encrypted database using the master key.
     */
    fun open(masterKey: ByteArray) {
        if (isOpen) return

        val keyHex = CryptoEngine.bytesToHex(masterKey)
        val dbFile = storage.dbFile
        dbFile.parentFile?.mkdirs()

        val database = SQLiteDatabase.openOrCreateDatabase(dbFile, keyHex, null, null)

        // Run essential PRAGMAs outside transactions
        database.rawQuery("PRAGMA journal_mode = WAL;", null).close()
        database.execSQL("PRAGMA foreign_keys = ON;")

        this.db = database

        runMigrations(database)
    }

    fun close() {
        try {
            db?.close()
        } catch (_: Exception) {}
        db = null
    }

    private fun runMigrations(database: SQLiteDatabase) {
        val cursor = database.rawQuery("PRAGMA user_version;", null)
        var currentVersion = 0
        if (cursor.moveToFirst()) {
            currentVersion = cursor.getInt(0)
        }
        cursor.close()

        if (currentVersion < 1) {
            database.beginTransaction()
            try {
                createInitialSchema(database)
                database.execSQL("PRAGMA user_version = 2;")
                database.setTransactionSuccessful()
            } finally {
                database.endTransaction()
            }
        } else if (currentVersion < 2) {
            database.beginTransaction()
            try {
                database.execSQL("""
                    CREATE TRIGGER IF NOT EXISTS entries_ad_permanent AFTER DELETE ON entries
                    BEGIN
                      DELETE FROM fts_entries WHERE entryId = old.id;
                    END;
                """.trimIndent())
                database.execSQL("PRAGMA user_version = 2;")
                database.setTransactionSuccessful()
            } finally {
                database.endTransaction()
            }
        }
    }

    private fun createInitialSchema(database: SQLiteDatabase) {
        // entries
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS entries (
              id          TEXT PRIMARY KEY NOT NULL,
              date        TEXT NOT NULL,
              title       TEXT,
              body        TEXT NOT NULL DEFAULT '',
              wordCount   INTEGER NOT NULL DEFAULT 0,
              entryType   TEXT NOT NULL DEFAULT 'journal',
              createdAt   TEXT NOT NULL,
              updatedAt   TEXT NOT NULL,
              localDate   TEXT NOT NULL,
              deletedAt   TEXT,
              CHECK (entryType IN ('journal','note','memory','quote')),
              CHECK (date GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]')
            );
        """.trimIndent())
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_date ON entries(date) WHERE deletedAt IS NULL;")
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_localDate ON entries(localDate) WHERE deletedAt IS NULL;")
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_updatedAt ON entries(updatedAt);")
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_deletedAt ON entries(deletedAt);")

        // moods
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS moods (
              id        TEXT PRIMARY KEY NOT NULL,
              date      TEXT NOT NULL UNIQUE,
              mood      INTEGER NOT NULL,
              color     TEXT NOT NULL,
              note      TEXT,
              entryId   TEXT REFERENCES entries(id) ON DELETE SET NULL,
              createdAt TEXT NOT NULL,
              updatedAt TEXT NOT NULL,
              deletedAt TEXT,
              CHECK (mood BETWEEN 1 AND 5)
            );
        """.trimIndent())
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_moods_date ON moods(date) WHERE deletedAt IS NULL;")
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_moods_year ON moods(substr(date,1,4)) WHERE deletedAt IS NULL;")

        // daily_summary
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS daily_summary (
              date       TEXT PRIMARY KEY NOT NULL,
              mood       INTEGER,
              color      TEXT,
              entryCount INTEGER NOT NULL DEFAULT 0,
              mediaCount INTEGER NOT NULL DEFAULT 0,
              wordCount  INTEGER NOT NULL DEFAULT 0,
              updatedAt  TEXT NOT NULL
            );
        """.trimIndent())
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_ds_year ON daily_summary(substr(date,1,4));")
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_ds_month ON daily_summary(substr(date,1,7));")

        // media
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS media (
              id                TEXT PRIMARY KEY NOT NULL,
              entryId           TEXT NOT NULL REFERENCES entries(id) ON DELETE CASCADE,
              mediaType         TEXT NOT NULL,
              mimeType          TEXT NOT NULL,
              fileName          TEXT NOT NULL,
              fileSizeBytes     INTEGER NOT NULL,
              originalSizeBytes INTEGER NOT NULL,
              width             INTEGER,
              height            INTEGER,
              durationMs        INTEGER,
              thumbnailId       TEXT,
              sortOrder         INTEGER NOT NULL DEFAULT 0,
              createdAt         TEXT NOT NULL,
              updatedAt         TEXT NOT NULL,
              deletedAt         TEXT,
              CHECK (mediaType IN ('photo','video','audio','document'))
            );
        """.trimIndent())
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_media_entryId ON media(entryId) WHERE deletedAt IS NULL;")

        // tags
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS tags (
              id        TEXT PRIMARY KEY NOT NULL,
              name      TEXT NOT NULL UNIQUE,
              color     TEXT,
              createdAt TEXT NOT NULL,
              updatedAt TEXT NOT NULL,
              deletedAt TEXT
            );
        """.trimIndent())
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS entry_tags (
              entryId   TEXT NOT NULL REFERENCES entries(id) ON DELETE CASCADE,
              tagId     TEXT NOT NULL REFERENCES tags(id)    ON DELETE CASCADE,
              createdAt TEXT NOT NULL,
              PRIMARY KEY (entryId, tagId)
            );
        """.trimIndent())

        // FTS5 virtual table using unicode61 tokenizer
        database.execSQL("""
            CREATE VIRTUAL TABLE IF NOT EXISTS fts_entries USING fts5(
              entryId   UNINDEXED,
              date      UNINDEXED,
              title,
              body,
              tokenize='unicode61'
            );
        """.trimIndent())

        // FTS sync triggers
        database.execSQL("""
            CREATE TRIGGER IF NOT EXISTS entries_ai AFTER INSERT ON entries
            WHEN new.deletedAt IS NULL
            BEGIN
              INSERT INTO fts_entries(entryId, date, title, body)
              VALUES (new.id, new.date, new.title, new.body);
            END;
        """.trimIndent())

        database.execSQL("""
            CREATE TRIGGER IF NOT EXISTS entries_ad AFTER UPDATE OF deletedAt ON entries
            WHEN new.deletedAt IS NOT NULL AND old.deletedAt IS NULL
            BEGIN
              DELETE FROM fts_entries WHERE entryId = old.id;
            END;
        """.trimIndent())

        database.execSQL("""
            CREATE TRIGGER IF NOT EXISTS entries_au AFTER UPDATE ON entries
            WHEN new.deletedAt IS NULL
            BEGIN
              DELETE FROM fts_entries WHERE entryId = old.id;
              INSERT INTO fts_entries(entryId, date, title, body)
              VALUES (new.id, new.date, new.title, new.body);
            END;
        """.trimIndent())

        database.execSQL("""
            CREATE TRIGGER IF NOT EXISTS entries_ad_permanent AFTER DELETE ON entries
            BEGIN
              DELETE FROM fts_entries WHERE entryId = old.id;
            END;
        """.trimIndent())

        // vault_settings
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS vault_settings (
              key       TEXT PRIMARY KEY NOT NULL,
              value     TEXT NOT NULL,
              updatedAt TEXT NOT NULL
            );
        """.trimIndent())

        database.execSQL("INSERT OR IGNORE INTO vault_settings (key, value, updatedAt) VALUES ('securityLevel', '\"standard\"', datetime('now'));")
        database.execSQL("INSERT OR IGNORE INTO vault_settings (key, value, updatedAt) VALUES ('sessionLockTimeoutMs', '300000', datetime('now'));")
        database.execSQL("INSERT OR IGNORE INTO vault_settings (key, value, updatedAt) VALUES ('defaultMoodPalette', '\"system\"', datetime('now'));")
    }
}
