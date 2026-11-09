import type { DB } from '@op-engineering/op-sqlite';
import type { DailySummary, DayPixel, ISODate, MoodLevel, YearPixelMap } from '@domain/entities';

import { calculateStreakStats, type StreakStats, type VaultStats } from '@shared/utils/streakHelper';

interface SummaryRow {
  date: string; mood: number | null; color: string | null;
  entryCount: number; mediaCount: number; wordCount: number; updatedAt: string;
}

function rowToSummary(row: SummaryRow): DailySummary {
  return {
    date: row.date, mood: (row.mood ?? null) as MoodLevel | null,
    color: row.color ?? null, entryCount: row.entryCount,
    mediaCount: row.mediaCount, wordCount: row.wordCount, updatedAt: row.updatedAt,
  };
}

export class SqliteDailySummaryRepository {
  constructor(private readonly db: DB) {}

  async findByDate(date: ISODate): Promise<DailySummary | null> {
    const res = await this.db.execute(
      `SELECT * FROM daily_summary WHERE date = ? LIMIT 1`, [date],
    );
    const row = res.rows?.[0] as SummaryRow | undefined;
    return row ? rowToSummary(row) : null;
  }

  async findByYear(year: string): Promise<DailySummary[]> {
    const res = await this.db.execute(
      `SELECT * FROM daily_summary WHERE substr(date,1,4) = ? ORDER BY date ASC`, [year],
    );
    return ((res.rows ?? []) as unknown as SummaryRow[]).map(rowToSummary);
  }

  /**
   * Recompute the daily_summary row for a single date.
   * Called after any entry/mood/media mutation.
   */
  async refresh(date: ISODate): Promise<void> {
    await this.db.execute(
      `INSERT INTO daily_summary (date, mood, color, entryCount, mediaCount, wordCount, updatedAt)
       SELECT
         ? AS date,
         (SELECT mood  FROM moods   WHERE date=? AND deletedAt IS NULL LIMIT 1),
         (SELECT color FROM moods   WHERE date=? AND deletedAt IS NULL LIMIT 1),
         (SELECT COUNT(*) FROM entries WHERE date=? AND deletedAt IS NULL),
         (SELECT COUNT(*) FROM media
            JOIN entries e ON media.entryId=e.id
            WHERE e.date=? AND media.deletedAt IS NULL AND e.deletedAt IS NULL),
         (SELECT COALESCE(SUM(wordCount),0) FROM entries WHERE date=? AND deletedAt IS NULL),
         datetime('now')
       ON CONFLICT(date) DO UPDATE SET
         mood=excluded.mood, color=excluded.color,
         entryCount=excluded.entryCount, mediaCount=excluded.mediaCount,
         wordCount=excluded.wordCount, updatedAt=excluded.updatedAt`,
      [date, date, date, date, date, date],
    );
  }

  async bulkRefresh(dates: ISODate[]): Promise<void> {
    for (const date of dates) {
      await this.refresh(date);
    }
  }

  async getYearPixelMap(year: string): Promise<YearPixelMap> {
    const summaries = await this.findByYear(year);
    const map: YearPixelMap = new Map();
    for (const s of summaries) {
      map.set(s.date, {
        date: s.date, mood: s.mood, color: s.color,
        entryCount: s.entryCount, wordCount: s.wordCount, mediaCount: s.mediaCount,
      } satisfies DayPixel);
    }
    return map;
  }

  async countTotalDays(): Promise<number> {
    const res = await this.db.execute(
      `SELECT COUNT(*) as count FROM daily_summary WHERE entryCount > 0`
    );
    const row = res.rows?.[0] as any;
    return row?.count ?? 0;
  }

  async getStreakStats(referenceDate: string): Promise<StreakStats> {
    const res = await this.db.execute(
      `SELECT date FROM daily_summary WHERE entryCount > 0 ORDER BY date DESC`
    );
    const dates = ((res.rows ?? []) as unknown as Array<{ date: string }>).map(r => r.date);
    return calculateStreakStats(dates, referenceDate);
  }

  async getVaultStats(referenceDate: string): Promise<VaultStats> {
    const streak = await this.getStreakStats(referenceDate);
    const res = await this.db.execute(
      `SELECT 
         COUNT(DISTINCT date) as totalDays,
         COALESCE(SUM(entryCount), 0) as totalEntries,
         COALESCE(SUM(wordCount), 0) as totalWords
       FROM daily_summary 
       WHERE entryCount > 0`
    );
    const row = res.rows?.[0] as any;
    return {
      currentStreak: streak.currentStreak,
      longestStreak: streak.longestStreak,
      totalDays: Number(row?.totalDays ?? 0),
      totalEntries: Number(row?.totalEntries ?? 0),
      totalWords: Number(row?.totalWords ?? 0),
    };
  }
}
