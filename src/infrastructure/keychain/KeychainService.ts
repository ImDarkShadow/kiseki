// src/infrastructure/keychain/KeychainService.ts
/**
 * Session key manager — in-memory only.
 * masterKey is a 32-byte Buffer held in a JS closure.
 * Cleared (zeroed then nulled) when the vault is locked.
 * Keys are NEVER written to disk or persistent storage.
 */

export class SessionKeyHolder {
  private _masterKey: Buffer | null = null;
  private _vaultId: string | null = null;

  setSession(masterKey: Buffer, vaultId: string): void {
    this._masterKey = masterKey;
    this._vaultId   = vaultId;
  }

  get masterKey(): Buffer {
    if (!this._masterKey) throw new Error('Vault is locked. No active session key.');
    return this._masterKey;
  }

  get vaultId(): string {
    if (!this._vaultId) throw new Error('Vault is locked. No active vault ID.');
    return this._vaultId;
  }

  get isUnlocked(): boolean {
    return this._masterKey !== null;
  }

  /** Zero the master key buffer and null it — call on lock */
  clearSession(): void {
    if (this._masterKey) {
      this._masterKey.fill(0);
      this._masterKey = null;
    }
    this._vaultId = null;
  }
}

export { SessionKeyHolder as KeychainService };
