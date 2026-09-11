import React, { useCallback, useState, useEffect } from 'react';
import {
  View, Text, StyleSheet, TouchableOpacity, ScrollView, Alert, Linking, Modal, TextInput, ActivityIndicator,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useVault } from '@app/providers/VaultProvider';
import { COLORS } from '@presentation/theme/colors';
import {
  SESSION_LOCK_OPTIONS, type SessionLockMs,
} from '@shared/constants/CryptoConstants';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import { NativeCrypto, type BiometricStatus } from '@infra/crypto/NativeCryptoBridge';

function SettingsRow({
  label, value, onPress, danger, external,
}: {
  label: string;
  value?: string | undefined;
  onPress?: (() => void) | undefined;
  danger?: boolean | undefined;
  external?: boolean | undefined;
}) {
  return (
    <TouchableOpacity style={styles.row} onPress={onPress} activeOpacity={onPress ? 0.7 : 1}>
      <Text style={[styles.rowLabel, danger && styles.dangerText]}>{label}</Text>
      {value && (
        <Text style={styles.rowValue} numberOfLines={1}>{value}</Text>
      )}
      {onPress && (
        external
          ? <MaterialIcons name="open-in-new" size={16} color={COLORS.outline} />
          : <MaterialIcons name="chevron-right" size={20} color={COLORS.outline} />
      )}
    </TouchableOpacity>
  );
}

export function SettingsScreen() {
  const { lock, sessionLockMs, setSessionLockMs } = useVault();
  const [isPickerVisible, setPickerVisible] = useState(false);
  const [biometricStatus, setBiometricStatus] = useState<BiometricStatus | null>(null);
  const [isBioModalVisible, setBioModalVisible] = useState(false);
  const [bioPassword, setBioPassword] = useState('');
  const [bioError, setBioError] = useState('');
  const [bioLoading, setBioLoading] = useState(false);

  useEffect(() => {
    NativeCrypto.canAuthenticate().then(setBiometricStatus).catch(() => {});
  }, []);

  const handleToggleBiometric = useCallback(async () => {
    if (!biometricStatus?.isAvailable) {
      Alert.alert(
        'Biometrics Not Available',
        'Your device does not support hardware biometric authentication or no fingerprints are enrolled in system settings.',
      );
      return;
    }

    if (biometricStatus.enabledInApp) {
      Alert.alert(
        'Disable Fingerprint Lock',
        'Disable fingerprint unlock and permanently remove the hardware key from the Android Keystore (TEE)?',
        [
          { text: 'Cancel', style: 'cancel' },
          {
            text: 'Disable',
            style: 'destructive',
            onPress: async () => {
              await NativeCrypto.disableBiometric();
              const s = await NativeCrypto.canAuthenticate();
              setBiometricStatus(s);
            },
          },
        ],
      );
    } else {
      setBioPassword('');
      setBioError('');
      setBioModalVisible(true);
    }
  }, [biometricStatus]);

  const handleConfirmEnableBio = useCallback(async () => {
    if (!bioPassword) {
      setBioError('Please enter your master password');
      return;
    }
    setBioLoading(true);
    setBioError('');
    try {
      const res = await NativeCrypto.enableBiometric(bioPassword);
      if (res.success) {
        setBioModalVisible(false);
        const s = await NativeCrypto.canAuthenticate();
        setBiometricStatus(s);
        Alert.alert('Fingerprint Lock Enabled', 'Your vault key is now securely locked inside the Android Keystore (TEE).');
      } else if (!res.canceled && res.error) {
        setBioError(res.error);
      }
    } catch (e: any) {
      setBioError(e?.message || 'Biometric enrollment failed');
    } finally {
      setBioLoading(false);
    }
  }, [bioPassword]);

  const handleLockNow = useCallback(() => {
    Alert.alert('Lock Vault', 'You will need your password to unlock again.', [
      { text: 'Cancel', style: 'cancel' },
      { text: 'Lock', style: 'destructive', onPress: lock },
    ]);
  }, [lock]);

  const handleChangeLockTimeout = useCallback(() => {
    setPickerVisible(true);
  }, []);

  const handleSelectTimeout = useCallback((val: number | null) => {
    setSessionLockMs(val);
    setPickerVisible(false);
  }, [setSessionLockMs]);

  const currentTimeoutLabel = SESSION_LOCK_OPTIONS.find(o => o.value === sessionLockMs)?.label ?? 'Unknown';

  const handleChangeSecurityLevel = useCallback(() => {
    Alert.alert(
      'Security Level',
      'Changing the security level requires your current password and re-encrypts the database key.\n\nThis feature is available in the next release.',
    );
  }, []);

  const handleGithub = useCallback(() => {
    Linking.openURL('https://github.com');
  }, []);

  return (
    <SafeAreaView style={styles.safe}>
      {/* Header */}
      <View style={styles.topBar}>
        <MaterialIcons name="lock" size={18} color={COLORS.outline} />
        <Text style={styles.appName}>KISEKI</Text>
        <MaterialIcons name="settings" size={18} color={COLORS.outline} />
      </View>

      {/* E2E badge */}
      <View style={styles.e2eBadge}>
        <MaterialIcons name="lock" size={13} color={COLORS.outline} style={{ marginRight: 5 }} />
        <Text style={styles.e2eText}>END-TO-END ENCRYPTED</Text>
      </View>

      <ScrollView contentContainerStyle={styles.scroll}>
        {/* Security */}
        <Text style={styles.sectionHeader}>SECURITY</Text>
        <View style={styles.card}>
          <SettingsRow
            label="Security Level"
            value="Standard"
            onPress={handleChangeSecurityLevel}
          />
          <SettingsRow
            label="Fingerprint / TEE Lock"
            value={
              !biometricStatus?.isAvailable
                ? 'Not Supported'
                : biometricStatus.enabledInApp
                ? 'Enabled'
                : 'Disabled'
            }
            onPress={biometricStatus?.isAvailable ? handleToggleBiometric : undefined}
          />
          <View style={styles.divider} />
          <SettingsRow
            label="Session Lock Timeout"
            value={currentTimeoutLabel}
            onPress={handleChangeLockTimeout}
          />
          <View style={styles.divider} />
          <SettingsRow label="Lock Vault Now" onPress={handleLockNow} danger />
        </View>

        {/* Vault info */}
        <Text style={styles.sectionHeader}>VAULT</Text>
        <View style={styles.card}>
          <SettingsRow label="Encryption" value="SQLCipher AES-256" />
          <View style={styles.divider} />
          <SettingsRow label="Search Index" value="FTS5 + unicode61" />
          <View style={styles.divider} />
          <SettingsRow label="Version" value="1.0.0" />
        </View>

        {/* Data */}
        <Text style={styles.sectionHeader}>DATA</Text>
        <View style={styles.card}>
          <SettingsRow
            label="Export Vault"
            onPress={() => Alert.alert('Export', 'Export feature coming in next release.')}
          />
          <View style={styles.divider} />
          <SettingsRow
            label="Import"
            onPress={() => Alert.alert('Import', 'Import feature coming in next release.')}
          />
        </View>

        {/* About */}
        <Text style={styles.sectionHeader}>ABOUT</Text>
        <View style={styles.card}>
          <SettingsRow label="Github" onPress={handleGithub} external />
        </View>
      </ScrollView>

      {/* Timeout Dropdown Modal */}
      <Modal
        visible={isPickerVisible}
        transparent
        animationType="fade"
        onRequestClose={() => setPickerVisible(false)}
      >
        <TouchableOpacity 
          style={styles.modalOverlay} 
          activeOpacity={1} 
          onPress={() => setPickerVisible(false)}
        >
          <View style={styles.dropdownContainer}>
            <Text style={styles.dropdownTitle}>Session Lock Timeout</Text>
            <Text style={styles.dropdownSubtitle}>Choose how long to stay unlocked in background</Text>
            
            {SESSION_LOCK_OPTIONS.map((opt, i) => {
              const isSelected = opt.value === sessionLockMs;
              return (
                <View key={i}>
                  {i > 0 && <View style={styles.divider} />}
                  <TouchableOpacity 
                    style={styles.dropdownOption}
                    onPress={() => handleSelectTimeout(opt.value)}
                  >
                    <Text style={[styles.dropdownOptionText, isSelected && styles.dropdownOptionTextSelected]}>
                      {opt.label}
                    </Text>
                    {isSelected && (
                      <MaterialIcons name="check" size={20} color={COLORS.primary} />
                    )}
                  </TouchableOpacity>
                </View>
              );
            })}
          </View>
        </TouchableOpacity>
      </Modal>

      {/* Biometric Enable Modal */}
      <Modal
        visible={isBioModalVisible}
        transparent
        animationType="fade"
        onRequestClose={() => setBioModalVisible(false)}
      >
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setBioModalVisible(false)}
        >
          <TouchableOpacity activeOpacity={1} style={styles.bioModalContainer}>
            <MaterialIcons name="fingerprint" size={36} color={COLORS.primary} style={{ alignSelf: 'center', marginBottom: 8 }} />
            <Text style={styles.dropdownTitle}>Enable Fingerprint Lock</Text>
            <Text style={styles.dropdownSubtitle}>Enter your master password to store your key in the Android Keystore (TEE)</Text>

            <TextInput
              style={styles.bioInput}
              placeholder="Enter Master Password"
              placeholderTextColor={COLORS.outline + '80'}
              secureTextEntry
              value={bioPassword}
              onChangeText={t => { setBioPassword(t); setBioError(''); }}
              autoCapitalize="none"
              autoCorrect={false}
              textAlign="center"
            />

            {!!bioError && <Text style={styles.bioErrorText}>{bioError}</Text>}

            <View style={styles.bioBtnRow}>
              <TouchableOpacity
                style={styles.bioCancelBtn}
                onPress={() => setBioModalVisible(false)}
                disabled={bioLoading}
              >
                <Text style={styles.bioCancelBtnText}>Cancel</Text>
              </TouchableOpacity>

              <TouchableOpacity
                style={[styles.bioConfirmBtn, bioLoading && { opacity: 0.6 }]}
                onPress={handleConfirmEnableBio}
                disabled={bioLoading}
              >
                {bioLoading ? (
                  <ActivityIndicator size="small" color={COLORS.onPrimary} />
                ) : (
                  <Text style={styles.bioConfirmBtnText}>Enroll</Text>
                )}
              </TouchableOpacity>
            </View>
          </TouchableOpacity>
        </TouchableOpacity>
      </Modal>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe:          { flex: 1, backgroundColor: COLORS.background },

  // Header: lock | KISEKI | settings
  topBar:        {
    height: 56,
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingHorizontal: 20,
    borderBottomWidth: 1,
    borderBottomColor: COLORS.outlineVariant + '25',
  },
  appName:       { fontSize: 14, fontWeight: '500', color: COLORS.outline, letterSpacing: 8 },

  // E2E badge
  e2eBadge:      {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    paddingVertical: 12,
    borderBottomWidth: 1,
    borderBottomColor: COLORS.outlineVariant + '15',
  },
  e2eText:       {
    fontSize: 11,
    fontWeight: '500',
    color: COLORS.outline,
    letterSpacing: 2,
  },

  scroll:        { paddingHorizontal: 20, paddingTop: 8, paddingBottom: 48 },

  sectionHeader: {
    fontSize: 11,
    fontWeight: '500',
    color: COLORS.outline,
    letterSpacing: 2,
    marginBottom: 8,
    marginTop: 24,
  },
  card:          {
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    overflow: 'hidden',
  },
  divider:       {
    height: 1,
    backgroundColor: COLORS.outlineVariant + '25',
    marginLeft: 16,
  },
  row:           {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 16,
    paddingVertical: 16,
  },
  rowLabel:      { flex: 1, fontSize: 16, color: COLORS.onSurface },
  rowValue:      {
    fontSize: 13,
    color: COLORS.outline,
    marginRight: 8,
    flexShrink: 1,
    textAlign: 'right',
    maxWidth: '50%',
    fontFamily: 'monospace',
  },
  dangerText:    { color: '#e57373' },

  // Modal Dropdown Styles
  modalOverlay: {
    flex: 1,
    backgroundColor: 'rgba(0,0,0,0.6)',
    justifyContent: 'center',
    alignItems: 'center',
    padding: 24,
  },
  dropdownContainer: {
    width: '100%',
    backgroundColor: COLORS.surfaceContainer,
    borderRadius: 16,
    paddingVertical: 16,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    shadowColor: '#000',
    shadowOpacity: 0.3,
    shadowRadius: 12,
    elevation: 10,
  },
  dropdownTitle: {
    fontSize: 18,
    fontWeight: '600',
    color: COLORS.primary,
    textAlign: 'center',
    marginBottom: 4,
  },
  dropdownSubtitle: {
    fontSize: 13,
    color: COLORS.outline,
    textAlign: 'center',
    marginBottom: 16,
    paddingHorizontal: 24,
  },
  dropdownOption: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingVertical: 16,
    paddingHorizontal: 24,
  },
  dropdownOptionText: {
    fontSize: 16,
    color: COLORS.onSurface,
  },
  dropdownOptionTextSelected: {
    fontWeight: '600',
    color: COLORS.primary,
  },
  bioModalContainer: {
    width: '100%',
    backgroundColor: COLORS.surfaceContainer,
    borderRadius: 16,
    padding: 24,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
  },
  bioInput: {
    height: 52,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '50',
    backgroundColor: 'rgba(18,18,18,0.6)',
    color: COLORS.onSurface,
    paddingHorizontal: 16,
    fontSize: 16,
    letterSpacing: 2,
    marginTop: 8,
  },
  bioErrorText: {
    color: COLORS.error,
    fontSize: 13,
    textAlign: 'center',
    marginTop: 8,
  },
  bioBtnRow: {
    flexDirection: 'row',
    gap: 12,
    marginTop: 20,
  },
  bioCancelBtn: {
    flex: 1,
    height: 48,
    borderRadius: 8,
    justifyContent: 'center',
    alignItems: 'center',
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '40',
  },
  bioCancelBtnText: {
    color: COLORS.outline,
    fontSize: 14,
    fontWeight: '500',
  },
  bioConfirmBtn: {
    flex: 1,
    height: 48,
    borderRadius: 8,
    backgroundColor: COLORS.primary,
    justifyContent: 'center',
    alignItems: 'center',
  },
  bioConfirmBtnText: {
    color: COLORS.onPrimary,
    fontSize: 14,
    fontWeight: '600',
  },
});
