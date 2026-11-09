import React, { useCallback, useState } from 'react';
import {
  View, Text, StyleSheet, ScrollView, TouchableOpacity,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation, useRoute, useFocusEffect, type RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { MainStackParamList } from '@app/navigation/MainNavigator';
import { getJournalRepo, getDailySummaryRepo } from '@di/container';
import { COLORS } from '@presentation/theme/colors';
import { formatDate, todayLocalDate } from '@shared/utils/dateHelpers';
import type { MoodLevel } from '@domain/entities';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import { DecryptedMedia } from '@shared/components/DecryptedMedia';
import { useVault } from '@app/providers/VaultProvider';
import { FONT_CONFIG } from '@shared/components/MarkdownView';

const MOOD_LABELS: Record<MoodLevel, string> = { 1:'Awful', 2:'Bad', 3:'Neutral', 4:'Good', 5:'Excellent' };

type Route = RouteProp<MainStackParamList, 'DayView'>;
type Nav   = NativeStackNavigationProp<MainStackParamList>;

function addDays(isoDate: string, days: number): string {
  const parts = isoDate.split('-');
  const y = Number(parts[0]);
  const m = Number(parts[1]);
  const d = Number(parts[2]);
  const dt = new Date(Date.UTC(y, m - 1, d + days));
  return dt.toISOString().split('T')[0]!;
}

export function DayViewScreen() {
  const nav   = useNavigation<Nav>();
  const route = useRoute<Route>();
  const { diaryFont } = useVault();
  const fontDef = FONT_CONFIG[diaryFont] || FONT_CONFIG.sans;
  const fontStyle = fontDef.fontFamily ? { fontFamily: fontDef.fontFamily } : null;

  const initialDate = route.params.date;
  const [currentDate, setCurrentDate] = useState(initialDate);
  const today = todayLocalDate();
  const queryClient = useQueryClient();

  const canGoNext = currentDate < today;

  const handlePrevDay = useCallback(() => {
    setCurrentDate(d => addDays(d, -1));
  }, []);

  const handleNextDay = useCallback(() => {
    if (canGoNext) {
      setCurrentDate(d => addDays(d, 1));
    }
  }, [canGoNext]);

  const handleJumpToday = useCallback(() => {
    setCurrentDate(today);
  }, [today]);

  const { data: entries = [] } = useQuery({
    queryKey: ['dayEntries', currentDate],
    queryFn:  () => getJournalRepo().findByDate(currentDate),
    staleTime: 10_000,
  });

  const { data: summary } = useQuery({
    queryKey: ['daySummary', currentDate],
    queryFn:  () => getDailySummaryRepo().findByDate(currentDate),
    staleTime: 10_000,
  });

  useFocusEffect(
    useCallback(() => {
      queryClient.invalidateQueries({ queryKey: ['dayEntries', currentDate] });
      queryClient.invalidateQueries({ queryKey: ['daySummary', currentDate] });
    }, [queryClient, currentDate])
  );

  const handleNewEntry = useCallback(() => {
    nav.navigate('EntryEditor', { date: currentDate });
  }, [nav, currentDate]);

  const handleEditEntry = useCallback((entryId: string) => {
    nav.navigate('EntryEditor', { date: currentDate, entryId });
  }, [nav, currentDate]);

  return (
    <SafeAreaView style={styles.safe}>
      {/* Header */}
      <View style={styles.header}>
        <TouchableOpacity onPress={() => nav.goBack()} style={styles.backBtn} activeOpacity={0.7}>
          <MaterialIcons name="chevron-left" size={28} color={COLORS.onSurface} />
        </TouchableOpacity>

        {/* Date Paging */}
        <View style={styles.dateNavRow}>
          <TouchableOpacity
            onPress={handlePrevDay}
            style={styles.navArrowBtn}
            activeOpacity={0.7}
            accessibilityLabel="Previous Day"
          >
            <MaterialIcons name="chevron-left" size={22} color={COLORS.outline} />
          </TouchableOpacity>

          <TouchableOpacity
            onPress={handleJumpToday}
            activeOpacity={currentDate !== today ? 0.7 : 1}
            style={styles.dateTitleContainer}
          >
            <Text style={styles.dateText}>{formatDate(currentDate)}</Text>
            {currentDate === today && (
              <View style={styles.todayPill}>
                <Text style={styles.todayPillText}>TODAY</Text>
              </View>
            )}
          </TouchableOpacity>

          <TouchableOpacity
            onPress={handleNextDay}
            disabled={!canGoNext}
            style={[styles.navArrowBtn, !canGoNext && styles.navArrowDisabled]}
            activeOpacity={0.7}
            accessibilityLabel="Next Day"
          >
            <MaterialIcons
              name="chevron-right"
              size={22}
              color={canGoNext ? COLORS.outline : COLORS.outline + '30'}
            />
          </TouchableOpacity>
        </View>

        {currentDate !== today ? (
          <TouchableOpacity onPress={handleJumpToday} style={styles.jumpTodayBtn} activeOpacity={0.7}>
            <Text style={styles.jumpTodayText}>Today</Text>
          </TouchableOpacity>
        ) : (
          <View style={styles.headerSpacer} />
        )}
      </View>

      {/* Mood badge */}
      {summary?.mood != null && (
        <View style={[styles.moodBadge, { borderLeftColor: summary.color ?? COLORS.primary }]}>
          <View style={[styles.moodDot, { backgroundColor: summary.color ?? COLORS.primary }]} />
          <Text style={styles.moodLabel}>{MOOD_LABELS[summary.mood]}</Text>
          {summary.wordCount > 0 && (
            <Text style={styles.moodWords}>{summary.wordCount} words</Text>
          )}
        </View>
      )}

      <ScrollView contentContainerStyle={styles.scroll}>
        {entries.length === 0 ? (
          <View style={styles.empty}>
            <View style={styles.emptyIconWrap}>
              <MaterialIcons name="edit-note" size={40} color={COLORS.outline} />
            </View>
            <Text style={styles.emptyTitle}>Nothing written yet.</Text>
            <Text style={styles.emptySubtitle}>Capture your thoughts for this day.</Text>
            <TouchableOpacity style={styles.emptyBtn} onPress={handleNewEntry} activeOpacity={0.85}>
              <MaterialIcons name="add" size={18} color={COLORS.onPrimary} />
              <Text style={styles.emptyBtnText}>Write something</Text>
            </TouchableOpacity>
          </View>
        ) : (
          <>
            {entries.map(entry => (
              <TouchableOpacity
                key={entry.id}
                style={styles.entryCard}
                onPress={() => handleEditEntry(entry.id)}
                activeOpacity={0.8}
              >
                {entry.title && <Text style={[styles.entryTitle, fontStyle]}>{entry.title}</Text>}
                <Text style={[styles.entryBody, fontStyle]} numberOfLines={5}>
                  {entry.body.replace(/(?:\s*#[a-zA-Z0-9_-]+)+$/g, '').trim() || entry.body}
                </Text>

                {/* Attached media gallery */}
                {entry.media && entry.media.length > 0 && (
                  <ScrollView
                    horizontal
                    showsHorizontalScrollIndicator={false}
                    style={styles.cardMediaScroll}
                    contentContainerStyle={styles.cardMediaContent}
                  >
                    {entry.media.map(m => (
                      <DecryptedMedia
                        key={m.id}
                        media={m}
                        size={84}
                      />
                    ))}
                  </ScrollView>
                )}

                {(() => {
                  const dbTags = (entry.tags || []).map(t => typeof t === 'string' ? t : t.name).filter(Boolean);
                  const bodyHashtags = (entry.body.match(/(?:^|\s)#([a-zA-Z0-9_\u0080-\uFFFF-]+)/g) || [])
                    .map(h => h.trim().replace(/^#/, ''))
                    .filter(Boolean);
                  const tagMap = new Map<string, string>();
                  for (const t of [...dbTags, ...bodyHashtags]) {
                    const clean = t.replace(/^#+/, '').trim();
                    if (clean && !tagMap.has(clean.toLowerCase())) tagMap.set(clean.toLowerCase(), clean);
                  }
                  const resolvedTags = Array.from(tagMap.values());
                  if (resolvedTags.length === 0) return null;
                  return (
                    <View style={styles.tagRow}>
                      {resolvedTags.map((tagName, i) => (
                        <TouchableOpacity
                          key={i}
                          style={styles.tag}
                          onPress={() => nav.navigate('Tabs', { screen: 'Search', params: { tag: tagName } })}
                          activeOpacity={0.7}
                        >
                          <Text style={styles.tagText}>#{tagName.toLowerCase()}</Text>
                        </TouchableOpacity>
                      ))}
                    </View>
                  );
                })()}
                
                <Text style={styles.entryMeta}>
                  {entry.wordCount} words
                  {entry.media?.length ? ` · 📷 ${entry.media.length}` : ''}
                  {` · ${entry.entryType}`}
                </Text>
              </TouchableOpacity>
            ))}
            {/* Add another entry button at bottom of list */}
            <TouchableOpacity style={styles.addMoreBtn} onPress={handleNewEntry} activeOpacity={0.8}>
              <MaterialIcons name="add" size={18} color={COLORS.primary} />
              <Text style={styles.addMoreText}>Add another entry</Text>
            </TouchableOpacity>
          </>
        )}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe:           { flex: 1, backgroundColor: COLORS.background },

  // Header
  header:         {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 8,
    paddingVertical: 10,
    borderBottomWidth: 1,
    borderBottomColor: COLORS.outlineVariant + '25',
  },
  backBtn:        {
    width: 40,
    height: 40,
    justifyContent: 'center',
    alignItems: 'center',
    borderRadius: 20,
  },
  dateNavRow:     {
    flexDirection: 'row',
    alignItems: 'center',
    flex: 1,
    justifyContent: 'center',
    gap: 2,
  },
  navArrowBtn:    {
    width: 32,
    height: 32,
    justifyContent: 'center',
    alignItems: 'center',
    borderRadius: 16,
  },
  navArrowDisabled: {
    opacity: 0.3,
  },
  dateTitleContainer: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingHorizontal: 4,
  },
  dateText:       {
    fontSize: 16,
    fontWeight: '600',
    color: COLORS.onSurface,
    letterSpacing: 0.2,
  },
  todayPill:      {
    backgroundColor: COLORS.surfaceContainerHigh,
    paddingHorizontal: 5,
    paddingVertical: 1.5,
    borderRadius: 3,
  },
  todayPillText:  {
    fontSize: 8,
    fontWeight: '700',
    color: COLORS.primary,
    letterSpacing: 0.5,
  },
  jumpTodayBtn:   {
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 6,
    backgroundColor: COLORS.surfaceContainerLow,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
  },
  jumpTodayText:  {
    fontSize: 12,
    color: COLORS.primary,
    fontWeight: '500',
  },
  headerSpacer:   { width: 40 },

  // Mood badge
  moodBadge:      {
    flexDirection: 'row',
    alignItems: 'center',
    marginHorizontal: 20,
    marginTop: 16,
    marginBottom: 4,
    paddingHorizontal: 14,
    paddingVertical: 10,
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    borderLeftWidth: 3,
    gap: 10,
  },
  moodDot:        { width: 10, height: 10, borderRadius: 5 },
  moodLabel:      { fontSize: 14, fontWeight: '600', color: COLORS.onSurface, flex: 1 },
  moodWords:      { fontSize: 13, color: COLORS.outline, fontFamily: 'monospace' },

  scroll:         { padding: 20, paddingBottom: 60 },

  // Entry cards
  entryCard:      {
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 20,
    padding: 18,
    marginBottom: 14,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
  },
  entryTitle:     {
    fontSize: 18,
    fontWeight: '600',
    color: COLORS.primary,
    marginBottom: 8,
    letterSpacing: -0.3,
  },
  entryBody:      { fontSize: 15, color: COLORS.onSurfaceVariant, lineHeight: 22 },
  entryMeta:      {
    marginTop: 12,
    fontSize: 12,
    color: COLORS.outline,
    fontWeight: '500',
    letterSpacing: 0.5,
    fontFamily: 'monospace',
  },
  
  // Add more button
  addMoreBtn:     {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    paddingVertical: 12,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '40',
    borderRadius: 8,
    borderStyle: 'dashed',
    marginTop: 4,
  },
  addMoreText:    { fontSize: 14, color: COLORS.primary, fontWeight: '500' },

  // Empty state
  empty:          { alignItems: 'center', paddingTop: 72 },
  emptyIconWrap:  {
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
  emptyTitle:     {
    fontSize: 18,
    fontWeight: '600',
    color: COLORS.onSurface,
    marginBottom: 6,
  },
  emptySubtitle:  {
    fontSize: 14,
    color: COLORS.outline,
    marginBottom: 32,
    textAlign: 'center',
    paddingHorizontal: 24,
  },
  emptyBtn:       {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: COLORS.primary,
    borderRadius: 8,
    paddingHorizontal: 24,
    paddingVertical: 12,
  },
  emptyBtnText:   {
    color: COLORS.onPrimary,
    fontSize: 15,
    fontWeight: '600',
  },
  tagRow:         { flexDirection: 'row', gap: 6, flexWrap: 'wrap', marginTop: 10 },
  tag:            {
    backgroundColor: COLORS.surfaceContainer,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 9999,
  },
  tagText:        {
    fontSize: 10,
    fontWeight: '500',
    color: COLORS.secondary,
    letterSpacing: 0.5,
  },
  cardMediaScroll:{
    marginTop: 10,
    marginBottom: 4,
  },
  cardMediaContent:{
    paddingVertical: 2,
  },
});
