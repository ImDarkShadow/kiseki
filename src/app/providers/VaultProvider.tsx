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
import RNFS from 'react-native-fs';
import {
  vaultStorage, keychainService, unlockVaultUseCase, createVaultUseCase, dbManager,
} from '@di/container';
import type { CreateVaultInput } from '@domain/usecases/vault/CreateVaultUseCase';
import { DEFAULT_SESSION_LOCK_MS } from '@shared/constants/CryptoConstants';

import { purgeMediaCache } from '@shared/utils/mediaCache';

// ─── 5-second debounce to avoid locking on brief interruptions (incoming call)
const BACKGROUND_DEBOUNCE_MS = 5_000;
const SETTINGS_PATH = `${RNFS.DocumentDirectoryPath}/app_settings.json`;

interface VaultContextValue {
  isUnlocked: boolean;
  vaultExists: boolean | null; // null = checking
  sessionLockMs: number | null;
  setSessionLockMs: (ms: number | null) => void;
  unlock: (password: string) => Promise<void>;
  createVault: (input: CreateVaultInput) => Promise<void>;
  lock: () => void;
}

const VaultContext = createContext<VaultContextValue | null>(null);

export function VaultProvider({ children }: { children: React.ReactNode }) {
  const [isUnlocked, setIsUnlocked]   = useState(false);
  const [vaultExists, setVaultExists] = useState<boolean | null>(null);
  const [sessionLockMsState, setSessionLockMsState] = useState<number | null>(DEFAULT_SESSION_LOCK_MS);

  const lockTimerRef      = useRef<ReturnType<typeof setTimeout> | null>(null);
  const bgTimestampRef    = useRef<number | null>(null);
  const sessionLockMsRef  = useRef<number | null>(DEFAULT_SESSION_LOCK_MS);

  // Load settings and check vault
  useEffect(() => {
    vaultStorage.vaultExists().then(setVaultExists);
    
    RNFS.readFile(SETTINGS_PATH, 'utf8')
      .then(json => {
        const data = JSON.parse(json);
        if (data.sessionLockMs !== undefined) {
          setSessionLockMsState(data.sessionLockMs);
          sessionLockMsRef.current = data.sessionLockMs;
        }
      })
      .catch(() => { /* file doesn't exist yet, ignore */ });
  }, []);

  const setSessionLockMs = useCallback((ms: number | null) => {
    setSessionLockMsState(ms);
    sessionLockMsRef.current = ms;
    RNFS.writeFile(SETTINGS_PATH, JSON.stringify({ sessionLockMs: ms }), 'utf8').catch(console.error);
  }, []);

  const lock = useCallback(() => {
    if (lockTimerRef.current) clearTimeout(lockTimerRef.current);
    keychainService.clearSession();
    dbManager.close();
    purgeMediaCache().catch(() => {});
    setIsUnlocked(false);
  }, []);

  const startLockTimer = useCallback(() => {
    if (lockTimerRef.current) clearTimeout(lockTimerRef.current);
    const timeout = sessionLockMsRef.current;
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

  // AppState listener: start timer on background, check elapsed time on foreground
  useEffect(() => {
    let debounceRef: ReturnType<typeof setTimeout> | null = null;

    const handleAppState = (nextState: AppStateStatus) => {
      if (nextState === 'background' || nextState === 'inactive') {
        if (!bgTimestampRef.current) {
          bgTimestampRef.current = Date.now();
        }
        debounceRef = setTimeout(() => {
          if (isUnlocked) startLockTimer();
        }, BACKGROUND_DEBOUNCE_MS);
      } else if (nextState === 'active') {
        if (debounceRef) clearTimeout(debounceRef);
        cancelLockTimer();

        if (bgTimestampRef.current && isUnlocked) {
          const timeInBackground = Date.now() - bgTimestampRef.current;
          const timeout = sessionLockMsRef.current;
          
          if (timeout !== null && timeInBackground >= timeout) {
            // JS thread was suspended, but enough time passed!
            lock();
          }
        }
        bgTimestampRef.current = null;
      }
    };

    const sub = AppState.addEventListener('change', handleAppState);
    return () => {
      sub.remove();
      if (debounceRef) clearTimeout(debounceRef);
    };
  }, [isUnlocked, startLockTimer, cancelLockTimer, lock]);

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
    <VaultContext.Provider value={{ 
      isUnlocked, vaultExists, sessionLockMs: sessionLockMsState, setSessionLockMs, 
      unlock, createVault, lock 
    }}>
      {children}
    </VaultContext.Provider>
  );
}

export function useVault(): VaultContextValue {
  const ctx = useContext(VaultContext);
  if (!ctx) throw new Error('useVault must be used within VaultProvider');
  return ctx;
}
