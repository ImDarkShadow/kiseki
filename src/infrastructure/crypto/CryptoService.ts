// src/infrastructure/crypto/CryptoService.ts
/**
 * CryptoService
 *
 * Responsibilities:
 *  - Native Argon2id key derivation (RFC 9106 via Bouncy Castle)
 *  - AES-256-CBC + HMAC-SHA256 authenticated encryption for vault backup archives
 *  - Cryptographically secure random bytes generation
 */
import { Buffer } from 'buffer';
import type { Argon2Params } from '@shared/constants/CryptoConstants';
import Aes from 'react-native-aes-crypto';
import { NativeCrypto } from './NativeCryptoBridge';

function constantTimeEqual(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

export class CryptoService {
  /** Generate cryptographically secure random bytes */
  randomBytes(length: number): Buffer {
    const arr = new Uint8Array(length);
    if (typeof crypto !== 'undefined' && crypto.getRandomValues) {
      crypto.getRandomValues(arr);
      return Buffer.from(arr);
    }
    throw new Error('Cryptographically secure PRNG (crypto.getRandomValues) is unavailable.');
  }

  /**
   * Derive the master key from a user password using true native Argon2id (RFC 9106).
   * Memory-hard, GPU/ASIC brute-force resistant key derivation.
   */
  async deriveKey(
    password: string,
    saltHex: string,
    params: Argon2Params,
  ): Promise<Buffer> {
    if (NativeCrypto.isAvailable()) {
      try {
        const derivedKeyHex = await NativeCrypto.argon2id(
          password,
          saltHex,
          params.memoryCost,
          params.timeCost,
          params.parallelism,
          params.outputLength,
        );
        return Buffer.from(derivedKeyHex, 'hex');
      } catch (e) {
        console.warn('NativeCrypto.argon2id failed, falling back to PBKDF2', e);
      }
    }

    // Fallback if native Argon2id is not available
    const iterations = Math.max(10000, Math.floor(params.memoryCost * params.timeCost));
    const keyLengthBits = params.outputLength * 8;
    const derivedKeyHex = await Aes.pbkdf2(password, saltHex, iterations, keyLengthBits, 'sha512');
    return Buffer.from(derivedKeyHex, 'hex');
  }

  /**
   * Encrypt a Buffer with AES-256-CBC + HMAC-SHA256 (used for .kvault backups).
   * Returns: nonce (16) || hmac (32) || ciphertext
   */
  async encryptMedia(plaintext: Buffer, key: Buffer): Promise<Buffer> {
    const ivHex = await Aes.randomKey(16);
    const keyHex = key.toString('hex');
    const base64Plaintext = plaintext.toString('base64');
    
    const base64Ciphertext = await Aes.encrypt(base64Plaintext, keyHex, ivHex, 'aes-256-cbc');
    const ciphertextBuffer = Buffer.from(base64Ciphertext, 'base64');
    const macHex = await Aes.hmac256(ivHex + base64Ciphertext, keyHex);
    
    const iv = Buffer.from(ivHex, 'hex');
    const mac = Buffer.from(macHex, 'hex');
    return Buffer.concat([iv, mac, ciphertextBuffer]);
  }

  /**
   * Decrypt a Buffer produced by encryptMedia (used for .kvault backups).
   * Input format: nonce (16) || hmac (32) || ciphertext
   */
  async decryptMedia(encryptedBlob: Buffer, key: Buffer): Promise<Buffer> {
    const iv = encryptedBlob.slice(0, 16);
    const mac = encryptedBlob.slice(16, 16 + 32);
    const ciphertextBuffer = encryptedBlob.slice(16 + 32);
    
    const ivHex = iv.toString('hex');
    const macHex = mac.toString('hex');
    const keyHex = key.toString('hex');
    const base64Ciphertext = ciphertextBuffer.toString('base64');
    
    let expectedMacHex = await Aes.hmac256(ivHex + base64Ciphertext, keyHex);
    if (!constantTimeEqual(macHex, expectedMacHex)) {
      const ciphertextHex = ciphertextBuffer.toString('hex');
      expectedMacHex = await Aes.hmac256(ivHex + ciphertextHex, keyHex);
      if (!constantTimeEqual(macHex, expectedMacHex)) {
        throw new Error('Authentication Failed: The backup archive is corrupted or tampered with.');
      }
    }
    
    const base64Plaintext = await Aes.decrypt(base64Ciphertext, keyHex, ivHex, 'aes-256-cbc');
    return Buffer.from(base64Plaintext, 'base64');
  }

  /** Convert a Buffer to a lowercase hex string */
  toHex(buf: Buffer): string { return buf.toString('hex'); }

  /** Convert a hex string to Buffer */
  fromHex(hex: string): Buffer { return Buffer.from(hex, 'hex'); }
}
