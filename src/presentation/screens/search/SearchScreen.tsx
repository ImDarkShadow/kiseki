// src/presentation/screens/search/SearchScreen.tsx
import React, { useState, useCallback, useEffect } from 'react';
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
import RNFS from 'react-native-fs';
import { DecryptedImage } from '@shared/components/DecryptedImage';

type Nav = NativeStackNavigationProp<MainStackParamList>;

export function SearchScreen() {
  const nav   = useNavigation<Nav>();
  const [query, setQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [recent, setRecent] = useState<string[]>([]);

  // 300ms debounce to prevent firing FTS5 queries on every single keystroke
  useEffect(() => {
    const handler = setTimeout(() => {
      setDebouncedQuery(query);
    }, 300);
    return () => clearTimeout(handler);
  }, [query]);

  const saveRecent = useCallback((term: string) => {
    if (term.trim().length < 2) return;
    setRecent(prev => {
      return [term.trim(), ...prev.filter(t => t !== term.trim())].slice(0, 8);
    });
  }, []);

  const { data: results = [], isFetching } = useQuery({
    queryKey: ['search', debouncedQuery],
    queryFn: () =>
      debouncedQuery.trim().length >= 2
        ? getJournalRepo().search({ text: debouncedQuery.trim(), limit: 30 })
        : Promise.resolve([]),
    staleTime: 10_000,
  });

  useEffect(() => {
    if (debouncedQuery.trim().length >= 2 && results.length > 0 && !isFetching) {
      const timer = setTimeout(() => {
        saveRecent(debouncedQuery);
      }, 1000);
      return () => clearTimeout(timer);
    }
    return undefined;
  }, [debouncedQuery, results.length, isFetching, saveRecent]);

  const handleResultPress = useCallback((date: string) => {
    saveRecent(query);
    nav.navigate('DayView', { date });
  }, [nav, query, saveRecent]);

  const handleClear = useCallback(() => {
    if (results.length > 0) {
      saveRecent(query);
    }
    setQuery('');
  }, [results.length, query, saveRecent]);

  const renderItem = useCallback(({ item }: { item: SearchResult }) => {
    const firstMedia = item.entry.media && item.entry.media.length > 0 ? item.entry.media[0] : null;
    return (
      <TouchableOpacity
        style={styles.card}
        onPress={() => handleResultPress(item.entry.date)}
        activeOpacity={0.8}
      >
        <View style={{ flex: 1 }}>
          <View style={styles.cardMeta}>
            <MaterialIcons name="history" size={14} color={COLORS.outline} style={{ marginRight: 6 }} />
            <Text style={styles.cardDate}>{formatDate(item.entry.date)}</Text>
          </View>
          {item.entry.title && <Text style={styles.cardTitle}>{item.entry.title}</Text>}
          <Text style={styles.cardSnippet}>
            {item.snippet.replace(/<[^>]+>/g, '')}
          </Text>
        </View>
        {firstMedia && (
          <View style={styles.cardImageWrap}>
            <DecryptedImage 
              fileName={firstMedia.fileName} 
              mimeType={firstMedia.mimeType} 
              style={styles.cardImage} 
            />
          </View>
        )}
      </TouchableOpacity>
    );
  }, [handleResultPress]);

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
            onSubmitEditing={() => saveRecent(query)}
          />
          {query.length > 0 && (
            <TouchableOpacity onPress={handleClear} style={styles.clearBtn}>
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

          {/* Recent section */}
          {recent.length > 0 && (
            <View style={styles.recentCard}>
              <View style={styles.recentHeader}>
                <MaterialIcons name="history" size={16} color={COLORS.outline} />
                <Text style={styles.recentLabel}>RECENT</Text>
              </View>
              <View style={styles.recentChipRow}>
                {recent.map(term => (
                  <TouchableOpacity
                    key={term}
                    style={styles.recentChip}
                    onPress={() => { setQuery(term); saveRecent(term); }}
                  >
                    <Text style={styles.recentChipText}>{term}</Text>
                  </TouchableOpacity>
                ))}
              </View>
            </View>
          )}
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
  recentChipRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 8,
  },
  recentChip: {
    backgroundColor: COLORS.surfaceContainerHigh,
    borderRadius: 16,
    paddingHorizontal: 12,
    paddingVertical: 6,
  },
  recentChipText: {
    fontSize: 14,
    color: COLORS.onSurface,
  },

  // Results
  list:         { paddingHorizontal: 20, paddingBottom: 40 },
  card:         {
    flexDirection: 'row',
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 4,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    padding: 16,
    marginBottom: 10,
    alignItems: 'center',
  },
  cardMeta:     { flexDirection: 'row', alignItems: 'center', marginBottom: 6 },
  cardDate:     { fontSize: 12, color: COLORS.outline, fontFamily: 'monospace' },
  cardTitle:    { fontSize: 16, fontWeight: '600', color: COLORS.primary, marginBottom: 4 },
  cardSnippet:  { fontSize: 14, color: COLORS.onSurfaceVariant, lineHeight: 20 },
  cardImageWrap:{
    width: 60,
    height: 60,
    borderRadius: 4,
    overflow: 'hidden',
    marginLeft: 12,
  },
  cardImage:    { width: '100%', height: '100%', resizeMode: 'cover' },
  empty:        { alignItems: 'center', paddingTop: 40 },
  emptyText:    { fontSize: 15, color: COLORS.onSurfaceVariant },
});
