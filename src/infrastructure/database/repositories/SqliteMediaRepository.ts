// src/infrastructure/database/repositories/SqliteMediaRepository.ts
import type { DB } from '@op-engineering/op-sqlite';
import type { MediaAttachment, UUID } from '@domain/entities';

interface MediaRow {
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

export class SqliteMediaRepository {
  constructor(private readonly db: DB) {}

  async findByEntryId(entryId: UUID): Promise<MediaAttachment[]> {
    const result = await this.db.execute(
      `SELECT * FROM media WHERE entryId = ? AND deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC`,
      [entryId],
    );
    return ((result.rows ?? []) as unknown as MediaRow[]).map(rowToMedia);
  }

  async findById(id: UUID): Promise<MediaAttachment | null> {
    const result = await this.db.execute(
      `SELECT * FROM media WHERE id = ? AND deletedAt IS NULL LIMIT 1`,
      [id],
    );
    const row = result.rows?.[0] as MediaRow | undefined;
    return row ? rowToMedia(row) : null;
  }

  async save(media: MediaAttachment): Promise<void> {
    await this.db.execute(
      `INSERT INTO media
         (id, entryId, mediaType, mimeType, fileName, fileSizeBytes, originalSizeBytes, width, height, durationMs, thumbnailId, sortOrder, createdAt, updatedAt, deletedAt)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(id) DO UPDATE SET
         entryId = excluded.entryId,
         mediaType = excluded.mediaType,
         mimeType = excluded.mimeType,
         fileName = excluded.fileName,
         fileSizeBytes = excluded.fileSizeBytes,
         originalSizeBytes = excluded.originalSizeBytes,
         width = excluded.width,
         height = excluded.height,
         durationMs = excluded.durationMs,
         thumbnailId = excluded.thumbnailId,
         sortOrder = excluded.sortOrder,
         updatedAt = excluded.updatedAt,
         deletedAt = excluded.deletedAt`,
      [
        media.id,
        media.entryId,
        media.mediaType,
        media.mimeType,
        media.fileName,
        media.fileSizeBytes,
        media.originalSizeBytes,
        media.width ?? null,
        media.height ?? null,
        media.durationMs ?? null,
        media.thumbnailId ?? null,
        media.sortOrder,
        media.createdAt,
        media.updatedAt,
        media.deletedAt ?? null,
      ],
    );
  }

  async softDelete(id: UUID, deletedAt: string): Promise<void> {
    await this.db.execute(
      `UPDATE media SET deletedAt = ?, updatedAt = ? WHERE id = ?`,
      [deletedAt, deletedAt, id],
    );
  }

  async delete(id: UUID): Promise<void> {
    await this.db.execute(`DELETE FROM media WHERE id = ?`, [id]);
  }
}
