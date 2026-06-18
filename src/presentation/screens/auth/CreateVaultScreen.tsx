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

const LEVELS: { key: SecurityLevel; label: string; description: string }[] = [
  { key: 'low',      label: 'Low',      description: 'Fastest unlock (~100ms). Less brute-force resistance.' },
  { key: 'standard', label: 'Standard', description: 'Recommended. Balanced security and speed (~400ms).' },
  { key: 'high',     label: 'High',     description: 'Maximum protection (~1s). Best for high-end devices.' },
];

export function CreateVaultScreen() {
  const { createVault } = useVault();
  const [password, setPassword]           = useState('');
  const [confirm, setConfirm]             = useState('');
  const [level, setLevel]                 = useState<SecurityLevel>(DEFAULT_SECURITY_LEVEL);
  const [benchmarks, setBenchmarks]       = useState<Partial<Record<SecurityLevel, number>>>({});
  const [benchmarking, setBenchmarking]   = useState(false);
  const [creating, setCreating]           = useState(false);
  const [showPass, setShowPass]           = useState(false);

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
      <ScrollView contentContainerStyle={styles.scroll} keyboardShouldPersistTaps="handled">
        {/* Header */}
        <View style={styles.header}>
          <Text style={styles.logo}>🔒</Text>
          <Text style={styles.title}>Create Your Vault</Text>
          <Text style={styles.subtitle}>
            Your journal is encrypted on-device.{'\n'}Only you hold the key.
          </Text>
        </View>

        {/* Password */}
        <View style={styles.section}>
          <Text style={styles.label}>Vault Password</Text>
          <View style={styles.inputRow}>
            <TextInput
              style={styles.input}
              placeholder="Enter a strong password"
              placeholderTextColor={COLORS.textMuted}
              secureTextEntry={!showPass}
              value={password}
              onChangeText={setPassword}
              autoCapitalize="none"
              autoCorrect={false}
            />
            <TouchableOpacity onPress={() => setShowPass(v => !v)} style={styles.eyeBtn}>
              <Text style={styles.eyeIcon}>{showPass ? '🙈' : '👁'}</Text>
            </TouchableOpacity>
          </View>
          <TextInput
            style={[styles.input, { marginTop: 10 }]}
            placeholder="Confirm password"
            placeholderTextColor={COLORS.textMuted}
            secureTextEntry={!showPass}
            value={confirm}
            onChangeText={setConfirm}
            autoCapitalize="none"
            autoCorrect={false}
          />
        </View>

        {/* Security Level */}
        <View style={styles.section}>
          <View style={styles.labelRow}>
            <Text style={styles.label}>Security Level</Text>
            <TouchableOpacity onPress={runBenchmarks} disabled={benchmarking}>
              {benchmarking
                ? <ActivityIndicator size="small" color={COLORS.accent} />
                : <Text style={styles.benchLink}>Benchmark device</Text>}
            </TouchableOpacity>
          </View>
          {LEVELS.map(l => (
            <TouchableOpacity
              key={l.key}
              style={[styles.levelCard, level === l.key && styles.levelCardActive]}
              onPress={() => setLevel(l.key)}
            >
              <View style={styles.levelRow}>
                <Text style={[styles.levelLabel, level === l.key && styles.levelLabelActive]}>
                  {l.label}
                </Text>
                {benchmarks[l.key] != null && (
                  <Text style={styles.benchTime}>{benchmarks[l.key]}ms</Text>
                )}
              </View>
              <Text style={styles.levelDesc}>{l.description}</Text>
            </TouchableOpacity>
          ))}
        </View>

        {/* Warning */}
        <View style={styles.warning}>
          <Text style={styles.warningText}>
            ⚠️  There is no password recovery. If you forget your password, your journal cannot be recovered.
          </Text>
        </View>

        {/* Create button */}
        <TouchableOpacity
          style={[styles.createBtn, creating && styles.createBtnDisabled]}
          onPress={handleCreate}
          disabled={creating}
        >
          {creating
            ? <ActivityIndicator color="#fff" />
            : <Text style={styles.createBtnText}>Create Vault</Text>}
        </TouchableOpacity>
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe:              { flex: 1, backgroundColor: COLORS.background },
  scroll:            { padding: 24, paddingBottom: 40 },
  header:            { alignItems: 'center', marginBottom: 36, marginTop: 16 },
  logo:              { fontSize: 48, marginBottom: 12 },
  title:             { fontSize: 28, fontWeight: '800', color: COLORS.textPrimary, marginBottom: 8 },
  subtitle:          { fontSize: 15, color: COLORS.textSecondary, textAlign: 'center', lineHeight: 22 },
  section:           { marginBottom: 28 },
  label:             { fontSize: 13, fontWeight: '700', color: COLORS.textSecondary, marginBottom: 10, textTransform: 'uppercase', letterSpacing: 0.8 },
  labelRow:          { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 },
  inputRow:          { flexDirection: 'row', alignItems: 'center', backgroundColor: COLORS.surface, borderRadius: 12, borderWidth: 1, borderColor: COLORS.border },
  input:             { flex: 1, height: 50, paddingHorizontal: 16, color: COLORS.textPrimary, fontSize: 16, backgroundColor: COLORS.surface, borderRadius: 12, borderWidth: 1, borderColor: COLORS.border },
  eyeBtn:            { padding: 14 },
  eyeIcon:           { fontSize: 18 },
  benchLink:         { fontSize: 13, color: COLORS.accent, fontWeight: '600' },
  levelCard:         { backgroundColor: COLORS.surface, borderRadius: 12, padding: 16, marginBottom: 10, borderWidth: 1, borderColor: COLORS.border },
  levelCardActive:   { borderColor: COLORS.accent, backgroundColor: COLORS.surfaceElevated },
  levelRow:          { flexDirection: 'row', justifyContent: 'space-between', marginBottom: 4 },
  levelLabel:        { fontSize: 16, fontWeight: '700', color: COLORS.textSecondary },
  levelLabelActive:  { color: COLORS.accentLight },
  levelDesc:         { fontSize: 13, color: COLORS.textMuted, lineHeight: 18 },
  benchTime:         { fontSize: 13, color: COLORS.textSecondary, fontWeight: '600' },
  warning:           { backgroundColor: 'rgba(252,129,129,0.10)', borderRadius: 12, padding: 16, marginBottom: 24, borderWidth: 1, borderColor: 'rgba(252,129,129,0.3)' },
  warningText:       { color: COLORS.error, fontSize: 13, lineHeight: 20 },
  createBtn:         { backgroundColor: COLORS.accent, borderRadius: 14, height: 54, justifyContent: 'center', alignItems: 'center' },
  createBtnDisabled: { opacity: 0.6 },
  createBtnText:     { color: '#fff', fontSize: 17, fontWeight: '700' },
});
