import type { DB } from '@op-engineering/op-sqlite';
import type {
  JournalEntry,
  SearchQuery,
  SearchResult,
  MoodRecord,
  Tag,
  ISODate,
  UUID,
  MediaAttachment,
} from '@domain/entities';
import { generateId } from '@shared/utils/uuid';
import { nowISO, todayLocalDate, countWords } from '@shared/utils/dateHelpers';

export interface CreateEntryInput {
  date: string;
  title?: string | null;
  body: string;
  entryType?: JournalEntry['entryType'];
  tags?: string[];
}

export interface UpdateEntryInput {
  id: string;
  title?: string | null;
  body: string;
  entryType?: JournalEntry['entryType'];
  tags?: string[];
}

// Raw DB row shape
interface EntryRow {
  id: string; date: string; title: string | null; body: string;
  wordCount: number; entryType: string; createdAt: string;
  updatedAt: string; localDate: string; deletedAt: string | null;
  mood?: number | null; color?: string | null;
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

export class SqliteJournalRepository {
  constructor(private readonly db: DB) {}

  async createEntry(input: CreateEntryInput): Promise<JournalEntry> {
    const now = nowISO();
    const entry: JournalEntry = {
      id: generateId(),
      date: input.date,
      title: input.title?.trim() || null,
      body: input.body,
      wordCount: countWords(input.body),
      entryType: input.entryType ?? 'journal',
      localDate: todayLocalDate(),
      createdAt: now,
      updatedAt: now,
      deletedAt: null,
      media: [],
      tags: [],
    };
    await this.save(entry);
    if (input.tags && input.tags.length > 0) {
      await this.saveTagsForEntry(entry.id, input.tags);
    }
    await this.attachRelations([entry]);
    return entry;
  }

  async updateEntry(input: UpdateEntryInput): Promise<JournalEntry | null> {
    const existing = await this.findById(input.id);
    if (!existing) return null;
    const now = nowISO();
    const updated: JournalEntry = {
      ...existing,
      title: input.title !== undefined ? (input.title?.trim() || null) : existing.title,
      body: input.body,
      wordCount: countWords(input.body),
      entryType: input.entryType ?? existing.entryType,
      updatedAt: now,
    };
    await this.save(updated);
    if (input.tags !== undefined) {
      await this.saveTagsForEntry(updated.id, input.tags);
    }
    await this.attachRelations([updated]);
    return updated;
  }

  async deleteEntry(id: UUID): Promise<void> {
    await this.softDelete(id, nowISO());
  }

  async findById(id: UUID): Promise<JournalEntry | null> {
    const result = await this.db.execute(
      `SELECT * FROM entries WHERE id = ? AND deletedAt IS NULL LIMIT 1`,
      [id],
    );
    const row = result.rows?.[0] as EntryRow | undefined;
    if (!row) return null;
    const entry = rowToEntry(row);
    await this.attachRelations([entry]);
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
    await this.attachRelations(entries);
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
    await this.attachRelations(entries);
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
      
    await this.attachRelations(searchResults.map(sr => sr.entry));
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

  async getAllTags(): Promise<string[]> {
    const result = await this.db.execute(
      `SELECT DISTINCT t.name
       FROM tags t
       JOIN entry_tags et ON et.tagId = t.id
       JOIN entries e ON e.id = et.entryId
       WHERE e.deletedAt IS NULL AND t.deletedAt IS NULL
       ORDER BY t.name ASC`
    );
    const rows = (result.rows ?? []) as unknown as Array<{ name: string }>;
    return rows.map(r => r.name);
  }

  async findByTag(tag: string): Promise<JournalEntry[]> {
    const clean = tag.replace(/^#+/, '').trim().toLowerCase();
    if (!clean) return [];
    const result = await this.db.execute(
      `SELECT e.*
       FROM entries e
       JOIN entry_tags et ON et.entryId = e.id
       JOIN tags t ON t.id = et.tagId
       WHERE t.name = ? AND e.deletedAt IS NULL AND t.deletedAt IS NULL
       ORDER BY e.date DESC, e.createdAt DESC`,
      [clean]
    );
    const entries = ((result.rows ?? []) as unknown as EntryRow[]).map(rowToEntry);
    await this.attachRelations(entries);
    return entries;
  }

  private async attachTags(entries: JournalEntry[]): Promise<void> {
    if (entries.length === 0) return;
    const CHUNK_SIZE = 250;
    const tagsByEntry = new Map<string, Tag[]>();
    for (let i = 0; i < entries.length; i += CHUNK_SIZE) {
      const chunk = entries.slice(i, i + CHUNK_SIZE);
      const placeholders = chunk.map(() => '?').join(',');
      const ids = chunk.map(e => e.id);
      const result = await this.db.execute(
        `SELECT et.entryId, t.id, t.name, t.color, t.createdAt, t.updatedAt, t.deletedAt
         FROM entry_tags et
         JOIN tags t ON et.tagId = t.id
         WHERE et.entryId IN (${placeholders}) AND t.deletedAt IS NULL
         ORDER BY t.name ASC`,
        ids,
      );
      const rows = (result.rows ?? []) as unknown as Array<{
        entryId: string;
        id: string;
        name: string;
        color: string | null;
        createdAt: string;
        updatedAt: string;
        deletedAt: string | null;
      }>;
      
      for (const r of rows) {
        if (!tagsByEntry.has(r.entryId)) {
          tagsByEntry.set(r.entryId, []);
        }
        tagsByEntry.get(r.entryId)!.push({
          id: r.id,
          name: r.name,
          color: r.color,
          createdAt: r.createdAt,
          updatedAt: r.updatedAt,
          deletedAt: r.deletedAt,
        });
      }
    }
    
    for (const entry of entries) {
      entry.tags = tagsByEntry.get(entry.id) ?? [];
    }
  }

  private async attachRelations(entries: JournalEntry[]): Promise<void> {
    if (entries.length === 0) return;
    await Promise.all([
      this.attachTags(entries),
      this.attachMedia(entries),
    ]);
  }

  private async attachMedia(entries: JournalEntry[]): Promise<void> {
    if (entries.length === 0) return;
    const CHUNK_SIZE = 250;
    const mediaByEntry = new Map<string, MediaAttachment[]>();
    for (let i = 0; i < entries.length; i += CHUNK_SIZE) {
      const chunk = entries.slice(i, i + CHUNK_SIZE);
      const placeholders = chunk.map(() => '?').join(',');
      const ids = chunk.map(e => e.id);
      const result = await this.db.execute(
        `SELECT * FROM media WHERE entryId IN (${placeholders}) AND deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC`,
        ids,
      );
      const rows = (result.rows ?? []) as unknown as Array<{
        id: string;
        entryId: string;
        mediaType: string;
        mimeType: string;
        fileName: string;
        fileSizeBytes: number;
        originalSizeBytes: number;
        width: number | null;
        height: number | null;
        durationMs: number | null;
        thumbnailId: string | null;
        sortOrder: number;
        createdAt: string;
        updatedAt: string;
        deletedAt: string | null;
      }>;

      for (const r of rows) {
        if (!mediaByEntry.has(r.entryId)) {
          mediaByEntry.set(r.entryId, []);
        }
        mediaByEntry.get(r.entryId)!.push({
          id: r.id,
          entryId: r.entryId,
          mediaType: r.mediaType as MediaAttachment['mediaType'],
          mimeType: r.mimeType,
          fileName: r.fileName,
          fileSizeBytes: r.fileSizeBytes,
          originalSizeBytes: r.originalSizeBytes,
          width: r.width,
          height: r.height,
          durationMs: r.durationMs,
          thumbnailId: r.thumbnailId,
          sortOrder: r.sortOrder,
          createdAt: r.createdAt,
          updatedAt: r.updatedAt,
          deletedAt: r.deletedAt,
        });
      }
    }

    for (const entry of entries) {
      entry.media = mediaByEntry.get(entry.id) ?? [];
    }
  }

  private async saveTagsForEntry(entryId: string, tagNames: string[]): Promise<void> {
    const now = nowISO();
    await this.db.execute(`DELETE FROM entry_tags WHERE entryId = ?`, [entryId]);

    for (const rawName of tagNames) {
      const cleanName = rawName.replace(/^#+/, '').trim().toLowerCase();
      if (!cleanName) continue;

      await this.db.execute(
        `INSERT OR IGNORE INTO tags (id, name, createdAt, updatedAt) VALUES (?, ?, ?, ?)`,
        [generateId(), cleanName, now, now],
      );

      const res = await this.db.execute(
        `SELECT id FROM tags WHERE name = ? LIMIT 1`,
        [cleanName],
      );
      const tagId = (res.rows?.[0] as any)?.id as string | undefined;
      if (tagId) {
        await this.db.execute(
          `INSERT OR IGNORE INTO entry_tags (entryId, tagId, createdAt) VALUES (?, ?, ?)`,
          [entryId, tagId, now],
        );
      }
    }
  }
}
