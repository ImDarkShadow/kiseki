import type { DB } from '@op-engineering/op-sqlite';

export async function runV3FixFtsTriggers(db: DB): Promise<void> {
  // Drop the buggy v2 triggers
  await db.execute('DROP TRIGGER IF EXISTS entries_ad');
  await db.execute('DROP TRIGGER IF EXISTS entries_au');

  // Recreate the DELETE trigger using standard SQL DELETE for a normal FTS table
  await db.execute(`
    CREATE TRIGGER IF NOT EXISTS entries_ad AFTER UPDATE OF deletedAt ON entries
    WHEN new.deletedAt IS NOT NULL AND old.deletedAt IS NULL
    BEGIN
      DELETE FROM fts_entries WHERE entryId = old.id;
    END;
  `);

  // Recreate the UPDATE trigger using standard SQL DELETE + INSERT
  await db.execute(`
    CREATE TRIGGER IF NOT EXISTS entries_au AFTER UPDATE ON entries
    WHEN new.deletedAt IS NULL
    BEGIN
      DELETE FROM fts_entries WHERE entryId = old.id;
      INSERT INTO fts_entries(entryId, date, title, body)
      VALUES (new.id, new.date, new.title, new.body);
    END;
  `);
}
