// src/domain/usecases/vault/UnlockVaultUseCase.ts
import type { IVaultStorage } from '@infra/vault/IVaultStorage';
import type { CryptoService } from '@infra/crypto/CryptoService';
import type { DatabaseManager } from '@infra/database/DatabaseManager';
import type { KeychainService } from '@infra/keychain/KeychainService';
import type { VaultMeta } from '@domain/entities';
import type { Argon2Params } from '@shared/constants/CryptoConstants';
import RNFS from 'react-native-fs';

export class WrongPasswordError extends Error {
  constructor() { super('Incorrect password'); this.name = 'WrongPasswordError'; }
}

export class UnlockVaultUseCase {
  constructor(
    private readonly storage: IVaultStorage,
    private readonly crypto: CryptoService,
    private readonly dbManager: DatabaseManager,
    private readonly keychain: KeychainService,
  ) {}

  async execute(password: string): Promise<void> {
    // 1. Read vault.meta
    const metaPath = await this.storage.getMetaPath();
    const metaRaw = await RNFS.readFile(metaPath, 'utf8');
    const meta: VaultMeta = JSON.parse(metaRaw);

    // 2. Derive master key from password + stored KDF params
    const params: Argon2Params = {
      memoryCost:  meta.kdf.memoryCost,
      timeCost:    meta.kdf.timeCost,
      parallelism: meta.kdf.parallelism,
      outputLength: 32,
      saltLength:   32,
    };
    const masterKey = await this.crypto.deriveKey(
      password, meta.kdf.saltHex, params,
    );

    // 3. Try opening the database — SQLCipher will fail if the key is wrong
    try {
      await this.dbManager.open(masterKey);
    } catch {
      masterKey.fill(0);
      throw new WrongPasswordError();
    }

    // 4. Verify the key worked by running a harmless query
    try {
      await this.dbManager.getDb().execute(
        `SELECT count(*) FROM sqlite_master`,
      );
    } catch {
      this.dbManager.close();
      masterKey.fill(0);
      throw new WrongPasswordError();
    }

    // 5. Derive media key
    const mediaKey = await this.crypto.deriveMediaKey(masterKey, meta.vaultId);

    // 6. Store session keys
    this.keychain.setSession(masterKey, mediaKey, meta.vaultId);
  }

  /** Read vault.meta without unlocking — for showing the vault info screen */
  async readMeta(): Promise<VaultMeta> {
    const metaPath = await this.storage.getMetaPath();
    const raw = await RNFS.readFile(metaPath, 'utf8');
    return JSON.parse(raw) as VaultMeta;
  }
}
