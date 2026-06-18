// src/infrastructure/keychain/KeychainService.ts
/**
 * Session key manager — in-memory only for MVP.
 *
 * masterKey and mediaKey are 32-byte Buffers held in a JS closure.
 * They are cleared (zeroed then nulled) when the vault is locked.
 * Keys are NEVER written to AsyncStorage, SecureStore, or disk.
 */

export class KeychainService {
  private _masterKey: Buffer | null = null;
  private _mediaKey: Buffer | null = null;
  private _vaultId: string | null = null;

  setSession(masterKey: Buffer, mediaKey: Buffer, vaultId: string): void {
    this._masterKey = masterKey;
    this._mediaKey  = mediaKey;
    this._vaultId   = vaultId;
  }

  get masterKey(): Buffer {
    if (!this._masterKey) throw new Error('Vault is locked. No active session key.');
    return this._masterKey;
  }

  get mediaKey(): Buffer {
    if (!this._mediaKey) throw new Error('Vault is locked. No active media key.');
    return this._mediaKey;
  }

  get vaultId(): string {
    if (!this._vaultId) throw new Error('Vault is locked. No active vault ID.');
    return this._vaultId;
  }

  get isUnlocked(): boolean {
    return this._masterKey !== null;
  }

  /** Zero the key buffers and null them — call on lock */
  clearSession(): void {
    if (this._masterKey) {
      this._masterKey.fill(0);
      this._masterKey = null;
    }
    if (this._mediaKey) {
      this._mediaKey.fill(0);
      this._mediaKey = null;
    }
    this._vaultId = null;
  }
}
