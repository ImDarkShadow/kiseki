// src/infrastructure/crypto/NativeCryptoBridge.ts
import { NativeModules, Platform } from 'react-native';

export interface BiometricStatus {
  isAvailable: boolean;
  isEnrolled: boolean;
  enabledInApp: boolean;
}

export interface BiometricAuthResult {
  success: boolean;
  password?: string;
  canceled?: boolean;
  error?: string;
}

export interface NativeCryptoInterface {
  encryptFile(
    sourceUri: string,
    destPath: string,
    keyHex: string,
  ): Promise<{ success: boolean; fileSizeBytes: number }>;

  decryptToMemory(
    sourcePath: string,
    keyHex: string,
  ): Promise<string>; // Returns Base64 string

  pbkdf2(
    password: string,
    saltHex: string,
    iterations: number,
    keyLengthBits: number,
  ): Promise<string>; // Returns hex string

  canAuthenticate(): Promise<BiometricStatus>;
  enableBiometric(password: string): Promise<{ success: boolean; canceled?: boolean; error?: string }>;
  authenticateWithBiometric(): Promise<BiometricAuthResult>;
  disableBiometric(): Promise<{ success: boolean }>;
}

function getModule(): NativeCryptoInterface | undefined {
  return NativeModules?.LifeVaultCrypto;
}

export const NativeCrypto = {
  isAvailable(): boolean {
    const mod = getModule();
    return Platform.OS === 'android' && !!mod && typeof mod.encryptFile === 'function';
  },

  async encryptFile(
    sourceUri: string,
    destPath: string,
    keyHex: string,
  ): Promise<{ success: boolean; fileSizeBytes: number }> {
    const mod = getModule();
    if (!mod || typeof mod.encryptFile !== 'function') {
      throw new Error('NativeCrypto module is not available');
    }
    return mod.encryptFile(sourceUri, destPath, keyHex);
  },

  async decryptToMemory(
    sourcePath: string,
    keyHex: string,
  ): Promise<string> {
    const mod = getModule();
    if (!mod || typeof mod.decryptToMemory !== 'function') {
      throw new Error('NativeCrypto module is not available');
    }
    return mod.decryptToMemory(sourcePath, keyHex);
  },

  async pbkdf2(
    password: string,
    saltHex: string,
    iterations: number,
    keyLengthBits: number,
  ): Promise<string> {
    const mod = getModule();
    if (!mod || typeof mod.pbkdf2 !== 'function') {
      throw new Error('NativeCrypto module is not available');
    }
    return mod.pbkdf2(password, saltHex, iterations, keyLengthBits);
  },

  async canAuthenticate(): Promise<BiometricStatus> {
    const mod = getModule();
    if (!mod || typeof mod.canAuthenticate !== 'function') {
      return { isAvailable: false, isEnrolled: false, enabledInApp: false };
    }
    return mod.canAuthenticate();
  },

  async enableBiometric(password: string): Promise<{ success: boolean; canceled?: boolean; error?: string }> {
    const mod = getModule();
    if (!mod || typeof mod.enableBiometric !== 'function') {
      return { success: false, error: 'Native module not available' };
    }
    return mod.enableBiometric(password);
  },

  async authenticateWithBiometric(): Promise<BiometricAuthResult> {
    const mod = getModule();
    if (!mod || typeof mod.authenticateWithBiometric !== 'function') {
      return { success: false, error: 'Native module not available' };
    }
    return mod.authenticateWithBiometric();
  },

  async disableBiometric(): Promise<{ success: boolean }> {
    const mod = getModule();
    if (!mod || typeof mod.disableBiometric !== 'function') {
      return { success: false };
    }
    return mod.disableBiometric();
  },
};
