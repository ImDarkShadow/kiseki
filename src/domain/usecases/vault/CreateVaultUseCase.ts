// src/domain/usecases/vault/CreateVaultUseCase.ts
import type { IVaultStorage } from '@infra/vault/IVaultStorage';
import type { CryptoService } from '@infra/crypto/CryptoService';
import type { DatabaseManager } from '@infra/database/DatabaseManager';
import type { KeychainService } from '@infra/keychain/KeychainService';
import type { SecurityLevel } from '@shared/constants/CryptoConstants';
import { ARGON2_PRESETS } from '@shared/constants/CryptoConstants';
import { generateId } from '@shared/utils/uuid';
import { nowISO } from '@shared/utils/dateHelpers';
import type { VaultMeta } from '@domain/entities';
import RNFS from 'react-native-fs';

export interface CreateVaultInput {
  password: string;
  securityLevel: SecurityLevel;
}

export class CreateVaultUseCase {
  constructor(
    private readonly storage: IVaultStorage,
    private readonly crypto: CryptoService,
    private readonly dbManager: DatabaseManager,
    private readonly keychain: KeychainService,
  ) {}

  async execute(input: CreateVaultInput): Promise<void> {
    const params = ARGON2_PRESETS[input.securityLevel];

    // 1. Initialize vault directory structure
    await this.storage.initialize();

    // 2. Generate random salt and vault ID
    const salt = this.crypto.randomBytes(32);
    const saltHex = this.crypto.toHex(salt);
    const vaultId = generateId();

    // 3. Derive master key
    const masterKey = await this.crypto.deriveKey(input.password, saltHex, params);

    // 4. Derive media key
    const mediaKey = await this.crypto.deriveMediaKey(masterKey, vaultId);

    // 5. Open the encrypted database (creates vault.db)
    await this.dbManager.open(masterKey);

    // 6. Write vault.meta
    const meta: VaultMeta = {
      vaultVersion: 1,
      appVersion: '1.0.0',
      vaultId,
      createdAt: nowISO(),
      kdf: {
        algorithm: 'argon2id',
        version: 19,
        memoryCost: params.memoryCost,
        timeCost: params.timeCost,
        parallelism: params.parallelism,
        saltHex,
      },
      dbCipher: { algorithm: 'sqlcipher-aes-256-cbc', hmac: 'sha512' },
      mediaEncryption: { algorithm: 'aes-256-gcm', keySource: 'hkdf-from-master' },
      features: ['fts5', 'mood-tracking', 'year-in-pixels', 'daily-summary'],
    };
    const metaPath = await this.storage.getMetaPath();
    await RNFS.writeFile(metaPath, JSON.stringify(meta, null, 2), 'utf8');

    // 7. Store session keys in memory
    this.keychain.setSession(masterKey, mediaKey, vaultId);
  }
}
