import type { DB } from '@op-engineering/op-sqlite';
import type { MoodRecord, ISODate, UUID, MoodLevel } from '@domain/entities';
import { MOOD_PALETTE } from '@domain/entities';
import { generateId } from '@shared/utils/uuid';
import { nowISO } from '@shared/utils/dateHelpers';

interface MoodRow {
  id: string; date: string; mood: number; color: string;
  note: string | null; entryId: string | null;
  createdAt: string; updatedAt: string; deletedAt: string | null;
}

function rowToMood(row: MoodRow): MoodRecord {
  return {
    id: row.id, date: row.date, mood: row.mood as MoodRecord['mood'],
    color: row.color, note: row.note ?? null, entryId: row.entryId ?? null,
    createdAt: row.createdAt, updatedAt: row.updatedAt, deletedAt: row.deletedAt ?? null,
  };
}

export class SqliteMoodRepository {
  constructor(private readonly db: DB) {}

  async setMood(date: ISODate, level: MoodLevel, note?: string): Promise<MoodRecord> {
    const existing = await this.findByDate(date);
    const now = nowISO();
    const mood: MoodRecord = {
      id: existing?.id ?? generateId(),
      date,
      mood: level,
      color: MOOD_PALETTE[level],
      note: note !== undefined ? note : (existing?.note ?? null),
      entryId: existing?.entryId ?? null,
      createdAt: existing?.createdAt ?? now,
      updatedAt: now,
      deletedAt: null,
    };
    await this.save(mood);
    return mood;
  }

  async findByDate(date: ISODate): Promise<MoodRecord | null> {
    const res = await this.db.execute(
      `SELECT * FROM moods WHERE date = ? AND deletedAt IS NULL LIMIT 1`, [date],
    );
    const row = res.rows?.[0] as MoodRow | undefined;
    return row ? rowToMood(row) : null;
  }

  async findByYear(year: string): Promise<MoodRecord[]> {
    const res = await this.db.execute(
      `SELECT * FROM moods WHERE substr(date,1,4) = ? AND deletedAt IS NULL ORDER BY date ASC`,
      [year],
    );
    return ((res.rows ?? []) as unknown as MoodRow[]).map(rowToMood);
  }

  async save(mood: MoodRecord): Promise<void> {
    await this.db.execute(
      `INSERT INTO moods (id, date, mood, color, note, entryId, createdAt, updatedAt, deletedAt)
       VALUES (?,?,?,?,?,?,?,?,?)
       ON CONFLICT(id) DO UPDATE SET
         mood=excluded.mood, color=excluded.color, note=excluded.note,
         entryId=excluded.entryId, updatedAt=excluded.updatedAt, deletedAt=excluded.deletedAt`,
      [mood.id, mood.date, mood.mood, mood.color, mood.note ?? null,
       mood.entryId ?? null, mood.createdAt, mood.updatedAt, mood.deletedAt ?? null],
    );
  }

  async softDelete(id: UUID, deletedAt: string): Promise<void> {
    await this.db.execute(
      `UPDATE moods SET deletedAt=?, updatedAt=? WHERE id=?`, [deletedAt, deletedAt, id],
    );
  }
}
