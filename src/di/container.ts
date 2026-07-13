// src/di/container.ts
/**
 * Dependency Injection container (manual, singleton pattern).
 *
 * All infrastructure implementations are instantiated here and
 * injected into use cases. Swap InternalVaultStorage for any
 * IVaultStorage implementation without touching business logic.
 */
import { InternalVaultStorage } from '@infra/vault/InternalVaultStorage';
import { CryptoService }        from '@infra/crypto/CryptoService';
import { DatabaseManager }      from '@infra/database/DatabaseManager';
import { KeychainService }      from '@infra/keychain/KeychainService';
import { SqliteJournalRepository }      from '@infra/database/repositories/SqliteJournalRepository';
import { SqliteMoodRepository }         from '@infra/database/repositories/SqliteMoodRepository';
import { SqliteDailySummaryRepository } from '@infra/database/repositories/SqliteDailySummaryRepository';
import { SqliteMediaRepository }        from '@infra/database/repositories/SqliteMediaRepository';
import { CreateVaultUseCase }  from '@domain/usecases/vault/CreateVaultUseCase';
import { UnlockVaultUseCase }  from '@domain/usecases/vault/UnlockVaultUseCase';
import { CreateEntryUseCase }  from '@domain/usecases/journal/CreateEntryUseCase';
import { UpdateEntryUseCase }  from '@domain/usecases/journal/UpdateEntryUseCase';
import { DeleteEntryUseCase }  from '@domain/usecases/journal/DeleteEntryUseCase';
import { SetMoodUseCase }      from '@domain/usecases/mood/SetMoodUseCase';
import { AddMediaUseCase }     from '@domain/usecases/journal/AddMediaUseCase';
import { DeleteMediaUseCase }  from '@domain/usecases/journal/DeleteMediaUseCase';

// ─── Singletons ──────────────────────────────────────────────────────────────
export const vaultStorage  = new InternalVaultStorage();
export const cryptoService = new CryptoService();
export const dbManager     = new DatabaseManager(vaultStorage);
export const keychainService = new KeychainService();

// Repositories (constructed lazily via factory, since db must be open first)
export function getJournalRepo() {
  return new SqliteJournalRepository(dbManager.getDb());
}
export function getMoodRepo() {
  return new SqliteMoodRepository(dbManager.getDb());
}
export function getDailySummaryRepo() {
  return new SqliteDailySummaryRepository(dbManager.getDb());
}
export function getMediaRepo() {
  return new SqliteMediaRepository(dbManager.getDb());
}

// ─── Use cases ───────────────────────────────────────────────────────────────
export const createVaultUseCase = new CreateVaultUseCase(
  vaultStorage, cryptoService, dbManager, keychainService,
);
export const unlockVaultUseCase = new UnlockVaultUseCase(
  vaultStorage, cryptoService, dbManager, keychainService,
);

export function getCreateEntryUseCase() {
  return new CreateEntryUseCase(getJournalRepo(), getDailySummaryRepo());
}
export function getUpdateEntryUseCase() {
  return new UpdateEntryUseCase(getJournalRepo(), getDailySummaryRepo());
}
export function getDeleteEntryUseCase() {
  return new DeleteEntryUseCase(getJournalRepo(), getDailySummaryRepo());
}
export function getSetMoodUseCase() {
  return new SetMoodUseCase(getMoodRepo(), getDailySummaryRepo());
}
export function getAddMediaUseCase() {
  return new AddMediaUseCase(getMediaRepo());
}
export function getDeleteMediaUseCase() {
  return new DeleteMediaUseCase(getMediaRepo(), vaultStorage);
}
