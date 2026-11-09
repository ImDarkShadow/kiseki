jest.mock('react-native-fs', () => ({
  CachesDirectoryPath: '/mock/cache',
  DocumentDirectoryPath: '/mock/docs',
  readFile: jest.fn(),
  writeFile: jest.fn(),
}));

import { ExportImportService } from '../src/infrastructure/backup/ExportImportService';
import RNFS from 'react-native-fs';

describe('ExportImportService', () => {
  let mockDb: any;
  let mockDbManager: any;
  let mockCryptoService: any;
  let mockKeychainService: any;
  let mockSummaryRepo: any;
  let mockJournalRepo: any;
  let mockVaultStorage: any;
  let service: ExportImportService;

  beforeEach(() => {
    mockDb = {
      execute: jest.fn().mockResolvedValue({ rows: [] }),
    };
    mockDbManager = {
      getDb: jest.fn().mockReturnValue(mockDb),
    };
    mockCryptoService = {
      randomBytes: jest.fn().mockReturnValue(Buffer.from('0123456789abcdef')),
      deriveKey: jest.fn().mockResolvedValue(Buffer.alloc(32, 1)),
      encryptMedia: jest.fn().mockResolvedValue(Buffer.from('encrypted_payload')),
      decryptMedia: jest.fn().mockResolvedValue(
        Buffer.from(
          JSON.stringify({
            entries: [{ id: 'e1', date: '2026-09-11', title: 'Test', body: 'Hello' }],
            moods: [{ id: 'm1', date: '2026-09-11', mood: 4, color: '#43a047' }],
          }),
        ),
      ),
    };
    mockKeychainService = {
      masterKey: Buffer.alloc(32, 2),
    };
    mockSummaryRepo = {
      refresh: jest.fn().mockResolvedValue(undefined),
    };
    mockJournalRepo = {
      rebuildFts: jest.fn().mockResolvedValue(undefined),
    };

    mockVaultStorage = {
      getOriginalsDir: jest.fn().mockResolvedValue('/mock/docs/vault/media/originals'),
    };

    service = new ExportImportService(
      mockDbManager,
      mockCryptoService,
      mockKeychainService,
      mockVaultStorage,
      mockSummaryRepo,
      mockJournalRepo,
    );
  });

  test('inspectBackupFile recognizes encrypted .kvault backup', async () => {
    (RNFS.readFile as jest.Mock).mockResolvedValueOnce(
      JSON.stringify({
        format: 'kiseki_vault_backup',
        version: 1,
        exportedAt: '2026-09-11T12:00:00Z',
        encryptedPayloadBase64: 'ZW5jcnlwdGVk',
      }),
    );

    const meta = await service.inspectBackupFile('/fake/backup.kvault');
    expect(meta.isEncrypted).toBe(true);
    expect(meta.exportedAt).toBe('2026-09-11T12:00:00Z');
  });

  test('inspectBackupFile recognizes plain JSON backup', async () => {
    (RNFS.readFile as jest.Mock).mockResolvedValueOnce(
      JSON.stringify({
        format: 'kiseki_plain_export',
        version: 1,
        entries: [{ id: '1', date: '2026-09-11', body: 'Test' }],
        moods: [{ id: 'm1', date: '2026-09-11', mood: 3 }],
      }),
    );

    const meta = await service.inspectBackupFile('/fake/export.json');
    expect(meta.isEncrypted).toBe(false);
    expect(meta.entryCount).toBe(1);
    expect(meta.moodCount).toBe(1);
  });

  test('restorePayload inserts entries, moods, refreshes summary, and rebuilds FTS', async () => {
    const payload = {
      entries: [
        { id: 'entry-1', date: '2026-09-11', title: 'A Day', body: 'Writing in Kiseki' },
      ],
      moods: [
        { id: 'mood-1', date: '2026-09-11', mood: 5, color: '#1e88e5' },
      ],
    };

    const res = await service.restorePayload(payload);

    expect(res.entriesImported).toBe(1);
    expect(res.moodsImported).toBe(1);
    expect(mockDb.execute).toHaveBeenCalledWith('BEGIN TRANSACTION');
    expect(mockDb.execute).toHaveBeenCalledWith('COMMIT');
    expect(mockSummaryRepo.refresh).toHaveBeenCalledWith('2026-09-11');
    expect(mockJournalRepo.rebuildFts).toHaveBeenCalledTimes(1);
  });
});
