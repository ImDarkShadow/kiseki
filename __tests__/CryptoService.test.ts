import { Buffer } from 'buffer';
import { CryptoService } from '../src/infrastructure/crypto/CryptoService';
import { NativeCrypto } from '../src/infrastructure/crypto/NativeCryptoBridge';
import Aes from 'react-native-aes-crypto';

jest.mock('react-native-aes-crypto', () => ({
  randomKey: jest.fn().mockResolvedValue('00112233445566778899aabbccddeeff'),
  encrypt: jest.fn().mockResolvedValue('ZW5jcnlwdGVkRGF0YQ=='),
  decrypt: jest.fn().mockResolvedValue('c2VjcmV0IHBsYWludGV4dA=='),
  hmac256: jest.fn().mockResolvedValue('0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef'),
  pbkdf2: jest.fn().mockResolvedValue('aabbccddeeff00112233445566778899aabbccddeeff00112233445566778899'),
}));

jest.mock('../src/infrastructure/crypto/NativeCryptoBridge', () => ({
  NativeCrypto: {
    isAvailable: jest.fn(),
    argon2id: jest.fn(),
  },
}));

import { ARGON2_PRESETS } from '../src/shared/constants/CryptoConstants';

describe('CryptoService', () => {
  let service: CryptoService;

  beforeEach(() => {
    jest.clearAllMocks();
    service = new CryptoService();
  });

  describe('randomBytes', () => {
    test('generates secure random bytes buffer of specified length', () => {
      const bytes = service.randomBytes(32);
      expect(Buffer.isBuffer(bytes)).toBe(true);
      expect(bytes.length).toBe(32);
    });

    test('throws error if crypto.getRandomValues is undefined', () => {
      const originalCrypto = global.crypto;
      // @ts-ignore
      delete global.crypto;
      try {
        expect(() => service.randomBytes(16)).toThrow(
          'Cryptographically secure PRNG (crypto.getRandomValues) is unavailable.'
        );
      } finally {
        global.crypto = originalCrypto;
      }
    });
  });

  describe('deriveKey', () => {
    const params = ARGON2_PRESETS.standard;

    test('calls NativeCrypto.argon2id when available', async () => {
      (NativeCrypto.isAvailable as jest.Mock).mockReturnValue(true);
      (NativeCrypto.argon2id as jest.Mock).mockResolvedValue(
        '11223344556677889900aabbccddeeff11223344556677889900aabbccddeeff'
      );

      const key = await service.deriveKey('masterPassword', 'saltHex', params);
      expect(NativeCrypto.argon2id).toHaveBeenCalledWith(
        'masterPassword',
        'saltHex',
        65536,
        3,
        4,
        32
      );
      expect(key.length).toBe(32);
      expect(key.toString('hex')).toBe(
        '11223344556677889900aabbccddeeff11223344556677889900aabbccddeeff'
      );
    });

    test('falls back to Aes.pbkdf2 when NativeCrypto throws or is unavailable', async () => {
      (NativeCrypto.isAvailable as jest.Mock).mockReturnValue(false);
      const key = await service.deriveKey('masterPassword', 'saltHex', params);

      expect(Aes.pbkdf2).toHaveBeenCalled();
      expect(key.length).toBe(32);
    });
  });

  describe('encryptMedia & decryptMedia', () => {
    const key = Buffer.alloc(32, 0xaa);
    const plaintext = Buffer.from('secret plaintext');

    test('encryptMedia creates [IV 16] + [HMAC 32] + [Ciphertext] envelope', async () => {
      const blob = await service.encryptMedia(plaintext, key);
      // IV (16) + HMAC (32) = 48 bytes header + ciphertext
      expect(blob.length).toBeGreaterThan(48);
      expect(Aes.encrypt).toHaveBeenCalled();
      expect(Aes.hmac256).toHaveBeenCalled();
    });

    test('decryptMedia verifies HMAC and returns decrypted plaintext', async () => {
      const iv = Buffer.alloc(16, 0x01);
      const macHex = '0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef';
      const mac = Buffer.from(macHex, 'hex');
      const ciphertext = Buffer.from('ZW5jcnlwdGVkRGF0YQ==', 'base64');
      const blob = Buffer.concat([iv, mac, ciphertext]);

      (Aes.hmac256 as jest.Mock).mockResolvedValue(macHex);
      (Aes.decrypt as jest.Mock).mockResolvedValue(Buffer.from('secret plaintext').toString('base64'));

      const decrypted = await service.decryptMedia(blob, key);
      expect(decrypted.toString()).toBe('secret plaintext');
    });

    test('decryptMedia throws authentication error if HMAC does not match', async () => {
      const iv = Buffer.alloc(16, 0x01);
      const fakeMac = Buffer.alloc(32, 0x99);
      const ciphertext = Buffer.from('ZW5jcnlwdGVkRGF0YQ==', 'base64');
      const blob = Buffer.concat([iv, fakeMac, ciphertext]);

      (Aes.hmac256 as jest.Mock).mockResolvedValue('0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef');

      await expect(service.decryptMedia(blob, key)).rejects.toThrow(
        'Authentication Failed: The backup archive is corrupted or tampered with.'
      );
    });
  });

  describe('hex helpers', () => {
    test('toHex and fromHex roundtrip correctly', () => {
      const original = Buffer.from('Hello, World!');
      const hex = service.toHex(original);
      const restored = service.fromHex(hex);
      expect(restored.toString()).toBe('Hello, World!');
    });
  });
});
