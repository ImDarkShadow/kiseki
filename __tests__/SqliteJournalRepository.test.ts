import { SqliteJournalRepository } from '../src/infrastructure/database/repositories/SqliteJournalRepository';

describe('SqliteJournalRepository', () => {
  let mockDb: any;
  let repo: SqliteJournalRepository;

  beforeEach(() => {
    mockDb = {
      execute: jest.fn().mockImplementation((sql: string, params: any[]) => {
        if (sql.includes('SELECT * FROM entries WHERE id = ?')) {
          return Promise.resolve({
            rows: [
              {
                id: params[0],
                date: '2026-09-27',
                title: 'Test Entry',
                body: 'Hello world #reflection',
                wordCount: 3,
                entryType: 'journal',
                localDate: '2026-09-27',
                createdAt: '2026-09-27T00:00:00Z',
                updatedAt: '2026-09-27T00:00:00Z',
                deletedAt: null,
              },
            ],
          });
        }
        if (sql.includes('SELECT et.entryId')) {
          return Promise.resolve({
            rows: [
              {
                entryId: 'e1',
                id: 't1',
                name: 'reflection',
                color: null,
                createdAt: '2026-09-27T00:00:00Z',
                updatedAt: '2026-09-27T00:00:00Z',
                deletedAt: null,
              },
            ],
          });
        }
        if (sql.includes('SELECT * FROM media WHERE entryId IN')) {
          return Promise.resolve({ rows: [] });
        }
        return Promise.resolve({ rows: [] });
      }),
    };

    repo = new SqliteJournalRepository(mockDb);
  });

  test('findById returns entry with attached parameterized relations', async () => {
    const entry = await repo.findById('e1');
    expect(entry).not.toBeNull();
    expect(entry?.title).toBe('Test Entry');
    expect(entry?.tags).toBeDefined();
    expect(entry?.media).toBeDefined();
    expect(mockDb.execute).toHaveBeenCalledWith(
      expect.stringContaining('SELECT et.entryId, t.id, t.name'),
      ['e1'],
    );
  });

  test('save executes parameterized INSERT / ON CONFLICT', async () => {
    await repo.save({
      id: 'e2',
      date: '2026-09-27',
      title: 'Title',
      body: 'Content',
      wordCount: 1,
      entryType: 'journal',
      localDate: '2026-09-27',
      createdAt: '2026-09-27T00:00:00Z',
      updatedAt: '2026-09-27T00:00:00Z',
      deletedAt: null,
      media: [],
      tags: [],
    });

    expect(mockDb.execute).toHaveBeenCalledWith(
      expect.stringContaining('INSERT INTO entries'),
      expect.arrayContaining(['e2', '2026-09-27', 'Title', 'Content']),
    );
  });
});
