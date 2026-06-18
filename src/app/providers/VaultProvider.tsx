// src/app/providers/VaultProvider.tsx
/**
 * VaultProvider
 *
 * Owns the vault session state: isUnlocked, vaultExists.
 * Manages the session lock timer (configurable timeout from vault_settings).
 * Provides lock() and unlock() to the rest of the app.
 */
import React, {
  createContext, useContext, useEffect, useRef, useState, useCallback,
} from 'react';
import { AppState, type AppStateStatus } from 'react-native';
import {
  vaultStorage, keychainService, unlockVaultUseCase, createVaultUseCase, dbManager,
} from '@di/container';
import type { CreateVaultInput } from '@domain/usecases/vault/CreateVaultUseCase';
import { DEFAULT_SESSION_LOCK_MS } from '@shared/constants/CryptoConstants';

// ─── 5-second debounce to avoid locking on brief interruptions (incoming call)
const BACKGROUND_DEBOUNCE_MS = 5_000;

interface VaultContextValue {
  isUnlocked: boolean;
  vaultExists: boolean | null; // null = checking
  unlock: (password: string) => Promise<void>;
  createVault: (input: CreateVaultInput) => Promise<void>;
  lock: () => void;
}

const VaultContext = createContext<VaultContextValue | null>(null);

export function VaultProvider({ children }: { children: React.ReactNode }) {
  const [isUnlocked, setIsUnlocked]   = useState(false);
  const [vaultExists, setVaultExists] = useState<boolean | null>(null);

  const lockTimerRef      = useRef<ReturnType<typeof setTimeout> | null>(null);
  const bgTimestampRef    = useRef<number | null>(null);
  const sessionLockMs     = useRef<number | null>(DEFAULT_SESSION_LOCK_MS);

  // Check if a vault exists on mount
  useEffect(() => {
    vaultStorage.vaultExists().then(setVaultExists);
  }, []);

  const lock = useCallback(() => {
    if (lockTimerRef.current) clearTimeout(lockTimerRef.current);
    keychainService.clearSession();
    dbManager.close();
    setIsUnlocked(false);
  }, []);

  const startLockTimer = useCallback(() => {
    if (lockTimerRef.current) clearTimeout(lockTimerRef.current);
    const timeout = sessionLockMs.current;
    if (timeout === null) return; // Never
    lockTimerRef.current = setTimeout(() => {
      lock();
    }, timeout);
  }, [lock]);

  const cancelLockTimer = useCallback(() => {
    if (lockTimerRef.current) {
      clearTimeout(lockTimerRef.current);
      lockTimerRef.current = null;
    }
  }, []);

  // AppState listener: start timer on background, cancel on foreground
  useEffect(() => {
    let debounceRef: ReturnType<typeof setTimeout> | null = null;

    const handleAppState = (nextState: AppStateStatus) => {
      if (nextState === 'background' || nextState === 'inactive') {
        bgTimestampRef.current = Date.now();
        debounceRef = setTimeout(() => {
          if (isUnlocked) startLockTimer();
        }, BACKGROUND_DEBOUNCE_MS);
      } else if (nextState === 'active') {
        if (debounceRef) clearTimeout(debounceRef);
        cancelLockTimer();
      }
    };

    const sub = AppState.addEventListener('change', handleAppState);
    return () => {
      sub.remove();
      if (debounceRef) clearTimeout(debounceRef);
    };
  }, [isUnlocked, startLockTimer, cancelLockTimer]);

  const unlock = useCallback(async (password: string) => {
    await unlockVaultUseCase.execute(password);
    setIsUnlocked(true);
  }, []);

  const createVault = useCallback(async (input: CreateVaultInput) => {
    await createVaultUseCase.execute(input);
    setIsUnlocked(true);
    setVaultExists(true);
  }, []);

  return (
    <VaultContext.Provider value={{ isUnlocked, vaultExists, unlock, createVault, lock }}>
      {children}
    </VaultContext.Provider>
  );
}

export function useVault(): VaultContextValue {
  const ctx = useContext(VaultContext);
  if (!ctx) throw new Error('useVault must be used within VaultProvider');
  return ctx;
}
