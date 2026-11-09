import { SqliteMediaRepository } from '../src/infrastructure/database/repositories/SqliteMediaRepository';
import type { MediaAttachment } from '../src/domain/entities';

describe('SqliteMediaRepository', () => {
  let mockDb: any;
  let repo: SqliteMediaRepository;

  beforeEach(() => {
    mockDb = {
      execute: jest.fn().mockResolvedValue({ rows: [] }),
    };
    repo = new SqliteMediaRepository(mockDb);
  });

  it('saves media attachment using ON CONFLICT update', async () => {
    const media: MediaAttachment = {
      id: 'm1',
      entryId: 'e1',
      mediaType: 'photo',
      mimeType: 'image/jpeg',
      fileName: 'm1.enc',
      fileSizeBytes: 1024,
      originalSizeBytes: 2048,
      width: 800,
      height: 600,
      durationMs: null,
      thumbnailId: null,
      sortOrder: 0,
      createdAt: '2026-09-22T00:00:00.000Z',
      updatedAt: '2026-09-22T00:00:00.000Z',
      deletedAt: null,
    };

    await repo.save(media);

    expect(mockDb.execute).toHaveBeenCalledWith(
      expect.stringContaining('INSERT INTO media'),
      expect.arrayContaining(['m1', 'e1', 'photo', 'image/jpeg', 'm1.enc', 1024, 2048]),
    );
  });

  it('finds media by entryId ordered by sortOrder and createdAt', async () => {
    mockDb.execute.mockResolvedValueOnce({
      rows: [
        {
          id: 'm1',
          entryId: 'e1',
          mediaType: 'photo',
          mimeType: 'image/jpeg',
          fileName: 'm1.enc',
          fileSizeBytes: 1024,
          originalSizeBytes: 2048,
          width: 800,
          height: 600,
          durationMs: null,
          thumbnailId: null,
          sortOrder: 0,
          createdAt: '2026-09-22T00:00:00.000Z',
          updatedAt: '2026-09-22T00:00:00.000Z',
          deletedAt: null,
        },
      ],
    });

    const results = await repo.findByEntryId('e1');
    expect(results).toHaveLength(1);
    expect(results[0]?.id).toBe('m1');
    expect(results[0]?.mediaType).toBe('photo');
    expect(mockDb.execute).toHaveBeenCalledWith(
      expect.stringContaining('WHERE entryId = ? AND deletedAt IS NULL'),
      ['e1'],
    );
  });

  it('finds media by id', async () => {
    mockDb.execute.mockResolvedValueOnce({
      rows: [
        {
          id: 'm1',
          entryId: 'e1',
          mediaType: 'video',
          mimeType: 'video/mp4',
          fileName: 'm1.enc',
          fileSizeBytes: 5000,
          originalSizeBytes: 5000,
          width: 1920,
          height: 1080,
          durationMs: 45000,
          thumbnailId: null,
          sortOrder: 1,
          createdAt: '2026-09-22T00:00:00.000Z',
          updatedAt: '2026-09-22T00:00:00.000Z',
          deletedAt: null,
        },
      ],
    });

    const res = await repo.findById('m1');
    expect(res).not.toBeNull();
    expect(res?.mediaType).toBe('video');
    expect(res?.durationMs).toBe(45000);
  });

  it('soft deletes media', async () => {
    await repo.softDelete('m1', '2026-09-22T01:00:00.000Z');
    expect(mockDb.execute).toHaveBeenCalledWith(
      expect.stringContaining('UPDATE media SET deletedAt = ?, updatedAt = ? WHERE id = ?'),
      ['2026-09-22T01:00:00.000Z', '2026-09-22T01:00:00.000Z', 'm1'],
    );
  });

  it('permanently deletes media', async () => {
    await repo.delete('m1');
    expect(mockDb.execute).toHaveBeenCalledWith(
      expect.stringContaining('DELETE FROM media WHERE id = ?'),
      ['m1'],
    );
  });
});
