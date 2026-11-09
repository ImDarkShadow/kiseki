// src/infrastructure/backup/ExportImportService.ts
import RNFS from 'react-native-fs';
import { Buffer } from 'buffer';
import type { DatabaseManager } from '../database/DatabaseManager';
import type { CryptoService } from '../crypto/CryptoService';
import type { KeychainService } from '../keychain/KeychainService';
import type { InternalVaultStorage } from '../vault/InternalVaultStorage';
import type { SqliteDailySummaryRepository } from '../database/repositories/SqliteDailySummaryRepository';
import type { SqliteJournalRepository } from '../database/repositories/SqliteJournalRepository';
import type { JournalEntry, MoodRecord, MediaAttachment } from '@domain/entities';
import { ARGON2_PRESETS, DEFAULT_SECURITY_LEVEL } from '@shared/constants/CryptoConstants';
import { todayLocalDate } from '@shared/utils/dateHelpers';

export interface VaultBackupPayload {
  format?: string;
  version?: number;
  exportedAt?: string;
  entries: Array<Partial<JournalEntry> & { id?: string; date?: string; title?: string | null; body?: string }>;
  moods?: Array<Partial<Omit<MoodRecord, 'mood'>> & { id?: string; date?: string; mood?: number; color?: string }>;
  tags?: any[];
  entryTags?: any[];
  media?: Array<Partial<MediaAttachment> & { fileBase64?: string }>;
}

export interface BackupMetadata {
  isEncrypted: boolean;
  exportedAt?: string;
  entryCount?: number;
  moodCount?: number;
  mediaCount?: number;
  payload?: VaultBackupPayload;
}

export interface ImportResult {
  entriesImported: number;
  moodsImported: number;
  mediaImported: number;
}

const MOOD_NAMES: Record<number, string> = {
  1: 'Awful',
  2: 'Bad',
  3: 'Neutral',
  4: 'Good',
  5: 'Excellent',
};

export class ExportImportService {
  constructor(
    private readonly dbManager: DatabaseManager,
    private readonly cryptoService: CryptoService,
    private readonly keychainService: KeychainService,
    private readonly vaultStorage: InternalVaultStorage,
    private readonly summaryRepo: SqliteDailySummaryRepository,
    private readonly journalRepo: SqliteJournalRepository,
  ) {}

  /**
   * Export encrypted vault backup (.kvault).
   * Encrypts all journal entries, moods, tags, media files (pictures), and metadata using AES-256-GCM.
   */
  async exportEncryptedVault(password?: string): Promise<{ filePath: string; fileName: string }> {
    const db = this.dbManager.getDb();
    const today = todayLocalDate();
    const originalsDir = await this.vaultStorage.getOriginalsDir();

    // Fetch entries
    const entriesRes = await db.execute(
      `SELECT * FROM entries WHERE deletedAt IS NULL ORDER BY date ASC, createdAt ASC`
    );
    const entries = (entriesRes.rows ?? []) as unknown as JournalEntry[];

    // Fetch moods
    const moodsRes = await db.execute(
      `SELECT * FROM moods WHERE deletedAt IS NULL ORDER BY date ASC`
    );
    const moods = (moodsRes.rows ?? []) as unknown as MoodRecord[];

    // Fetch tags & entry_tags
    const tagsRes = await db.execute(`SELECT * FROM tags WHERE deletedAt IS NULL`);
    const tags = tagsRes.rows ?? [];
    const entryTagsRes = await db.execute(`SELECT * FROM entry_tags`);
    const entryTags = entryTagsRes.rows ?? [];

    const mediaRes = await db.execute(`SELECT * FROM media WHERE deletedAt IS NULL`);
    const rawMedia = (mediaRes.rows ?? []) as unknown as any[];
    const mediaWithFiles: any[] = [];
    for (const m of rawMedia) {
      try {
        const filePath = `${originalsDir}/${m.fileName}`;
        if (await RNFS.exists(filePath)) {
          const fileBase64 = await RNFS.readFile(filePath, 'base64');
          mediaWithFiles.push({ ...m, fileBase64 });
        } else {
          mediaWithFiles.push(m);
        }
      } catch {
        mediaWithFiles.push(m);
      }
    }

    const dataPayload = {
      format: 'kiseki_vault_backup',
      version: 1,
      exportedAt: new Date().toISOString(),
      entries,
      moods,
      tags,
      entryTags,
      media: mediaWithFiles,
    };

    const jsonStr = JSON.stringify(dataPayload);
    const plaintextBuffer = Buffer.from(jsonStr, 'utf-8');

    let key: Buffer;
    let saltHex: string | undefined;

    if (password && password.trim().length > 0) {
      const salt = this.cryptoService.randomBytes(16);
      saltHex = salt.toString('hex');
      key = await this.cryptoService.deriveKey(password, saltHex, ARGON2_PRESETS[DEFAULT_SECURITY_LEVEL]);
    } else {
      key = this.keychainService.masterKey;
    }

    const encryptedBlob = await this.cryptoService.encryptMedia(plaintextBuffer, key);

    const envelope = {
      format: 'kiseki_vault_backup',
      version: 1,
      exportedAt: dataPayload.exportedAt,
      saltHex,
      encryptedPayloadBase64: encryptedBlob.toString('base64'),
    };

    const fileName = `kiseki_backup_${today}.kvault`;
    const filePath = `${RNFS.CachesDirectoryPath}/${fileName}`;
    await RNFS.writeFile(filePath, JSON.stringify(envelope, null, 2), 'utf8');

    return { filePath, fileName };
  }

  /**
   * Export all entries as a beautifully formatted Markdown journal (.md).
   */
  async exportMarkdown(): Promise<{ filePath: string; fileName: string }> {
    const db = this.dbManager.getDb();
    const today = todayLocalDate();

    const entriesRes = await db.execute(
      `SELECT * FROM entries WHERE deletedAt IS NULL ORDER BY date ASC, createdAt ASC`
    );
    const entries = (entriesRes.rows ?? []) as unknown as JournalEntry[];

    const moodsRes = await db.execute(
      `SELECT * FROM moods WHERE deletedAt IS NULL ORDER BY date ASC`
    );
    const moods = (moodsRes.rows ?? []) as unknown as MoodRecord[];
    const moodMap = new Map<string, MoodRecord>();
    for (const m of moods) {
      moodMap.set(m.date, m);
    }

    const mediaRes = await db.execute(`SELECT * FROM media WHERE deletedAt IS NULL`);
    const mediaRows = (mediaRes.rows ?? []) as unknown as MediaAttachment[];
    const mediaMap = new Map<string, MediaAttachment[]>();
    for (const m of mediaRows) {
      if (!mediaMap.has(m.entryId)) mediaMap.set(m.entryId, []);
      mediaMap.get(m.entryId)!.push(m);
    }

    let md = `# KISEKI JOURNAL EXPORT\n`;
    md += `*Exported on ${new Date().toLocaleDateString('en-US', { month: 'long', day: 'numeric', year: 'numeric' })}*\n\n`;
    md += `---\n\n`;

    if (entries.length === 0) {
      md += `*No journal entries recorded.*\n`;
    } else {
      let currentDate = '';
      for (const entry of entries) {
        if (entry.date !== currentDate) {
          currentDate = entry.date;
          const mood = moodMap.get(currentDate);
          const moodLabel = mood ? MOOD_NAMES[mood.mood] ?? 'Logged' : null;

          md += `## 📅 ${currentDate}\n`;
          if (moodLabel) {
            md += `**Mood**: ${moodLabel}\n\n`;
          }
        }

        if (entry.title && entry.title.trim()) {
          md += `### ${entry.title.trim()}\n\n`;
        }
        md += `${entry.body}\n\n`;

        const attachedMedia = mediaMap.get(entry.id);
        if (attachedMedia && attachedMedia.length > 0) {
          md += `📷 *[Attached ${attachedMedia.length} photo(s)]*\n\n`;
        }

        md += `---\n\n`;
      }
    }

    const fileName = `kiseki_journal_${today}.md`;
    const filePath = `${RNFS.CachesDirectoryPath}/${fileName}`;
    await RNFS.writeFile(filePath, md, 'utf8');

    return { filePath, fileName };
  }

  /**
   * Export unencrypted raw JSON backup (.json).
   */
  async exportJson(): Promise<{ filePath: string; fileName: string }> {
    const db = this.dbManager.getDb();
    const today = todayLocalDate();

    const entriesRes = await db.execute(
      `SELECT * FROM entries WHERE deletedAt IS NULL ORDER BY date ASC, createdAt ASC`
    );
    const moodsRes = await db.execute(
      `SELECT * FROM moods WHERE deletedAt IS NULL ORDER BY date ASC`
    );
    const tagsRes = await db.execute(`SELECT * FROM tags WHERE deletedAt IS NULL`);
    const entryTagsRes = await db.execute(`SELECT * FROM entry_tags`);
    const mediaRes = await db.execute(`SELECT * FROM media WHERE deletedAt IS NULL`);

    const dataPayload = {
      format: 'kiseki_plain_export',
      version: 1,
      exportedAt: new Date().toISOString(),
      entries: entriesRes.rows ?? [],
      moods: moodsRes.rows ?? [],
      tags: tagsRes.rows ?? [],
      entryTags: entryTagsRes.rows ?? [],
      media: mediaRes.rows ?? [],
    };

    const fileName = `kiseki_export_${today}.json`;
    const filePath = `${RNFS.CachesDirectoryPath}/${fileName}`;
    await RNFS.writeFile(filePath, JSON.stringify(dataPayload, null, 2), 'utf8');

    return { filePath, fileName };
  }

  /**
   * Inspect a selected backup file to determine if it is encrypted and extract metadata.
   */
  async inspectBackupFile(filePath: string): Promise<BackupMetadata> {
    const content = await RNFS.readFile(filePath, 'utf8');
    let parsed: any;
    try {
      parsed = JSON.parse(content);
    } catch {
      throw new Error('Selected file is not a valid JSON or Kiseki backup file.');
    }

    if (parsed.format === 'kiseki_vault_backup' && parsed.encryptedPayloadBase64) {
      return {
        isEncrypted: true,
        exportedAt: parsed.exportedAt,
      };
    }

    if (Array.isArray(parsed.entries)) {
      return {
        isEncrypted: false,
        exportedAt: parsed.exportedAt,
        entryCount: parsed.entries.length,
        moodCount: Array.isArray(parsed.moods) ? parsed.moods.length : 0,
        payload: parsed,
      };
    }

    throw new Error('Unrecognized backup format. Please select a valid .kvault or .json backup.');
  }

  /**
   * Decrypts an encrypted .kvault backup using the provided password (or active session key).
   */
  async decryptEncryptedBackup(
    filePath: string,
    password?: string,
  ): Promise<{ entryCount: number; moodCount: number; mediaCount?: number; payload: VaultBackupPayload }> {
    const content = await RNFS.readFile(filePath, 'utf8');
    const parsed = JSON.parse(content);

    if (!parsed.encryptedPayloadBase64) {
      throw new Error('Invalid encrypted backup file structure.');
    }

    const encryptedBlob = Buffer.from(parsed.encryptedPayloadBase64, 'base64');
    let key: Buffer;

    if (parsed.saltHex) {
      if (!password || password.trim().length === 0) {
        throw new Error('Password required to decrypt this backup.');
      }
      key = await this.cryptoService.deriveKey(password, parsed.saltHex, ARGON2_PRESETS[DEFAULT_SECURITY_LEVEL]);
    } else {
      // Try active session key or password if provided
      if (password && password.trim().length > 0) {
        key = await this.cryptoService.deriveKey(password, '', ARGON2_PRESETS[DEFAULT_SECURITY_LEVEL]);
      } else {
        key = this.keychainService.masterKey;
      }
    }

    const decryptedBuffer = await this.cryptoService.decryptMedia(encryptedBlob, key);
    const jsonStr = decryptedBuffer.toString('utf-8');
    const payload = JSON.parse(jsonStr) as VaultBackupPayload;

    if (!Array.isArray(payload.entries)) {
      throw new Error('Invalid payload inside encrypted backup.');
    }

    return {
      entryCount: payload.entries.length,
      moodCount: Array.isArray(payload.moods) ? payload.moods.length : 0,
      mediaCount: Array.isArray(payload.media) ? payload.media.length : 0,
      payload,
    };
  }

  /**
   * Restore a validated payload into the SQLite database and restore media files in a single atomic transaction.
   */
  async restorePayload(payload: VaultBackupPayload): Promise<ImportResult> {
    const db = this.dbManager.getDb();
    const entries = Array.isArray(payload.entries) ? payload.entries : [];
    const moods = Array.isArray(payload.moods) ? payload.moods : [];
    const tags = Array.isArray(payload.tags) ? payload.tags : [];
    const entryTags = Array.isArray(payload.entryTags) ? payload.entryTags : [];
    const media = Array.isArray(payload.media) ? payload.media : [];

    const affectedDates = new Set<string>();
    const originalsDir = await this.vaultStorage.getOriginalsDir();

    await db.execute('BEGIN TRANSACTION');
    try {
      // 1. Upsert entries
      for (const e of entries) {
        if (!e.id || !e.date) continue;
        affectedDates.add(e.date);

        await db.execute(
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
            e.id,
            e.date,
            e.title ?? null,
            e.body ?? '',
            e.wordCount ?? 0,
            e.entryType ?? 'journal',
            e.createdAt ?? new Date().toISOString(),
            e.updatedAt ?? new Date().toISOString(),
            e.localDate ?? e.date,
            e.deletedAt ?? null,
          ],
        );
      }

      // 2. Upsert moods
      for (const m of moods) {
        if (!m.id || !m.date || !m.mood) continue;
        affectedDates.add(m.date);

        await db.execute(
          `INSERT INTO moods
             (id, date, mood, color, note, entryId, createdAt, updatedAt, deletedAt)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
           ON CONFLICT(date) DO UPDATE SET
             mood      = excluded.mood,
             color     = excluded.color,
             note      = excluded.note,
             entryId   = excluded.entryId,
             updatedAt = excluded.updatedAt,
             deletedAt = excluded.deletedAt`,
          [
            m.id,
            m.date,
            m.mood,
            m.color ?? '#43a047',
            m.note ?? null,
            m.entryId ?? null,
            m.createdAt ?? new Date().toISOString(),
            m.updatedAt ?? new Date().toISOString(),
            m.deletedAt ?? null,
          ],
        );
      }

      // 3. Insert tags
      for (const t of tags) {
        if (!t.id || !t.name) continue;
        await db.execute(
          `INSERT OR IGNORE INTO tags (id, name, color, createdAt, updatedAt, deletedAt)
           VALUES (?, ?, ?, ?, ?, ?)`,
          [t.id, t.name, t.color ?? null, t.createdAt, t.updatedAt, t.deletedAt ?? null],
        );
      }

      // 4. Insert entry_tags
      for (const et of entryTags) {
        if (!et.entryId || !et.tagId) continue;
        await db.execute(
          `INSERT OR IGNORE INTO entry_tags (entryId, tagId, createdAt)
           VALUES (?, ?, ?)`,
          [et.entryId, et.tagId, et.createdAt ?? new Date().toISOString()],
        );
      }

      // 5. Upsert media records and write files to disk
      for (const med of media) {
        if (!med.id || !med.entryId || !med.fileName) continue;
        await db.execute(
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
            med.id,
            med.entryId,
            med.mediaType ?? 'photo',
            med.mimeType ?? 'image/jpeg',
            med.fileName,
            med.fileSizeBytes ?? 0,
            med.originalSizeBytes ?? med.fileSizeBytes ?? 0,
            med.width ?? null,
            med.height ?? null,
            med.durationMs ?? null,
            med.thumbnailId ?? null,
            med.sortOrder ?? 0,
            med.createdAt ?? new Date().toISOString(),
            med.updatedAt ?? new Date().toISOString(),
            med.deletedAt ?? null,
          ],
        );

        if (med.fileBase64) {
          try {
            const destPath = `${originalsDir}/${med.fileName}`;
            await RNFS.writeFile(destPath, med.fileBase64, 'base64');
          } catch (writeErr) {
            console.warn(`Failed to restore media file ${med.fileName}:`, writeErr);
          }
        }
      }

      await db.execute('COMMIT');
    } catch (err) {
      await db.execute('ROLLBACK');
      throw new Error(`Database restore failed: ${String(err)}`);
    }

    // 6. Refresh daily summaries for affected dates
    for (const date of affectedDates) {
      try {
        await this.summaryRepo.refresh(date);
      } catch (err) {
        console.warn(`Failed to refresh summary for ${date}:`, err);
      }
    }

    // 7. Rebuild FTS5 index
    try {
      await this.journalRepo.rebuildFts();
    } catch (err) {
      console.warn('Failed to rebuild FTS index after import:', err);
    }

    return {
      entriesImported: entries.length,
      moodsImported: moods.length,
      mediaImported: media.length,
    };
  }
}
