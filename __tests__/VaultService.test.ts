jest.mock('react-native-fs', () => ({
  CachesDirectoryPath: '/mock/cache',
  DocumentDirectoryPath: '/mock/docs',
  readFile: jest.fn(),
  writeFile: jest.fn(),
}));

import { VaultService, WrongPasswordError } from '../src/infrastructure/vault/VaultService';
import RNFS from 'react-native-fs';

describe('VaultService', () => {
  let mockStorage: any;
  let mockCrypto: any;
  let mockDbManager: any;
  let mockKeychain: any;
  let mockDb: any;
  let service: VaultService;

  beforeEach(() => {
    mockDb = {
      execute: jest.fn().mockResolvedValue({ rows: [{ count: 1 }] }),
    };
    mockDbManager = {
      open: jest.fn().mockResolvedValue(undefined),
      close: jest.fn(),
      getDb: jest.fn().mockReturnValue(mockDb),
    };
    mockCrypto = {
      randomBytes: jest.fn().mockReturnValue(Buffer.from('0123456789abcdef0123456789abcdef')),
      deriveKey: jest.fn().mockResolvedValue(Buffer.alloc(32, 1)),
    };
    mockKeychain = {
      setSession: jest.fn(),
    };
    mockStorage = {
      initialize: jest.fn().mockResolvedValue(undefined),
      getMetaPath: jest.fn().mockResolvedValue('/mock/docs/vault/vault.meta'),
    };

    service = new VaultService(mockStorage, mockCrypto, mockDbManager, mockKeychain);
  });

  test('createVault derives key, initializes DB, and writes meta', async () => {
    await service.createVault({ password: 'secure_password_123' });

    expect(mockStorage.initialize).toHaveBeenCalled();
    expect(mockCrypto.randomBytes).toHaveBeenCalledWith(32);
    expect(mockCrypto.deriveKey).toHaveBeenCalled();
    expect(mockDbManager.open).toHaveBeenCalled();
    expect(RNFS.writeFile).toHaveBeenCalled();
    expect(mockKeychain.setSession).toHaveBeenCalled();
  });

  test('unlockVault reads meta, derives key, and sets session on success', async () => {
    const meta = {
      vaultVersion: 1,
      appVersion: '1.0',
      vaultId: 'mock-vault-id',
      createdAt: '2026-09-27T00:00:00.000Z',
      kdf: {
        algorithm: 'argon2id',
        version: 19,
        memoryCost: 65536,
        timeCost: 3,
        parallelism: 4,
        saltHex: '0123456789abcdef',
      },
    };
    (RNFS.readFile as jest.Mock).mockResolvedValueOnce(JSON.stringify(meta));

    await service.unlockVault('secure_password_123');

    expect(RNFS.readFile).toHaveBeenCalled();
    expect(mockCrypto.deriveKey).toHaveBeenCalled();
    expect(mockDbManager.open).toHaveBeenCalled();
    expect(mockKeychain.setSession).toHaveBeenCalledWith(expect.any(Buffer), 'mock-vault-id');
  });

  test('unlockVault throws WrongPasswordError when db open fails', async () => {
    const meta = {
      vaultVersion: 1,
      vaultId: 'mock-vault-id',
      kdf: { memoryCost: 65536, timeCost: 3, parallelism: 4, saltHex: '0123' },
    };
    (RNFS.readFile as jest.Mock).mockResolvedValueOnce(JSON.stringify(meta));
    mockDbManager.open.mockRejectedValueOnce(new Error('SQLITE_NOTADB'));

    await expect(service.unlockVault('wrong_pass')).rejects.toThrow(WrongPasswordError);
  });
});
