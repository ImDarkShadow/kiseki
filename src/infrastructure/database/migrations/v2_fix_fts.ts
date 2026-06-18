import type { DB } from '@op-engineering/op-sqlite';

export async function runV2FixFts(db: DB): Promise<void> {
  // Drop the old triggers first
  await db.execute('DROP TRIGGER IF EXISTS entries_ai');
  await db.execute('DROP TRIGGER IF EXISTS entries_ad');
  await db.execute('DROP TRIGGER IF EXISTS entries_au');

  // Drop the broken contentless FTS table
  await db.execute('DROP TABLE IF EXISTS fts_entries');

  // Recreate the FTS table as a normal FTS5 table (not contentless)
  // This allows the snippet() function to work and correctly stores entryId
  await db.execute(`
    CREATE VIRTUAL TABLE IF NOT EXISTS fts_entries USING fts5(
      entryId   UNINDEXED,
      date      UNINDEXED,
      title,
      body,
      tokenize='unicode61'
    );
  `);

  // Recreate triggers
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
      DELETE FROM fts_entries WHERE entryId = old.id;
    END;
  `);

  await db.execute(`
    CREATE TRIGGER IF NOT EXISTS entries_au AFTER UPDATE ON entries
    WHEN new.deletedAt IS NULL
    BEGIN
      DELETE FROM fts_entries WHERE entryId = old.id;
      INSERT INTO fts_entries(entryId, date, title, body)
      VALUES (new.id, new.date, new.title, new.body);
    END;
  `);

  // Backfill existing entries into the new FTS table
  await db.execute(`
    INSERT INTO fts_entries(entryId, date, title, body)
    SELECT id, date, title, body FROM entries WHERE deletedAt IS NULL;
  `);
}
