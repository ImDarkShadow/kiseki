package com.kiseki.app.data.crypto

class SessionKeyHolder {
    private var _masterKey: ByteArray? = null
    private var _vaultId: String? = null

    val isUnlocked: Boolean
        get() = _masterKey != null

    val masterKey: ByteArray
        get() = _masterKey ?: throw IllegalStateException("Vault is locked. No active session key.")

    val vaultId: String
        get() = _vaultId ?: throw IllegalStateException("Vault is locked. No active vault ID.")

    fun setSession(key: ByteArray, id: String) {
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
