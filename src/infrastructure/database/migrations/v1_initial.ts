// src/infrastructure/database/migrations/v1_initial.ts
/**
 * Migration v1 — Initial schema
 *
 * Creates all tables for the LifeVault MVP:
 *   entries, moods, daily_summary, media, tags, entry_tags,
 *   fts_entries (FTS5 with unicode61 tokenizer), vault_settings
 *
 * FTS5 tokenizer: unicode61 (no Porter stemming)
 *   - Correct Unicode word splitting for Bengali, Hindi, English, mixed scripts
 *   - Exact-match search; prefix search via MATCH 'term*'
 */
import type { DB } from '@op-engineering/op-sqlite';

export async function runV1Initial(db: DB): Promise<void> {

  // ── entries ────────────────────────────────────────────────────────────────
  await db.execute(`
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
      CHECK (entryType IN ('journal','note','memory')),
      CHECK (date GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]')
    );
  `);
  await db.execute(`CREATE INDEX IF NOT EXISTS idx_entries_date      ON entries(date)      WHERE deletedAt IS NULL;`);
  await db.execute(`CREATE INDEX IF NOT EXISTS idx_entries_localDate ON entries(localDate) WHERE deletedAt IS NULL;`);
  await db.execute(`CREATE INDEX IF NOT EXISTS idx_entries_updatedAt ON entries(updatedAt);`);
  await db.execute(`CREATE INDEX IF NOT EXISTS idx_entries_deletedAt ON entries(deletedAt);`);

  // ── moods ──────────────────────────────────────────────────────────────────
  await db.execute(`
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
  `);
  await db.execute(`CREATE INDEX IF NOT EXISTS idx_moods_date ON moods(date) WHERE deletedAt IS NULL;`);
  await db.execute(`CREATE INDEX IF NOT EXISTS idx_moods_year ON moods(substr(date,1,4)) WHERE deletedAt IS NULL;`);

  // ── daily_summary ──────────────────────────────────────────────────────────
  await db.execute(`
    CREATE TABLE IF NOT EXISTS daily_summary (
      date       TEXT PRIMARY KEY NOT NULL,
      mood       INTEGER,
      color      TEXT,
      entryCount INTEGER NOT NULL DEFAULT 0,
      mediaCount INTEGER NOT NULL DEFAULT 0,
      wordCount  INTEGER NOT NULL DEFAULT 0,
      updatedAt  TEXT NOT NULL
    );
  `);
  await db.execute(`CREATE INDEX IF NOT EXISTS idx_ds_year  ON daily_summary(substr(date,1,4));`);
  await db.execute(`CREATE INDEX IF NOT EXISTS idx_ds_month ON daily_summary(substr(date,1,7));`);

  // ── media ──────────────────────────────────────────────────────────────────
  await db.execute(`
    CREATE TABLE IF NOT EXISTS media (
      id                TEXT PRIMARY KEY NOT NULL,
      entryId           TEXT NOT NULL REFERENCES entries(id) ON DELETE RESTRICT,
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
  `);
  await db.execute(`CREATE INDEX IF NOT EXISTS idx_media_entryId ON media(entryId) WHERE deletedAt IS NULL;`);

  // ── tags ───────────────────────────────────────────────────────────────────
  await db.execute(`
    CREATE TABLE IF NOT EXISTS tags (
      id        TEXT PRIMARY KEY NOT NULL,
      name      TEXT NOT NULL UNIQUE,
      color     TEXT,
      createdAt TEXT NOT NULL,
      updatedAt TEXT NOT NULL,
      deletedAt TEXT
    );
  `);
  await db.execute(`
    CREATE TABLE IF NOT EXISTS entry_tags (
      entryId   TEXT NOT NULL REFERENCES entries(id) ON DELETE CASCADE,
      tagId     TEXT NOT NULL REFERENCES tags(id)    ON DELETE CASCADE,
      createdAt TEXT NOT NULL,
      PRIMARY KEY (entryId, tagId)
    );
  `);

  // ── FTS5 — unicode61 tokenizer (no Porter stemming) ───────────────────────
  // Correct for Bengali, Hindi, English, and mixed-language entries.
  // Use MATCH 'term*' for prefix search across all scripts.
  await db.execute(`
    CREATE VIRTUAL TABLE IF NOT EXISTS fts_entries USING fts5(
      entryId   UNINDEXED,
      date      UNINDEXED,
      title,
      body,
      content='',
      tokenize='unicode61'
    );
  `);

  // FTS5 sync triggers
  await db.execute(`
    CREATE TRIGGER IF NOT EXISTS entries_ai AFTER INSERT ON entries
    WHEN new.deletedAt IS NULL
    BEGIN
      INSERT INTO fts_entries(entryId, date, title, body)
      VALUES (new.id, new.date, new.title, new.body);
    END;
  `);
  await db.execute(`
    CREATE TRIGGER IF NOT EXISTS entries_ad AFTER UPDATE OF deletedAt ON entries
    WHEN new.deletedAt IS NOT NULL AND old.deletedAt IS NULL
    BEGIN
      INSERT INTO fts_entries(fts_entries, entryId, date, title, body)
      VALUES ('delete', old.id, old.date, old.title, old.body);
    END;
  `);
  await db.execute(`
    CREATE TRIGGER IF NOT EXISTS entries_au AFTER UPDATE ON entries
    WHEN new.deletedAt IS NULL
    BEGIN
      INSERT INTO fts_entries(fts_entries, entryId, date, title, body)
      VALUES ('delete', old.id, old.date, old.title, old.body);
      INSERT INTO fts_entries(entryId, date, title, body)
      VALUES (new.id, new.date, new.title, new.body);
    END;
  `);

  // ── vault_settings ─────────────────────────────────────────────────────────
  await db.execute(`
    CREATE TABLE IF NOT EXISTS vault_settings (
      key       TEXT PRIMARY KEY NOT NULL,
      value     TEXT NOT NULL,
      updatedAt TEXT NOT NULL
    );
  `);
  // Insert each default setting row individually (one statement per execute)
  await db.execute(
    `INSERT OR IGNORE INTO vault_settings (key, value, updatedAt) VALUES ('securityLevel', '"standard"', datetime('now'))`,
  );
  await db.execute(
    `INSERT OR IGNORE INTO vault_settings (key, value, updatedAt) VALUES ('sessionLockTimeoutMs', '300000', datetime('now'))`,
  );
  await db.execute(
    `INSERT OR IGNORE INTO vault_settings (key, value, updatedAt) VALUES ('defaultMoodPalette', '"system"', datetime('now'))`,
  );
}
