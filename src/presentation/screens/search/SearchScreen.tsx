// src/presentation/screens/search/SearchScreen.tsx
import React, { useState, useCallback } from 'react';
import {
  View, Text, TextInput, StyleSheet, TouchableOpacity, FlatList,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { MainStackParamList } from '@app/navigation/MainNavigator';
import { getJournalRepo } from '@di/container';
import type { SearchResult } from '@domain/entities';
import { COLORS } from '@presentation/theme/colors';
import { formatDate } from '@shared/utils/dateHelpers';
import { useQuery } from '@tanstack/react-query';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';

type Nav = NativeStackNavigationProp<MainStackParamList>;

export function SearchScreen() {
  const nav   = useNavigation<Nav>();
  const [query, setQuery] = useState('');

  const { data: results = [], isFetching } = useQuery({
    queryKey: ['search', query],
    queryFn: () =>
      query.trim().length >= 2
        ? getJournalRepo().search({ text: query.trim(), limit: 30 })
        : Promise.resolve([]),
    staleTime: 5_000,
    placeholderData: [],
  });

  const renderItem = useCallback(({ item }: { item: SearchResult }) => (
    <TouchableOpacity
      style={styles.card}
      onPress={() => nav.navigate('DayView', { date: item.entry.date })}
      activeOpacity={0.8}
    >
      <View style={styles.cardMeta}>
        <MaterialIcons name="history" size={14} color={COLORS.outline} style={{ marginRight: 6 }} />
        <Text style={styles.cardDate}>{formatDate(item.entry.date)}</Text>
      </View>
      {item.entry.title && <Text style={styles.cardTitle}>{item.entry.title}</Text>}
      <Text style={styles.cardSnippet}>
        {item.snippet.replace(/<[^>]+>/g, '')}
      </Text>
    </TouchableOpacity>
  ), [nav]);

  const showHint = query.trim().length < 2;

  return (
    <SafeAreaView style={styles.safe}>
      {/* Header */}
      <View style={styles.topBar}>
        <Text style={styles.appName}>KISEKI</Text>
      </View>

      {/* Search bar */}
      <View style={styles.searchBarWrap}>
        <View style={styles.searchBar}>
          <MaterialIcons name="search" size={18} color={COLORS.outline} style={styles.searchIcon} />
          <TextInput
            style={styles.searchInput}
            placeholder="Search your journal..."
            placeholderTextColor={COLORS.outline + '80'}
            value={query}
            onChangeText={setQuery}
            autoCapitalize="none"
            autoCorrect={false}
            returnKeyType="search"
          />
          {query.length > 0 && (
            <TouchableOpacity onPress={() => setQuery('')} style={styles.clearBtn}>
              <MaterialIcons name="close" size={16} color={COLORS.outline} />
            </TouchableOpacity>
          )}
        </View>
      </View>

      {/* Hint or results */}
      {showHint ? (
        <View style={styles.hintArea}>
          <Text style={styles.hintMain}>Type at least 2 characters to search.</Text>
          <Text style={styles.hintSub}>
            Supports English, বাংলা, हिन्दी and mixed text.
          </Text>
          <View style={styles.hintCodeRow}>
            <View style={styles.hintCode}>
              <Text style={styles.hintCodeText}>term*</Text>
            </View>
            <Text style={styles.hintSub}> for prefix search.</Text>
          </View>

          {/* Recent section (placeholder) */}
          <View style={styles.recentCard}>
            <View style={styles.recentHeader}>
              <MaterialIcons name="history" size={16} color={COLORS.outline} />
              <Text style={styles.recentLabel}>RECENT</Text>
            </View>
          </View>
        </View>
      ) : (
        <FlatList
          data={results}
          keyExtractor={r => r.entry.id}
          renderItem={renderItem}
          contentContainerStyle={styles.list}
          ListEmptyComponent={
            !isFetching ? (
              <View style={styles.empty}>
                <Text style={styles.emptyText}>No results for "{query}"</Text>
              </View>
            ) : null
          }
        />
      )}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe:         { flex: 1, backgroundColor: COLORS.background },

  topBar:       {
    height: 56,
    justifyContent: 'center',
    alignItems: 'center',
    borderBottomWidth: 1,
    borderBottomColor: COLORS.outlineVariant + '25',
  },
  appName:      { fontSize: 14, fontWeight: '500', color: COLORS.outline, letterSpacing: 8 },

  searchBarWrap:{ paddingHorizontal: 20, paddingVertical: 12 },
  searchBar:    {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
    paddingHorizontal: 12,
    height: 48,
  },
  searchIcon:   { marginRight: 8 },
  searchInput:  { flex: 1, height: '100%', color: COLORS.onSurface, fontSize: 15 },
  clearBtn:     { padding: 6 },

  hintArea:     { flex: 1, paddingHorizontal: 20, paddingTop: 32 },
  hintMain:     {
    fontSize: 18,
    fontWeight: '500',
    color: COLORS.onSurface,
    marginBottom: 8,
    lineHeight: 26,
  },
  hintSub:      {
    fontSize: 14,
    color: COLORS.onSurfaceVariant,
    lineHeight: 20,
  },
  hintCodeRow:  { flexDirection: 'row', alignItems: 'center', marginTop: 4 },
  hintCode:     {
    backgroundColor: COLORS.surfaceContainerHigh,
    borderRadius: 4,
    paddingHorizontal: 8,
    paddingVertical: 2,
    marginRight: 4,
  },
  hintCodeText: {
    fontFamily: 'monospace',
    fontSize: 13,
    color: COLORS.onSurface,
  },

  // Recent section
  recentCard:   {
    marginTop: 32,
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    padding: 16,
  },
  recentHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    marginBottom: 12,
  },
  recentLabel:  {
    fontSize: 11,
    fontWeight: '500',
    color: COLORS.outline,
    letterSpacing: 2,
  },

  // Results
  list:         { paddingHorizontal: 20, paddingBottom: 40 },
  card:         {
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 4,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    padding: 16,
    marginBottom: 10,
  },
  cardMeta:     { flexDirection: 'row', alignItems: 'center', marginBottom: 6 },
  cardDate:     { fontSize: 12, color: COLORS.outline, fontFamily: 'monospace' },
  cardTitle:    { fontSize: 16, fontWeight: '600', color: COLORS.primary, marginBottom: 4 },
  cardSnippet:  { fontSize: 14, color: COLORS.onSurfaceVariant, lineHeight: 20 },
  empty:        { alignItems: 'center', paddingTop: 40 },
  emptyText:    { fontSize: 15, color: COLORS.onSurfaceVariant },
});
