import React, { useState, useCallback, useEffect } from 'react';
import {
  View, Text, TextInput, TouchableOpacity, StyleSheet,
  ActivityIndicator, Animated, KeyboardAvoidingView, Platform,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useVault } from '@app/providers/VaultProvider';
import { COLORS } from '@presentation/theme/colors';
import { WrongPasswordError } from '@domain/usecases/vault/UnlockVaultUseCase';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';

import { NativeCrypto, type BiometricStatus } from '@infra/crypto/NativeCryptoBridge';

export function UnlockVaultScreen() {
  const { unlock } = useVault();
  const [password, setPassword] = useState('');
  const [loading, setLoading]   = useState(false);
  const [biometricLoading, setBiometricLoading] = useState(false);
  const [biometricStatus, setBiometricStatus] = useState<BiometricStatus | null>(null);
  const [error, setError]       = useState('');
  const shakeAnim = React.useRef(new Animated.Value(0)).current;

  const shake = useCallback(() => {
    Animated.sequence([
      Animated.timing(shakeAnim, { toValue: 10,  duration: 60, useNativeDriver: true }),
      Animated.timing(shakeAnim, { toValue: -10, duration: 60, useNativeDriver: true }),
      Animated.timing(shakeAnim, { toValue: 8,   duration: 60, useNativeDriver: true }),
      Animated.timing(shakeAnim, { toValue: -8,  duration: 60, useNativeDriver: true }),
      Animated.timing(shakeAnim, { toValue: 0,   duration: 60, useNativeDriver: true }),
    ]).start();
  }, [shakeAnim]);

  const triggerBiometricUnlock = useCallback(async () => {
    setBiometricLoading(true);
    setError('');
    try {
      const res = await NativeCrypto.authenticateWithBiometric();
      if (res.success && res.password) {
        setLoading(true);
        await unlock(res.password);
      } else if (!res.canceled && res.error) {
        setError(res.error);
        shake();
      }
    } catch (e: any) {
      setError(e?.message || 'Biometric authentication failed');
      shake();
    } finally {
      setBiometricLoading(false);
      setLoading(false);
    }
  }, [unlock, shake]);

  useEffect(() => {
    let mounted = true;
    async function checkBio() {
      try {
        const status = await NativeCrypto.canAuthenticate();
        if (mounted) {
          setBiometricStatus(status);
          if (status.enabledInApp) {
            // Auto prompt fingerprint when opening screen
            setTimeout(() => {
              if (mounted) triggerBiometricUnlock();
            }, 300);
          }
        }
      } catch (e) {
        console.warn('Biometric check failed', e);
      }
    }
    checkBio();
    return () => { mounted = false; };
  }, [triggerBiometricUnlock]);

  const handleUnlock = useCallback(async () => {
    if (!password) return;
    setLoading(true);
    setError('');
    try {
      await unlock(password);
    } catch (e) {
      if (e instanceof WrongPasswordError) {
        setError('Incorrect password. Try again.');
      } else {
        setError(String(e));
      }
      shake();
    } finally {
      setLoading(false);
    }
  }, [password, unlock, shake]);

  return (
    <SafeAreaView style={styles.safe}>
      <KeyboardAvoidingView
        style={styles.kav}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        <View style={styles.container}>
          {/* Identity */}
          <View style={styles.identity}>
            <Text style={styles.wordmark}>軌跡</Text>
            <Text style={styles.appName}>KISEKI</Text>
          </View>

          {/* Form */}
          <View style={styles.form}>
            <Animated.View
              style={[styles.inputWrap, error ? styles.inputWrapError : null,
                { transform: [{ translateX: shakeAnim }] }]}
            >
              <TextInput
                style={styles.input}
                placeholder="Enter Master Key"
                placeholderTextColor={COLORS.outline + '80'}
                secureTextEntry
                value={password}
                onChangeText={text => { setPassword(text); setError(''); }}
                onSubmitEditing={handleUnlock}
                returnKeyType="done"
                autoCapitalize="none"
                autoCorrect={false}
                autoFocus
                textAlign="center"
              />
            </Animated.View>

            <TouchableOpacity
              style={[styles.unlockBtn, loading && styles.unlockBtnDisabled]}
              onPress={handleUnlock}
              disabled={loading}
              activeOpacity={0.85}
            >
              {loading
                ? <ActivityIndicator color={COLORS.onPrimary} />
                : <Text style={styles.unlockBtnText}>Unlock Vault</Text>
              }
            </TouchableOpacity>

            {biometricStatus?.enabledInApp && (
              <TouchableOpacity
                style={styles.biometricBtn}
                onPress={triggerBiometricUnlock}
                disabled={biometricLoading || loading}
                activeOpacity={0.8}
              >
                {biometricLoading ? (
                  <ActivityIndicator color={COLORS.primary} size="small" />
                ) : (
                  <>
                    <MaterialIcons name="fingerprint" size={22} color={COLORS.primary} />
                    <Text style={styles.biometricBtnText}>Unlock with Fingerprint</Text>
                  </>
                )}
              </TouchableOpacity>
            )}

            {!!error && <Text style={styles.error}>{error}</Text>}
          </View>

          {/* Footer */}
          <View style={styles.footer}>
            <View style={styles.footerBadgeRow}>
              <MaterialIcons name="lock" size={11} color={COLORS.outline + '99'} />
              <Text style={styles.footerBadge}>ENCRYPTED & PRIVATE</Text>
            </View>
            <Text style={styles.footerSub}>
              {'Access requires biometric verification\nor secondary key injection.'}
            </Text>
          </View>
        </View>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe:            { flex: 1, backgroundColor: COLORS.background },
  kav:             { flex: 1 },
  container:       { flex: 1, justifyContent: 'center', alignItems: 'center', paddingHorizontal: 32, gap: 56 },
  identity:        { alignItems: 'center', gap: 8 },
  wordmark:        { fontSize: 28, fontWeight: '200', color: COLORS.primary, letterSpacing: 4, opacity: 0.85 },
  appName:         { fontSize: 14, fontWeight: '400', color: COLORS.primary, letterSpacing: 8, opacity: 0.45 },
  form:            { width: '100%', gap: 16, alignItems: 'center' },
  inputWrap:       {
    width: '100%',
    borderRadius: 8,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '50',
    backgroundColor: 'rgba(18,18,18,0.6)',
    overflow: 'hidden',
  },
  inputWrapError:  { borderColor: COLORS.error + '80' },
  input:           {
    height: 56,
    paddingHorizontal: 24,
    color: COLORS.onSurface,
    fontSize: 16,
    letterSpacing: 4,
  },
  unlockBtn:       {
    width: '100%',
    height: 56,
    backgroundColor: COLORS.primary,
    borderRadius: 8,
    justifyContent: 'center',
    alignItems: 'center',
  },
  unlockBtnDisabled: { opacity: 0.6 },
  unlockBtnText:   { color: COLORS.onPrimary, fontSize: 14, fontWeight: '500', letterSpacing: 1 },
  biometricBtn:    {
    width: '100%',
    height: 52,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 10,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '40',
    backgroundColor: 'rgba(255,255,255,0.03)',
  },
  biometricBtnText:{
    color: COLORS.primary,
    fontSize: 14,
    fontWeight: '500',
    letterSpacing: 0.5,
  },
  error:           { color: COLORS.error, fontSize: 13, textAlign: 'center', marginTop: 4 },
  footer:          { alignItems: 'center', gap: 10 },
  footerBadgeRow:  { flexDirection: 'row', alignItems: 'center', gap: 5 },
  footerBadge:     { fontSize: 11, color: COLORS.outline + '99', letterSpacing: 2, fontWeight: '500' },
  footerSub:       { fontSize: 13, color: COLORS.outline + '60', textAlign: 'center', lineHeight: 20 },
});
