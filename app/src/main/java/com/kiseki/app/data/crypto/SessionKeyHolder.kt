package com.kiseki.app.data.crypto

class SessionKeyHolder {
    @Volatile
    private var _masterKey: ByteArray? = null
    @Volatile
    private var _vaultId: String? = null

    val isUnlocked: Boolean
        get() = _masterKey != null

    val masterKey: ByteArray
        get() = _masterKey ?: throw IllegalStateException("Vault is locked. No active session key.")

    fun masterKeyOrNull(): ByteArray? = _masterKey

    val vaultId: String
        get() = _vaultId ?: throw IllegalStateException("Vault is locked. No active vault ID.")

    fun setSession(key: ByteArray, id: String) {
        if (_masterKey !== key) {
            _masterKey?.fill(0)
        }
        _masterKey = key
        _vaultId = id
    }

    /**
     * Cryptographically zeroes the master key buffer in RAM and clears the session.
     */
    fun clearSession() {
        _masterKey?.fill(0)
        _masterKey = null
        _vaultId = null
    }
}
