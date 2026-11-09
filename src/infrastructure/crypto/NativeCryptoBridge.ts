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

export interface PickedDocument {
  canceled: boolean;
  filePath?: string;
  fileName?: string;
  fileSizeBytes?: number;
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

  decryptFile(
    sourcePath: string,
    destPath: string,
    keyHex: string,
  ): Promise<{ fileSizeBytes: number }>;

  viewFile(filePath: string, mimeType: string): Promise<boolean>;

  argon2id(
    password: string,
    saltHex: string,
    memoryCostKB: number,
    timeCost: number,
    parallelism: number,
    outputLengthBytes: number,
  ): Promise<string>; // Returns hex string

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

  pickDocument(mimeType?: string): Promise<PickedDocument>;
  shareFile(filePath: string, mimeType: string, title: string): Promise<boolean>;
}

function getModule(): NativeCryptoInterface | undefined {
  return NativeModules?.KisekiCrypto || NativeModules?.LifeVaultCrypto;
}

export const NativeCrypto = {
  isAvailable(): boolean {
    const mod = getModule();
    return Platform.OS === 'android' && !!mod && typeof mod.encryptFile === 'function';
  },

  async argon2id(
    password: string,
    saltHex: string,
    memoryCostKB: number,
    timeCost: number,
    parallelism: number,
    outputLengthBytes: number = 32,
  ): Promise<string> {
    const mod = getModule();
    if (!mod || typeof mod.argon2id !== 'function') {
      throw new Error('NativeCrypto.argon2id is not available on this platform.');
    }
    return mod.argon2id(password, saltHex, memoryCostKB, timeCost, parallelism, outputLengthBytes);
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
    const res: any = await mod.canAuthenticate();
    return {
      isAvailable: Boolean(res?.isAvailable ?? res?.available),
      isEnrolled: Boolean(res?.isEnrolled ?? res?.enrolled),
      enabledInApp: Boolean(res?.enabledInApp ?? res?.enabled),
    };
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

  async pickDocument(mimeType?: string): Promise<PickedDocument> {
    const mod = getModule();
    if (!mod || typeof mod.pickDocument !== 'function') {
      throw new Error('Native file picker is not available on this platform.');
    }
    return mod.pickDocument(mimeType);
  },

  async shareFile(filePath: string, mimeType: string = '*/*', title: string = 'Export File'): Promise<boolean> {
    const mod = getModule();
    if (!mod || typeof mod.shareFile !== 'function') {
      throw new Error('Native file sharing is not available on this platform.');
    }
    return mod.shareFile(filePath, mimeType, title);
  },

  async decryptFile(
    sourcePath: string,
    destPath: string,
    keyHex: string,
  ): Promise<{ fileSizeBytes: number }> {
    const mod = getModule();
    if (!mod || typeof mod.decryptFile !== 'function') {
      throw new Error('Native file decryption is not available on this platform.');
    }
    return mod.decryptFile(sourcePath, destPath, keyHex);
  },

  async viewFile(filePath: string, mimeType: string = '*/*'): Promise<boolean> {
    const mod = getModule();
    if (!mod || typeof mod.viewFile !== 'function') {
      throw new Error('Native file viewer is not available on this platform.');
    }
    return mod.viewFile(filePath, mimeType);
  },
};
