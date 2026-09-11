// src/presentation/screens/dayView/DayViewScreen.tsx
import React, { useCallback } from 'react';
import {
  View, Text, StyleSheet, ScrollView, TouchableOpacity,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { MainStackParamList } from '@app/navigation/MainNavigator';
import { getJournalRepo, getDailySummaryRepo } from '@di/container';
import { COLORS } from '@presentation/theme/colors';
import { formatDate } from '@shared/utils/dateHelpers';
import type { MoodLevel } from '@domain/entities';
import { useQuery } from '@tanstack/react-query';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import { DecryptedImage } from '@shared/components/DecryptedImage';

const MOOD_LABELS: Record<MoodLevel, string> = { 1:'Awful', 2:'Bad', 3:'Neutral', 4:'Good', 5:'Excellent' };

type Route = RouteProp<MainStackParamList, 'DayView'>;
type Nav   = NativeStackNavigationProp<MainStackParamList>;

export function DayViewScreen() {
  const nav   = useNavigation<Nav>();
  const route = useRoute<Route>();
  const { date } = route.params;

  const { data: entries = [] } = useQuery({
    queryKey: ['dayEntries', date],
    queryFn:  () => getJournalRepo().findByDate(date),
    staleTime: 30_000,
  });

  const { data: summary } = useQuery({
    queryKey: ['daySummary', date],
    queryFn:  () => getDailySummaryRepo().findByDate(date),
    staleTime: 30_000,
  });

  const handleNewEntry = useCallback(() => {
    nav.navigate('EntryEditor', { date });
  }, [nav, date]);

  const handleEditEntry = useCallback((entryId: string) => {
    nav.navigate('EntryEditor', { date, entryId });
  }, [nav, date]);

  return (
    <SafeAreaView style={styles.safe}>
      {/* Header */}
      <View style={styles.header}>
        {/* Clean chevron back button */}
        <TouchableOpacity onPress={() => nav.goBack()} style={styles.backBtn}>
          <MaterialIcons name="chevron-left" size={28} color={COLORS.onSurface} />
        </TouchableOpacity>
        <Text style={styles.dateText}>{formatDate(date)}</Text>
        {/* Spacer to balance header */}
        <View style={styles.headerSpacer} />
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
                {entry.title && <Text style={styles.entryTitle}>{entry.title}</Text>}
                <Text style={styles.entryBody} numberOfLines={5}>{entry.body}</Text>
                
                {entry.media && entry.media.length > 0 && (
                  <ScrollView horizontal style={styles.mediaScroll} showsHorizontalScrollIndicator={false}>
                    {entry.media.map(m => (
                      <View key={m.id} style={styles.mediaWrapper}>
                        <DecryptedImage fileName={m.fileName} mimeType={m.mimeType} style={styles.mediaPreview} />
                      </View>
                    ))}
                  </ScrollView>
                )}

                <Text style={styles.entryMeta}>{entry.wordCount} words · {entry.entryType}</Text>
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
  dateText:       {
    flex: 1,
    textAlign: 'center',
    fontSize: 16,
    fontWeight: '600',
    color: COLORS.onSurface,
    letterSpacing: 0.2,
  },
  headerSpacer:   { width: 40 }, // mirrors backBtn to center the title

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
  
  // Media in DayView
  mediaScroll:      {
    marginTop: 12,
  },
  mediaWrapper:     {
    marginRight: 10,
    borderRadius: 8,
    overflow: 'hidden',
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '40',
  },
  mediaPreview:     {
    width: 80,
    height: 80,
    resizeMode: 'cover',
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
});
