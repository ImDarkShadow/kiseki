package com.kiseki.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import com.facebook.react.bridge.ActivityEventListener
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.BaseActivityEventListener
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.bridge.UiThreadUtil
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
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

class KisekiCryptoModule(private val reactContext: ReactApplicationContext) :
    ReactContextBaseJavaModule(reactContext) {

    private val executor = Executors.newFixedThreadPool(4)
    private val MAGIC = byteArrayOf(0x4c.toByte(), 0x56.toByte(), 0x4d.toByte(), 0x31.toByte()) // "LVM1"
    private val BIOMETRIC_KEY_ALIAS = "KisekiBiometricKey"
    private val PREFS_NAME = "kiseki_biometrics"
    private val KEY_CIPHERTEXT = "vault_secret_ciphertext"
    private val KEY_IV = "vault_secret_iv"

    private var pickDocumentPromise: Promise? = null
    private val PICK_DOCUMENT_REQUEST_CODE = 42001

    private val activityEventListener: ActivityEventListener = object : BaseActivityEventListener() {
        override fun onActivityResult(activity: Activity, requestCode: Int, resultCode: Int, data: Intent?) {
            if (requestCode == PICK_DOCUMENT_REQUEST_CODE) {
                val promise = pickDocumentPromise
                pickDocumentPromise = null
                if (promise == null) return

                if (resultCode != Activity.RESULT_OK || data?.data == null) {
                    val map = Arguments.createMap().apply {
                        putBoolean("canceled", true)
                    }
                    promise.resolve(map)
                    return
                }

                val uri: Uri = data.data!!
                executor.execute {
                    try {
                        var displayName = "import_file"
                        reactContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (nameIndex >= 0) {
                                    val name = cursor.getString(nameIndex)
                                    if (!name.isNullOrEmpty()) {
                                        displayName = name
                                    }
                                }
                            }
                        }

                        val tempFile = File(reactContext.cacheDir, "imported_" + displayName)
                        val inputStream = reactContext.contentResolver.openInputStream(uri)
                            ?: throw IllegalStateException("Unable to open input stream for URI: $uri")

                        FileOutputStream(tempFile).use { out ->
                            inputStream.copyTo(out)
                        }
                        inputStream.close()

                        val map = Arguments.createMap().apply {
                            putBoolean("canceled", false)
                            putString("filePath", tempFile.absolutePath)
                            putString("fileName", displayName)
                            putDouble("fileSizeBytes", tempFile.length().toDouble())
                        }
                        promise.resolve(map)
                    } catch (e: Exception) {
                        promise.reject("PICK_DOCUMENT_ERROR", e.message, e)
                    }
                }
            }
        }
    }

    init {
        reactContext.addActivityEventListener(activityEventListener)
    }

    override fun getName(): String = "KisekiCrypto"

    /**
     * Fast streaming file encryption (AES-256-CBC + HMAC-SHA256).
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

                val iv = ByteArray(16)
                SecureRandom().nextBytes(iv)

                val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                cipher.init(Cipher.ENCRYPT_MODE, secretKey, IvParameterSpec(iv))

                val mac = Mac.getInstance("HmacSHA256")
                mac.init(macKey)
                mac.update(MAGIC)
                mac.update(iv)

                val raf = RandomAccessFile(destFile, "rw")
                raf.setLength(0)
                raf.write(MAGIC)
                raf.write(iv)
                raf.write(ByteArray(32)) // Placeholder for HMAC

                val buffer = ByteArray(64 * 1024)
                var bytesRead: Int

                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    val encryptedChunk = cipher.update(buffer, 0, bytesRead)
                    if (encryptedChunk != null && encryptedChunk.isNotEmpty()) {
                        mac.update(encryptedChunk)
                        raf.write(encryptedChunk)
                    }
                }

                val finalChunk = cipher.doFinal()
                if (finalChunk != null && finalChunk.isNotEmpty()) {
                    mac.update(finalChunk)
                    raf.write(finalChunk)
                }

                val hmac = mac.doFinal()
                raf.seek(4L + 16L)
                raf.write(hmac)
                raf.close()
                inputStream.close()

                val map = Arguments.createMap().apply {
                    putDouble("fileSizeBytes", destFile.length().toDouble())
                }
                promise.resolve(map)
            } catch (e: Exception) {
                promise.reject("ENCRYPTION_ERROR", e.message, e)
            }
        }
    }

    /**
     * Fast streaming file decryption (AES-256-CBC + HMAC-SHA256).
     */
    @ReactMethod
    fun decryptFile(sourcePath: String, destPath: String, keyHex: String, promise: Promise) {
        executor.execute {
            try {
                val sourceFile = File(sourcePath)
                if (!sourceFile.exists()) {
                    throw FileNotFoundException("Source encrypted file not found: $sourcePath")
                }

                val keyBytes = hexToBytes(keyHex)
                val secretKey = SecretKeySpec(keyBytes, "AES")
                val macKey = SecretKeySpec(keyBytes, "HmacSHA256")

                val destFile = File(destPath)
                destFile.parentFile?.mkdirs()

                FileInputStream(sourceFile).use { fis ->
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

                    if (isMagic) {
                        fis.read(iv)
                        fis.read(expectedHmac)
                        mac.update(MAGIC)
                        mac.update(iv)
                    } else {
                        System.arraycopy(header, 0, iv, 0, 4)
                        fis.read(iv, 4, 12)
                        fis.read(expectedHmac)
                        mac.update(iv)
                    }

                    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                    cipher.init(Cipher.DECRYPT_MODE, secretKey, IvParameterSpec(iv))

                    val fos = FileOutputStream(destFile)
                    val buffer = ByteArray(64 * 1024)
                    var bytesRead: Int

                    while (fis.read(buffer).also { bytesRead = it } != -1) {
                        mac.update(buffer, 0, bytesRead)
                        val decryptedChunk = cipher.update(buffer, 0, bytesRead)
                        if (decryptedChunk != null && decryptedChunk.isNotEmpty()) {
                            fos.write(decryptedChunk)
                        }
                    }

                    val computedHmac = mac.doFinal()
                    if (!MessageDigest.isEqual(expectedHmac, computedHmac)) {
                        fos.close()
                        destFile.delete()
                        throw SecurityException("Authentication Failed: The encrypted file is corrupted or tampered with.")
                    }

                    val finalChunk = cipher.doFinal()
                    if (finalChunk != null && finalChunk.isNotEmpty()) {
                        fos.write(finalChunk)
                    }
                    fos.close()
                }

                val map = Arguments.createMap().apply {
                    putDouble("fileSizeBytes", destFile.length().toDouble())
                }
                promise.resolve(map)
            } catch (e: Exception) {
                promise.reject("DECRYPTION_ERROR", e.message, e)
            }
        }
    }

    /**
     * Decrypts encrypted media file directly to base64 in memory.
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
     * Native multithreaded Argon2id (RFC 9106) key derivation.
     * GPU and ASIC resistant memory-hard derivation using Bouncy Castle.
     */
    @ReactMethod
    fun argon2id(
        password: String,
        saltHex: String,
        memoryCostKB: Int,
        timeCost: Int,
        parallelism: Int,
        outputLengthBytes: Int,
        promise: Promise
    ) {
        executor.execute {
            try {
                val salt = hexToBytes(saltHex)
                val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                    .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                    .withMemoryAsKB(memoryCostKB)
                    .withIterations(timeCost)
                    .withParallelism(parallelism)
                    .withSalt(salt)
                    .build()

                val generator = Argon2BytesGenerator()
                generator.init(params)
                val result = ByteArray(outputLengthBytes)
                generator.generateBytes(password.toByteArray(Charsets.UTF_8), result)
                promise.resolve(bytesToHex(result))
            } catch (e: Exception) {
                promise.reject("ARGON2_ERROR", e.message, e)
            }
        }
    }

    /**
     * Native multithreaded PBKDF2-SHA512 derivation (kept for backward compatibility).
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
     * Checks if biometric hardware is present, enrolled, and enabled in Kiseki.
     */
    @ReactMethod
    fun canAuthenticate(promise: Promise) {
        try {
            val biometricManager = BiometricManager.from(reactContext)
            val strongAuth = biometricManager.canAuthenticate(BIOMETRIC_STRONG)
            val weakAuth = biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)

            val isHardwareAvailable = (strongAuth != BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ||
                    weakAuth != BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE) &&
                    strongAuth != BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED

            val isEnrolled = strongAuth == BiometricManager.BIOMETRIC_SUCCESS ||
                    weakAuth == BiometricManager.BIOMETRIC_SUCCESS

            val prefs = reactContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val hasStoredKey = prefs.getString(KEY_CIPHERTEXT, null) != null

            val map = Arguments.createMap().apply {
                putBoolean("isAvailable", isHardwareAvailable)
                putBoolean("isEnrolled", isEnrolled)
                putBoolean("enabledInApp", isEnrolled && hasStoredKey)
                putBoolean("available", isHardwareAvailable)
                putBoolean("enrolled", isEnrolled)
                putBoolean("enabled", isEnrolled && hasStoredKey)
                putString("biometryType", "Fingerprint / TEE")
            }
            promise.resolve(map)
        } catch (e: Exception) {
            promise.reject("BIOMETRIC_CHECK_ERROR", e.message, e)
        }
    }

    /**
     * Enables biometric unlock for the vault:
     * Generates a 256-bit AES key in Android Keystore backed by TEE / StrongBox.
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

                val keyStore = KeyStore.getInstance("AndroidKeyStore")
                keyStore.load(null)

                val keyGenerator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    "AndroidKeyStore"
                )

                val builder = KeyGenParameterSpec.Builder(
                    BIOMETRIC_KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setUserAuthenticationRequired(true)
                    .setInvalidatedByBiometricEnrollment(true)

                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                }

                keyGenerator.init(builder.build())
                val secretKey = keyGenerator.generateKey()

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
                                val passwordBytes = password.toByteArray(Charsets.UTF_8)
                                val ciphertext = authCipher.doFinal(passwordBytes)
                                val iv = authCipher.iv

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
                    .setTitle("Enroll Fingerprint Lock")
                    .setSubtitle("Confirm your fingerprint to secure the vault key in hardware Keystore")
                    .setNegativeButtonText("Cancel")
                    .setAllowedAuthenticators(BIOMETRIC_STRONG)
                    .build()

                biometricPrompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
            } catch (e: Exception) {
                promise.reject("BIOMETRIC_ENROLL_ERROR", e.message, e)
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
                    .setTitle("Unlock Kiseki")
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

    /**
     * Launch system file picker to select a backup file (.kvault or .json).
     */
    @ReactMethod
    fun pickDocument(mimeType: String?, promise: Promise) {
        val currentActivity = reactApplicationContext.currentActivity
        if (currentActivity == null) {
            promise.reject("ACTIVITY_NOT_FOUND", "Current activity is null")
            return
        }
        pickDocumentPromise = promise
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = if (!mimeType.isNullOrEmpty()) mimeType else "*/*"
            }
            currentActivity.startActivityForResult(intent, PICK_DOCUMENT_REQUEST_CODE)
        } catch (e: Exception) {
            pickDocumentPromise = null
            promise.reject("PICK_DOCUMENT_LAUNCH_ERROR", e.message, e)
        }
    }

    /**
     * Shares a local file via Android system Share Sheet using FileProvider.
     */
    @ReactMethod
    fun shareFile(filePath: String, mimeType: String, title: String, promise: Promise) {
        UiThreadUtil.runOnUiThread {
            try {
                val file = File(filePath)
                if (!file.exists()) {
                    promise.reject("FILE_NOT_FOUND", "File does not exist at $filePath")
                    return@runOnUiThread
                }
                val authority = "${reactContext.packageName}.fileprovider"
                val contentUri = FileProvider.getUriForFile(reactContext, authority, file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = if (mimeType.isNotEmpty()) mimeType else "*/*"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(intent, if (title.isNotEmpty()) title else "Export File").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                reactContext.startActivity(chooser)
                promise.resolve(true)
            } catch (e: Exception) {
                promise.reject("SHARE_FILE_ERROR", e.message, e)
            }
        }
    }

    /**
     * Opens a local file (e.g. decrypted video or photo) via Android system viewer using FileProvider.
     */
    @ReactMethod
    fun viewFile(filePath: String, mimeType: String, promise: Promise) {
        UiThreadUtil.runOnUiThread {
            try {
                val file = File(filePath)
                if (!file.exists()) {
                    promise.reject("FILE_NOT_FOUND", "File does not exist at $filePath")
                    return@runOnUiThread
                }
                val authority = "${reactContext.packageName}.fileprovider"
                val contentUri = FileProvider.getUriForFile(reactContext, authority, file)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, if (mimeType.isNotEmpty()) mimeType else "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                reactContext.startActivity(intent)
                promise.resolve(true)
            } catch (e: Exception) {
                promise.reject("VIEW_FILE_ERROR", e.message, e)
            }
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
