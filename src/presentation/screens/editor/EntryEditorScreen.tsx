// src/presentation/screens/editor/EntryEditorScreen.tsx
import React, { useState, useCallback, useEffect } from 'react';
import {
  View, Text, TextInput, StyleSheet, TouchableOpacity,
  KeyboardAvoidingView, Platform, ScrollView, Alert, ActivityIndicator, Image,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { MainStackParamList } from '@app/navigation/MainNavigator';
import {
  getJournalRepo, getCreateEntryUseCase, getUpdateEntryUseCase, getDeleteEntryUseCase, getMoodRepo, getSetMoodUseCase,
  getAddMediaUseCase, getDeleteMediaUseCase, vaultStorage, cryptoService, keychainService
} from '@di/container';
import { COLORS } from '@presentation/theme/colors';
import { formatDate, countWords } from '@shared/utils/dateHelpers';
import type { MoodLevel, MediaAttachment } from '@domain/entities';
import { MOOD_PALETTE } from '@domain/entities';
import { useQueryClient } from '@tanstack/react-query';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import { launchImageLibrary, type Asset } from 'react-native-image-picker';
import RNFS from 'react-native-fs';
import { Buffer } from 'buffer';
import { v4 as uuidv4 } from 'uuid';
import { DecryptedImage } from '@shared/components/DecryptedImage';

type Route = RouteProp<MainStackParamList, 'EntryEditor'>;
type Nav   = NativeStackNavigationProp<MainStackParamList>;

const MOODS: MoodLevel[] = [1, 2, 3, 4, 5];

// Matches Kiseki mood palette: Awful→Excellent
const MOOD_COLORS: Record<MoodLevel, string> = {
  1: '#e53935', // Awful - red
  2: '#fb8c00', // Bad - orange
  3: '#fdd835', // Neutral - yellow
  4: '#43a047', // Good - green
  5: '#1e88e5', // Excellent - blue
};

const MOOD_LABELS: Record<MoodLevel, string> = {
  1: 'Awful',
  2: 'Bad',
  3: 'Neutral',
  4: 'Good',
  5: 'Excellent',
};

function formatTimeDisplay(): string {
  const now = new Date();
  return now.toLocaleTimeString('en-US', {
    hour: 'numeric',
    minute: '2-digit',
    hour12: true,
  });
}

function formatDateDisplay(dateStr: string): string {
  const d = new Date(dateStr + 'T00:00:00');
  return d.toLocaleDateString('en-US', { month: 'long', day: 'numeric', year: 'numeric' });
}

export function EntryEditorScreen() {
  const nav    = useNavigation<Nav>();
  const route  = useRoute<Route>();
  const qc     = useQueryClient();
  const { date, entryId } = route.params;

  const [title, setTitle]       = useState('');
  const [body, setBody]         = useState('');
  const [mood, setMood]         = useState<MoodLevel | null>(null);
  const [saving, setSaving]     = useState(false);
  const [loading, setLoading]   = useState(!!entryId);
  const [attachedMedia, setAttachedMedia] = useState<MediaAttachment[]>([]);
  const [pendingAssets, setPendingAssets] = useState<Asset[]>([]);
  const wc = countWords(body);

  // Load existing entry if editing
  useEffect(() => {
    if (!entryId) { setLoading(false); return; }
    getJournalRepo().findById(entryId).then(e => {
      if (e) { 
        setTitle(e.title ?? ''); 
        setBody(e.body); 
        setAttachedMedia(e.media || []);
      }
      setLoading(false);
    });
    getMoodRepo().findByDate(date).then(m => {
      if (m) setMood(m.mood);
    });
  }, [entryId, date]);

  const handleSelectImage = useCallback(() => {
    Alert.alert(
      'Attach Image',
      'Choose image import quality:',
      [
        {
          text: 'Original / Raw (Full Quality)',
          onPress: () => {
            launchImageLibrary({
              mediaType: 'photo',
              selectionLimit: 0,
              quality: 1.0,
            }, (res) => {
              if (res.didCancel || !res.assets) return;
              setPendingAssets(prev => [...prev, ...res.assets!]);
            });
          },
        },
        {
          text: 'Optimized (Fast & Compact)',
          onPress: () => {
            launchImageLibrary({
              mediaType: 'photo',
              selectionLimit: 0,
              maxWidth: 1600,
              maxHeight: 1600,
              quality: 0.8,
            }, (res) => {
              if (res.didCancel || !res.assets) return;
              setPendingAssets(prev => [...prev, ...res.assets!]);
            });
          },
        },
        { text: 'Cancel', style: 'cancel' },
      ],
      { cancelable: true },
    );
  }, []);

  const handleRemovePendingAsset = useCallback((index: number) => {
    setPendingAssets(prev => prev.filter((_, i) => i !== index));
  }, []);

  const handleSave = useCallback(async () => {
    if (!body.trim() && pendingAssets.length === 0) { 
      Alert.alert('Empty entry', 'Write something or attach media before saving.'); 
      return; 
    }
    setSaving(true);
    try {
      let activeEntryId = entryId;
      if (entryId) {
        await getUpdateEntryUseCase().execute({ id: entryId, title: title || null, body });
      } else {
        const newEntry = await getCreateEntryUseCase().execute({ date, title, body });
        activeEntryId = newEntry.id;
      }
      if (mood) {
        await getSetMoodUseCase().execute({ date, mood });
      }

      // Process pending media via streaming native crypto
      if (activeEntryId && pendingAssets.length > 0) {
        const originalsDir = await vaultStorage.getOriginalsDir();
        for (const asset of pendingAssets) {
          if (!asset.uri) continue;
          const encFileName = `${Date.now()}_${uuidv4()}.enc`;
          const destPath = `${originalsDir}/${encFileName}`;

          const { fileSizeBytes } = await cryptoService.encryptFileStreaming(
            asset.uri,
            destPath,
            keychainService.mediaKey,
          );

          await getAddMediaUseCase().execute({
            entryId: activeEntryId,
            mediaType: asset.type?.startsWith('video/') ? 'video' : 'photo',
            mimeType: asset.type || 'image/jpeg',
            fileName: encFileName,
            fileSizeBytes,
            originalSizeBytes: asset.fileSize || fileSizeBytes,
            width: asset.width ?? null,
            height: asset.height ?? null,
          });
        }
      }

      qc.invalidateQueries({ queryKey: ['dayEntries', date] });
      qc.invalidateQueries({ queryKey: ['daySummary', date] });
      qc.invalidateQueries({ queryKey: ['storyline'] });
      qc.invalidateQueries({ queryKey: ['yearPixels'] });
      qc.invalidateQueries({ queryKey: ['homeRecent'] });
      qc.invalidateQueries({ queryKey: ['homeTotalDays'] });
      nav.goBack();
    } catch (e) {
      Alert.alert('Error saving', String(e));
    } finally {
      setSaving(false);
    }
  }, [entryId, title, body, mood, date, nav, qc, pendingAssets]);

  const handleDelete = useCallback(() => {
    if (!entryId) return;
    Alert.alert('Delete entry?', 'This will permanently delete this entry.', [
      { text: 'Cancel', style: 'cancel' },
      { text: 'Delete', style: 'destructive', onPress: async () => {
        await getDeleteEntryUseCase().execute(entryId);
        qc.invalidateQueries({ queryKey: ['dayEntries', date] });
        qc.invalidateQueries({ queryKey: ['daySummary', date] });
        qc.invalidateQueries({ queryKey: ['storyline'] });
        qc.invalidateQueries({ queryKey: ['yearPixels'] });
        qc.invalidateQueries({ queryKey: ['homeRecent'] });
        qc.invalidateQueries({ queryKey: ['homeTotalDays'] });
        nav.goBack();
      }},
    ]);
  }, [entryId, date, nav, qc]);

  if (loading) {
    return (
      <View style={styles.loadingContainer}>
        <ActivityIndicator color={COLORS.primary} size="large" />
      </View>
    );
  }

  return (
    <SafeAreaView style={styles.safe}>
      <KeyboardAvoidingView
        style={styles.kav}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        {/* Toolbar */}
        <View style={styles.toolbar}>
          <TouchableOpacity onPress={() => nav.goBack()} style={styles.cancelBtn}>
            <Text style={styles.cancelText}>Cancel</Text>
          </TouchableOpacity>
          <Text style={styles.toolTitle}>{entryId ? 'Edit Memory' : 'New Memory'}</Text>
          <TouchableOpacity onPress={handleSave} disabled={saving} style={[styles.saveBtn, saving && styles.saveBtnDisabled]}>
            {saving
              ? <ActivityIndicator size="small" color={COLORS.onPrimary} />
              : <Text style={styles.saveText}>Save</Text>}
          </TouchableOpacity>
        </View>

        <ScrollView style={styles.scroll} keyboardShouldPersistTaps="handled">
          {/* Date + time */}
          <View style={styles.dateMeta}>
            <Text style={styles.dateDisplay}>{formatDateDisplay(date)}</Text>
            <Text style={styles.timeDisplay}>{formatTimeDisplay()}</Text>
          </View>

          {/* Mood label */}
          <Text style={styles.moodLabel}>MOOD FOR TODAY</Text>

          {/* Mood picker — full width, space between */}
          <View style={styles.moodRow}>
            {MOODS.map(m => (
              <TouchableOpacity
                key={m}
                style={[
                  styles.moodCircle,
                  { backgroundColor: MOOD_COLORS[m] },
                  mood === m && styles.moodCircleActive,
                ]}
                onPress={() => setMood(m)}
                accessibilityLabel={MOOD_LABELS[m]}
                activeOpacity={0.8}
              />
            ))}
          </View>

          {/* Formatting toolbar */}
          <View style={styles.formatBar}>
            <TouchableOpacity style={styles.formatBtn}>
              <Text style={styles.formatIcon}>B</Text>
            </TouchableOpacity>
            <TouchableOpacity style={styles.formatBtn}>
              <Text style={[styles.formatIcon, { fontStyle: 'italic' }]}>I</Text>
            </TouchableOpacity>
            <TouchableOpacity style={styles.formatBtn}>
              <MaterialIcons name="format-list-bulleted" size={18} color={COLORS.outline} />
            </TouchableOpacity>
            <TouchableOpacity style={styles.formatBtn} onPress={handleSelectImage}>
              <MaterialIcons name="image" size={18} color={COLORS.outline} />
            </TouchableOpacity>
          </View>

          {/* Editor area */}
          <View style={styles.editorArea}>
            <TextInput
              style={styles.titleInput}
              placeholder="Title your reflection..."
              placeholderTextColor={COLORS.outline + '80'}
              value={title}
              onChangeText={setTitle}
              maxLength={200}
              returnKeyType="next"
            />
            <TextInput
              style={styles.bodyInput}
              placeholder="What's on your mind..."
              placeholderTextColor={COLORS.outline + '60'}
              value={body}
              onChangeText={setBody}
              multiline
              autoFocus={!entryId}
              textAlignVertical="top"
            />
          </View>

          {/* Media Previews */}
          {(attachedMedia.length > 0 || pendingAssets.length > 0) && (
            <ScrollView horizontal style={styles.mediaScroll} showsHorizontalScrollIndicator={false}>
              {attachedMedia.map(m => (
                <View key={m.id} style={styles.mediaWrapper}>
                  <DecryptedImage fileName={m.fileName} mimeType={m.mimeType} style={styles.mediaPreview} />
                </View>
              ))}
              {pendingAssets.map((asset, i) => (
                <View key={`pending-${i}`} style={styles.mediaWrapper}>
                  <Image source={{ uri: asset.uri }} style={styles.mediaPreview} />
                  <TouchableOpacity
                    style={styles.removeMediaBtn}
                    onPress={() => handleRemovePendingAsset(i)}
                    activeOpacity={0.8}
                  >
                    <MaterialIcons name="close" size={14} color="#ffffff" />
                  </TouchableOpacity>
                </View>
              ))}
            </ScrollView>
          )}
        </ScrollView>

        {/* Footer */}
        <View style={styles.footer}>
          <Text style={styles.wordCount}>{wc} {wc === 1 ? 'word' : 'words'}</Text>
          {entryId && (
            <TouchableOpacity onPress={handleDelete}>
              <Text style={styles.deleteBtn}>Delete</Text>
            </TouchableOpacity>
          )}
        </View>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe:             { flex: 1, backgroundColor: COLORS.background },
  loadingContainer: { flex: 1, justifyContent: 'center', alignItems: 'center', backgroundColor: COLORS.background },
  kav:              { flex: 1 },

  // Toolbar
  toolbar:          {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 12,
    paddingVertical: 10,
    borderBottomWidth: 1,
    borderBottomColor: COLORS.outlineVariant + '20',
  },
  cancelBtn:        {
    paddingHorizontal: 14,
    paddingVertical: 7,
    borderRadius: 6,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '60',
    backgroundColor: COLORS.surfaceContainerLow,
    minWidth: 72,
    alignItems: 'center',
  },
  cancelText:       {
    fontSize: 14,
    fontWeight: '500',
    color: COLORS.onSurfaceVariant,
  },
  saveBtn:          {
    paddingHorizontal: 14,
    paddingVertical: 7,
    borderRadius: 6,
    backgroundColor: COLORS.primary,
    minWidth: 72,
    alignItems: 'center',
  },
  saveBtnDisabled:  { opacity: 0.6 },
  saveText:         {
    fontSize: 14,
    fontWeight: '600',
    color: COLORS.onPrimary,
  },
  toolTitle:        {
    fontSize: 16,
    fontWeight: '600',
    color: COLORS.primary,
    textAlign: 'center',
    flex: 1,
    marginHorizontal: 8,
  },

  scroll:           { flex: 1 },

  // Date & time
  dateMeta:         { paddingHorizontal: 20, paddingTop: 20, marginBottom: 16 },
  dateDisplay:      {
    fontSize: 26,
    fontWeight: '700',
    color: COLORS.primary,
    letterSpacing: -0.5,
    marginBottom: 4,
  },
  timeDisplay:      { fontSize: 14, color: COLORS.outline, fontFamily: 'monospace' },

  // Mood
  moodLabel:        {
    fontSize: 11,
    fontWeight: '500',
    color: COLORS.outline,
    letterSpacing: 2,
    paddingHorizontal: 20,
    marginBottom: 12,
    textTransform: 'uppercase',
  },
  moodRow:          {
    flexDirection: 'row',
    paddingHorizontal: 20,
    justifyContent: 'space-between',
    marginBottom: 20,
  },
  moodCircle:       {
    width: 44,
    height: 44,
    borderRadius: 22,
    borderWidth: 1.5,
    borderColor: 'transparent',
  },
  moodCircleActive: {
    borderColor: COLORS.primary,
    transform: [{ scale: 1.2 }],
    shadowColor: '#fff',
    shadowOpacity: 0.2,
    shadowRadius: 6,
    elevation: 4,
  },

  // Formatting toolbar
  formatBar:        {
    flexDirection: 'row',
    paddingHorizontal: 20,
    paddingVertical: 8,
    borderTopWidth: 1,
    borderBottomWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    marginBottom: 0,
    gap: 4,
  },
  formatBtn:        {
    width: 36,
    height: 36,
    justifyContent: 'center',
    alignItems: 'center',
    borderRadius: 4,
  },
  formatIcon:       {
    fontSize: 15,
    fontWeight: '700',
    color: COLORS.outline,
  },

  // Editor
  editorArea:       {
    backgroundColor: COLORS.surfaceContainerLow,
    margin: 20,
    borderRadius: 4,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    padding: 16,
  },
  titleInput:       {
    fontSize: 20,
    fontWeight: '600',
    color: COLORS.primary,
    paddingVertical: 0,
    marginBottom: 12,
  },
  bodyInput:        {
    fontSize: 15,
    color: COLORS.onSurface,
    lineHeight: 24,
    minHeight: 240,
    paddingVertical: 0,
  },
  
  // Media
  mediaScroll:      {
    paddingHorizontal: 20,
    marginBottom: 20,
  },
  mediaWrapper:     {
    marginRight: 12,
    borderRadius: 8,
    overflow: 'hidden',
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '40',
  },
  mediaPreview:     {
    width: 120,
    height: 120,
    resizeMode: 'cover',
  },
  removeMediaBtn:   {
    position: 'absolute',
    top: 6,
    right: 6,
    backgroundColor: 'rgba(0,0,0,0.65)',
    borderRadius: 12,
    width: 24,
    height: 24,
    justifyContent: 'center',
    alignItems: 'center',
  },

  // Footer
  footer:           {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingHorizontal: 20,
    paddingVertical: 12,
    borderTopWidth: 1,
    borderTopColor: COLORS.outlineVariant + '20',
  },
  wordCount:        { fontSize: 13, color: COLORS.outline },
  deleteBtn:        { fontSize: 14, color: COLORS.error, fontWeight: '600' },
});
