// src/presentation/screens/home/HomeScreen.tsx
import React, { useState, useCallback, useEffect, useRef } from 'react';
import {
  View, Text, StyleSheet, TouchableOpacity, ScrollView,
  Image, Animated,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation, useFocusEffect } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { MainStackParamList } from '@app/navigation/MainNavigator';
import { getJournalRepo, getDailySummaryRepo, getMoodRepo } from '@di/container';
import { COLORS } from '@presentation/theme/colors';
import { todayLocalDate, formatDate } from '@shared/utils/dateHelpers';
import type { JournalEntry, MediaAttachment } from '@domain/entities';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import quotes from '@shared/assets/quotes.json';
import { useVault } from '@app/providers/VaultProvider';
import { FONT_CONFIG } from '@shared/components/MarkdownView';
import { DecryptedMedia } from '@shared/components/DecryptedMedia';

type Nav = NativeStackNavigationProp<MainStackParamList>;

// Mood colors: Awful → Excellent
const MOOD_COLORS = ['#e53935', '#fb8c00', '#fdd835', '#43a047', '#1e88e5'];
const MOOD_LABELS = ['Awful', 'Bad', 'Neutral', 'Good', 'Excellent'];

function getTodayGreeting(): string {
  const h = new Date().getHours();
  if (h < 12) return 'Good Morning';
  if (h < 17) return 'Good Afternoon';
  return 'Good Evening';
}

function formatFullDate(dateStr: string): string {
  const d = new Date(dateStr + 'T00:00:00');
  return d.toLocaleDateString('en-US', { month: 'long', day: 'numeric', year: 'numeric' });
}

function formatEntryTime(createdAt: string | undefined): string {
  if (!createdAt) return '';
  const d = new Date(createdAt);
  return d.toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit', hour12: true });
}

// Stacked Media component for entry card header
const EntryMediaStack = React.memo(function EntryMediaStack({
  media,
  onPressCard,
}: {
  media: MediaAttachment[];
  onPressCard: () => void;
}) {
  const [activeIndex, setActiveIndex] = useState(0);
  const count = media.length;
  const safeIndex = Math.min(activeIndex, Math.max(0, count - 1));
  const currentMedia = media[safeIndex];

  // Touch tracking for horizontal swipe
  const touchStartX = useRef(0);

  const handlePrev = useCallback((e?: any) => {
    e?.stopPropagation?.();
    setActiveIndex(prev => (prev > 0 ? prev - 1 : count - 1));
  }, [count]);

  const handleNext = useCallback((e?: any) => {
    e?.stopPropagation?.();
    setActiveIndex(prev => (prev < count - 1 ? prev + 1 : 0));
  }, [count]);

  if (count === 0 || !currentMedia) return null;

  return (
    <View
      style={styles.mediaStackContainer}
      onTouchStart={e => {
        touchStartX.current = e.nativeEvent.pageX;
      }}
      onTouchEnd={e => {
        const dx = e.nativeEvent.pageX - touchStartX.current;
        if (Math.abs(dx) > 40) {
          if (dx < 0) {
            handleNext();
          } else {
            handlePrev();
          }
        }
      }}
    >
      {/* If more than 1 item, render physical card stack background layers */}
      {count > 1 && (
        <>
          <View style={styles.stackBackdrop2} pointerEvents="none" />
          <View style={styles.stackBackdrop1} pointerEvents="none" />
        </>
      )}

      {/* Main Active Media */}
      <View style={styles.mediaViewport}>
        <DecryptedMedia
          key={currentMedia.id}
          media={currentMedia}
          width="100%"
          height={200}
          style={styles.decryptedMediaStyle}
          imageStyle={styles.decryptedMediaImage}
        />

        {/* Multi-item Badge and Navigation Controls */}
        {count > 1 && (
          <>
            {/* Number of image badge */}
            <View style={styles.mediaCountBadge}>
              <MaterialIcons
                name={currentMedia.mediaType === 'video' ? 'videocam' : 'photo-library'}
                size={13}
                color="#ffffff"
                style={{ marginRight: 4 }}
              />
              <Text style={styles.mediaCountText}>
                {safeIndex + 1} / {count}
              </Text>
            </View>

            {/* Left Arrow Button */}
            <TouchableOpacity
              style={[styles.arrowButton, styles.arrowLeft]}
              onPress={handlePrev}
              activeOpacity={0.75}
              hitSlop={{ top: 12, bottom: 12, left: 12, right: 12 }}
              accessibilityLabel="Previous image"
            >
              <MaterialIcons name="chevron-left" size={24} color="#ffffff" />
            </TouchableOpacity>

            {/* Right Arrow Button */}
            <TouchableOpacity
              style={[styles.arrowButton, styles.arrowRight]}
              onPress={handleNext}
              activeOpacity={0.75}
              hitSlop={{ top: 12, bottom: 12, left: 12, right: 12 }}
              accessibilityLabel="Next image"
            >
              <MaterialIcons name="chevron-right" size={24} color="#ffffff" />
            </TouchableOpacity>

            {/* Pagination Dots */}
            <View style={styles.paginationDotsRow} pointerEvents="none">
              {media.map((_, idx) => (
                <View
                  key={idx}
                  style={[
                    styles.paginationDot,
                    idx === safeIndex ? styles.paginationDotActive : styles.paginationDotInactive,
                  ]}
                />
              ))}
            </View>
          </>
        )}
      </View>
    </View>
  );
});

// Memory card for entries
const MemoryCard = React.memo(function MemoryCard({
  entry,
  onPress,
  onTagPress,
}: {
  entry: JournalEntry;
  onPress: () => void;
  onTagPress?: (tag: string) => void;
}) {
  // Extract tags from relational entry.tags
  const rawTags = entry.tags ?? [];
  const dbTags: string[] = rawTags
    .map(t => (typeof t === 'string' ? t : t?.name || ''))
    .filter(Boolean);

  // Also extract hashtags from body in case user wrote #tags in text
  const bodyHashtags: string[] = (entry.body.match(/(?:^|\s)#([a-zA-Z0-9_\u0080-\uFFFF-]+)/g) || [])
    .map(h => h.trim().replace(/^#/, ''))
    .filter(Boolean);

  // Combine and deduplicate
  const tagMap = new Map<string, string>();
  for (const t of [...dbTags, ...bodyHashtags]) {
    const clean = t.replace(/^#+/, '').trim();
    if (clean && !tagMap.has(clean.toLowerCase())) {
      tagMap.set(clean.toLowerCase(), clean);
    }
  }
  const tags = Array.from(tagMap.values());

  const timeStr = formatEntryTime(entry.createdAt);
  const displayBody = entry.body.replace(/(?:\s*#[a-zA-Z0-9_\u0080-\uFFFF-]+)+$/g, '').trim();
  const { diaryFont } = useVault();
  const fontDef = FONT_CONFIG[diaryFont] || FONT_CONFIG.sans;
  const fontStyle = fontDef.fontFamily ? { fontFamily: fontDef.fontFamily } : null;

  const mediaList = entry.media ?? [];
  const hasMedia = mediaList.length > 0;

  return (
    <View style={styles.memCard}>
      {/* Top Stacked Media if images/videos exist */}
      {hasMedia && (
        <EntryMediaStack
          media={mediaList}
          onPressCard={onPress}
        />
      )}

      {/* Card Content Touchable */}
      <TouchableOpacity
        style={styles.memContent}
        onPress={onPress}
        activeOpacity={0.8}
      >
        {/* Date + time row */}
        <View style={styles.memMeta}>
          <Text style={styles.memDate}>{formatDate(entry.date)}</Text>
          {timeStr ? (
            <>
              <View style={styles.metaDot} />
              <Text style={styles.memDate}>{timeStr}</Text>
            </>
          ) : null}
        </View>

        {/* Title */}
        {entry.title ? (
          <Text style={[styles.memTitle, fontStyle]}>{entry.title}</Text>
        ) : null}

        {/* Preview */}
        {displayBody || (!hasMedia && !entry.title) ? (
          <Text style={[styles.memBody, fontStyle]} numberOfLines={2}>
            {displayBody || entry.body || 'Untitled entry'}
          </Text>
        ) : null}

        {/* Tags */}
        {tags.length > 0 && (
          <View style={styles.tagRow}>
            {tags.map((t, i) => (
              <TouchableOpacity
                key={i}
                style={styles.tag}
                onPress={() => onTagPress?.(t)}
                activeOpacity={0.7}
              >
                <Text style={styles.tagText}>#{t.toLowerCase()}</Text>
              </TouchableOpacity>
            ))}
          </View>
        )}
      </TouchableOpacity>
    </View>
  );
});

export function HomeScreen() {
  const nav = useNavigation<Nav>();
  const today = todayLocalDate();
  const queryClient = useQueryClient();

  // Load today's saved mood reactively from DB
  const { data: selectedMood = null } = useQuery<number | null>({
    queryKey: ['homeTodayMood', today],
    queryFn: async () => {
      const m = await getMoodRepo().findByDate(today);
      return m ? m.mood - 1 : null; // mood is 1-5, index is 0-4
    },
    staleTime: 10_000,
  });

  // Recent entries (latest 5)
  const { data: recentEntries = [] } = useQuery<JournalEntry[]>({
    queryKey: ['homeRecent'],
    queryFn: () => getJournalRepo().findPage(null, 5),
    staleTime: 10_000,
    retry: false,
  });

  // Active unbroken streak and all-time longest streak
  const { data: streakStats = { currentStreak: 0, longestStreak: 0 } } = useQuery({
    queryKey: ['homeStreak', today],
    queryFn: () => getDailySummaryRepo().getStreakStats(today),
    staleTime: 10_000,
    retry: false,
  });

  // Check if today already has an entry
  const { data: todaySummary } = useQuery({
    queryKey: ['homeTodaySummary', today],
    queryFn: () => getDailySummaryRepo().findByDate(today),
    staleTime: 10_000,
  });
  const writtenToday = (todaySummary?.entryCount ?? 0) > 0;

  // Re-fetch all home data when screen gains focus (e.g. returning from editor)
  useFocusEffect(
    useCallback(() => {
      queryClient.invalidateQueries({ queryKey: ['homeRecent'] });
      queryClient.invalidateQueries({ queryKey: ['homeStreak', today] });
      queryClient.invalidateQueries({ queryKey: ['homeTodaySummary', today] });
      queryClient.invalidateQueries({ queryKey: ['homeTodayMood', today] });
    }, [queryClient, today])
  );

  // Curated daily quote (changes daily based on date hash)
  const quoteObj = React.useMemo(() => {
    let hash = 0;
    for (let i = 0; i < today.length; i++) {
      hash = today.charCodeAt(i) + ((hash << 5) - hash);
    }
    const index = Math.abs(hash) % quotes.length;
    return quotes[index] ?? quotes[0]!;
  }, [today]);

  const handleMoodSelect = useCallback(async (idx: number) => {
    // 1 = awful, 2 = bad, 3 = neutral, 4 = good, 5 = excellent
    const moodLevel = (idx + 1) as 1 | 2 | 3 | 4 | 5;
    try {
      await getMoodRepo().setMood(today, moodLevel);
      await getDailySummaryRepo().refresh(today);
      // Invalidate queries so mood and days reflect immediately
      queryClient.invalidateQueries({ queryKey: ['homeTodayMood', today] });
      queryClient.invalidateQueries({ queryKey: ['homeStreak', today] });
      queryClient.invalidateQueries({ queryKey: ['yearPixels'] });
    } catch (e) {
      console.error('Failed to save mood:', e);
    }
  }, [today, queryClient]);

  const todayStr = formatFullDate(today);
  const greeting = getTodayGreeting();

  const handleEntryPress = useCallback((entryDate: string) => {
    nav.navigate('DayView', { date: entryDate });
  }, [nav]);

  const handleTagPress = useCallback((tag: string) => {
    nav.navigate('Tabs', { screen: 'Search', params: { tag } });
  }, [nav]);

  return (
    <SafeAreaView style={styles.safe}>
      {/* Header */}
      <View style={styles.topBar}>
        <Text style={styles.appName}>KISEKI</Text>
      </View>

      <ScrollView
        style={styles.scroll}
        contentContainerStyle={styles.scrollContent}
        showsVerticalScrollIndicator={false}
      >
        {/* Greeting */}
        <View style={styles.greetingSection}>
          <Text style={styles.greeting}>{greeting},{'\n'}{todayStr}</Text>
        </View>

        {/* Mood selector */}
        <View style={styles.moodSection}>
          <Text style={styles.sectionLabel}>TODAY'S MOOD</Text>
          <View style={styles.moodRow}>
            {MOOD_COLORS.map((color, i) => {
              const isSelected = selectedMood === i;
              return (
                <TouchableOpacity
                  key={color}
                  style={[
                    styles.moodNode,
                    { backgroundColor: color },
                    isSelected && styles.moodNodeActive,
                  ]}
                  onPress={() => handleMoodSelect(i)}
                  accessibilityRole="button"
                  accessibilityLabel={`Mood: ${MOOD_LABELS[i]}${isSelected ? ', currently selected' : ''}`}
                  activeOpacity={0.8}
                >
                  {isSelected && (
                    <MaterialIcons name="check" size={20} color="#ffffff" />
                  )}
                </TouchableOpacity>
              );
            })}
          </View>
        </View>

        {/* Streak card */}
        <View style={styles.streakCard}>
          <View style={styles.streakLeft}>
            <View style={styles.streakCountRow}>
              <Text style={styles.streakNum}>{streakStats.currentStreak > 0 ? streakStats.currentStreak : '0'}</Text>
              {streakStats.currentStreak > 0 && (
                <MaterialIcons
                  name="local-fire-department"
                  size={20}
                  color={writtenToday ? '#ff9800' : COLORS.outline}
                  style={styles.fireIcon}
                />
              )}
            </View>
            <Text style={styles.streakDaysLabel}>
              {streakStats.currentStreak === 1 ? 'DAY STREAK' : 'DAYS STREAK'}
            </Text>
            {writtenToday && (
              <View style={styles.writtenBadge}>
                <MaterialIcons name="check" size={10} color={COLORS.primary} />
                <Text style={styles.writtenBadgeText}>LOGGED</Text>
              </View>
            )}
          </View>
          <View style={styles.streakDivider} />
          <View style={styles.streakRight}>
            {quoteObj && (
              <View style={styles.quoteContainer}>
                <Text style={styles.quoteText}>
                  <Text style={styles.quoteSymbol}>“</Text>
                  {quoteObj.text}
                  <Text style={styles.quoteSymbol}>”</Text>
                </Text>
                <View style={styles.authorRow}>
                  <Text style={styles.quoteAuthor}>— {quoteObj.author}</Text>
                </View>
              </View>
            )}
          </View>
        </View>

        {/* Recent Memories */}
        <View style={styles.recentSection}>
          <View style={styles.recentHeader}>
            <Text style={styles.sectionLabel}>RECENT MEMORIES</Text>
            <TouchableOpacity onPress={() => nav.navigate('Tabs', { screen: 'Storyline' })}>
              <Text style={styles.viewArchive}>View Archive</Text>
            </TouchableOpacity>
          </View>

          {recentEntries.length === 0 ? (
            <View style={styles.emptyState}>
              <Text style={styles.emptyTitle}>Your story starts here.</Text>
              <Text style={styles.emptyBody}>
                Capture your thoughts, reflections, and moments.
              </Text>
              <TouchableOpacity
                style={styles.emptyBtn}
                onPress={() => nav.navigate('EntryEditor', { date: today })}
              >
                <Text style={styles.emptyBtnText}>Write your first entry</Text>
              </TouchableOpacity>
            </View>
          ) : (
            recentEntries.map(entry => (
              <MemoryCard
                key={entry.id}
                entry={entry}
                onPress={() => handleEntryPress(entry.date)}
                onTagPress={handleTagPress}
              />
            ))
          )}
        </View>
      </ScrollView>

      {/* FAB */}
      <TouchableOpacity
        style={styles.fab}
        onPress={() => nav.navigate('EntryEditor', { date: today })}
        activeOpacity={0.85}
      >
        <MaterialIcons name="add" size={28} color={COLORS.onPrimary} />
      </TouchableOpacity>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: COLORS.background },

  topBar: {
    height: 56,
    justifyContent: 'center',
    alignItems: 'center',
    borderBottomWidth: 1,
    borderBottomColor: COLORS.outlineVariant + '25',
  },
  appName: { fontSize: 14, fontWeight: '500', color: COLORS.outline, letterSpacing: 8 },

  scroll: { flex: 1 },
  scrollContent: { paddingHorizontal: 20, paddingBottom: 120 },

  // Greeting
  greetingSection: { marginTop: 28, marginBottom: 28 },
  greeting: {
    fontSize: 32,
    fontWeight: '700',
    color: COLORS.primary,
    letterSpacing: -0.5,
    lineHeight: 40,
  },

  // Mood
  moodSection: { marginBottom: 32 },
  sectionLabel: {
    fontSize: 11,
    fontWeight: '500',
    color: COLORS.outline,
    letterSpacing: 2,
    marginBottom: 16,
    textTransform: 'uppercase',
  },
  moodRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  moodNode: {
    width: 44,
    height: 44,
    borderRadius: 22,
    borderWidth: 1.5,
    borderColor: 'transparent',
    justifyContent: 'center',
    alignItems: 'center',
  },
  moodNodeActive: {
    borderColor: COLORS.primary,
    transform: [{ scale: 1.18 }],
    shadowColor: '#fff',
    shadowOpacity: 0.25,
    shadowRadius: 6,
    shadowOffset: { width: 0, height: 0 },
    elevation: 4,
  },

  // Streak card
  streakCard: {
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 20,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    flexDirection: 'row',
    alignItems: 'center',
    padding: 24,
    marginBottom: 36,
    gap: 20,
    shadowColor: '#000',
    shadowOpacity: 0.1,
    shadowRadius: 10,
    shadowOffset: { width: 0, height: 4 },
    elevation: 3,
  },
  streakLeft: { alignItems: 'center', minWidth: 48 },
  streakCountRow: { flexDirection: 'row', alignItems: 'center', gap: 2 },
  fireIcon: { marginTop: -4 },
  streakNum: {
    fontSize: 36,
    fontWeight: '300',
    color: COLORS.primary,
    lineHeight: 40,
    letterSpacing: -1.5,
  },
  streakDaysLabel: {
    fontSize: 10,
    fontWeight: '600',
    color: COLORS.outline,
    letterSpacing: 2,
    marginTop: 4,
    textAlign: 'center',
  },
  writtenBadge: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 3,
    backgroundColor: COLORS.surfaceContainerHigh,
    paddingHorizontal: 6,
    paddingVertical: 2,
    borderRadius: 4,
    marginTop: 6,
  },
  writtenBadgeText: {
    fontSize: 9,
    fontWeight: '700',
    color: COLORS.primary,
    letterSpacing: 1,
  },
  streakDivider: { width: 1, height: 50, backgroundColor: COLORS.outlineVariant + '40' },
  streakRight: { flex: 1, justifyContent: 'center' },
  quoteContainer: { flex: 1 },
  quoteText: {
    fontSize: 15,
    color: COLORS.onSurfaceVariant,
    fontStyle: 'italic',
    lineHeight: 24,
    marginBottom: 8,
  },
  quoteSymbol: {
    fontSize: 24,
    color: COLORS.primary + '90',
    fontStyle: 'italic',
    fontWeight: '700',
  },
  authorRow: {
    flexDirection: 'row',
    justifyContent: 'flex-end',
    alignItems: 'center',
  },
  quoteAuthor: {
    fontSize: 15,
    fontWeight: '600',
    color: COLORS.primary,
    letterSpacing: 0.2,
    textAlign: 'right',
  },

  // Recent memories
  recentSection: { flex: 1 },
  recentHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 16,
  },
  viewArchive: {
    fontSize: 14,
    fontWeight: '500',
    color: COLORS.primary,
  },

  // Memory card
  memCard: {
    backgroundColor: COLORS.surfaceContainerLow,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    marginBottom: 16,
    overflow: 'hidden',
    borderRadius: 20,
  },
  memContent: { padding: 20 },
  memMeta: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    marginBottom: 8,
  },
  metaDot: {
    width: 3,
    height: 3,
    borderRadius: 1.5,
    backgroundColor: COLORS.outlineVariant,
  },
  memDate: {
    fontSize: 13,
    color: COLORS.outline,
    fontFamily: 'monospace',
  },
  memTitle: {
    fontSize: 20,
    fontWeight: '600',
    color: COLORS.primary,
    marginBottom: 6,
    letterSpacing: -0.3,
    lineHeight: 26,
  },
  memBody: {
    fontSize: 15,
    color: COLORS.onSurfaceVariant,
    lineHeight: 22,
    marginBottom: 12,
  },
  tagRow: { flexDirection: 'row', gap: 6, flexWrap: 'wrap' },
  tag: {
    backgroundColor: COLORS.surfaceContainer,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 9999,
  },
  tagText: {
    fontSize: 10,
    fontWeight: '500',
    color: COLORS.outline,
    letterSpacing: 1,
  },

  // Media Stack Header for Memory Card
  mediaStackContainer: {
    width: '100%',
    position: 'relative',
    backgroundColor: '#0d0d0d',
  },
  stackBackdrop1: {
    position: 'absolute',
    bottom: -3,
    left: 8,
    right: 8,
    height: 6,
    backgroundColor: COLORS.surfaceContainerHighest,
    borderBottomLeftRadius: 8,
    borderBottomRightRadius: 8,
    opacity: 0.6,
    zIndex: 1,
  },
  stackBackdrop2: {
    position: 'absolute',
    bottom: -6,
    left: 16,
    right: 16,
    height: 6,
    backgroundColor: COLORS.surfaceContainer,
    borderBottomLeftRadius: 8,
    borderBottomRightRadius: 8,
    opacity: 0.35,
    zIndex: 0,
  },
  mediaViewport: {
    width: '100%',
    height: 200,
    position: 'relative',
    overflow: 'hidden',
    zIndex: 2,
    backgroundColor: '#121212',
  },
  decryptedMediaStyle: {
    width: '100%',
    height: 200,
    marginRight: 0,
    borderRadius: 0,
    backgroundColor: '#141414',
  },
  decryptedMediaImage: {
    width: '100%',
    height: 200,
    borderRadius: 0,
  },
  mediaCountBadge: {
    position: 'absolute',
    top: 10,
    right: 10,
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: 'rgba(15, 15, 15, 0.78)',
    paddingHorizontal: 9,
    paddingVertical: 4,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: 'rgba(255, 255, 255, 0.18)',
    zIndex: 10,
  },
  mediaCountText: {
    fontSize: 11,
    fontWeight: '700',
    color: '#ffffff',
    fontFamily: 'monospace',
    letterSpacing: 0.5,
  },
  arrowButton: {
    position: 'absolute',
    top: '50%',
    marginTop: -18,
    width: 36,
    height: 36,
    borderRadius: 18,
    backgroundColor: 'rgba(15, 15, 15, 0.65)',
    justifyContent: 'center',
    alignItems: 'center',
    borderWidth: 1,
    borderColor: 'rgba(255, 255, 255, 0.22)',
    zIndex: 10,
  },
  arrowLeft: {
    left: 10,
  },
  arrowRight: {
    right: 10,
  },
  paginationDotsRow: {
    position: 'absolute',
    bottom: 8,
    left: 0,
    right: 0,
    flexDirection: 'row',
    justifyContent: 'center',
    alignItems: 'center',
    gap: 4,
    zIndex: 10,
  },
  paginationDot: {
    height: 4,
    borderRadius: 2,
  },
  paginationDotActive: {
    width: 14,
    backgroundColor: '#ffffff',
  },
  paginationDotInactive: {
    width: 4,
    backgroundColor: 'rgba(255, 255, 255, 0.45)',
  },

  // Empty state
  emptyState: { paddingTop: 32, alignItems: 'flex-start' },
  emptyTitle: { fontSize: 18, fontWeight: '500', color: COLORS.primary, marginBottom: 8 },
  emptyBody: {
    fontSize: 14,
    color: COLORS.onSurfaceVariant,
    lineHeight: 20,
    marginBottom: 24,
  },
  emptyBtn: {
    borderWidth: 1,
    borderColor: COLORS.outlineVariant,
    borderRadius: 4,
    paddingHorizontal: 16,
    paddingVertical: 10,
  },
  emptyBtnText: { fontSize: 14, color: COLORS.primary, fontWeight: '500' },

  // FAB
  fab: {
    position: 'absolute',
    bottom: 24,
    right: 20,
    width: 56,
    height: 56,
    borderRadius: 28,
    backgroundColor: COLORS.primary,
    justifyContent: 'center',
    alignItems: 'center',
    shadowColor: '#000',
    shadowOpacity: 0.4,
    shadowRadius: 10,
    shadowOffset: { width: 0, height: 4 },
    elevation: 10,
  },
});
