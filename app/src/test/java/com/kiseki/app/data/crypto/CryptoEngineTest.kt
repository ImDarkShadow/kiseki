package com.kiseki.app.data.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Arrays

class CryptoEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testHexConversionRoundTrip() {
        val original = byteArrayOf(0x00, 0x01, 0x0F, 0x10, 0x7F, 0x80.toByte(), 0xFF.toByte())
        val hex = CryptoEngine.bytesToHex(original)
        assertEquals("00010f107f80ff", hex)
        val decoded = CryptoEngine.hexToBytes(hex)
        assertArrayEquals(original, decoded)
    }

    @Test
    fun testRandomBytesLengthAndNonZero() {
        val bytes16 = CryptoEngine.randomBytes(16)
        val bytes32 = CryptoEngine.randomBytes(32)
        assertEquals(16, bytes16.size)
        assertEquals(32, bytes32.size)
        // Two random byte arrays should practically never be identical
        val bytes16b = CryptoEngine.randomBytes(16)
        assertFalse(Arrays.equals(bytes16, bytes16b))
    }

    @Test
    fun testArgon2idKeyDerivationIsDeterministic() {
        val password = "StrongMasterPassword123!"
        val salt = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16)

        // Using smaller iterations/memory for unit test speed
        val key1 = CryptoEngine.argon2id(password, salt, memoryCostKB = 1024, timeCost = 1, parallelism = 1)
        val key2 = CryptoEngine.argon2id(password, salt, memoryCostKB = 1024, timeCost = 1, parallelism = 1)

        assertEquals(32, key1.size)
        assertArrayEquals(key1, key2)

        // Different password yields different key
        val keyDifferentPass = CryptoEngine.argon2id("OtherPassword", salt, memoryCostKB = 1024, timeCost = 1, parallelism = 1)
        assertFalse(Arrays.equals(key1, keyDifferentPass))
    }

    @Test
    fun testEncryptAndDecryptBytesRoundTrip() {
        val key = CryptoEngine.randomBytes(32)
        val plaintext = "Kiseki Encrypted Journal Entry: Secrets & Memories.".toByteArray(Charsets.UTF_8)

        val encrypted = CryptoEngine.encryptBytes(plaintext, key)
        assertTrue(encrypted.size > plaintext.size + 48) // IV(16) + HMAC(32) + padding

        val decrypted = CryptoEngine.decryptBytes(encrypted, key)
        assertArrayEquals(plaintext, decrypted)
        assertEquals("Kiseki Encrypted Journal Entry: Secrets & Memories.", String(decrypted, Charsets.UTF_8))
    }

    @Test(expected = SecurityException::class)
    fun testDecryptBytesFailsOnTamperedCiphertext() {
        val key = CryptoEngine.randomBytes(32)
        val plaintext = "Sensitive data to protect".toByteArray(Charsets.UTF_8)
        val encrypted = CryptoEngine.encryptBytes(plaintext, key)

        // Tamper with the ciphertext (byte after IV and HMAC header)
        val tampered = encrypted.clone()
        tampered[49] = (tampered[49].toInt() xor 0xFF).toByte()

        CryptoEngine.decryptBytes(tampered, key)
    }

    @Test(expected = SecurityException::class)
    fun testDecryptBytesFailsWithWrongKey() {
        val key1 = CryptoEngine.randomBytes(32)
        val key2 = CryptoEngine.randomBytes(32)
        val plaintext = "Super secret text".toByteArray(Charsets.UTF_8)
        val encrypted = CryptoEngine.encryptBytes(plaintext, key1)

        CryptoEngine.decryptBytes(encrypted, key2)
    }

    @Test
    fun testDecryptToBitmapHandlesTruncatedFileWithoutNegativeArraySize() {
        val key = CryptoEngine.randomBytes(32)
        val tinyFile = tempFolder.newFile("truncated.enc")
        tinyFile.writeBytes(byteArrayOf(0x4c, 0x56, 0x4d, 0x31, 0x01, 0x02))

        try {
            CryptoEngine.decryptToBitmap(tinyFile, key)
            fail("Expected SecurityException for truncated header")
        } catch (_: SecurityException) {
            // Expected safe rejection instead of NegativeArraySizeException
        }
    }

    @Test
    fun testDecryptFileRejectsTruncatedAndCleansDestination() {
        val key = CryptoEngine.randomBytes(32)
        val badSource = tempFolder.newFile("bad.enc")
        badSource.writeBytes(CryptoEngine.MAGIC + ByteArray(20)) // Missing full HMAC

        val dest = File(tempFolder.root, "out.mp4")
        try {
            CryptoEngine.decryptFile(badSource, dest, key)
            fail("Expected SecurityException for truncated header")
        } catch (_: SecurityException) {
            assertFalse(dest.exists())
        }
    }
}
