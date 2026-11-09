// src/infrastructure/vault/VaultService.ts
import { InternalVaultStorage } from './InternalVaultStorage';
import type { CryptoService } from '../crypto/CryptoService';
import type { DatabaseManager } from '../database/DatabaseManager';
import type { KeychainService } from '../keychain/KeychainService';
import type { VaultMeta } from '@domain/entities';
import {
  ARGON2_PRESETS,
  DEFAULT_SECURITY_LEVEL,
  type SecurityLevel,
  type Argon2Params,
} from '@shared/constants/CryptoConstants';
import { generateId } from '@shared/utils/uuid';
import { nowISO } from '@shared/utils/dateHelpers';
import RNFS from 'react-native-fs';

export class WrongPasswordError extends Error {
  constructor() {
    super('Incorrect password');
    this.name = 'WrongPasswordError';
  }
}

export interface CreateVaultInput {
  password: string;
  securityLevel?: SecurityLevel;
}

export class VaultService {
  constructor(
    private readonly storage: InternalVaultStorage,
    private readonly crypto: CryptoService,
    private readonly dbManager: DatabaseManager,
    private readonly keychain: KeychainService,
  ) {}

  async createVault(input: CreateVaultInput): Promise<void> {
    const level = input.securityLevel ?? DEFAULT_SECURITY_LEVEL;
    const params: Argon2Params = ARGON2_PRESETS[level];

    const vaultId = generateId();
    const salt = this.crypto.randomBytes(params.saltLength);
    const saltHex = salt.toString('hex');

    const masterKey = await this.crypto.deriveKey(input.password, saltHex, params);

    await this.storage.initialize();
    await this.dbManager.open(masterKey);

    const now = nowISO();
    const meta: VaultMeta = {
      vaultVersion: 1,
      appVersion: '1.0',
      vaultId,
      createdAt: now,
      kdf: {
        algorithm: 'argon2id',
        version: 19,
        memoryCost: params.memoryCost,
        timeCost: params.timeCost,
        parallelism: params.parallelism,
        saltHex,
      },
      dbCipher: {
        algorithm: 'sqlcipher-aes-256-cbc',
        hmac: 'sha512',
      },
      mediaEncryption: {
        algorithm: 'aes-256-gcm',
        keySource: 'hkdf-from-master',
      },
      features: ['sqlite-fts5'],
    };

    const metaPath = await this.storage.getMetaPath();
    await RNFS.writeFile(metaPath, JSON.stringify(meta, null, 2), 'utf8');

    this.keychain.setSession(masterKey, vaultId);
  }

  async unlockVault(password: string): Promise<void> {
    const metaPath = await this.storage.getMetaPath();
    const metaRaw = await RNFS.readFile(metaPath, 'utf8');
    const meta: VaultMeta = JSON.parse(metaRaw);

    const params: Argon2Params = {
      memoryCost: meta.kdf.memoryCost,
      timeCost: meta.kdf.timeCost,
      parallelism: meta.kdf.parallelism,
      outputLength: 32,
      saltLength: 32,
    };

    const masterKey = await this.crypto.deriveKey(password, meta.kdf.saltHex, params);

    try {
      await this.dbManager.open(masterKey);
    } catch {
      masterKey.fill(0);
      throw new WrongPasswordError();
    }

    try {
      await this.dbManager.getDb().execute(`SELECT count(*) FROM sqlite_master`);
    } catch {
      this.dbManager.close();
      masterKey.fill(0);
      throw new WrongPasswordError();
    }

    this.keychain.setSession(masterKey, meta.vaultId);
  }

  async readMeta(): Promise<VaultMeta> {
    const metaPath = await this.storage.getMetaPath();
    const raw = await RNFS.readFile(metaPath, 'utf8');
    return JSON.parse(raw) as VaultMeta;
  }
}
