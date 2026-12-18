package com.kiseki.app.data.crypto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object CryptoEngine {

    val MAGIC = byteArrayOf(0x4c.toByte(), 0x56.toByte(), 0x4d.toByte(), 0x31.toByte()) // "LVM1"

    /**
     * Native RFC 9106 Argon2id key derivation using Bouncy Castle.
     * Memory-hard, GPU/ASIC resistant key derivation.
     */
    fun argon2id(
        password: String,
        salt: ByteArray,
        memoryCostKB: Int = 65536,
        timeCost: Int = 3,
        parallelism: Int = 4,
        outputLengthBytes: Int = 32
    ): ByteArray {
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
        return result
    }

    /**
     * Generates cryptographically secure random bytes.
     */
    fun randomBytes(length: Int): ByteArray {
        val bytes = ByteArray(length)
        SecureRandom().nextBytes(bytes)
        return bytes
    }

    /**
     * Fast streaming authenticated file encryption (AES-256-CBC + HMAC-SHA256).
     * Output format: MAGIC(4) || IV(16) || HMAC(32) || ciphertext
     */
    fun encryptFile(
        context: Context,
        sourceUri: Uri,
        destFile: File,
        key: ByteArray
    ): Long {
        destFile.parentFile?.mkdirs()

        val secretKey = SecretKeySpec(key, "AES")
        val macKey = SecretKeySpec(key, "HmacSHA256")

        val inputStream: InputStream = if (sourceUri.scheme == "content") {
            context.contentResolver.openInputStream(sourceUri)
                ?: throw FileNotFoundException("Cannot open content URI: $sourceUri")
        } else {
            val path = sourceUri.path ?: sourceUri.toString()
            FileInputStream(File(path))
        }

        val iv = randomBytes(16)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, IvParameterSpec(iv))

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(macKey)
        mac.update(MAGIC)
        mac.update(iv)

        val raf = RandomAccessFile(destFile, "rw")
        try {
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
        } finally {
            raf.close()
            inputStream.close()
        }

        return destFile.length()
    }

    /**
     * Fast streaming authenticated file decryption (AES-256-CBC + HMAC-SHA256).
     */
    fun decryptFile(
        sourceFile: File,
        destFile: File,
        key: ByteArray
    ): Long {
        if (!sourceFile.exists()) {
            throw FileNotFoundException("Encrypted source file not found: ${sourceFile.absolutePath}")
        }

        destFile.parentFile?.mkdirs()

        val secretKey = SecretKeySpec(key, "AES")
        val macKey = SecretKeySpec(key, "HmacSHA256")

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
                if (readExact(fis, iv) != 16 || readExact(fis, expectedHmac) != 32) {
                    throw SecurityException("Encrypted file header is truncated or corrupted.")
                }
                mac.update(MAGIC)
                mac.update(iv)
            } else if (readMagic == 4) {
                System.arraycopy(header, 0, iv, 0, 4)
                if (readExact(fis, iv, 4, 12) != 12 || readExact(fis, expectedHmac) != 32) {
                    throw SecurityException("Encrypted file header is truncated or corrupted.")
                }
                mac.update(iv)
            } else {
                throw SecurityException("Encrypted file header is truncated or corrupted.")
            }

            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, IvParameterSpec(iv))

            val fos = FileOutputStream(destFile)
            var succeeded = false
            try {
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
                    throw SecurityException("Authentication Failed: The file is corrupted or tampered with.")
                }

                val finalChunk = cipher.doFinal()
                if (finalChunk != null && finalChunk.isNotEmpty()) {
                    fos.write(finalChunk)
                }
                succeeded = true
            } finally {
                fos.close()
                if (!succeeded && destFile.exists()) {
                    destFile.delete()
                }
            }
        }

        return destFile.length()
    }

    /**
     * Decrypts encrypted photo directly in memory and decodes into Bitmap.
     * Prevents writing plaintext images to physical storage!
     * Supports memory-efficient downsampling (inSampleSize) to prevent OOM.
     */
    fun decryptToBitmap(
        sourceFile: File,
        key: ByteArray,
        maxDim: Int = 1200
    ): Bitmap? {
        if (!sourceFile.exists()) return null

        val secretKey = SecretKeySpec(key, "AES")
        val macKey = SecretKeySpec(key, "HmacSHA256")

        return FileInputStream(sourceFile).use { fis ->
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
                if (readExact(fis, iv) != 16 || readExact(fis, expectedHmac) != 32) {
                    throw SecurityException("Encrypted media header is truncated or corrupted.")
                }
                mac.update(MAGIC)
                mac.update(iv)
                cipherOffset = 4L + 16L + 32L
            } else if (readMagic == 4) {
                System.arraycopy(header, 0, iv, 0, 4)
                if (readExact(fis, iv, 4, 12) != 12 || readExact(fis, expectedHmac) != 32) {
                    throw SecurityException("Encrypted media header is truncated or corrupted.")
                }
                mac.update(iv)
                cipherOffset = 16L + 32L
            } else {
                throw SecurityException("Encrypted media header is truncated or corrupted.")
            }

            val cipherLength = sourceFile.length() - cipherOffset
            if (cipherLength <= 0L || cipherLength > 64L * 1024L * 1024L) {
                throw SecurityException("Invalid encrypted media payload size: $cipherLength")
            }
            val cipherBytes = ByteArray(cipherLength.toInt())
            var totalRead = 0
            while (totalRead < cipherLength) {
                val r = fis.read(cipherBytes, totalRead, (cipherLength - totalRead).toInt())
                if (r == -1) break
                totalRead += r
            }
            if (totalRead != cipherBytes.size) {
                throw SecurityException("Encrypted media payload is truncated.")
            }

            mac.update(cipherBytes, 0, totalRead)
            val computedHmac = mac.doFinal()

            if (!MessageDigest.isEqual(expectedHmac, computedHmac)) {
                throw SecurityException("Authentication Failed: Encrypted media file corrupted or tampered with.")
            }

            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, IvParameterSpec(iv))
            val decryptedBytes = cipher.doFinal(cipherBytes, 0, totalRead)

            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeByteArray(decryptedBytes, 0, decryptedBytes.size, boundsOptions)

            var sampleSize = 1
            if (boundsOptions.outWidth > maxDim || boundsOptions.outHeight > maxDim) {
                val halfWidth = boundsOptions.outWidth / 2
                val halfHeight = boundsOptions.outHeight / 2
                while (halfWidth / sampleSize >= maxDim && halfHeight / sampleSize >= maxDim) {
                    sampleSize *= 2
                }
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(decryptedBytes, 0, decryptedBytes.size, decodeOptions)
        }
    }

    /**
     * Encrypt in-memory byte array (used for .kvault backups).
     * Format: IV(16) || HMAC(32) || Ciphertext
     */
    fun encryptBytes(plaintext: ByteArray, key: ByteArray): ByteArray {
        val iv = randomBytes(16)
        val secretKey = SecretKeySpec(key, "AES")
        val macKey = SecretKeySpec(key, "HmacSHA256")

        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, IvParameterSpec(iv))
        val ciphertext = cipher.doFinal(plaintext)

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(macKey)
        mac.update(iv)
        mac.update(ciphertext)
        val hmac = mac.doFinal()

        val output = ByteArray(16 + 32 + ciphertext.size)
        System.arraycopy(iv, 0, output, 0, 16)
        System.arraycopy(hmac, 0, output, 16, 32)
        System.arraycopy(ciphertext, 0, output, 16 + 32, ciphertext.size)
        return output
    }

    /**
     * Decrypt in-memory byte array (used for .kvault backups).
     * Input: IV(16) || HMAC(32) || Ciphertext
     */
    fun decryptBytes(encryptedBlob: ByteArray, key: ByteArray): ByteArray {
        if (encryptedBlob.size < 48) {
            throw IllegalArgumentException("Encrypted blob too small")
        }

        val iv = ByteArray(16)
        val expectedHmac = ByteArray(32)
        val cipherLength = encryptedBlob.size - 48
        val ciphertext = ByteArray(cipherLength)

        System.arraycopy(encryptedBlob, 0, iv, 0, 16)
        System.arraycopy(encryptedBlob, 16, expectedHmac, 0, 32)
        System.arraycopy(encryptedBlob, 48, ciphertext, 0, cipherLength)

        val secretKey = SecretKeySpec(key, "AES")
        val macKey = SecretKeySpec(key, "HmacSHA256")

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(macKey)
        mac.update(iv)
        mac.update(ciphertext)
        val computedHmac = mac.doFinal()

        if (!MessageDigest.isEqual(expectedHmac, computedHmac)) {
            // Also check legacy string concatenation format HMAC
            val ivHex = bytesToHex(iv)
            val b64Cipher = org.bouncycastle.util.encoders.Base64.toBase64String(ciphertext)
            val legacyMac = Mac.getInstance("HmacSHA256")
            legacyMac.init(macKey)
            legacyMac.update((ivHex + b64Cipher).toByteArray(Charsets.UTF_8))
            val legacyComputedHmac = legacyMac.doFinal()

            if (!MessageDigest.isEqual(expectedHmac, legacyComputedHmac)) {
                throw SecurityException("Authentication Failed: The backup archive is corrupted or tampered with.")
            }
        }

        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, IvParameterSpec(iv))
        return cipher.doFinal(ciphertext)
    }

    private fun readExact(stream: InputStream, dest: ByteArray, offset: Int = 0, length: Int = dest.size): Int {
        var readTotal = 0
        while (readTotal < length) {
            val r = stream.read(dest, offset + readTotal, length - readTotal)
            if (r == -1) break
            readTotal += r
        }
        return readTotal
    }

    fun hexToBytes(hex: String): ByteArray {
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

    fun bytesToHex(bytes: ByteArray, length: Int = bytes.size): String {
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
