// src/presentation/screens/home/HomeScreen.tsx
import React, { useState, useCallback, useEffect } from 'react';
import {
  View, Text, StyleSheet, TouchableOpacity, ScrollView,
  Image, Animated,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation, useFocusEffect } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { MainStackParamList } from '@app/navigation/MainNavigator';
import { getJournalRepo, getDailySummaryRepo, getSetMoodUseCase, getMoodRepo } from '@di/container';
import { COLORS } from '@presentation/theme/colors';
import { todayLocalDate, formatDate } from '@shared/utils/dateHelpers';
import type { JournalEntry } from '@domain/entities';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import { DecryptedImage } from '@shared/components/DecryptedImage';
import quotes from '@shared/assets/quotes.json'; // adjust path if needed, we'll see if this works, if not we'll use root path. Wait, quotes.json is in the project root. Let's use relative path.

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

// Memory card for entries with optional image
function MemoryCard({
  entry,
  onPress,
}: { entry: JournalEntry; onPress: () => void }) {
  const hasImage = entry.media && entry.media.length > 0;
  const firstMedia = hasImage ? entry.media![0] : null;
  const tags: string[] = (entry as any).tags ?? [];
  const timeStr = formatEntryTime((entry as any).createdAt);

  return (
    <TouchableOpacity style={styles.memCard} onPress={onPress} activeOpacity={0.8}>
      {hasImage && firstMedia && (
        <DecryptedImage
          fileName={firstMedia.fileName}
          mimeType={firstMedia.mimeType}
          style={styles.memImage}
          resizeMode="cover"
        />
      )}
      <View style={styles.memContent}>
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
          <Text style={styles.memTitle}>{entry.title}</Text>
        ) : null}
        {/* Preview */}
        <Text style={styles.memBody} numberOfLines={2}>{entry.body}</Text>
        {/* Tags */}
        {tags.length > 0 && (
          <View style={styles.tagRow}>
            {tags.map((t, i) => (
              <View key={i} style={styles.tag}>
                <Text style={styles.tagText}>{t.toUpperCase()}</Text>
              </View>
            ))}
          </View>
        )}
      </View>
    </TouchableOpacity>
  );
}

export function HomeScreen() {
  const nav = useNavigation<Nav>();
  const today = todayLocalDate();
  const queryClient = useQueryClient();
  const [selectedMood, setSelectedMood] = useState<number | null>(null);

  // Load today's saved mood from DB on mount
  useEffect(() => {
    getMoodRepo().findByDate(today).then(m => {
      if (m) setSelectedMood(m.mood - 1); // mood is 1-5, index is 0-4
    });
  }, [today]);

  useFocusEffect(
    useCallback(() => {
      queryClient.invalidateQueries({ queryKey: ['homeRecent'] });
      queryClient.invalidateQueries({ queryKey: ['homeTotalDays'] });
    }, [queryClient])
  );

  // Recent entries (latest 5)
  const { data: recentEntries = [] } = useQuery<JournalEntry[]>({
    queryKey: ['homeRecent'],
    queryFn: () => getJournalRepo().findPage(null, 5),
    staleTime: 0,
    retry: false,
  });

  // Total days with entries
  const { data: totalDays = 0 } = useQuery<number>({
    queryKey: ['homeTotalDays'],
    queryFn: async () => {
      const repo = getDailySummaryRepo();
      return repo.countTotalDays();
    },
    staleTime: 60_000,
    retry: false,
  });

  // Random quote for 2+ days (changes daily)
  const quoteObj = React.useMemo(() => {
    const allQuotes = require('@shared/assets/quotes.json');
    let hash = 0;
    for (let i = 0; i < today.length; i++) {
      hash = today.charCodeAt(i) + ((hash << 5) - hash);
    }
    const index = Math.abs(hash) % allQuotes.length;
    return allQuotes[index];
  }, [today]);

  const handleMoodSelect = useCallback(async (idx: number) => {
    // 1 = awful, 2 = bad, 3 = neutral, 4 = good, 5 = excellent
    const moodLevel = (idx + 1) as 1 | 2 | 3 | 4 | 5;
    setSelectedMood(idx);
    try {
      await getSetMoodUseCase().execute({ date: today, mood: moodLevel });
      // Refresh totalDays and pixel data after saving mood
      queryClient.invalidateQueries({ queryKey: ['homeTotalDays'] });
      queryClient.invalidateQueries({ queryKey: ['yearPixels'] });
    } catch (e) {
      console.error('Failed to save mood:', e);
    }
  }, [today, queryClient]);

  const todayStr = formatFullDate(today);
  const greeting = getTodayGreeting();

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
            {MOOD_COLORS.map((color, i) => (
              <TouchableOpacity
                key={i}
                style={[
                  styles.moodNode,
                  { backgroundColor: color },
                  selectedMood === i && styles.moodNodeActive,
                ]}
                onPress={() => handleMoodSelect(i)}
                accessibilityLabel={MOOD_LABELS[i]}
                activeOpacity={0.8}
              />
            ))}
          </View>
        </View>

        {/* Streak card */}
        <View style={styles.streakCard}>
          <View style={styles.streakLeft}>
            <Text style={styles.streakNum}>{totalDays > 0 ? totalDays : '—'}</Text>
            <Text style={styles.streakDaysLabel}>DAYS</Text>
          </View>
          <View style={styles.streakDivider} />
          <View style={styles.streakRight}>
            {totalDays > 1 ? (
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
            ) : (
              <View style={styles.quoteContainer}>
                <Text style={[styles.quoteText, { fontStyle: 'normal', color: COLORS.onSurfaceVariant }]}>
                  {totalDays === 1
                    ? "You've taken the first step. Keep capturing your memories."
                    : "Write your first entry to start your journey."}
                </Text>
              </View>
            )}
          </View>
        </View>

        {/* Recent Memories */}
        <View style={styles.recentSection}>
          <View style={styles.recentHeader}>
            <Text style={styles.sectionLabel}>RECENT MEMORIES</Text>
            <TouchableOpacity onPress={() => nav.navigate('Tabs', { screen: 'Storyline' } as any)}>
              <Text style={styles.viewArchive}>View Archive</Text>
            </TouchableOpacity>
          </View>

          {recentEntries.length === 0 ? (
            <View style={styles.emptyState}>
              <Text style={styles.emptyTitle}>Your story starts here.</Text>
              <Text style={styles.emptyBody}>
                Write your first memory. Every entry is encrypted and private.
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
                onPress={() => nav.navigate('DayView', { date: entry.date })}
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
    letterSpacing: 3,
    marginTop: 4,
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
  memImage: {
    width: '100%',
    height: 180,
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
