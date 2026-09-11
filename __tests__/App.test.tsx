import { MOOD_PALETTE } from '../src/domain/entities';

describe('Domain Entities', () => {
  test('MOOD_PALETTE provides accurate 5-tier mood mappings', () => {
    expect(MOOD_PALETTE[1]).toBe('#E53E3E');
    expect(MOOD_PALETTE[2]).toBe('#ED8936');
    expect(MOOD_PALETTE[3]).toBe('#ECC94B');
    expect(MOOD_PALETTE[4]).toBe('#68D391');
    expect(MOOD_PALETTE[5]).toBe('#4299E1');
  });
});
