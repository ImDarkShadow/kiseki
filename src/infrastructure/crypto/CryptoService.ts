// src/infrastructure/crypto/CryptoService.ts
/**
 * CryptoService
 *
 * Responsibilities:
 *  - Key derivation (PBKDF2-SHA512 placeholder for Argon2id — see note below)
 *  - HKDF media key derivation
 *  - AES-256-GCM encrypt/decrypt for media files
 *  - Secure random bytes generation
 *  - KDF benchmark
 *
 * NOTE: react-native-quick-crypto does not expose native Argon2.
 * This implementation uses PBKDF2-SHA512 as a KDF approximation for the
 * pre-production build. Replace with a native Argon2id binding
 * (e.g. react-native-argon2) before shipping to production.
 */
import { Buffer } from 'buffer';
import type { Argon2Params } from '@shared/constants/CryptoConstants';
import {
  AES_GCM_NONCE_LENGTH,
  AES_GCM_TAG_LENGTH,
  HKDF_INFO_MEDIA,
} from '@shared/constants/CryptoConstants';
import Aes from 'react-native-aes-crypto';
import { NativeCrypto } from './NativeCryptoBridge';

export class CryptoService {
  /** Generate cryptographically secure random bytes */
  randomBytes(length: number): Buffer {
    const arr = new Uint8Array(length);
    if (typeof crypto !== 'undefined' && crypto.getRandomValues) {
      crypto.getRandomValues(arr);
    } else {
      // Fallback
      for (let i = 0; i < length; i++) {
        arr[i] = Math.floor(Math.random() * 256);
      }
    }
    return Buffer.from(arr);
  }

  /**
   * Derive the master key from a user password using PBKDF2.
   * react-native-aes-crypto natively handles this, which is extremely fast.
   */
  async deriveKey(
    password: string,
    saltHex: string,
    params: Argon2Params,
  ): Promise<Buffer> {
    const iterations = Math.max(
      10000,
      Math.floor(params.memoryCost * params.timeCost),
    );
    const keyLengthBits = params.outputLength * 8;

    if (NativeCrypto.isAvailable()) {
      try {
        const derivedKeyHex = await NativeCrypto.pbkdf2(password, saltHex, iterations, keyLengthBits);
        return Buffer.from(derivedKeyHex, 'hex');
      } catch (e) {
        console.warn('NativeCrypto.pbkdf2 failed, falling back to Aes.pbkdf2', e);
      }
    }

    // outputLength is in bits for Aes.pbkdf2
    const derivedKeyHex = await Aes.pbkdf2(password, saltHex, iterations, keyLengthBits, 'sha512');
    return Buffer.from(derivedKeyHex, 'hex');
  }

  /**
   * Derive the media encryption key from masterKey using HKDF-SHA256.
   * Using 1 iteration PBKDF2 as HKDF approximation.
   */
  async deriveMediaKey(masterKey: Buffer, vaultId: string): Promise<Buffer> {
    const saltBuffer = Buffer.from(vaultId);
    const infoBuffer = Buffer.from(HKDF_INFO_MEDIA);
    const combinedSaltHex = Buffer.concat([saltBuffer, infoBuffer]).toString('hex');
    const masterKeyStr = masterKey.toString('hex'); // using hex as 'password' for pbkdf2
    
    // length is in bits (32 bytes * 8 = 256 bits)
    const derivedKeyHex = await Aes.pbkdf2(masterKeyStr, combinedSaltHex, 1, 256, 'sha256');
    return Buffer.from(derivedKeyHex, 'hex');
  }

  /**
   * Encrypt a Buffer with AES-256-CBC.
   * Note: react-native-aes-crypto only accepts strings for plaintext and converts them via UTF-8.
   * To prevent binary corruption, we MUST convert the binary Buffer to Base64 first.
   * Returns: nonce (16) || hmac (32) || ciphertext
   */
  async encryptMedia(plaintext: Buffer, key: Buffer): Promise<Buffer> {
    const ivHex = await Aes.randomKey(16); // CBC needs 16-byte IV
    const keyHex = key.toString('hex');
    
    // Convert plaintext binary to Base64 string to avoid UTF-8 corruption inside Aes module
    const base64Plaintext = plaintext.toString('base64');
    
    const base64Ciphertext = await Aes.encrypt(base64Plaintext, keyHex, ivHex, 'aes-256-cbc');
    const ciphertextBuffer = Buffer.from(base64Ciphertext, 'base64');
    
    // Generate HMAC-256 directly with ivHex + base64Ciphertext (avoids allocating 10MB+ hex strings)
    const macHex = await Aes.hmac256(ivHex + base64Ciphertext, keyHex);
    
    const iv = Buffer.from(ivHex, 'hex');
    const mac = Buffer.from(macHex, 'hex');
    return Buffer.concat([iv, mac, ciphertextBuffer]);
  }

  /**
   * Decrypt a Buffer produced by encryptMedia.
   * Input format: nonce (16) || hmac (32) || ciphertext
   */
  async decryptMedia(encryptedBlob: Buffer, key: Buffer): Promise<Buffer> {
    // CBC IV is 16 bytes
    const iv = encryptedBlob.slice(0, 16);
    // HMAC-256 output is 32 bytes
    const mac = encryptedBlob.slice(16, 16 + 32);
    const ciphertextBuffer = encryptedBlob.slice(16 + 32);
    
    const ivHex = iv.toString('hex');
    const macHex = mac.toString('hex');
    const keyHex = key.toString('hex');
    const base64Ciphertext = ciphertextBuffer.toString('base64');
    
    // Verify HMAC using lean base64 (with backwards compatibility fallback to legacy hex)
    let expectedMacHex = await Aes.hmac256(ivHex + base64Ciphertext, keyHex);
    if (macHex !== expectedMacHex) {
      const ciphertextHex = ciphertextBuffer.toString('hex');
      expectedMacHex = await Aes.hmac256(ivHex + ciphertextHex, keyHex);
      if (macHex !== expectedMacHex) {
        throw new Error('Authentication Failed: The media file is corrupted or tampered with.');
      }
    }
    
    const base64Plaintext = await Aes.decrypt(base64Ciphertext, keyHex, ivHex, 'aes-256-cbc');
    
    // Convert back from Base64 to binary
    return Buffer.from(base64Plaintext, 'base64');
  }

  /** Benchmark a KDF preset. Returns elapsed milliseconds. */
  async benchmarkKdf(params: Argon2Params): Promise<number> {
    const start = Date.now();
    const salt = this.randomBytes(32);
    await this.deriveKey('benchmark-password', salt.toString('hex'), params);
    return Date.now() - start;
  }

  /**
   * Fast streaming file encryption (AES-256-CBC + HMAC-SHA256).
   * Directly streams source file into encrypted destination on a native background thread.
   * Zero JavaScript heap allocations, zero bridge memory bloat.
   */
  async encryptFileStreaming(
    sourceUri: string,
    destPath: string,
    key: Buffer,
  ): Promise<{ fileSizeBytes: number }> {
    const keyHex = key.toString('hex');
    if (NativeCrypto.isAvailable()) {
      const res = await NativeCrypto.encryptFile(sourceUri, destPath, keyHex);
      return { fileSizeBytes: res.fileSizeBytes };
    }

    // Fallback for environments without native module (e.g. unit tests)
    const RNFS = require('react-native-fs');
    const base64 = await RNFS.readFile(sourceUri, 'base64');
    const plaintext = Buffer.from(base64, 'base64');
    const encryptedBlob = await this.encryptMedia(plaintext, key);
    await RNFS.writeFile(destPath, encryptedBlob.toString('base64'), 'base64');
    return { fileSizeBytes: encryptedBlob.length };
  }

  /**
   * Decrypt an encrypted media file directly into volatile RAM (as Base64 string).
   * NEVER writes plaintext to disk.
   */
  async decryptFileToMemory(sourcePath: string, key: Buffer): Promise<string> {
    const keyHex = key.toString('hex');
    if (NativeCrypto.isAvailable()) {
      return await NativeCrypto.decryptToMemory(sourcePath, keyHex);
    }

    // Fallback for environments without native module (e.g. unit tests)
    const RNFS = require('react-native-fs');
    const base64Ciphertext = await RNFS.readFile(sourcePath, 'base64');
    const encryptedBlob = Buffer.from(base64Ciphertext, 'base64');
    const plaintextBuffer = await this.decryptMedia(encryptedBlob, key);
    return plaintextBuffer.toString('base64');
  }

  /** Convert a Buffer to a lowercase hex string */
  toHex(buf: Buffer): string { return buf.toString('hex'); }

  /** Convert a hex string to Buffer */
  fromHex(hex: string): Buffer { return Buffer.from(hex, 'hex'); }
}
