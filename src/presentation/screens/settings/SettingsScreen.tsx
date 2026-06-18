import React, { useCallback, useState } from 'react';
import {
  View, Text, StyleSheet, TouchableOpacity, ScrollView, Alert, Linking, Modal, TouchableWithoutFeedback
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useVault } from '@app/providers/VaultProvider';
import { COLORS } from '@presentation/theme/colors';
import {
  SESSION_LOCK_OPTIONS, type SessionLockMs,
} from '@shared/constants/CryptoConstants';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';

function SettingsRow({
  label, value, onPress, danger, external,
}: {
  label: string;
  value?: string;
  onPress?: () => void;
  danger?: boolean;
  external?: boolean;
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
});
