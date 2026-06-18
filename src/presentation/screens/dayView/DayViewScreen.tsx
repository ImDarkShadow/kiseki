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

const MOOD_EMOJI: Record<MoodLevel, string> = { 1:'😞',2:'😟',3:'😐',4:'😊',5:'😄' };

type Route = RouteProp<MainStackParamList, 'DayView'>;
type Nav   = NativeStackNavigationProp<MainStackParamList>;

export function DayViewScreen() {
  const nav   = useNavigation<Nav>();
  const route = useRoute<Route>();
  const { date } = route.params;

  const { data: entries = [] } = useQuery({
    queryKey: ['dayEntries', date],
    queryFn:  () => getJournalRepo().findByDate(date),
    staleTime: 15_000,
  });

  const { data: summary } = useQuery({
    queryKey: ['daySummary', date],
    queryFn:  () => getDailySummaryRepo().findByDate(date),
    staleTime: 15_000,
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
        <TouchableOpacity onPress={() => nav.goBack()} style={styles.backBtn}>
          <Text style={styles.backArrow}>←</Text>
        </TouchableOpacity>
        <Text style={styles.dateText}>{formatDate(date)}</Text>
        <TouchableOpacity onPress={handleNewEntry} style={styles.addBtn}>
          <Text style={styles.addIcon}>+</Text>
        </TouchableOpacity>
      </View>

      {/* Mood badge */}
      {summary?.mood != null && (
        <View style={[styles.moodBadge, { backgroundColor: summary.color ?? COLORS.surfaceElevated }]}>
          <Text style={styles.moodEmoji}>{MOOD_EMOJI[summary.mood]}</Text>
          <Text style={styles.moodText}>
            {summary.wordCount > 0 ? `${summary.wordCount} words` : 'No entries yet'}
          </Text>
        </View>
      )}

      <ScrollView contentContainerStyle={styles.scroll}>
        {entries.length === 0 ? (
          <View style={styles.empty}>
            <Text style={styles.emptyIcon}>📖</Text>
            <Text style={styles.emptyText}>No entries for this day.</Text>
            <TouchableOpacity style={styles.emptyBtn} onPress={handleNewEntry}>
              <Text style={styles.emptyBtnText}>Write something</Text>
            </TouchableOpacity>
          </View>
        ) : (
          entries.map(entry => (
            <TouchableOpacity
              key={entry.id}
              style={styles.entryCard}
              onPress={() => handleEditEntry(entry.id)}
              activeOpacity={0.8}
            >
              {entry.title && <Text style={styles.entryTitle}>{entry.title}</Text>}
              <Text style={styles.entryBody} numberOfLines={5}>{entry.body}</Text>
              <Text style={styles.entryMeta}>{entry.wordCount} words · {entry.entryType}</Text>
            </TouchableOpacity>
          ))
        )}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe:        { flex: 1, backgroundColor: COLORS.background },
  header:      { flexDirection: 'row', alignItems: 'center', paddingHorizontal: 20, paddingVertical: 14, borderBottomWidth: 1, borderBottomColor: COLORS.border },
  backBtn:     { padding: 4 },
  backArrow:   { fontSize: 24, color: COLORS.accent, fontWeight: '700' },
  dateText:    { flex: 1, textAlign: 'center', fontSize: 17, fontWeight: '700', color: COLORS.textPrimary },
  addBtn:      { width: 36, height: 36, borderRadius: 18, backgroundColor: COLORS.accent, justifyContent: 'center', alignItems: 'center' },
  addIcon:     { fontSize: 22, color: '#fff', lineHeight: 26 },
  moodBadge:   { flexDirection: 'row', alignItems: 'center', marginHorizontal: 20, marginVertical: 12, padding: 12, borderRadius: 12, gap: 8 },
  moodEmoji:   { fontSize: 24 },
  moodText:    { fontSize: 14, color: COLORS.textPrimary, fontWeight: '600' },
  scroll:      { padding: 20, paddingBottom: 40 },
  entryCard:   { backgroundColor: COLORS.surface, borderRadius: 14, padding: 18, marginBottom: 14, borderWidth: 1, borderColor: COLORS.border },
  entryTitle:  { fontSize: 18, fontWeight: '700', color: COLORS.textPrimary, marginBottom: 8 },
  entryBody:   { fontSize: 15, color: COLORS.textSecondary, lineHeight: 22 },
  entryMeta:   { marginTop: 10, fontSize: 12, color: COLORS.textMuted, fontWeight: '600' },
  empty:       { alignItems: 'center', paddingTop: 60 },
  emptyIcon:   { fontSize: 48, marginBottom: 12 },
  emptyText:   { fontSize: 16, color: COLORS.textSecondary, marginBottom: 24 },
  emptyBtn:    { backgroundColor: COLORS.accent, borderRadius: 12, paddingHorizontal: 24, paddingVertical: 12 },
  emptyBtnText:{ color: '#fff', fontSize: 15, fontWeight: '700' },
});
