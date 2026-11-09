import React, { useState, useCallback, useEffect, useRef } from 'react';
import {
  View, Text, TextInput, StyleSheet, TouchableOpacity,
  KeyboardAvoidingView, Platform, ScrollView, Alert, ActivityIndicator, Modal,
  PermissionsAndroid,
  type NativeSyntheticEvent, type TextInputSelectionChangeEventData,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { MainStackParamList } from '@app/navigation/MainNavigator';
import {
  getJournalRepo, getMoodRepo, getDailySummaryRepo, getMediaRepo,
  vaultStorage, keychainService, dbManager,
} from '@di/container';
import { NativeCrypto } from '@infra/crypto/NativeCryptoBridge';
import { DecryptedMedia } from '@shared/components/DecryptedMedia';
import {
  launchImageLibrary, launchCamera, type Asset,
} from 'react-native-image-picker';
import { COLORS } from '@presentation/theme/colors';
import { countWords, nowISO } from '@shared/utils/dateHelpers';
import { generateId } from '@shared/utils/uuid';
import type { MoodLevel, MediaAttachment } from '@domain/entities';
import { useQueryClient } from '@tanstack/react-query';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import { useVault } from '@app/providers/VaultProvider';
import {
  MarkdownView,
  FONT_CONFIG,
} from '@shared/components/MarkdownView';

type Route = RouteProp<MainStackParamList, 'EntryEditor'>;
type Nav   = NativeStackNavigationProp<MainStackParamList>;

const MOODS: MoodLevel[] = [1, 2, 3, 4, 5];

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

const SUGGESTED_TAGS = ['gratitude', 'reflection', 'memory', 'idea', 'daily', 'growth', 'life', 'goals'];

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

async function requestCameraPermission(): Promise<boolean> {
  if (Platform.OS !== 'android') return true;
  try {
    const granted = await PermissionsAndroid.request(
      PermissionsAndroid.PERMISSIONS.CAMERA,
      {
        title: 'Camera Permission',
        message: 'Kiseki requires camera permission to capture photos and videos directly into your encrypted vault.',
        buttonNeutral: 'Ask Later',
        buttonNegative: 'Cancel',
        buttonPositive: 'OK',
      },
    );
    return granted === PermissionsAndroid.RESULTS.GRANTED;
  } catch {
    return false;
  }
}

export function EntryEditorScreen() {
  const nav    = useNavigation<Nav>();
  const route  = useRoute<Route>();
  const qc     = useQueryClient();
  const { diaryFont } = useVault();
  const fontDef = FONT_CONFIG[diaryFont] || FONT_CONFIG.sans;
  const { date, entryId } = route.params;

  // Editor content
  const [title, setTitle]       = useState('');
  const [body, setBody]         = useState('');
  const [mood, setMood]         = useState<MoodLevel | null>(null);
  const [selectedTags, setSelectedTags] = useState<string[]>([]);
  const [saving, setSaving]     = useState(false);
  const [loading, setLoading]   = useState(!!entryId);
  const [viewMode, setViewMode] = useState<'edit' | 'preview'>('edit');

  // Media state
  const [existingMedia, setExistingMedia] = useState<MediaAttachment[]>([]);
  const [deletedMediaIds, setDeletedMediaIds] = useState<string[]>([]);
  const [pendingAssets, setPendingAssets] = useState<Asset[]>([]);
  const [isMediaModalVisible, setMediaModalVisible] = useState(false);

  // Selection state for cursor-aware formatting
  const [selection, setSelection] = useState<{ start: number; end: number }>({ start: 0, end: 0 });
  const bodyInputRef = useRef<TextInput>(null);

  // Modals
  const [isCustomTagModalVisible, setCustomTagModalVisible] = useState(false);
  const [customTagInput, setCustomTagInput] = useState('');

  const wc = countWords(body);
  const charCount = body.length;
  const readTimeMin = Math.max(1, Math.ceil(wc / 200));

  const activeExistingMedia = existingMedia.filter(m => !deletedMediaIds.includes(m.id));
  const activeMediaCount = activeExistingMedia.length + pendingAssets.length;

  const initialTitleRef = useRef('');
  const initialBodyRef  = useRef('');
  const isSavedRef      = useRef(false);

  // Load existing entry if editing
  useEffect(() => {
    if (!entryId) {
      initialTitleRef.current = '';
      initialBodyRef.current = '';
      setLoading(false);
      return;
    }
    getJournalRepo().findById(entryId).then(e => {
      if (e) {
        const cleanTitle = e.title ?? '';
        const cleanBody = e.body.replace(/(?:\s*#[a-zA-Z0-9_-]+)+$/g, '').trim() || e.body;
        setTitle(cleanTitle);
        setBody(cleanBody);
        initialTitleRef.current = cleanTitle;
        initialBodyRef.current = cleanBody;

        // Load existing tags
        const existingTags = (e.tags || []).map(t => (typeof t === 'string' ? t : t.name));
        setSelectedTags(existingTags);

        // Load existing media
        setExistingMedia(e.media || []);
      }
      setLoading(false);
    });
    getMoodRepo().findByDate(date).then(m => {
      if (m) setMood(m.mood);
    });
  }, [entryId, date]);

  const hasUnsavedChanges = useCallback(() => {
    if (isSavedRef.current) return false;
    return (
      title !== initialTitleRef.current ||
      body !== initialBodyRef.current ||
      pendingAssets.length > 0 ||
      deletedMediaIds.length > 0
    );
  }, [title, body, pendingAssets.length, deletedMediaIds.length]);

  useEffect(() => {
    const unsubscribe = nav.addListener('beforeRemove', (e) => {
      if (!hasUnsavedChanges()) {
        return;
      }
      e.preventDefault();

      Alert.alert(
        'Discard Changes?',
        'You have unsaved edits in this entry. Are you sure you want to discard them?',
        [
          { text: 'Keep Editing', style: 'cancel' },
          {
            text: 'Discard',
            style: 'destructive',
            onPress: () => nav.dispatch(e.data.action),
          },
        ],
      );
    });

    return unsubscribe;
  }, [nav, hasUnsavedChanges]);

  // ─── TAG TOGGLE & CUSTOM TAG ────────────────────────────────────────────────
  const toggleTag = useCallback((tagName: string) => {
    const clean = tagName.replace(/^#+/, '').trim().toLowerCase();
    if (!clean) return;
    setSelectedTags(prev =>
      prev.includes(clean) ? prev.filter(t => t !== clean) : [...prev, clean]
    );
  }, []);

  const handleAddCustomTag = useCallback(() => {
    const clean = customTagInput.replace(/^#+/, '').trim().toLowerCase();
    if (clean) {
      if (!selectedTags.includes(clean)) {
        setSelectedTags(prev => [...prev, clean]);
      }
      setCustomTagInput('');
      setCustomTagModalVisible(false);
    }
  }, [customTagInput, selectedTags]);

  // ─── TEXT FORMATTING ENGINE ─────────────────────────────────────────────────
  const handleSelectionChange = useCallback((e: NativeSyntheticEvent<TextInputSelectionChangeEventData>) => {
    setSelection(e.nativeEvent.selection);
  }, []);

  const applyInlineFormat = useCallback((prefix: string, suffix: string, placeholder: string) => {
    const { start, end } = selection;
    const isSelected = start !== end;
    const selectedText = isSelected ? body.substring(start, end) : placeholder;

    const formatted = `${prefix}${selectedText}${suffix}`;
    const newBody = body.substring(0, start) + formatted + body.substring(end);
    setBody(newBody);

    const newCursor = start + formatted.length;
    setTimeout(() => {
      bodyInputRef.current?.setNativeProps({
        selection: { start: newCursor, end: newCursor },
      });
    }, 50);
  }, [selection, body]);

  // ─── MEDIA HANDLERS ────────────────────────────────────────────────────────
  const handlePickMedia = useCallback(async (type: 'photo' | 'video' | 'mixed') => {
    setMediaModalVisible(false);
    try {
      const result = await launchImageLibrary({
        mediaType: type,
        selectionLimit: 0,
        quality: 0.8,
        videoQuality: 'high',
      });
      if (result.didCancel || !result.assets) return;
      const valid = result.assets.filter(a => !!a.uri);
      if (valid.length > 0) {
        setPendingAssets(prev => [...prev, ...valid]);
      }
    } catch (err: any) {
      Alert.alert('Media Picker Error', err?.message || String(err));
    }
  }, []);

  const handleCaptureMedia = useCallback(async (mediaType: 'photo' | 'video') => {
    setMediaModalVisible(false);
    const hasCam = await requestCameraPermission();
    if (!hasCam) {
      Alert.alert('Permission Denied', 'Camera permission is required to capture media.');
      return;
    }
    try {
      const result = await launchCamera({
        mediaType,
        cameraType: 'back',
        quality: 0.8,
        videoQuality: 'high',
        saveToPhotos: false,
      });
      if (result.didCancel || !result.assets) return;
      const valid = result.assets.filter(a => !!a.uri);
      if (valid.length > 0) {
        setPendingAssets(prev => [...prev, ...valid]);
      }
    } catch (err: any) {
      Alert.alert('Camera Error', err?.message || String(err));
    }
  }, []);

  const removePendingAsset = useCallback((index: number) => {
    setPendingAssets(prev => prev.filter((_, i) => i !== index));
  }, []);

  const removeExistingMedia = useCallback((mediaId: string) => {
    setDeletedMediaIds(prev => [...prev, mediaId]);
  }, []);

  // ─── SAVE PIPELINE ──────────────────────────────────────────────────────────
  const executeSave = useCallback(async (chosenMood: MoodLevel | null) => {
    setSaving(true);
    try {
      // Clean trailing hashtags from the body text if user typed any
      const cleanBody = body.replace(/(?:\s*#[a-zA-Z0-9_\u0080-\uFFFF-]+)+$/g, '').trim() || body;

      // Extract any hashtags written in body and merge with selectedTags
      const bodyHashtags: string[] = (body.match(/(?:^|\s)#([a-zA-Z0-9_\u0080-\uFFFF-]+)/g) || [])
        .map(h => h.trim().replace(/^#/, '').toLowerCase())
        .filter(Boolean);
      const mergedTags = Array.from(new Set([...selectedTags.map(t => t.toLowerCase()), ...bodyHashtags]));

      const targetEntryId = entryId || generateId();

      // 1. Pre-encrypt pending media assets to disk before touching the database
      const newAttachments: MediaAttachment[] = [];
      if (pendingAssets.length > 0) {
        const keyHex = keychainService.masterKey.toString('hex');
        const remainingExisting = existingMedia.filter(m => !deletedMediaIds.includes(m.id));
        const baseOrder = remainingExisting.length;

        for (let i = 0; i < pendingAssets.length; i++) {
          const asset = pendingAssets[i];
          if (!asset || !asset.uri) continue;

          const mediaId = generateId();
          const isVideo = asset.type?.startsWith('video/') || asset.duration !== undefined;
          const fileName = `${mediaId}.enc`;
          const destPath = await vaultStorage.getMediaFilePath(fileName);

          const encryptResult = await NativeCrypto.encryptFile(asset.uri, destPath, keyHex);

          newAttachments.push({
            id: mediaId,
            entryId: targetEntryId,
            mediaType: isVideo ? 'video' : 'photo',
            mimeType: asset.type || (isVideo ? 'video/mp4' : 'image/jpeg'),
            fileName,
            fileSizeBytes: encryptResult.fileSizeBytes,
            originalSizeBytes: asset.fileSize || encryptResult.fileSizeBytes,
            width: asset.width ?? null,
            height: asset.height ?? null,
            durationMs: asset.duration ? Math.round(asset.duration * 1000) : null,
            thumbnailId: null,
            sortOrder: baseOrder + i,
            createdAt: nowISO(),
            updatedAt: nowISO(),
            deletedAt: null,
          });
        }
      }

      // 2. Perform all DB mutations in an atomic transaction
      const db = dbManager.getDb();
      await db.execute('BEGIN TRANSACTION');
      try {
        if (entryId) {
          await getJournalRepo().updateEntry({
            id: entryId,
            title: title || null,
            body: cleanBody,
            tags: mergedTags,
          });
        } else {
          // Explicitly save entry with predetermined targetEntryId
          await getJournalRepo().save({
            id: targetEntryId,
            date,
            title: title?.trim() || null,
            body: cleanBody,
            wordCount: countWords(cleanBody),
            entryType: 'journal',
            localDate: date,
            createdAt: nowISO(),
            updatedAt: nowISO(),
            deletedAt: null,
            media: [],
            tags: [],
          });
          if (mergedTags.length > 0) {
            // Save tags for new entry
            for (const t of mergedTags) {
              const tid = generateId();
              const now = nowISO();
              await db.execute(`INSERT OR IGNORE INTO tags (id, name, createdAt, updatedAt) VALUES (?, ?, ?, ?)`, [tid, t, now, now]);
              const res = await db.execute(`SELECT id FROM tags WHERE name = ? LIMIT 1`, [t]);
              const resolvedId = (res.rows?.[0] as any)?.id;
              if (resolvedId) {
                await db.execute(`INSERT OR IGNORE INTO entry_tags (entryId, tagId, createdAt) VALUES (?, ?, ?)`, [targetEntryId, resolvedId, now]);
              }
            }
          }
        }

        // Process media deletions
        if (deletedMediaIds.length > 0) {
          const mediaRepo = getMediaRepo();
          for (const mid of deletedMediaIds) {
            const item = existingMedia.find(m => m.id === mid);
            await mediaRepo.delete(mid);
            if (item?.fileName) {
              await vaultStorage.deleteEncryptedMediaFile(item.fileName).catch(() => {});
            }
          }
        }

        // Save new media attachments
        if (newAttachments.length > 0) {
          const mediaRepo = getMediaRepo();
          for (const att of newAttachments) {
            await mediaRepo.save(att);
          }
        }

        // Save mood if chosen
        if (chosenMood) {
          await getMoodRepo().setMood(date, chosenMood);
        }

        await db.execute('COMMIT');
      } catch (dbErr) {
        await db.execute('ROLLBACK');
        throw dbErr;
      }

      await getDailySummaryRepo().refresh(date);

      qc.invalidateQueries({ queryKey: ['dayEntries', date] });
      qc.invalidateQueries({ queryKey: ['daySummary', date] });
      qc.invalidateQueries({ queryKey: ['storyline'] });
      qc.invalidateQueries({ queryKey: ['yearPixels'] });
      qc.invalidateQueries({ queryKey: ['homeRecent'] });
      qc.invalidateQueries({ queryKey: ['homeStreak', date] });
      qc.invalidateQueries({ queryKey: ['homeTodaySummary', date] });
      qc.invalidateQueries({ queryKey: ['homeTodayMood', date] });
      isSavedRef.current = true;
      nav.goBack();
    } catch (e: any) {
      Alert.alert('Error saving', e?.message || String(e));
    } finally {
      setSaving(false);
    }
  }, [entryId, title, body, date, nav, qc, selectedTags, deletedMediaIds, existingMedia, pendingAssets]);

  // Handle Save with prompt if no mood selected
  const handleSave = useCallback(() => {
    if (!body.trim()) {
      Alert.alert('Empty entry', 'Please write something before saving.');
      return;
    }

    if (mood === null) {
      Alert.alert(
        'No Mood Selected',
        'Would you like to log your mood for today before saving this memory?',
        [
          {
            text: 'Choose Mood',
            style: 'cancel',
          },
          {
            text: 'Save Without Mood',
            onPress: () => executeSave(null),
          },
        ],
        { cancelable: true },
      );
      return;
    }

    executeSave(mood);
  }, [body, mood, executeSave]);

  const handleDelete = useCallback(() => {
    if (!entryId) return;
    Alert.alert('Delete entry?', 'This will permanently delete this memory and all attached photos and videos.', [
      { text: 'Cancel', style: 'cancel' },
      {
        text: 'Delete',
        style: 'destructive',
        onPress: async () => {
          for (const m of existingMedia) {
            if (m.fileName) {
              await vaultStorage.deleteEncryptedMediaFile(m.fileName).catch(() => {});
            }
          }
          await getJournalRepo().deleteEntry(entryId);
          await getDailySummaryRepo().refresh(date);
          qc.invalidateQueries({ queryKey: ['dayEntries', date] });
          qc.invalidateQueries({ queryKey: ['daySummary', date] });
          qc.invalidateQueries({ queryKey: ['storyline'] });
          qc.invalidateQueries({ queryKey: ['yearPixels'] });
          qc.invalidateQueries({ queryKey: ['homeRecent'] });
          qc.invalidateQueries({ queryKey: ['homeStreak', date] });
          qc.invalidateQueries({ queryKey: ['homeTodaySummary', date] });
          qc.invalidateQueries({ queryKey: ['homeTodayMood', date] });
          isSavedRef.current = true;
          nav.goBack();
        },
      },
    ]);
  }, [entryId, date, nav, qc, existingMedia]);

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
        {/* Header Bar */}
        <View style={styles.toolbar}>
          <TouchableOpacity onPress={() => nav.goBack()} style={styles.cancelBtn}>
            <Text style={styles.cancelText}>Cancel</Text>
          </TouchableOpacity>

          {/* Edit / Preview Segmented Switcher */}
          <View style={styles.segmentedControl}>
            <TouchableOpacity
              style={[styles.segmentBtn, viewMode === 'edit' && styles.segmentBtnActive]}
              onPress={() => setViewMode('edit')}
              activeOpacity={0.8}
            >
              <MaterialIcons
                name="edit"
                size={14}
                color={viewMode === 'edit' ? COLORS.onPrimary : COLORS.outline}
              />
              <Text style={[styles.segmentText, viewMode === 'edit' && styles.segmentTextActive]}>
                Edit
              </Text>
            </TouchableOpacity>

            <TouchableOpacity
              style={[styles.segmentBtn, viewMode === 'preview' && styles.segmentBtnActive]}
              onPress={() => setViewMode('preview')}
              activeOpacity={0.8}
            >
              <MaterialIcons
                name="visibility"
                size={14}
                color={viewMode === 'preview' ? COLORS.onPrimary : COLORS.outline}
              />
              <Text style={[styles.segmentText, viewMode === 'preview' && styles.segmentTextActive]}>
                Preview
              </Text>
            </TouchableOpacity>
          </View>

          <View style={styles.topRightActions}>
            {entryId ? (
              <TouchableOpacity onPress={handleDelete} style={styles.deleteTopBtn} accessibilityLabel="Delete entry">
                <MaterialIcons name="delete-outline" size={20} color={COLORS.error} />
              </TouchableOpacity>
            ) : null}
            <TouchableOpacity
              onPress={handleSave}
              disabled={saving}
              style={[styles.saveBtn, saving && styles.saveBtnDisabled]}
            >
              {saving ? (
                <ActivityIndicator size="small" color={COLORS.onPrimary} />
              ) : (
                <Text style={styles.saveText}>Save</Text>
              )}
            </TouchableOpacity>
          </View>
        </View>

        <ScrollView style={styles.scroll} keyboardShouldPersistTaps="handled">
          {/* Date + Time Meta */}
          <View style={styles.dateMeta}>
            <View style={styles.dateLeft}>
              <Text style={styles.dateDisplay}>{formatDateDisplay(date)}</Text>
              <Text style={styles.timeDisplay}>{formatTimeDisplay()}</Text>
            </View>
            <View style={styles.metricsRow}>
              <Text style={styles.metricsText}>
                {wc} {wc === 1 ? 'word' : 'words'} · {readTimeMin}m read
              </Text>
            </View>
          </View>

          {/* Mood Section */}
          <View style={styles.moodSection}>
            <View style={styles.sectionHeaderRow}>
              <Text style={styles.sectionLabel}>MOOD FOR TODAY</Text>
              {mood && (
                <Text style={[styles.selectedMoodBadge, { color: MOOD_COLORS[mood] }]}>
                  {MOOD_LABELS[mood]}
                </Text>
              )}
            </View>
            <View style={styles.moodRow}>
              {MOODS.map(m => (
                <TouchableOpacity
                  key={m}
                  style={[
                    styles.moodCircle,
                    { backgroundColor: MOOD_COLORS[m] },
                    mood === m && styles.moodCircleActive,
                  ]}
                  onPress={() => setMood(m === mood ? null : m)}
                  accessibilityLabel={MOOD_LABELS[m]}
                  activeOpacity={0.8}
                />
              ))}
            </View>
          </View>

          {/* Dedicated Tags Section (Separate from text body) */}
          <View style={styles.tagsSection}>
            <View style={styles.sectionHeaderRow}>
              <Text style={styles.sectionLabel}>TAGS</Text>
              {selectedTags.length > 0 && (
                <Text style={styles.tagCountText}>{selectedTags.length} active</Text>
              )}
            </View>

            <ScrollView horizontal showsHorizontalScrollIndicator={false} style={styles.tagsScroll}>
              {/* Suggested tags */}
              {SUGGESTED_TAGS.map(tag => {
                const active = selectedTags.includes(tag);
                return (
                  <TouchableOpacity
                    key={tag}
                    style={[styles.tagPill, active && styles.tagPillActive]}
                    onPress={() => toggleTag(tag)}
                    activeOpacity={0.75}
                  >
                    {active ? (
                      <MaterialIcons name="check" size={13} color={COLORS.onPrimary} style={{ marginRight: 4 }} />
                    ) : null}
                    <Text style={[styles.tagPillText, active && styles.tagPillTextActive]}>
                      #{tag}
                    </Text>
                  </TouchableOpacity>
                );
              })}

              {/* Any custom selected tags not in suggested list */}
              {selectedTags.filter(t => !SUGGESTED_TAGS.includes(t)).map(tag => (
                <TouchableOpacity
                  key={tag}
                  style={[styles.tagPill, styles.tagPillActive]}
                  onPress={() => toggleTag(tag)}
                  activeOpacity={0.75}
                >
                  <MaterialIcons name="check" size={13} color={COLORS.onPrimary} style={{ marginRight: 4 }} />
                  <Text style={[styles.tagPillText, styles.tagPillTextActive]}>#{tag}</Text>
                </TouchableOpacity>
              ))}

              {/* Add Custom Tag Button */}
              <TouchableOpacity
                style={styles.addTagPill}
                onPress={() => setCustomTagModalVisible(true)}
                activeOpacity={0.75}
              >
                <MaterialIcons name="add" size={14} color={COLORS.outline} />
                <Text style={styles.addTagPillText}>New Tag</Text>
              </TouchableOpacity>
            </ScrollView>
          </View>

          {/* Photos & Videos Section */}
          <View style={styles.mediaSection}>
            <View style={styles.sectionHeaderRow}>
              <View style={styles.sectionHeaderLeftRow}>
                <Text style={styles.sectionLabel}>PHOTOS & VIDEOS</Text>
                {activeMediaCount > 0 && (
                  <Text style={styles.mediaCountBadge}>{activeMediaCount} attached</Text>
                )}
              </View>
              {viewMode === 'edit' && (
                <TouchableOpacity
                  style={styles.addMediaHeaderBtn}
                  onPress={() => setMediaModalVisible(true)}
                  activeOpacity={0.75}
                >
                  <MaterialIcons name="add-photo-alternate" size={15} color={COLORS.primary} />
                  <Text style={styles.addMediaHeaderBtnText}>Add Media</Text>
                </TouchableOpacity>
              )}
            </View>

            {activeMediaCount === 0 && viewMode === 'edit' ? (
              <TouchableOpacity
                style={styles.emptyMediaBox}
                onPress={() => setMediaModalVisible(true)}
                activeOpacity={0.75}
              >
                <MaterialIcons name="perm-media" size={22} color={COLORS.outline} />
                <Text style={styles.emptyMediaTitle}>Add Photo or Video</Text>
                <Text style={styles.emptyMediaSubtitle}>
                  Encrypted with AES-256 in your zero-knowledge vault
                </Text>
              </TouchableOpacity>
            ) : activeMediaCount > 0 ? (
              <ScrollView
                horizontal
                showsHorizontalScrollIndicator={false}
                style={styles.mediaScroll}
                contentContainerStyle={styles.mediaScrollContent}
              >
                {/* Existing media attachments (excluding deleted ones) */}
                {existingMedia
                  .filter(m => !deletedMediaIds.includes(m.id))
                  .map(m => (
                    <DecryptedMedia
                      key={m.id}
                      media={m}
                      size={100}
                      onRemove={viewMode === 'edit' ? () => removeExistingMedia(m.id) : undefined}
                    />
                  ))}

                {/* Pending assets (not yet encrypted) */}
                {viewMode === 'edit' &&
                  pendingAssets.map((asset, idx) => (
                    <DecryptedMedia
                      key={`pending-${idx}-${asset.uri}`}
                      pendingAsset={asset}
                      size={100}
                      onRemove={() => removePendingAsset(idx)}
                    />
                  ))}

                {/* Quick Add Card when has media */}
                {viewMode === 'edit' && (
                  <TouchableOpacity
                    style={styles.mediaAddCard}
                    onPress={() => setMediaModalVisible(true)}
                    activeOpacity={0.75}
                  >
                    <MaterialIcons name="add" size={24} color={COLORS.primary} />
                    <Text style={styles.mediaAddCardText}>Add More</Text>
                  </TouchableOpacity>
                )}
              </ScrollView>
            ) : null}
          </View>

          {/* Editor Area (Edit Mode) */}
          {viewMode === 'edit' ? (
            <View style={styles.editorArea}>
              <TextInput
                style={[
                  styles.titleInput,
                  fontDef.fontFamily ? { fontFamily: fontDef.fontFamily } : null,
                ]}
                placeholder="Title your reflection..."
                placeholderTextColor={COLORS.outline + '80'}
                value={title}
                onChangeText={setTitle}
                maxLength={200}
                returnKeyType="next"
              />
              <TextInput
                ref={bodyInputRef}
                style={[
                  styles.bodyInput,
                  fontDef.fontFamily ? { fontFamily: fontDef.fontFamily } : null,
                ]}
                placeholder="What's on your mind..."
                placeholderTextColor={COLORS.outline + '60'}
                value={body}
                onChangeText={setBody}
                onSelectionChange={handleSelectionChange}
                multiline
                autoFocus={!entryId}
                textAlignVertical="top"
              />
            </View>
          ) : (
            /* Live Markdown Preview Mode */
            <View style={styles.previewArea}>
              {title ? (
                <Text
                  style={[
                    styles.previewTitle,
                    fontDef.fontFamily ? { fontFamily: fontDef.fontFamily } : null,
                  ]}
                >
                  {title}
                </Text>
              ) : null}

              <MarkdownView
                content={body}
                fontFamily={diaryFont}
              />

              {/* Display tags in Preview */}
              {selectedTags.length > 0 && (
                <View style={styles.previewTagsRow}>
                  {selectedTags.map(tag => (
                    <View key={tag} style={styles.previewTagBadge}>
                      <Text style={styles.previewTagBadgeText}>#{tag}</Text>
                    </View>
                  ))}
                </View>
              )}
            </View>
          )}
        </ScrollView>

        {/* ─── DOCKED RICH TEXT TOOLBAR (Edit Mode Only) ─────────────────────── */}
        {viewMode === 'edit' && (
          <View style={styles.accessoryBar}>
            <View style={styles.accessoryRow}>
              {/* Quick Attach Media */}
              <TouchableOpacity
                style={styles.accessoryMediaBtn}
                onPress={() => setMediaModalVisible(true)}
                activeOpacity={0.7}
                accessibilityLabel="Attach photo or video"
              >
                <MaterialIcons name="add-photo-alternate" size={16} color={COLORS.primary} />
                <Text style={styles.accessoryMediaBtnText}>Media</Text>
                {activeMediaCount > 0 && (
                  <View style={styles.accessoryMediaCountBadge}>
                    <Text style={styles.accessoryMediaCountText}>{activeMediaCount}</Text>
                  </View>
                )}
              </TouchableOpacity>

              <View style={styles.toolbarDivider} />

              {/* Formatting Controls */}
              <TouchableOpacity
                style={styles.toolBtn}
                onPress={() => applyInlineFormat('**', '**', 'bold text')}
                accessibilityLabel="Bold"
              >
                <Text style={styles.toolBtnBold}>B</Text>
              </TouchableOpacity>

              <TouchableOpacity
                style={styles.toolBtn}
                onPress={() => applyInlineFormat('*', '*', 'italic text')}
                accessibilityLabel="Italic"
              >
                <Text style={styles.toolBtnItalic}>I</Text>
              </TouchableOpacity>

              <TouchableOpacity
                style={styles.toolBtn}
                onPress={() => applyInlineFormat('~~', '~~', 'strike')}
                accessibilityLabel="Strikethrough"
              >
                <Text style={styles.toolBtnStrike}>S</Text>
              </TouchableOpacity>

              <View style={{ flex: 1 }} />

              <Text style={styles.accessoryMetaText}>
                {wc} {wc === 1 ? 'word' : 'words'}
              </Text>
            </View>
          </View>
        )}

        {/* Footer Statistics (Preview Mode) */}
        {viewMode === 'preview' && (
          <View style={styles.footer}>
            <Text style={styles.statsText}>
              {wc} {wc === 1 ? 'word' : 'words'} · {charCount} chars · ~{readTimeMin} min read
            </Text>
            {entryId ? (
              <TouchableOpacity onPress={handleDelete}>
                <Text style={styles.deleteBtn}>Delete</Text>
              </TouchableOpacity>
            ) : null}
          </View>
        )}
      </KeyboardAvoidingView>

      {/* ─── CUSTOM TAG INPUT MODAL ───────────────────────────────────────── */}
      <Modal
        visible={isCustomTagModalVisible}
        transparent
        animationType="fade"
        onRequestClose={() => setCustomTagModalVisible(false)}
      >
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setCustomTagModalVisible(false)}
        >
          <TouchableOpacity activeOpacity={1} style={styles.modalSheet}>
            <View style={styles.sheetHeader}>
              <Text style={styles.sheetTitle}>Add Custom Tag</Text>
              <TouchableOpacity onPress={() => setCustomTagModalVisible(false)}>
                <MaterialIcons name="close" size={20} color={COLORS.outline} />
              </TouchableOpacity>
            </View>

            <TextInput
              style={styles.customTagInput}
              placeholder="e.g. mindfulness, project, workout"
              placeholderTextColor={COLORS.outline + '80'}
              value={customTagInput}
              onChangeText={setCustomTagInput}
              autoCapitalize="none"
              autoCorrect={false}
              autoFocus
              onSubmitEditing={handleAddCustomTag}
              returnKeyType="done"
            />

            <TouchableOpacity style={styles.addTagConfirmBtn} onPress={handleAddCustomTag}>
              <Text style={styles.addTagConfirmBtnText}>Add Tag</Text>
            </TouchableOpacity>
          </TouchableOpacity>
        </TouchableOpacity>
      </Modal>

      {/* ─── MEDIA ATTACHMENT MODAL ────────────────────────────────────────── */}
      <Modal
        visible={isMediaModalVisible}
        transparent
        animationType="fade"
        onRequestClose={() => setMediaModalVisible(false)}
      >
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setMediaModalVisible(false)}
        >
          <TouchableOpacity activeOpacity={1} style={styles.modalSheet}>
            <View style={styles.sheetHeader}>
              <View style={{ flexDirection: 'row', alignItems: 'center', gap: 6 }}>
                <MaterialIcons name="perm-media" size={20} color={COLORS.primary} />
                <Text style={styles.sheetTitle}>Add Photo or Video</Text>
              </View>
              <TouchableOpacity onPress={() => setMediaModalVisible(false)}>
                <MaterialIcons name="close" size={20} color={COLORS.outline} />
              </TouchableOpacity>
            </View>
            <Text style={styles.mediaModalSubtitle}>
              Encrypted with AES-256 in your local vault. Never leaves your device.
            </Text>

            <TouchableOpacity
              style={styles.mediaOptionBtn}
              onPress={() => handlePickMedia('mixed')}
              activeOpacity={0.75}
            >
              <View style={[styles.mediaOptionIconBox, { backgroundColor: '#7c4dff20' }]}>
                <MaterialIcons name="photo-library" size={22} color="#b388ff" />
              </View>
              <View style={styles.mediaOptionTextBox}>
                <Text style={styles.mediaOptionTitle}>Choose from Gallery</Text>
                <Text style={styles.mediaOptionSubtitle}>Select photos or videos from device</Text>
              </View>
              <MaterialIcons name="chevron-right" size={20} color={COLORS.outline} />
            </TouchableOpacity>

            <TouchableOpacity
              style={styles.mediaOptionBtn}
              onPress={() => handleCaptureMedia('photo')}
              activeOpacity={0.75}
            >
              <View style={[styles.mediaOptionIconBox, { backgroundColor: '#00b0ff20' }]}>
                <MaterialIcons name="camera-alt" size={22} color="#40c4ff" />
              </View>
              <View style={styles.mediaOptionTextBox}>
                <Text style={styles.mediaOptionTitle}>Take Photo</Text>
                <Text style={styles.mediaOptionSubtitle}>Capture with camera</Text>
              </View>
              <MaterialIcons name="chevron-right" size={20} color={COLORS.outline} />
            </TouchableOpacity>

            <TouchableOpacity
              style={styles.mediaOptionBtn}
              onPress={() => handleCaptureMedia('video')}
              activeOpacity={0.75}
            >
              <View style={[styles.mediaOptionIconBox, { backgroundColor: '#ff525220' }]}>
                <MaterialIcons name="videocam" size={22} color="#ff8a80" />
              </View>
              <View style={styles.mediaOptionTextBox}>
                <Text style={styles.mediaOptionTitle}>Record Video</Text>
                <Text style={styles.mediaOptionSubtitle}>Record with camera</Text>
              </View>
              <MaterialIcons name="chevron-right" size={20} color={COLORS.outline} />
            </TouchableOpacity>
          </TouchableOpacity>
        </TouchableOpacity>
      </Modal>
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
    paddingHorizontal: 16,
    paddingVertical: 10,
    borderBottomWidth: 1,
    borderBottomColor: COLORS.outlineVariant + '20',
  },
  cancelBtn:        {
    paddingHorizontal: 12,
    paddingVertical: 6,
    borderRadius: 6,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '50',
    backgroundColor: COLORS.surfaceContainerLow,
    alignItems: 'center',
  },
  cancelText:       {
    fontSize: 13,
    fontWeight: '500',
    color: COLORS.onSurfaceVariant,
  },
  saveBtn:          {
    paddingHorizontal: 16,
    paddingVertical: 7,
    borderRadius: 6,
    backgroundColor: COLORS.primary,
    minWidth: 64,
    alignItems: 'center',
  },
  saveBtnDisabled:  { opacity: 0.6 },
  saveText:         {
    fontSize: 13,
    fontWeight: '600',
    color: COLORS.onPrimary,
  },
  topRightActions:  {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  deleteTopBtn:     {
    padding: 6,
    borderRadius: 6,
    backgroundColor: COLORS.error + '15',
    alignItems: 'center',
    justifyContent: 'center',
  },

  // Segmented Control
  segmentedControl: {
    flexDirection: 'row',
    backgroundColor: COLORS.surfaceContainer,
    borderRadius: 8,
    padding: 3,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
  },
  segmentBtn:       {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    paddingHorizontal: 12,
    paddingVertical: 5,
    borderRadius: 6,
  },
  segmentBtnActive: {
    backgroundColor: COLORS.primary,
  },
  segmentText:      {
    fontSize: 12,
    fontWeight: '500',
    color: COLORS.outline,
  },
  segmentTextActive:{
    color: COLORS.onPrimary,
    fontWeight: '600',
  },

  scroll:           { flex: 1 },

  // Date & Time
  dateMeta:         {
    paddingHorizontal: 20,
    paddingTop: 18,
    marginBottom: 14,
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'flex-end',
  },
  dateLeft:         { flex: 1 },
  dateDisplay:      {
    fontSize: 24,
    fontWeight: '700',
    color: COLORS.primary,
    letterSpacing: -0.5,
    marginBottom: 2,
  },
  timeDisplay:      { fontSize: 13, color: COLORS.outline, fontFamily: 'monospace' },
  metricsRow:       {
    backgroundColor: COLORS.surfaceContainerLow,
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 6,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '25',
  },
  metricsText:      {
    fontSize: 11,
    color: COLORS.outline,
    fontFamily: 'monospace',
    fontWeight: '500',
  },

  // Section Headers
  sectionHeaderRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 10,
  },
  sectionLabel:     {
    fontSize: 11,
    fontWeight: '600',
    color: COLORS.outline,
    letterSpacing: 2,
  },

  // Mood Section
  moodSection:      { paddingHorizontal: 20, marginBottom: 18 },
  selectedMoodBadge:{
    fontSize: 12,
    fontWeight: '600',
  },
  moodRow:          {
    flexDirection: 'row',
    justifyContent: 'space-between',
  },
  moodCircle:       {
    width: 44,
    height: 44,
    borderRadius: 22,
    borderWidth: 2,
    borderColor: 'transparent',
  },
  moodCircleActive: {
    borderColor: COLORS.primary,
    transform: [{ scale: 1.18 }],
    elevation: 4,
  },

  // Dedicated Tags Section
  tagsSection:      { paddingHorizontal: 20, marginBottom: 16 },
  tagCountText:     { fontSize: 11, color: COLORS.secondary, fontWeight: '500' },
  tagsScroll:       { flexDirection: 'row' },
  tagPill:          {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: COLORS.surfaceContainer,
    borderRadius: 14,
    paddingHorizontal: 12,
    paddingVertical: 6,
    marginRight: 8,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
  },
  tagPillActive:    {
    backgroundColor: COLORS.primary,
    borderColor: COLORS.primary,
  },
  tagPillText:      {
    fontSize: 12,
    color: COLORS.outline,
    fontWeight: '500',
  },
  tagPillTextActive:{
    color: COLORS.onPrimary,
    fontWeight: '700',
  },
  addTagPill:       {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    borderRadius: 14,
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '40',
    borderStyle: 'dashed',
  },
  addTagPillText:   {
    fontSize: 12,
    color: COLORS.outline,
    fontWeight: '500',
  },

  // Photos & Videos Section
  mediaSection:     { paddingHorizontal: 20, marginBottom: 16 },
  sectionHeaderLeftRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  mediaCountBadge:  { fontSize: 11, color: COLORS.secondary, fontWeight: '500' },
  addMediaHeaderBtn:{
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    backgroundColor: COLORS.surfaceContainer,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
  },
  addMediaHeaderBtnText: {
    fontSize: 12,
    fontWeight: '600',
    color: COLORS.primary,
  },
  emptyMediaBox:    {
    borderWidth: 1.5,
    borderColor: COLORS.outlineVariant + '35',
    borderStyle: 'dashed',
    borderRadius: 12,
    paddingVertical: 18,
    paddingHorizontal: 16,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: COLORS.surfaceContainerLow,
  },
  emptyMediaTitle:  {
    fontSize: 13,
    fontWeight: '600',
    color: COLORS.onSurface,
    marginTop: 6,
  },
  emptyMediaSubtitle:{
    fontSize: 11,
    color: COLORS.outline,
    marginTop: 2,
    textAlign: 'center',
  },
  mediaScroll:      { marginTop: 4 },
  mediaScrollContent:{ paddingVertical: 4 },
  mediaAddCard:     {
    width: 100,
    height: 100,
    borderRadius: 12,
    borderWidth: 1.5,
    borderColor: COLORS.primary + '50',
    borderStyle: 'dashed',
    backgroundColor: COLORS.surfaceContainer,
    justifyContent: 'center',
    alignItems: 'center',
    marginRight: 10,
  },
  mediaAddCardText: {
    fontSize: 11,
    fontWeight: '600',
    color: COLORS.primary,
    marginTop: 4,
  },

  // Docked Accessory Toolbar
  accessoryBar:     {
    backgroundColor: COLORS.surfaceContainerLow,
    borderTopWidth: 1,
    borderTopColor: COLORS.outlineVariant + '25',
    paddingHorizontal: 12,
    paddingVertical: 8,
  },
  accessoryRow:     {
    flexDirection: 'row',
    alignItems: 'center',
  },
  accessoryMediaBtn:{
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 14,
    backgroundColor: COLORS.surfaceContainer,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
  },
  accessoryMediaBtnText:{
    fontSize: 12,
    color: COLORS.primary,
    fontWeight: '600',
  },
  accessoryMediaCountBadge:{
    backgroundColor: COLORS.primary,
    borderRadius: 8,
    paddingHorizontal: 5,
    paddingVertical: 1,
  },
  accessoryMediaCountText:{
    color: COLORS.onPrimary,
    fontSize: 9,
    fontWeight: '700',
  },
  toolbarDivider:   {
    width: 1,
    height: 20,
    backgroundColor: COLORS.outlineVariant + '35',
    marginHorizontal: 10,
  },
  toolBtn:          {
    width: 36,
    height: 34,
    marginHorizontal: 3,
    borderRadius: 6,
    backgroundColor: COLORS.surfaceContainer,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '25',
    justifyContent: 'center',
    alignItems: 'center',
  },
  toolBtnBold:      {
    fontSize: 14,
    fontWeight: '800',
    color: COLORS.onSurface,
  },
  toolBtnItalic:    {
    fontSize: 14,
    fontStyle: 'italic',
    fontWeight: '700',
    color: COLORS.onSurface,
  },
  toolBtnStrike:    {
    fontSize: 13,
    textDecorationLine: 'line-through',
    fontWeight: '700',
    color: COLORS.outline,
  },
  accessoryMetaText:{
    fontSize: 11,
    color: COLORS.outline,
    fontFamily: 'monospace',
    fontWeight: '500',
  },

  // Editor Inputs
  editorArea:       {
    backgroundColor: COLORS.surfaceContainerLow,
    marginHorizontal: 16,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    padding: 16,
    marginBottom: 16,
  },
  titleInput:       {
    fontSize: 20,
    fontWeight: '700',
    color: COLORS.primary,
    paddingVertical: 0,
    marginBottom: 12,
  },
  bodyInput:        {
    color: COLORS.onSurface,
    fontSize: 16,
    lineHeight: 26,
    minHeight: 280,
    paddingVertical: 0,
  },

  // Preview Area
  previewArea:      {
    backgroundColor: COLORS.surfaceContainerLow,
    marginHorizontal: 16,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    padding: 18,
    marginBottom: 16,
    minHeight: 300,
  },
  previewTitle:     {
    fontSize: 24,
    fontWeight: '700',
    color: COLORS.primary,
    marginBottom: 14,
    letterSpacing: -0.3,
  },
  previewTagsRow:   {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 6,
    marginTop: 20,
    paddingTop: 12,
    borderTopWidth: 1,
    borderTopColor: COLORS.outlineVariant + '20',
  },
  previewTagBadge:  {
    backgroundColor: COLORS.surfaceContainer,
    borderRadius: 9999,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
  },
  previewTagBadgeText:{
    fontSize: 11,
    color: COLORS.secondary,
    fontWeight: '600',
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
  statsText:        { fontSize: 12, color: COLORS.outline },
  deleteBtn:        { fontSize: 13, color: COLORS.error, fontWeight: '600' },

  // Modals & Sheets
  modalOverlay:     {
    flex: 1,
    backgroundColor: 'rgba(0,0,0,0.7)',
    justifyContent: 'flex-end',
  },
  modalSheet:       {
    backgroundColor: COLORS.surface,
    borderTopLeftRadius: 16,
    borderTopRightRadius: 16,
    padding: 20,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
  },
  sheetHeader:      {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 16,
  },
  sheetTitle:       {
    fontSize: 16,
    fontWeight: '700',
    color: COLORS.primary,
  },

  // Custom Tag Input Modal
  customTagInput:   {
    backgroundColor: COLORS.surfaceContainer,
    borderRadius: 8,
    paddingHorizontal: 14,
    paddingVertical: 12,
    color: COLORS.onSurface,
    fontSize: 15,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '40',
    marginBottom: 16,
  },
  addTagConfirmBtn: {
    backgroundColor: COLORS.primary,
    borderRadius: 8,
    paddingVertical: 12,
    alignItems: 'center',
  },
  addTagConfirmBtnText:{
    color: COLORS.onPrimary,
    fontWeight: '700',
    fontSize: 15,
  },

  // Media Modal
  mediaModalSubtitle:{
    fontSize: 12,
    color: COLORS.outline,
    marginBottom: 16,
    lineHeight: 16,
  },
  mediaOptionBtn:   {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: COLORS.surfaceContainer,
    padding: 14,
    borderRadius: 12,
    marginBottom: 10,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '25',
  },
  mediaOptionIconBox:{
    width: 42,
    height: 42,
    borderRadius: 21,
    justifyContent: 'center',
    alignItems: 'center',
    marginRight: 14,
  },
  mediaOptionTextBox:{ flex: 1 },
  mediaOptionTitle: {
    fontSize: 15,
    fontWeight: '600',
    color: COLORS.onSurface,
  },
  mediaOptionSubtitle:{
    fontSize: 12,
    color: COLORS.outline,
    marginTop: 2,
  },
});
