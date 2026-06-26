// src/presentation/screens/auth/CreateVaultScreen.tsx
import React, { useState, useCallback } from 'react';
import {
  View, Text, TextInput, TouchableOpacity, StyleSheet,
  ScrollView, ActivityIndicator, Alert,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useVault } from '@app/providers/VaultProvider';
import { COLORS } from '@presentation/theme/colors';
import type { SecurityLevel } from '@shared/constants/CryptoConstants';
import { ARGON2_PRESETS, DEFAULT_SECURITY_LEVEL } from '@shared/constants/CryptoConstants';
import { cryptoService } from '@di/container';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';

const LEVELS: { key: SecurityLevel; label: string; description: string; icon: string }[] = [
  { key: 'low',      label: 'Low',      icon: 'speed',          description: 'Fastest unlock (~100ms). Less brute-force resistance.' },
  { key: 'standard', label: 'Standard', icon: 'shield',         description: 'Recommended. Balanced security and speed (~400ms).' },
  { key: 'high',     label: 'High',     icon: 'security',       description: 'Maximum protection (~1s). Best for high-end devices.' },
];

export function CreateVaultScreen() {
  const { createVault } = useVault();
  const [password, setPassword]         = useState('');
  const [confirm, setConfirm]           = useState('');
  const [level, setLevel]               = useState<SecurityLevel>(DEFAULT_SECURITY_LEVEL);
  const [benchmarks, setBenchmarks]     = useState<Partial<Record<SecurityLevel, number>>>({});
  const [benchmarking, setBenchmarking] = useState(false);
  const [creating, setCreating]         = useState(false);
  const [showPass, setShowPass]         = useState(false);

  const runBenchmarks = useCallback(async () => {
    setBenchmarking(true);
    const results: Partial<Record<SecurityLevel, number>> = {};
    for (const l of ['low', 'standard', 'high'] as SecurityLevel[]) {
      results[l] = await cryptoService.benchmarkKdf(ARGON2_PRESETS[l]);
    }
    setBenchmarks(results);
    setBenchmarking(false);
  }, []);

  const handleCreate = useCallback(async () => {
    if (password.length < 8) {
      Alert.alert('Password too short', 'Minimum 8 characters.');
      return;
    }
    if (password !== confirm) {
      Alert.alert('Passwords do not match', 'Please re-enter your password.');
      return;
    }
    setCreating(true);
    try {
      await createVault({ password, securityLevel: level });
    } catch (e) {
      Alert.alert('Error', String(e));
      setCreating(false);
    }
  }, [password, confirm, level, createVault]);

  return (
    <SafeAreaView style={styles.safe}>
      <ScrollView
        contentContainerStyle={styles.scroll}
        keyboardShouldPersistTaps="handled"
        showsVerticalScrollIndicator={false}
      >
        {/* Header */}
        <View style={styles.header}>
          <View style={styles.logoWrap}>
            <MaterialIcons name="lock-outline" size={36} color={COLORS.primary} />
          </View>
          <Text style={styles.title}>Create Your Vault</Text>
          <Text style={styles.subtitle}>
            Your journal is encrypted on-device.{'\n'}Only you hold the key.
          </Text>
        </View>

        {/* Password */}
        <View style={styles.section}>
          <Text style={styles.label}>VAULT PASSWORD</Text>
          <View style={styles.inputRow}>
            <MaterialIcons name="key" size={18} color={COLORS.outline} style={styles.inputIcon} />
            <TextInput
              style={styles.input}
              placeholder="Enter a strong password"
              placeholderTextColor={COLORS.outline + '80'}
              secureTextEntry={!showPass}
              value={password}
              onChangeText={setPassword}
              autoCapitalize="none"
              autoCorrect={false}
            />
            <TouchableOpacity onPress={() => setShowPass(v => !v)} style={styles.eyeBtn}>
              <MaterialIcons
                name={showPass ? 'visibility-off' : 'visibility'}
                size={20}
                color={COLORS.outline}
              />
            </TouchableOpacity>
          </View>
          <View style={[styles.inputRow, { marginTop: 10 }]}>
            <MaterialIcons name="check-circle-outline" size={18} color={COLORS.outline} style={styles.inputIcon} />
            <TextInput
              style={styles.input}
              placeholder="Confirm password"
              placeholderTextColor={COLORS.outline + '80'}
              secureTextEntry={!showPass}
              value={confirm}
              onChangeText={setConfirm}
              autoCapitalize="none"
              autoCorrect={false}
            />
          </View>
        </View>

        {/* Security Level */}
        <View style={styles.section}>
          <View style={styles.labelRow}>
            <Text style={styles.label}>SECURITY LEVEL</Text>
            <TouchableOpacity onPress={runBenchmarks} disabled={benchmarking} style={styles.benchBtn}>
              {benchmarking
                ? <ActivityIndicator size="small" color={COLORS.primary} />
                : <>
                    <MaterialIcons name="timer" size={14} color={COLORS.primary} />
                    <Text style={styles.benchLink}>Benchmark</Text>
                  </>}
            </TouchableOpacity>
          </View>
          {LEVELS.map(l => (
            <TouchableOpacity
              key={l.key}
              style={[styles.levelCard, level === l.key && styles.levelCardActive]}
              onPress={() => setLevel(l.key)}
              activeOpacity={0.8}
            >
              <View style={styles.levelRow}>
                <View style={styles.levelLeft}>
                  <MaterialIcons
                    name={l.icon as any}
                    size={20}
                    color={level === l.key ? COLORS.primary : COLORS.outline}
                  />
                  <Text style={[styles.levelLabel, level === l.key && styles.levelLabelActive]}>
                    {l.label}
                  </Text>
                </View>
                <View style={styles.levelRight}>
                  {benchmarks[l.key] != null && (
                    <Text style={styles.benchTime}>{benchmarks[l.key]}ms</Text>
                  )}
                  {level === l.key && (
                    <MaterialIcons name="radio-button-checked" size={18} color={COLORS.primary} />
                  )}
                  {level !== l.key && (
                    <MaterialIcons name="radio-button-unchecked" size={18} color={COLORS.outline} />
                  )}
                </View>
              </View>
              <Text style={styles.levelDesc}>{l.description}</Text>
            </TouchableOpacity>
          ))}
        </View>

        {/* Warning */}
        <View style={styles.warning}>
          <MaterialIcons name="warning-amber" size={16} color={COLORS.error} style={{ marginRight: 8, marginTop: 1 }} />
          <Text style={styles.warningText}>
            There is no password recovery. If you forget your password, your journal cannot be recovered.
          </Text>
        </View>

        {/* Create button */}
        <TouchableOpacity
          style={[styles.createBtn, creating && styles.createBtnDisabled]}
          onPress={handleCreate}
          disabled={creating}
          activeOpacity={0.85}
        >
          {creating
            ? <ActivityIndicator color={COLORS.onPrimary} />
            : <>
                <MaterialIcons name="lock" size={20} color={COLORS.onPrimary} />
                <Text style={styles.createBtnText}>Create Vault</Text>
              </>}
        </TouchableOpacity>

        <Text style={styles.footerNote}>
          KISEKI · End-to-End Encrypted
        </Text>
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe:              { flex: 1, backgroundColor: COLORS.background },
  scroll:            { paddingHorizontal: 24, paddingBottom: 48, paddingTop: 8 },

  // Header
  header:            { alignItems: 'center', marginBottom: 36, marginTop: 20 },
  logoWrap:          {
    width: 80,
    height: 80,
    borderRadius: 40,
    backgroundColor: COLORS.surfaceContainerLow,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
    justifyContent: 'center',
    alignItems: 'center',
    marginBottom: 20,
  },
  title:             {
    fontSize: 26,
    fontWeight: '700',
    color: COLORS.primary,
    marginBottom: 8,
    letterSpacing: -0.5,
  },
  subtitle:          {
    fontSize: 14,
    color: COLORS.onSurfaceVariant,
    textAlign: 'center',
    lineHeight: 22,
  },

  // Form
  section:           { marginBottom: 28 },
  label:             {
    fontSize: 11,
    fontWeight: '500',
    color: COLORS.outline,
    letterSpacing: 2,
    marginBottom: 12,
  },
  labelRow:          {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 12,
  },
  inputRow:          {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '40',
    paddingHorizontal: 12,
    height: 52,
  },
  inputIcon:         { marginRight: 10 },
  input:             {
    flex: 1,
    color: COLORS.onSurface,
    fontSize: 16,
    height: '100%',
  },
  eyeBtn:            { padding: 6 },

  // Benchmark
  benchBtn:          { flexDirection: 'row', alignItems: 'center', gap: 4 },
  benchLink:         { fontSize: 13, color: COLORS.primary, fontWeight: '500' },

  // Security levels
  levelCard:         {
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 8,
    padding: 16,
    marginBottom: 10,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
  },
  levelCardActive:   {
    borderColor: COLORS.primary,
    backgroundColor: COLORS.surfaceContainer,
  },
  levelRow:          {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 6,
  },
  levelLeft:         { flexDirection: 'row', alignItems: 'center', gap: 10 },
  levelRight:        { flexDirection: 'row', alignItems: 'center', gap: 8 },
  levelLabel:        { fontSize: 15, fontWeight: '600', color: COLORS.onSurfaceVariant },
  levelLabelActive:  { color: COLORS.primary },
  levelDesc:         { fontSize: 13, color: COLORS.outline, lineHeight: 18, marginLeft: 30 },
  benchTime:         {
    fontSize: 12,
    color: COLORS.outline,
    fontFamily: 'monospace',
    fontWeight: '500',
  },

  // Warning
  warning:           {
    flexDirection: 'row',
    alignItems: 'flex-start',
    backgroundColor: COLORS.error + '12',
    borderRadius: 8,
    padding: 14,
    marginBottom: 24,
    borderWidth: 1,
    borderColor: COLORS.error + '30',
  },
  warningText:       {
    flex: 1,
    color: COLORS.error,
    fontSize: 13,
    lineHeight: 20,
  },

  // Create button — full width, very visible
  createBtn:         {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 10,
    backgroundColor: COLORS.primary,
    borderRadius: 10,
    height: 56,
    shadowColor: COLORS.primary,
    shadowOpacity: 0.35,
    shadowRadius: 12,
    shadowOffset: { width: 0, height: 4 },
    elevation: 8,
    marginBottom: 20,
  },
  createBtnDisabled: { opacity: 0.6 },
  createBtnText:     {
    color: COLORS.onPrimary,
    fontSize: 17,
    fontWeight: '700',
    letterSpacing: 0.3,
  },

  footerNote:        {
    textAlign: 'center',
    fontSize: 11,
    color: COLORS.outline,
    letterSpacing: 2,
    fontWeight: '500',
  },
});
