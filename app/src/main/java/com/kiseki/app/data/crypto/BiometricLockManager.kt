package com.kiseki.app.data.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

data class BiometricStatus(
    val isAvailable: Boolean,
    val isEnrolled: Boolean,
    val enabledInApp: Boolean
)

object BiometricLockManager {
    private const val BIOMETRIC_KEY_ALIAS = "KisekiBiometricKey"
    private const val PREFS_NAME = "kiseki_biometrics"
    private const val KEY_CIPHERTEXT = "vault_secret_ciphertext"
    private const val KEY_IV = "vault_secret_iv"

    fun canAuthenticate(context: Context): BiometricStatus {
        val biometricManager = BiometricManager.from(context)
        val strongAuth = biometricManager.canAuthenticate(BIOMETRIC_STRONG)
        val weakAuth = biometricManager.canAuthenticate(BIOMETRIC_WEAK)

        val isHardwareAvailable = (strongAuth != BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE &&
                weakAuth != BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE) &&
                strongAuth != BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED

        val isEnrolled = strongAuth == BiometricManager.BIOMETRIC_SUCCESS ||
                weakAuth == BiometricManager.BIOMETRIC_SUCCESS

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasStoredKey = prefs.getString(KEY_CIPHERTEXT, null) != null

        return BiometricStatus(
            isAvailable = isHardwareAvailable,
            isEnrolled = isEnrolled,
            enabledInApp = isEnrolled && hasStoredKey
        )
    }

    fun enableBiometric(
        activity: FragmentActivity,
        masterPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        try {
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
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        try {
                            val authCipher = result.cryptoObject?.cipher ?: cipher
                            val ciphertext = authCipher.doFinal(masterPassword.toByteArray(Charsets.UTF_8))
                            val iv = authCipher.iv

                            val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            prefs.edit()
                                .putString(KEY_CIPHERTEXT, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
                                .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                                .apply()

                            onSuccess()
                        } catch (e: Exception) {
                            onError(e.message ?: "Failed to encrypt key")
                        }
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        onError(errString.toString())
                    }
                }
            )

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Enroll Fingerprint Lock")
                .setSubtitle("Confirm your fingerprint to secure the vault key in hardware Keystore")
                .setNegativeButtonText("Cancel")
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .build()

            prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
        } catch (e: Exception) {
            onError(e.message ?: "Biometric enrollment error")
        }
    }

    fun authenticateWithBiometric(
        activity: FragmentActivity,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ciphertextBase64 = prefs.getString(KEY_CIPHERTEXT, null)
        val ivBase64 = prefs.getString(KEY_IV, null)

        if (ciphertextBase64 == null || ivBase64 == null) {
            onError("Biometric unlock not enabled")
            return
        }

        try {
            val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)

            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            val secretKey = keyStore.getKey(BIOMETRIC_KEY_ALIAS, null)
            if (secretKey == null) {
                onError("Hardware key invalidated (fingerprints changed)")
                return
            }

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))

            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        try {
                            val authCipher = result.cryptoObject?.cipher ?: cipher
                            val decryptedBytes = authCipher.doFinal(ciphertext)
                            val password = String(decryptedBytes, Charsets.UTF_8)
                            onSuccess(password)
                        } catch (e: Exception) {
                            onError(e.message ?: "Decryption failed")
                        }
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                            onError(errString.toString())
                        }
                    }
                }
            )

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Kiseki")
                .setSubtitle("Touch the fingerprint sensor to unlock")
                .setNegativeButtonText("Use Password")
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .build()

            prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
        } catch (e: Exception) {
            onError(e.message ?: "Biometric unlock error")
        }
    }

    fun disableBiometric(context: Context) {
        try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            if (keyStore.containsAlias(BIOMETRIC_KEY_ALIAS)) {
                keyStore.deleteEntry(BIOMETRIC_KEY_ALIAS)
            }
        } catch (_: Exception) {}

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }
}
