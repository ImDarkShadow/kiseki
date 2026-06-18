// src/infrastructure/database/DatabaseManager.ts
/**
 * DatabaseManager
 *
 * Opens and manages the SQLCipher-encrypted vault.db.
 * The masterKey (32-byte Buffer) is passed at open time and used as
 * the SQLCipher PRAGMA key. It is NEVER stored anywhere except in the
 * caller's in-memory session (VaultProvider).
 */
import { open, type DB } from '@op-engineering/op-sqlite';
import type { IVaultStorage } from '../vault/IVaultStorage';
import { runV1Initial } from './migrations/v1_initial';
import { runV2FixFts } from './migrations/v2_fix_fts';
import { runV3FixFtsTriggers } from './migrations/v3_fix_fts_triggers';

interface Migration {
  version: number;
  description: string;
  up: (db: DB) => Promise<void>;
}

const MIGRATIONS: Migration[] = [
  { version: 1, description: 'Initial schema', up: runV1Initial },
  { version: 2, description: 'Fix FTS contentless table', up: runV2FixFts },
  { version: 3, description: 'Fix FTS triggers', up: runV3FixFtsTriggers },
];

export class DatabaseManager {
  private db: DB | null = null;

  constructor(private readonly storage: IVaultStorage) {}

  /**
   * Open (or create) the encrypted database.
   * Runs any pending schema migrations automatically.
   */
  async open(masterKey: Buffer): Promise<void> {
    const dbPath = await this.storage.getDbPath();
    const vaultRoot = await this.storage.getVaultRoot();

    // op-sqlite opens the DB from a directory + name
    this.db = open({
      name: 'vault.db',
      location: vaultRoot,
      encryptionKey: masterKey.toString('hex'),
    });

    // These PRAGMAs must run outside any transaction:
    // - journal_mode=WAL cannot be changed inside a transaction
    // - foreign_keys is a per-connection setting (not transactional)
    await this.db.execute('PRAGMA journal_mode = WAL');
    await this.db.execute('PRAGMA foreign_keys = ON');

    await this.runMigrations();
  }

  /** Close the database connection (called on vault lock) */
  close(): void {
    if (this.db) {
      this.db.close();
      this.db = null;
    }
  }

  /** Get the active DB connection — throws if not open */
  getDb(): DB {
    if (!this.db) throw new Error('Database is not open. Unlock the vault first.');
    return this.db;
  }

  /** True if the DB is currently open */
  isOpen(): boolean {
    return this.db !== null;
  }

  private async runMigrations(): Promise<void> {
    const db = this.getDb();

    // Read current schema version
    const result = await db.execute('PRAGMA user_version');
    const currentVersion: number =
      (result.rows?.[0] as { user_version: number } | undefined)?.user_version ?? 0;

    for (const migration of MIGRATIONS) {
      if (migration.version > currentVersion) {
        await db.execute('BEGIN');
        try {
          await migration.up(db);
          await db.execute(`PRAGMA user_version = ${migration.version}`);
          await db.execute('COMMIT');
        } catch (err) {
          await db.execute('ROLLBACK');
          throw new Error(`Migration v${migration.version} failed: ${String(err)}`);
        }
      }
    }
  }
}
