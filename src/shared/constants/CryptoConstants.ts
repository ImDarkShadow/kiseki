// src/shared/constants/CryptoConstants.ts

// ─── Argon2id Security Level Presets ────────────────────────────────────────
export type SecurityLevel = 'low' | 'standard' | 'high';

export interface Argon2Params {
  memoryCost: number;   // KB
  timeCost: number;     // iterations
  parallelism: number;
  outputLength: 32;     // bytes — always 32
  saltLength: 32;       // bytes — always 32
}

export const ARGON2_PRESETS: Record<SecurityLevel, Argon2Params> = {
  low: {
    memoryCost: 16384,   // 16 MB  — ~80–150 ms on mid-range Android
    timeCost: 2,
    parallelism: 2,
    outputLength: 32,
    saltLength: 32,
  },
  standard: {
    memoryCost: 65536,   // 64 MB  — ~300–600 ms on mid-range Android (default)
    timeCost: 3,
    parallelism: 4,
    outputLength: 32,
    saltLength: 32,
  },
  high: {
    memoryCost: 131072,  // 128 MB — ~700–1400 ms on mid-range Android
    timeCost: 4,
    parallelism: 4,
    outputLength: 32,
    saltLength: 32,
  },
};

export const DEFAULT_SECURITY_LEVEL: SecurityLevel = 'standard';

// ─── Session Lock Timeout Options ────────────────────────────────────────────
// null = Never (key stays in memory until OS kills the process)
export type SessionLockMs =
  | 30_000
  | 60_000
  | 120_000
  | 300_000
  | 600_000
  | 1_800_000
  | null;

export const SESSION_LOCK_OPTIONS: Array<{ label: string; value: SessionLockMs }> = [
  { label: '30 seconds', value: 30_000 },
  { label: '1 minute', value: 60_000 },
  { label: '2 minutes', value: 120_000 },
  { label: '5 minutes', value: 300_000 }, // default
  { label: '10 minutes', value: 600_000 },
  { label: '30 minutes', value: 1_800_000 },
  { label: 'Never', value: null },
];

export const DEFAULT_SESSION_LOCK_MS: SessionLockMs = 300_000;

// ─── HKDF — Media Key Derivation ─────────────────────────────────────────────
export const HKDF_INFO_MEDIA = 'lifevault-media-v1' as const;
export const HKDF_HASH = 'SHA-256' as const;
export const HKDF_KEY_LENGTH = 32; // bytes

// ─── AES-256-GCM — Media File Encryption ─────────────────────────────────────
export const AES_GCM_KEY_LENGTH = 32;   // bytes
export const AES_GCM_NONCE_LENGTH = 12; // bytes — random per file
export const AES_GCM_TAG_LENGTH = 16;   // bytes — authentication tag

// ─── Media File Format ────────────────────────────────────────────────────────
export const MEDIA_MAGIC = new Uint8Array([0x4c, 0x56, 0x4d, 0x31]); // "LVM1"

// ─── vault_settings Keys ─────────────────────────────────────────────────────
export const SETTINGS_KEYS = {
  SECURITY_LEVEL: 'securityLevel',              // SecurityLevel
  SESSION_LOCK_TIMEOUT_MS: 'sessionLockTimeoutMs', // SessionLockMs
  DEFAULT_MOOD_PALETTE: 'defaultMoodPalette',   // 'system' | 'custom'
} as const;
