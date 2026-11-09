jest.mock('react-native-aes-crypto', () => ({
  randomKey: jest.fn().mockResolvedValue('0123456789abcdef'),
  encrypt: jest.fn(),
  decrypt: jest.fn(),
  hmac256: jest.fn(),
  pbkdf2: jest.fn(),
}));

import { ARGON2_PRESETS, DEFAULT_SECURITY_LEVEL } from '../src/shared/constants/CryptoConstants';
import { countWords, formatDate, monthOf, yearOf } from '../src/shared/utils/dateHelpers';
import { CryptoService } from '../src/infrastructure/crypto/CryptoService';

describe('Crypto & Date Helpers', () => {
  test('ARGON2_PRESETS contains high-security presets', () => {
    expect(ARGON2_PRESETS.low.memoryCost).toBe(16384);
    expect(ARGON2_PRESETS.low.timeCost).toBe(2);
    expect(ARGON2_PRESETS.standard.memoryCost).toBe(65536);
    expect(ARGON2_PRESETS.standard.timeCost).toBe(3);
    expect(ARGON2_PRESETS.high.memoryCost).toBe(131072);
    expect(ARGON2_PRESETS.high.timeCost).toBe(4);
    expect(DEFAULT_SECURITY_LEVEL).toBe('standard');
  });

  test('dateHelpers formats date accurately', () => {
    expect(yearOf('2026-09-10')).toBe('2026');
    expect(monthOf('2026-09-10')).toBe('2026-09');
    expect(countWords('  Hello   world! This is Kiseki.  ')).toBe(5);
    expect(countWords('')).toBe(0);
    expect(formatDate('2026-06-15')).toContain('June');
  });

  test('CryptoService generates cryptographically random bytes', () => {
    const service = new CryptoService();
    const bytes = service.randomBytes(32);
    expect(bytes).toBeDefined();
    expect(bytes.length).toBe(32);
  });
});
