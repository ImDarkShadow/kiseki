// src/di/container.ts
import { InternalVaultStorage } from '@infra/vault/InternalVaultStorage';
import { CryptoService } from '@infra/crypto/CryptoService';
import { DatabaseManager } from '@infra/database/DatabaseManager';
import { KeychainService } from '@infra/keychain/KeychainService';
import { VaultService } from '@infra/vault/VaultService';
import { SqliteJournalRepository } from '@infra/database/repositories/SqliteJournalRepository';
import { SqliteMoodRepository } from '@infra/database/repositories/SqliteMoodRepository';
import { SqliteDailySummaryRepository } from '@infra/database/repositories/SqliteDailySummaryRepository';
import { SqliteMediaRepository } from '@infra/database/repositories/SqliteMediaRepository';
import { ExportImportService } from '@infra/backup/ExportImportService';

// Singletons
export const vaultStorage = new InternalVaultStorage();
export const cryptoService = new CryptoService();
export const dbManager = new DatabaseManager(vaultStorage);
export const keychainService = new KeychainService();
export const vaultService = new VaultService(
  vaultStorage,
  cryptoService,
  dbManager,
  keychainService,
);

// Repositories (cached lazily once db is open)
let _journalRepo: SqliteJournalRepository | null = null;
let _moodRepo: SqliteMoodRepository | null = null;
let _summaryRepo: SqliteDailySummaryRepository | null = null;
let _mediaRepo: SqliteMediaRepository | null = null;
let _exportImportService: ExportImportService | null = null;

export function resetRepositorySingletons(): void {
  _journalRepo = null;
  _moodRepo = null;
  _summaryRepo = null;
  _mediaRepo = null;
  _exportImportService = null;
}

export function getJournalRepo() {
  if (!_journalRepo) {
    _journalRepo = new SqliteJournalRepository(dbManager.getDb());
  }
  return _journalRepo;
}

export function getMoodRepo() {
  if (!_moodRepo) {
    _moodRepo = new SqliteMoodRepository(dbManager.getDb());
  }
  return _moodRepo;
}

export function getDailySummaryRepo() {
  if (!_summaryRepo) {
    _summaryRepo = new SqliteDailySummaryRepository(dbManager.getDb());
  }
  return _summaryRepo;
}

export function getMediaRepo() {
  if (!_mediaRepo) {
    _mediaRepo = new SqliteMediaRepository(dbManager.getDb());
  }
  return _mediaRepo;
}

export function getExportImportService() {
  if (!_exportImportService) {
    _exportImportService = new ExportImportService(
      dbManager,
      cryptoService,
      keychainService,
      vaultStorage,
      getDailySummaryRepo(),
      getJournalRepo(),
    );
  }
  return _exportImportService;
}
