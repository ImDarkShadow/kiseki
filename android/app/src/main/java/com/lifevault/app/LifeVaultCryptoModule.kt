package com.lifevault.app

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.bridge.UiThreadUtil
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class LifeVaultCryptoModule(private val reactContext: ReactApplicationContext) :
    ReactContextBaseJavaModule(reactContext) {

    private val executor = Executors.newFixedThreadPool(4)
    private val MAGIC = byteArrayOf(0x4c.toByte(), 0x56.toByte(), 0x4d.toByte(), 0x31.toByte()) // "LVM1"
    private val BIOMETRIC_KEY_ALIAS = "LifeVaultBiometricKey"
    private val PREFS_NAME = "lifevault_biometrics"
    private val KEY_CIPHERTEXT = "vault_secret_ciphertext"
    private val KEY_IV = "vault_secret_iv"

    override fun getName(): String = "LifeVaultCrypto"

    /**
     * Fast streaming file encryption (AES-256-CBC + HMAC-SHA256).
     * Reads directly from sourceUri (content:// or file://) via 64KB buffer
     * and writes encrypted stream to destPath on a background thread.
     * ZERO JavaScript heap allocations, ZERO bridge memory bloat.
     */
    @ReactMethod
    fun encryptFile(sourceUri: String, destPath: String, keyHex: String, promise: Promise) {
        executor.execute {
            try {
                val keyBytes = hexToBytes(keyHex)
                val secretKey = SecretKeySpec(keyBytes, "AES")
                val macKey = SecretKeySpec(keyBytes, "HmacSHA256")

                val uri = Uri.parse(sourceUri)
                val inputStream: InputStream = if (sourceUri.startsWith("content://")) {
                    reactContext.contentResolver.openInputStream(uri)
                        ?: throw FileNotFoundException("Cannot open content URI: $sourceUri")
                } else {
                    val filePath = if (sourceUri.startsWith("file://")) uri.path!! else sourceUri
                    FileInputStream(File(filePath))
                }

                val destFile = File(destPath)
                destFile.parentFile?.mkdirs()
                val tempFile = File("$destPath.tmp_${System.currentTimeMillis()}")

                val iv = ByteArray(16)
                SecureRandom().nextBytes(iv)
                val ivSpec = IvParameterSpec(iv)

                val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                cipher.init(Cipher.ENCRYPT_MODE, secretKey, ivSpec)

                val mac = Mac.getInstance("HmacSHA256")
                mac.init(macKey)
                mac.update(MAGIC)
                mac.update(iv)

                val placeholderHmac = ByteArray(32)

                FileOutputStream(tempFile).use { fos ->
                    // 1. MAGIC (4 bytes)
                    fos.write(MAGIC)
                    // 2. IV (16 bytes)
                    fos.write(iv)
                    // 3. HMAC placeholder (32 bytes)
                    fos.write(placeholderHmac)

                    // 4. Stream encryption in 64KB chunks
                    val buffer = ByteArray(64 * 1024)
                    var bytesRead: Int
                    inputStream.use { ins ->
                        while (ins.read(buffer).also { bytesRead = it } != -1) {
                            val cipherChunk = cipher.update(buffer, 0, bytesRead)
                            if (cipherChunk != null && cipherChunk.isNotEmpty()) {
                                fos.write(cipherChunk)
                                mac.update(cipherChunk)
                            }
                        }
                    }

                    val finalChunk = cipher.doFinal()
                    if (finalChunk != null && finalChunk.isNotEmpty()) {
                        fos.write(finalChunk)
                        mac.update(finalChunk)
                    }
                    fos.flush()
                }

                // 5. Finalize HMAC and write into header at offset 20
                val hmac = mac.doFinal()
                RandomAccessFile(tempFile, "rw").use { raf ->
                    raf.seek(20L)
                    raf.write(hmac)
                }

                if (destFile.exists()) {
                    destFile.delete()
                }
                if (!tempFile.renameTo(destFile)) {
                    tempFile.copyTo(destFile, overwrite = true)
                    tempFile.delete()
                }

                val result = Arguments.createMap().apply {
                    putBoolean("success", true)
                    putDouble("fileSizeBytes", destFile.length().toDouble())
                }
                promise.resolve(result)
            } catch (e: Exception) {
                promise.reject("ENCRYPTION_ERROR", e.message, e)
            }
        }
    }

    /**
     * Decrypt file directly into volatile memory (RAM) as Base64 string.
     * NEVER touches disk. Memory is discarded once garbage collected or vault locked.
     */
    @ReactMethod
    fun decryptToMemory(sourcePath: String, keyHex: String, promise: Promise) {
        executor.execute {
            try {
                val file = File(sourcePath)
                if (!file.exists()) {
                    throw FileNotFoundException("File not found: $sourcePath")
                }

                val keyBytes = hexToBytes(keyHex)
                val secretKey = SecretKeySpec(keyBytes, "AES")
                val macKey = SecretKeySpec(keyBytes, "HmacSHA256")

                FileInputStream(file).use { fis ->
                    val header = ByteArray(4)
                    val readMagic = fis.read(header)
                    val isMagic = readMagic == 4 &&
                            header[0] == MAGIC[0] &&
                            header[1] == MAGIC[1] &&
                            header[2] == MAGIC[2] &&
                            header[3] == MAGIC[3]

                    val iv = ByteArray(16)
                    val expectedHmac = ByteArray(32)

                    val mac = Mac.getInstance("HmacSHA256")
                    mac.init(macKey)

                    val cipherOffset: Long
                    if (isMagic) {
                        fis.read(iv)
                        fis.read(expectedHmac)
                        mac.update(MAGIC)
                        mac.update(iv)
                        cipherOffset = 4L + 16L + 32L
                    } else {
                        System.arraycopy(header, 0, iv, 0, 4)
                        fis.read(iv, 4, 12)
                        fis.read(expectedHmac)
                        mac.update(iv)
                        cipherOffset = 16L + 32L
                    }

                    val cipherLength = file.length() - cipherOffset
                    val cipherBytes = ByteArray(cipherLength.toInt())
                    var totalRead = 0
                    while (totalRead < cipherLength) {
                        val r = fis.read(cipherBytes, totalRead, (cipherLength - totalRead).toInt())
                        if (r == -1) break
                        totalRead += r
                    }

                    mac.update(cipherBytes, 0, totalRead)
                    val computedHmac = mac.doFinal()

                    if (!MessageDigest.isEqual(expectedHmac, computedHmac)) {
                        val ivHex = bytesToHex(iv)
                        val base64Ciphertext = Base64.encodeToString(cipherBytes, 0, totalRead, Base64.NO_WRAP)
                        val legacyMac = Mac.getInstance("HmacSHA256")
                        legacyMac.init(macKey)
                        legacyMac.update((ivHex + base64Ciphertext).toByteArray(Charsets.UTF_8))
                        val legacyComputedHmac = legacyMac.doFinal()

                        if (!MessageDigest.isEqual(expectedHmac, legacyComputedHmac)) {
                            val hexCiphertext = bytesToHex(cipherBytes, totalRead)
                            val legacyHexMac = Mac.getInstance("HmacSHA256")
                            legacyHexMac.init(macKey)
                            legacyHexMac.update((ivHex + hexCiphertext).toByteArray(Charsets.UTF_8))
                            val legacyHexComputedHmac = legacyHexMac.doFinal()

                            if (!MessageDigest.isEqual(expectedHmac, legacyHexComputedHmac)) {
                                throw SecurityException("Authentication Failed: The media file is corrupted or tampered with.")
                            }
                        }
                    }

                    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                    cipher.init(Cipher.DECRYPT_MODE, secretKey, IvParameterSpec(iv))
                    val decryptedBytes = cipher.doFinal(cipherBytes, 0, totalRead)

                    val base64Result = if (!isMagic) {
                        try {
                            val asString = String(decryptedBytes, Charsets.UTF_8)
                            Base64.decode(asString, Base64.DEFAULT)
                            asString.trim()
                        } catch (e: Exception) {
                            Base64.encodeToString(decryptedBytes, Base64.NO_WRAP)
                        }
                    } else {
                        Base64.encodeToString(decryptedBytes, Base64.NO_WRAP)
                    }

                    promise.resolve(base64Result)
                }
            } catch (e: Exception) {
                promise.reject("DECRYPTION_ERROR", e.message, e)
            }
        }
    }

    /**
     * Native multithreaded PBKDF2-SHA512 derivation.
     */
    @ReactMethod
    fun pbkdf2(
        password: String,
        saltHex: String,
        iterations: Int,
        keyLengthBits: Int,
        promise: Promise
    ) {
        executor.execute {
            try {
                val salt = hexToBytes(saltHex)
                val spec = PBEKeySpec(password.toCharArray(), salt, iterations, keyLengthBits)
                val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512")
                val keyBytes = factory.generateSecret(spec).encoded
                promise.resolve(bytesToHex(keyBytes))
            } catch (e: Exception) {
                promise.reject("KDF_ERROR", e.message, e)
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Android Keystore / TEE / StrongBox Biometric Authentication
    // ─────────────────────────────────────────────────────────────────────────────

    /**
     * Checks if biometric hardware is present, enrolled, and enabled in LifeVault.
     */
    @ReactMethod
    fun canAuthenticate(promise: Promise) {
        try {
            val biometricManager = BiometricManager.from(reactContext)
            val canAuth = biometricManager.canAuthenticate(BIOMETRIC_STRONG)
            val isAvailable = canAuth == BiometricManager.BIOMETRIC_SUCCESS
            val isEnrolled = canAuth != BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED &&
                    canAuth != BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE &&
                    canAuth != BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE

            val prefs = reactContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val hasSecret = prefs.contains(KEY_CIPHERTEXT) && prefs.contains(KEY_IV)

            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            val hasKey = keyStore.containsAlias(BIOMETRIC_KEY_ALIAS)

            val result = Arguments.createMap().apply {
                putBoolean("isAvailable", isAvailable)
                putBoolean("isEnrolled", isEnrolled)
                putBoolean("enabledInApp", hasSecret && hasKey)
            }
            promise.resolve(result)
        } catch (e: Exception) {
            promise.reject("BIOMETRIC_CHECK_ERROR", e.message, e)
        }
    }

    /**
     * Generates a 256-bit AES-GCM key inside Android Keystore (TEE / StrongBox)
     * with setUserAuthenticationRequired(true) and setInvalidatedByBiometricEnrollment(true).
     * Encrypts the vault master password using authenticated BiometricPrompt.
     */
    @ReactMethod
    fun enableBiometric(password: String, promise: Promise) {
        UiThreadUtil.runOnUiThread {
            try {
                val activity = reactApplicationContext.currentActivity as? FragmentActivity
                if (activity == null) {
                    promise.reject("NO_ACTIVITY", "Current activity is not a FragmentActivity")
                    return@runOnUiThread
                }

                val keyGenerator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    "AndroidKeyStore"
                )

                var strongBoxFailed = false
                if (reactContext.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)) {
                    try {
                        val strongBoxBuilder = KeyGenParameterSpec.Builder(
                            BIOMETRIC_KEY_ALIAS,
                            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                        )
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .setKeySize(256)
                            .setUserAuthenticationRequired(true)
                            .setInvalidatedByBiometricEnrollment(true)
                            .setIsStrongBoxBacked(true)

                        keyGenerator.init(strongBoxBuilder.build())
                        keyGenerator.generateKey()
                    } catch (t: Throwable) {
                        strongBoxFailed = true
                    }
                } else {
                    strongBoxFailed = true
                }

                if (strongBoxFailed) {
                    val teeBuilder = KeyGenParameterSpec.Builder(
                        BIOMETRIC_KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .setUserAuthenticationRequired(true)
                        .setInvalidatedByBiometricEnrollment(true)

                    keyGenerator.init(teeBuilder.build())
                    keyGenerator.generateKey()
                }

                val keyStore = KeyStore.getInstance("AndroidKeyStore")
                keyStore.load(null)
                val secretKey = keyStore.getKey(BIOMETRIC_KEY_ALIAS, null)

                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)

                val executor = ContextCompat.getMainExecutor(activity)
                val biometricPrompt = BiometricPrompt(
                    activity,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            super.onAuthenticationSucceeded(result)
                            try {
                                val authCipher = result.cryptoObject?.cipher ?: cipher
                                val iv = authCipher.iv
                                val ciphertext = authCipher.doFinal(password.toByteArray(Charsets.UTF_8))

                                val prefs = reactContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                                prefs.edit()
                                    .putString(KEY_CIPHERTEXT, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
                                    .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                                    .apply()

                                val map = Arguments.createMap().apply {
                                    putBoolean("success", true)
                                }
                                promise.resolve(map)
                            } catch (e: Exception) {
                                promise.reject("ENCRYPTION_ERROR", e.message, e)
                            }
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            super.onAuthenticationError(errorCode, errString)
                            val map = Arguments.createMap().apply {
                                putBoolean("success", false)
                                putBoolean("canceled", errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON)
                                putString("error", errString.toString())
                            }
                            promise.resolve(map)
                        }

                        override fun onAuthenticationFailed() {
                            super.onAuthenticationFailed()
                        }
                    }
                )

                val promptInfo = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Enable Fingerprint Lock")
                    .setSubtitle("Confirm your fingerprint to lock your vault key in hardware (TEE)")
                    .setNegativeButtonText("Cancel")
                    .setAllowedAuthenticators(BIOMETRIC_STRONG)
                    .build()

                biometricPrompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
            } catch (e: Exception) {
                promise.reject("BIOMETRIC_INIT_ERROR", e.message, e)
            }
        }
    }

    /**
     * Shows BiometricPrompt with hardware-authenticated Cipher in DECRYPT_MODE.
     * Decrypts the vault master password in volatile RAM.
     */
    @ReactMethod
    fun authenticateWithBiometric(promise: Promise) {
        UiThreadUtil.runOnUiThread {
            try {
                val activity = reactApplicationContext.currentActivity as? FragmentActivity
                if (activity == null) {
                    promise.reject("NO_ACTIVITY", "Current activity is not a FragmentActivity")
                    return@runOnUiThread
                }

                val prefs = reactContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val ciphertextBase64 = prefs.getString(KEY_CIPHERTEXT, null)
                val ivBase64 = prefs.getString(KEY_IV, null)

                if (ciphertextBase64 == null || ivBase64 == null) {
                    val map = Arguments.createMap().apply {
                        putBoolean("success", false)
                        putBoolean("canceled", false)
                        putString("error", "Biometric unlock not enabled")
                    }
                    promise.resolve(map)
                    return@runOnUiThread
                }

                val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
                val iv = Base64.decode(ivBase64, Base64.NO_WRAP)

                val keyStore = KeyStore.getInstance("AndroidKeyStore")
                keyStore.load(null)
                val secretKey = keyStore.getKey(BIOMETRIC_KEY_ALIAS, null)
                if (secretKey == null) {
                    val map = Arguments.createMap().apply {
                        putBoolean("success", false)
                        putBoolean("canceled", false)
                        putString("error", "Hardware key invalidated (new fingerprint enrolled)")
                    }
                    promise.resolve(map)
                    return@runOnUiThread
                }

                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))

                val executor = ContextCompat.getMainExecutor(activity)
                val biometricPrompt = BiometricPrompt(
                    activity,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            super.onAuthenticationSucceeded(result)
                            try {
                                val authCipher = result.cryptoObject?.cipher ?: cipher
                                val decryptedBytes = authCipher.doFinal(ciphertext)
                                val password = String(decryptedBytes, Charsets.UTF_8)

                                val map = Arguments.createMap().apply {
                                    putBoolean("success", true)
                                    putString("password", password)
                                }
                                promise.resolve(map)
                            } catch (e: Exception) {
                                promise.reject("DECRYPTION_ERROR", e.message, e)
                            }
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            super.onAuthenticationError(errorCode, errString)
                            val map = Arguments.createMap().apply {
                                putBoolean("success", false)
                                putBoolean("canceled", errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON)
                                putString("error", errString.toString())
                            }
                            promise.resolve(map)
                        }

                        override fun onAuthenticationFailed() {
                            super.onAuthenticationFailed()
                        }
                    }
                )

                val promptInfo = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock LifeVault")
                    .setSubtitle("Touch the fingerprint sensor to unlock")
                    .setNegativeButtonText("Use Password")
                    .setAllowedAuthenticators(BIOMETRIC_STRONG)
                    .build()

                biometricPrompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
            } catch (e: Exception) {
                promise.reject("BIOMETRIC_UNLOCK_ERROR", e.message, e)
            }
        }
    }

    /**
     * Revokes biometric access: deletes key from AndroidKeyStore and clears stored ciphertext.
     */
    @ReactMethod
    fun disableBiometric(promise: Promise) {
        try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            if (keyStore.containsAlias(BIOMETRIC_KEY_ALIAS)) {
                keyStore.deleteEntry(BIOMETRIC_KEY_ALIAS)
            }

            val prefs = reactContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().clear().apply()

            val map = Arguments.createMap().apply {
                putBoolean("success", true)
            }
            promise.resolve(map)
        } catch (e: Exception) {
            promise.reject("DISABLE_BIOMETRIC_ERROR", e.message, e)
        }
    }

    private fun hexToBytes(hex: String): ByteArray {
        val len = hex.length
        val data = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            data[i / 2] = ((Character.digit(hex[i], 16) shl 4) +
                    Character.digit(hex[i + 1], 16)).toByte()
            i += 2
        }
        return data
    }

    private fun bytesToHex(bytes: ByteArray, length: Int = bytes.size): String {
        val hexChars = CharArray(length * 2)
        val hexArray = "0123456789abcdef".toCharArray()
        for (j in 0 until length) {
            val v = bytes[j].toInt() and 0xFF
            hexChars[j * 2] = hexArray[v ushr 4]
            hexChars[j * 2 + 1] = hexArray[v and 0x0F]
        }
        return String(hexChars)
    }
}
