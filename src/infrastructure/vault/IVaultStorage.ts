// src/infrastructure/vault/IVaultStorage.ts
import type { VaultLocation } from './VaultLocation';
import type { Buffer } from 'buffer';

export interface IVaultStorage {
  readonly location: VaultLocation;
  readonly displayName: string;

  getVaultRoot(): Promise<string>;
  getMetaPath(): Promise<string>;
  getDbPath(): Promise<string>;
  getMediaRoot(): Promise<string>;
  getOriginalsDir(): Promise<string>;
  getThumbnailsDir(): Promise<string>;

  vaultExists(): Promise<boolean>;
  initialize(): Promise<void>;

  writeMediaFile(fileName: string, sourcePath: string): Promise<string>;
  readMediaFile(fileName: string): Promise<string>;
  writeEncryptedMediaFile(fileName: string, encryptedBlob: Buffer): Promise<string>;
  readEncryptedMediaFile(fileName: string): Promise<Buffer>;
  deleteMediaFile(fileName: string): Promise<void>;
  listMediaFiles(): Promise<string[]>;

  isAccessible(): Promise<boolean>;
}
