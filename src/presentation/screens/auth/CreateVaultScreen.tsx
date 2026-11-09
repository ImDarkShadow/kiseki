// src/presentation/screens/auth/CreateVaultScreen.tsx
import React, { useState, useCallback } from 'react';
import {
  View, Text, TextInput, TouchableOpacity, StyleSheet,
  ScrollView, ActivityIndicator, Alert,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useVault } from '@app/providers/VaultProvider';
import { COLORS } from '@presentation/theme/colors';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';

export function CreateVaultScreen() {
  const { createVault } = useVault();
  const [password, setPassword] = useState('');
  const [confirm, setConfirm]   = useState('');
  const [creating, setCreating] = useState(false);
  const [showPass, setShowPass] = useState(false);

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
      await createVault({ password });
    } catch (e) {
      Alert.alert('Error', String(e));
      setCreating(false);
    }
  }, [password, confirm, createVault]);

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
            <MaterialIcons name="key" size={20} color={COLORS.outline} style={styles.inputIcon} />
            <TextInput
              style={styles.input}
              placeholder="At least 8 characters"
              placeholderTextColor={COLORS.outline}
              secureTextEntry={!showPass}
              value={password}
              onChangeText={setPassword}
              autoCapitalize="none"
              autoCorrect={false}
            />
            <TouchableOpacity onPress={() => setShowPass(!showPass)} style={styles.eyeBtn}>
              <MaterialIcons
                name={showPass ? 'visibility-off' : 'visibility'}
                size={20}
                color={COLORS.outline}
              />
            </TouchableOpacity>
          </View>
        </View>

        {/* Confirm password */}
        <View style={styles.section}>
          <Text style={styles.label}>CONFIRM PASSWORD</Text>
          <View style={styles.inputRow}>
            <MaterialIcons name="check" size={20} color={COLORS.outline} style={styles.inputIcon} />
            <TextInput
              style={styles.input}
              placeholder="Re-enter your password"
              placeholderTextColor={COLORS.outline}
              secureTextEntry={!showPass}
              value={confirm}
              onChangeText={setConfirm}
              autoCapitalize="none"
              autoCorrect={false}
            />
          </View>
        </View>

        {/* Security Info */}
        <View style={styles.securityBadge}>
          <MaterialIcons name="shield" size={18} color={COLORS.primary} />
          <Text style={styles.securityBadgeText}>
            Secured with AES-256 and Argon2id hardware key derivation
          </Text>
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
          Stored locally on your device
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
  title:             { fontSize: 24, fontWeight: '700', color: COLORS.onBackground, marginBottom: 8 },
  subtitle:          { fontSize: 14, color: COLORS.outline, textAlign: 'center', lineHeight: 20 },

  // Section
  section:           { marginBottom: 20 },
  label:             {
    fontSize: 11,
    fontWeight: '600',
    color: COLORS.outline,
    letterSpacing: 1.5,
    marginBottom: 8,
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

  // Security badge
  securityBadge:     {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 8,
    padding: 14,
    marginBottom: 20,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '25',
  },
  securityBadgeText: {
    flex: 1,
    fontSize: 13,
    color: COLORS.onSurfaceVariant,
    lineHeight: 18,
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

  // Create button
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
    textTransform: 'uppercase',
  },
});
