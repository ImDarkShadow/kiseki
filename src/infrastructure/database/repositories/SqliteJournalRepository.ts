// src/infrastructure/database/repositories/SqliteJournalRepository.ts
import type { DB } from '@op-engineering/op-sqlite';
import type {
  IJournalRepository,
} from '@domain/repositories/IJournalRepository';
import type {
  JournalEntry,
  SearchQuery,
  SearchResult,
  MoodRecord,
  MediaAttachment,
  Tag,
  ISODate,
  UUID,
} from '@domain/entities';

// Raw DB row shape
interface EntryRow {
  id: string; date: string; title: string | null; body: string;
  wordCount: number; entryType: string; createdAt: string;
  updatedAt: string; localDate: string; deletedAt: string | null;
  mood?: number | null; color?: string | null;
}

interface MediaRow {
  id: string; entryId: string; mediaType: string; mimeType: string;
  fileName: string; fileSizeBytes: number; originalSizeBytes: number;
  width: number | null; height: number | null; durationMs: number | null;
  thumbnailId: string | null; sortOrder: number;
  createdAt: string; updatedAt: string; deletedAt: string | null;
}

function rowToMedia(row: MediaRow): MediaAttachment {
  return {
    id: row.id,
    entryId: row.entryId,
    mediaType: row.mediaType as MediaAttachment['mediaType'],
    mimeType: row.mimeType,
    fileName: row.fileName,
    fileSizeBytes: row.fileSizeBytes,
    originalSizeBytes: row.originalSizeBytes,
    width: row.width,
    height: row.height,
    durationMs: row.durationMs,
    thumbnailId: row.thumbnailId,
    sortOrder: row.sortOrder,
    createdAt: row.createdAt,
    updatedAt: row.updatedAt,
    deletedAt: row.deletedAt,
  };
}

function rowToEntry(row: EntryRow): JournalEntry {
  return {
    id: row.id,
    date: row.date,
    title: row.title ?? null,
    body: row.body,
    wordCount: row.wordCount,
    entryType: row.entryType as JournalEntry['entryType'],
    localDate: row.localDate,
    createdAt: row.createdAt,
    updatedAt: row.updatedAt,
    deletedAt: row.deletedAt ?? null,
    media: [],
    tags: [],
  };
}

export class SqliteJournalRepository implements IJournalRepository {
  constructor(private readonly db: DB) {}

  async findById(id: UUID): Promise<JournalEntry | null> {
    const result = await this.db.execute(
      `SELECT * FROM entries WHERE id = ? AND deletedAt IS NULL LIMIT 1`,
      [id],
    );
    const row = result.rows?.[0] as EntryRow | undefined;
    if (!row) return null;
    const entry = rowToEntry(row);
    await this.attachMedia([entry]);
    return entry;
  }

  async findByDate(date: ISODate): Promise<JournalEntry[]> {
    const result = await this.db.execute(
      `SELECT e.* FROM entries e
       WHERE e.date = ? AND e.deletedAt IS NULL
       ORDER BY e.createdAt ASC`,
      [date],
    );
    const entries = ((result.rows ?? []) as unknown as EntryRow[]).map(rowToEntry);
    await this.attachMedia(entries);
    return entries;
  }

  async findPage(cursor: string | null, limit: number): Promise<JournalEntry[]> {
    const sql = cursor
      ? `SELECT e.*, ds.mood, ds.color
         FROM entries e
         LEFT JOIN daily_summary ds ON ds.date = e.date
         WHERE e.deletedAt IS NULL AND e.date < ?
         ORDER BY e.date DESC, e.createdAt DESC
         LIMIT ?`
      : `SELECT e.*, ds.mood, ds.color
         FROM entries e
         LEFT JOIN daily_summary ds ON ds.date = e.date
         WHERE e.deletedAt IS NULL
         ORDER BY e.date DESC, e.createdAt DESC
         LIMIT ?`;
    const params = cursor ? [cursor, limit] : [limit];
    const result = await this.db.execute(sql, params);
    const entries = ((result.rows ?? []) as unknown as EntryRow[]).map(rowToEntry);
    await this.attachMedia(entries);
    return entries;
  }

  async search(query: SearchQuery): Promise<SearchResult[]> {
    if (!query.text.trim()) return [];

    // Sanitize user input for FTS5: split by space, remove quotes, wrap each word in quotes, and append *
    // This turns "hello world" into '"hello"* AND "world"*' for a robust prefix search.
    const words = query.text.trim().split(/\s+/).filter(Boolean);
    const ftsQuery = words.map(w => `"${w.replace(/"/g, '')}"*`).join(' AND ');

    const conditions: string[] = ['e.deletedAt IS NULL'];
    const params: (string | number)[] = [ftsQuery];

    if (query.dateFrom) { conditions.push(`e.date >= ?`); params.push(query.dateFrom); }
    if (query.dateTo)   { conditions.push(`e.date <= ?`); params.push(query.dateTo); }

    const where = conditions.join(' AND ');
    
    // Push cursor BEFORE limit, as the SQL statement expects `e.date < ?` before `LIMIT ?`
    if (query.cursor) params.push(query.cursor);
    params.push(query.limit);

    const sql = `
      SELECT
        e.*,
        snippet(fts_entries, 3, '<b>', '</b>', '...', 32) AS snippet,
        rank
      FROM fts_entries
      JOIN entries e ON fts_entries.entryId = e.id
      WHERE fts_entries MATCH ? AND ${where}
      ${query.cursor ? 'AND e.date < ?' : ''}
      ORDER BY rank
      LIMIT ?
    `;

    const result = await this.db.execute(sql, params);
    const searchResults = ((result.rows ?? []) as unknown as Array<EntryRow & { snippet: string; rank: number }>)
      .map(row => ({
        entry: rowToEntry(row),
        snippet: row.snippet ?? '',
        rank: row.rank ?? 0,
      }));
      
    await this.attachMedia(searchResults.map(sr => sr.entry));
    return searchResults;
  }

  async save(entry: JournalEntry): Promise<void> {
    await this.db.execute(
      `INSERT INTO entries
         (id, date, title, body, wordCount, entryType, createdAt, updatedAt, localDate, deletedAt)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(id) DO UPDATE SET
         title     = excluded.title,
         body      = excluded.body,
         wordCount = excluded.wordCount,
         entryType = excluded.entryType,
         updatedAt = excluded.updatedAt,
         localDate = excluded.localDate,
         deletedAt = excluded.deletedAt`,
      [
        entry.id, entry.date, entry.title ?? null, entry.body,
        entry.wordCount, entry.entryType, entry.createdAt,
        entry.updatedAt, entry.localDate, entry.deletedAt ?? null,
      ],
    );
  }

  async softDelete(id: UUID, deletedAt: string): Promise<void> {
    await this.db.execute(
      `UPDATE entries SET deletedAt = ?, updatedAt = ? WHERE id = ?`,
      [deletedAt, deletedAt, id],
    );
  }

  async rebuildFts(): Promise<void> {
    await this.db.execute(
      `INSERT INTO fts_entries(fts_entries) VALUES('rebuild')`,
    );
  }

  private async attachMedia(entries: JournalEntry[]): Promise<void> {
    if (entries.length === 0) return;
    const entryIds = entries.map(e => `'${e.id}'`).join(',');
    const result = await this.db.execute(
      `SELECT * FROM media WHERE entryId IN (${entryIds}) AND deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC`
    );
    const mediaRows = ((result.rows ?? []) as unknown as MediaRow[]).map(rowToMedia);
    
    // Group by entryId
    const mediaByEntry = new Map<string, MediaAttachment[]>();
    for (const media of mediaRows) {
      if (!mediaByEntry.has(media.entryId)) {
        mediaByEntry.set(media.entryId, []);
      }
      mediaByEntry.get(media.entryId)!.push(media);
    }
    
    // Assign to entries
    for (const entry of entries) {
      entry.media = mediaByEntry.get(entry.id) ?? [];
    }
  }
}
