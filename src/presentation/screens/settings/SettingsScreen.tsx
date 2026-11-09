import React, { useCallback, useState, useEffect } from 'react';
import {
  View, Text, StyleSheet, TouchableOpacity, ScrollView, Alert, Linking, Modal, TextInput, ActivityIndicator,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useFocusEffect } from '@react-navigation/native';
import { useVault } from '@app/providers/VaultProvider';
import { COLORS } from '@presentation/theme/colors';
import {
  SESSION_LOCK_OPTIONS, type SessionLockMs,
} from '@shared/constants/CryptoConstants';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import { NativeCrypto, type BiometricStatus } from '@infra/crypto/NativeCryptoBridge';
import { getExportImportService, getDailySummaryRepo } from '@di/container';
import type { VaultBackupPayload } from '@infra/backup/ExportImportService';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { todayLocalDate } from '@shared/utils/dateHelpers';
import { FONT_CONFIG, type EditorFontFamily } from '@shared/components/MarkdownView';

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
  const { lock, sessionLockMs, setSessionLockMs, diaryFont, setDiaryFont } = useVault();
  const queryClient = useQueryClient();

  const [isPickerVisible, setPickerVisible] = useState(false);
  const [isFontModalVisible, setFontModalVisible] = useState(false);
  const [biometricStatus, setBiometricStatus] = useState<BiometricStatus | null>(null);
  const [isBioModalVisible, setBioModalVisible] = useState(false);
  const [bioPassword, setBioPassword] = useState('');
  const [bioError, setBioError] = useState('');
  const [bioLoading, setBioLoading] = useState(false);

  // Export / Import states
  const [isExportModalVisible, setExportModalVisible] = useState(false);
  const [exportLoading, setExportLoading] = useState(false);
  const [isImportModalVisible, setImportModalVisible] = useState(false);
  const [importFilePath, setImportFilePath] = useState<string | null>(null);
  const [importPassword, setImportPassword] = useState('');
  const [importError, setImportError] = useState('');
  const [importLoading, setImportLoading] = useState(false);

  const today = todayLocalDate();
  const { data: vaultStats = { currentStreak: 0, longestStreak: 0, totalDays: 0, totalEntries: 0, totalWords: 0 } } = useQuery({
    queryKey: ['settingsVaultStats', today],
    queryFn: () => getDailySummaryRepo().getVaultStats(today),
    staleTime: 10_000,
  });

  useFocusEffect(
    useCallback(() => {
      NativeCrypto.canAuthenticate().then(setBiometricStatus).catch(() => {});
      queryClient.invalidateQueries({ queryKey: ['settingsVaultStats', today] });
    }, [queryClient, today]),
  );

  const handleToggleBiometric = useCallback(async () => {
    if (!biometricStatus?.isAvailable) {
      Alert.alert(
        'Biometrics Not Supported',
        'No compatible biometric hardware found. If running on an emulator, configure fingerprint emulation in device settings.',
      );
      return;
    }

    if (!biometricStatus.isEnrolled) {
      Alert.alert(
        'No Fingerprints Enrolled',
        'Please enroll at least one fingerprint in your device Android Settings before enabling.',
      );
      return;
    }

    if (biometricStatus.enabledInApp) {
      Alert.alert(
        'Disable Fingerprint Lock',
        'Disable fingerprint unlock and remove the hardware key from the Android Keystore (TEE)?',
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
        Alert.alert('Fingerprint Lock Enabled', 'Your vault key is now securely stored in the Android Keystore (TEE).');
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

  const handleGithub = useCallback(() => {
    Linking.openURL('https://github.com');
  }, []);

  // ─── EXPORT FLOW ─────────────────────────────────────────────────────────────
  const handleExportOption = useCallback(async (type: 'kvault' | 'markdown' | 'json') => {
    setExportLoading(true);
    try {
      const exportService = getExportImportService();
      let res: { filePath: string; fileName: string };
      let mime = 'application/octet-stream';

      if (type === 'kvault') {
        res = await exportService.exportEncryptedVault();
        mime = 'application/octet-stream';
      } else if (type === 'markdown') {
        res = await exportService.exportMarkdown();
        mime = 'text/markdown';
      } else {
        res = await exportService.exportJson();
        mime = 'application/json';
      }

      setExportModalVisible(false);
      await NativeCrypto.shareFile(res.filePath, mime, `Share ${res.fileName}`);
    } catch (e: any) {
      Alert.alert('Export Failed', e?.message || String(e));
    } finally {
      setExportLoading(false);
    }
  }, []);

  // ─── IMPORT FLOW ─────────────────────────────────────────────────────────────
  const executeRestore = useCallback(async (payload: VaultBackupPayload) => {
    setImportLoading(true);
    try {
      const exportService = getExportImportService();
      const result = await exportService.restorePayload(payload);
      
      // Invalidate all query caches across the application
      queryClient.invalidateQueries();

      setImportModalVisible(false);
      setImportFilePath(null);
      setImportPassword('');
      setImportError('');

      Alert.alert(
        'Import Successful',
        `Successfully restored ${result.entriesImported} journal entries and ${result.moodsImported} mood logs.`,
      );
    } catch (e: any) {
      Alert.alert('Restore Failed', e?.message || String(e));
    } finally {
      setImportLoading(false);
    }
  }, [queryClient]);

  const handleImportVault = useCallback(async () => {
    try {
      const res = await NativeCrypto.pickDocument();
      if (res.canceled || !res.filePath) return;

      const exportService = getExportImportService();
      const meta = await exportService.inspectBackupFile(res.filePath);

      if (meta.isEncrypted) {
        setImportFilePath(res.filePath);
        setImportPassword('');
        setImportError('');
        setImportModalVisible(true);
      } else {
        Alert.alert(
          'Import Backup',
          `Found ${meta.entryCount ?? 0} journal entries and ${meta.moodCount ?? 0} mood logs.\n\nDo you want to import and merge them into your journal?`,
          [
            { text: 'Cancel', style: 'cancel' },
            {
              text: 'Import',
              onPress: () => {
                if (meta.payload) executeRestore(meta.payload);
              },
            },
          ],
        );
      }
    } catch (e: any) {
      Alert.alert('Import Error', e?.message || String(e));
    }
  }, [executeRestore]);

  const handleConfirmDecryptAndImport = useCallback(async () => {
    if (!importFilePath) return;
    setImportLoading(true);
    setImportError('');

    try {
      const exportService = getExportImportService();
      const { entryCount, moodCount, payload } = await exportService.decryptEncryptedBackup(
        importFilePath,
        importPassword,
      );

      setImportModalVisible(false);

      Alert.alert(
        'Import Backup',
        `Found ${entryCount} journal entries and ${moodCount} mood logs.\n\nDo you want to import and merge them into your journal?`,
        [
          { text: 'Cancel', style: 'cancel' },
          {
            text: 'Import',
            onPress: () => executeRestore(payload),
          },
        ],
      );
    } catch (e: any) {
      setImportError(e?.message || 'Decryption failed. Please check your password.');
    } finally {
      setImportLoading(false);
    }
  }, [importFilePath, importPassword, executeRestore]);

  return (
    <SafeAreaView style={styles.safe}>
      {/* Clean Zen Header */}
      <View style={styles.topBar}>
        <Text style={styles.appName}>KISEKI</Text>
      </View>

      <ScrollView contentContainerStyle={styles.scroll}>
        {/* Security */}
        <Text style={styles.sectionHeader}>SECURITY</Text>
        <View style={styles.card}>
          <SettingsRow
            label="Fingerprint / TEE Lock"
            value={
              !biometricStatus
                ? 'Checking...'
                : !biometricStatus.isAvailable
                ? 'Not Supported'
                : !biometricStatus.isEnrolled
                ? 'Not Enrolled'
                : biometricStatus.enabledInApp
                ? 'Enabled'
                : 'Disabled'
            }
            onPress={handleToggleBiometric}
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

        {/* Appearance & Typography */}
        <Text style={styles.sectionHeader}>APPEARANCE & TYPOGRAPHY</Text>
        <View style={styles.card}>
          <SettingsRow
            label="Diary Font"
            value={FONT_CONFIG[diaryFont]?.name ?? 'Sans'}
            onPress={() => setFontModalVisible(true)}
          />
        </View>

        {/* Vault info */}
        <Text style={styles.sectionHeader}>VAULT</Text>
        <View style={styles.card}>
          <SettingsRow label="Encryption" value="AES-256" />
          <View style={styles.divider} />
          <SettingsRow label="Storage" value="On-Device Only" />
          <View style={styles.divider} />
          <SettingsRow label="Total Entries" value={String(vaultStats.totalEntries)} />
          <View style={styles.divider} />
          <SettingsRow label="Words Written" value={vaultStats.totalWords.toLocaleString()} />
          <View style={styles.divider} />
          <SettingsRow label="Longest Streak" value={`${vaultStats.longestStreak} ${vaultStats.longestStreak === 1 ? 'day' : 'days'}`} />
          <View style={styles.divider} />
          <SettingsRow label="Version" value="1.0.0" />
        </View>

        {/* Data */}
        <Text style={styles.sectionHeader}>DATA & BACKUP</Text>
        <View style={styles.card}>
          <SettingsRow
            label="Export Vault"
            onPress={() => setExportModalVisible(true)}
          />
          <View style={styles.divider} />
          <SettingsRow
            label="Import Backup"
            onPress={handleImportVault}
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

      {/* Export Options Modal */}
      <Modal
        visible={isExportModalVisible}
        transparent
        animationType="fade"
        onRequestClose={() => setExportModalVisible(false)}
      >
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setExportModalVisible(false)}
        >
          <TouchableOpacity activeOpacity={1} style={styles.dropdownContainer}>
            <Text style={styles.dropdownTitle}>Export Vault</Text>
            <Text style={styles.dropdownSubtitle}>Choose export format for backup or notes</Text>

            {exportLoading ? (
              <View style={{ paddingVertical: 24, alignItems: 'center' }}>
                <ActivityIndicator color={COLORS.primary} size="large" />
                <Text style={{ marginTop: 12, color: COLORS.outline, fontSize: 13 }}>Preparing export...</Text>
              </View>
            ) : (
              <>
                <TouchableOpacity
                  style={styles.dropdownOption}
                  onPress={() => handleExportOption('kvault')}
                >
                  <View>
                    <Text style={styles.dropdownOptionText}>Encrypted Backup (.kvault)</Text>
                    <Text style={styles.optionSubText}>Full AES-256 encrypted archive for restore</Text>
                  </View>
                  <MaterialIcons name="lock-outline" size={20} color={COLORS.primary} />
                </TouchableOpacity>

                <View style={styles.divider} />

                <TouchableOpacity
                  style={styles.dropdownOption}
                  onPress={() => handleExportOption('markdown')}
                >
                  <View>
                    <Text style={styles.dropdownOptionText}>Markdown Journal (.md)</Text>
                    <Text style={styles.optionSubText}>Clean formatted notes for Obsidian / Notion</Text>
                  </View>
                  <MaterialIcons name="description" size={20} color={COLORS.primary} />
                </TouchableOpacity>

                <View style={styles.divider} />

                <TouchableOpacity
                  style={styles.dropdownOption}
                  onPress={() => handleExportOption('json')}
                >
                  <View>
                    <Text style={styles.dropdownOptionText}>Plain JSON (.json)</Text>
                    <Text style={styles.optionSubText}>Raw structured database export</Text>
                  </View>
                  <MaterialIcons name="code" size={20} color={COLORS.primary} />
                </TouchableOpacity>
              </>
            )}
          </TouchableOpacity>
        </TouchableOpacity>
      </Modal>

      {/* Import Password Prompt Modal */}
      <Modal
        visible={isImportModalVisible}
        transparent
        animationType="fade"
        onRequestClose={() => setImportModalVisible(false)}
      >
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setImportModalVisible(false)}
        >
          <TouchableOpacity activeOpacity={1} style={styles.bioModalContainer}>
            <MaterialIcons name="lock" size={36} color={COLORS.primary} style={{ alignSelf: 'center', marginBottom: 8 }} />
            <Text style={styles.dropdownTitle}>Encrypted Backup</Text>
            <Text style={styles.dropdownSubtitle}>Enter the vault password used when creating this backup file</Text>

            <TextInput
              style={styles.bioInput}
              placeholder="Backup Password"
              placeholderTextColor={COLORS.outline + '80'}
              secureTextEntry
              value={importPassword}
              onChangeText={t => { setImportPassword(t); setImportError(''); }}
              autoCapitalize="none"
              autoCorrect={false}
              textAlign="center"
            />

            {!!importError && <Text style={styles.bioErrorText}>{importError}</Text>}

            <View style={styles.bioBtnRow}>
              <TouchableOpacity
                style={styles.bioCancelBtn}
                onPress={() => setImportModalVisible(false)}
                disabled={importLoading}
              >
                <Text style={styles.bioCancelBtnText}>Cancel</Text>
              </TouchableOpacity>

              <TouchableOpacity
                style={[styles.bioConfirmBtn, importLoading && { opacity: 0.6 }]}
                onPress={handleConfirmDecryptAndImport}
                disabled={importLoading}
              >
                {importLoading ? (
                  <ActivityIndicator size="small" color={COLORS.onPrimary} />
                ) : (
                  <Text style={styles.bioConfirmBtnText}>Unlock & Import</Text>
                )}
              </TouchableOpacity>
            </View>
          </TouchableOpacity>
        </TouchableOpacity>
      </Modal>

      {/* Diary Font Selection Modal */}
      <Modal
        visible={isFontModalVisible}
        transparent
        animationType="fade"
        onRequestClose={() => setFontModalVisible(false)}
      >
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setFontModalVisible(false)}
        >
          <TouchableOpacity activeOpacity={1} style={styles.fontModalContainer}>
            <View style={styles.fontModalHeader}>
              <View style={{ flex: 1 }}>
                <Text style={styles.dropdownTitle}>Diary Font</Text>
                <Text style={styles.dropdownSubtitle}>Universal typeface for all journal entries and memories</Text>
              </View>
              <TouchableOpacity
                onPress={() => setFontModalVisible(false)}
                hitSlop={{ top: 12, bottom: 12, left: 12, right: 12 }}
              >
                <MaterialIcons name="close" size={22} color={COLORS.outline} />
              </TouchableOpacity>
            </View>

            {(Object.keys(FONT_CONFIG) as EditorFontFamily[]).map(key => {
              const conf = FONT_CONFIG[key];
              const isSelected = diaryFont === key;
              return (
                <TouchableOpacity
                  key={key}
                  style={[
                    styles.fontOptionCard,
                    isSelected && styles.fontOptionCardSelected,
                  ]}
                  onPress={() => {
                    setDiaryFont(key);
                    setFontModalVisible(false);
                  }}
                  activeOpacity={0.7}
                >
                  <View style={styles.fontOptionTopRow}>
                    <Text
                      style={[
                        styles.fontOptionName,
                        conf.fontFamily ? { fontFamily: conf.fontFamily } : null,
                        isSelected && styles.fontOptionNameSelected,
                      ]}
                    >
                      {conf.label}
                    </Text>
                    {isSelected ? (
                      <MaterialIcons name="check-circle" size={20} color={COLORS.primary} />
                    ) : (
                      <MaterialIcons name="radio-button-unchecked" size={20} color={COLORS.outlineVariant} />
                    )}
                  </View>
                  <Text
                    style={[
                      styles.fontOptionPreview,
                      conf.fontFamily ? { fontFamily: conf.fontFamily } : null,
                    ]}
                    numberOfLines={2}
                  >
                    "The soul should always stand ajar, ready to welcome the ecstatic experience."
                  </Text>
                </TouchableOpacity>
              );
            })}
          </TouchableOpacity>
        </TouchableOpacity>
      </Modal>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe:          { flex: 1, backgroundColor: COLORS.background },

  // Clean Header
  topBar:        {
    height: 56,
    flexDirection: 'row',
    justifyContent: 'center',
    alignItems: 'center',
    paddingHorizontal: 20,
    borderBottomWidth: 1,
    borderBottomColor: COLORS.outlineVariant + '25',
  },
  appName:       { fontSize: 14, fontWeight: '500', color: COLORS.outline, letterSpacing: 8 },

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
  optionSubText: {
    fontSize: 12,
    color: COLORS.outline,
    marginTop: 2,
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
  fontModalContainer: {
    width: '100%',
    backgroundColor: COLORS.surfaceContainerLow,
    borderTopLeftRadius: 16,
    borderTopRightRadius: 16,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
    padding: 24,
    paddingBottom: 36,
  },
  fontModalHeader: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    justifyContent: 'space-between',
    marginBottom: 20,
  },
  fontOptionCard: {
    backgroundColor: COLORS.surfaceContainer,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '25',
    padding: 14,
    marginBottom: 10,
  },
  fontOptionCardSelected: {
    borderColor: COLORS.primary,
    backgroundColor: COLORS.surfaceContainerHigh,
  },
  fontOptionTopRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 6,
  },
  fontOptionName: {
    fontSize: 15,
    fontWeight: '600',
    color: COLORS.onSurface,
  },
  fontOptionNameSelected: {
    color: COLORS.primary,
  },
  fontOptionPreview: {
    fontSize: 13,
    color: COLORS.outline,
    lineHeight: 18,
  },
});
