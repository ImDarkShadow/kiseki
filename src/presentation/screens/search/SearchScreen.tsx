// src/presentation/screens/search/SearchScreen.tsx
import React, { useState, useCallback, useEffect, useMemo } from 'react';
import {
  View, Text, TextInput, StyleSheet, TouchableOpacity, FlatList,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { MainStackParamList, MainTabParamList } from '@app/navigation/MainNavigator';
import { getJournalRepo } from '@di/container';
import type { SearchResult } from '@domain/entities';
import { COLORS } from '@presentation/theme/colors';
import { formatDate } from '@shared/utils/dateHelpers';
import { useQuery } from '@tanstack/react-query';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';

type Nav = NativeStackNavigationProp<MainStackParamList>;
type SearchRouteProp = RouteProp<MainTabParamList, 'Search'>;

export function SearchScreen() {
  const nav   = useNavigation<Nav>();
  const route = useRoute<SearchRouteProp>();

  const [query, setQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [recent, setRecent] = useState<string[]>([]);
  const [activeTag, setActiveTag] = useState<string | null>(null);

  // Sync if navigated here with a tag param
  useEffect(() => {
    if (route.params?.tag) {
      setActiveTag(route.params.tag.toLowerCase());
      setQuery('');
    }
  }, [route.params?.tag]);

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

  // Fetch all active tags in the vault
  const { data: allTags = [] } = useQuery<string[]>({
    queryKey: ['searchAllTags'],
    queryFn: () => getJournalRepo().getAllTags(),
    staleTime: 10_000,
  });

  // Query by text (FTS5)
  const { data: textResults = [], isFetching: isFetchingText } = useQuery<SearchResult[]>({
    queryKey: ['search', debouncedQuery],
    queryFn: () =>
      debouncedQuery.trim().length >= 2
        ? getJournalRepo().search({ text: debouncedQuery.trim(), limit: 40 })
        : Promise.resolve([]),
    enabled: !activeTag && debouncedQuery.trim().length >= 2,
    staleTime: 10_000,
  });

  // Query by tag
  const { data: tagEntries = [], isFetching: isFetchingTag } = useQuery({
    queryKey: ['searchByTag', activeTag],
    queryFn: () => activeTag ? getJournalRepo().findByTag(activeTag) : Promise.resolve([]),
    enabled: !!activeTag,
    staleTime: 10_000,
  });

  useEffect(() => {
    if (!activeTag && debouncedQuery.trim().length >= 2 && textResults.length > 0 && !isFetchingText) {
      const timer = setTimeout(() => {
        saveRecent(debouncedQuery);
      }, 1000);
      return () => clearTimeout(timer);
    }
    return undefined;
  }, [activeTag, debouncedQuery, textResults.length, isFetchingText, saveRecent]);

  const handleResultPress = useCallback((date: string) => {
    if (query) saveRecent(query);
    nav.navigate('DayView', { date });
  }, [nav, query, saveRecent]);

  const handleClear = useCallback(() => {
    if (query && textResults.length > 0) {
      saveRecent(query);
    }
    setQuery('');
    setActiveTag(null);
  }, [textResults.length, query, saveRecent]);

  const handleSelectTag = useCallback((tag: string) => {
    setActiveTag(tag.toLowerCase());
    setQuery('');
  }, []);

  const handleQueryChange = useCallback((text: string) => {
    if (activeTag) setActiveTag(null);
    setQuery(text);
  }, [activeTag]);

  // Unified items list
  const displayResults = useMemo<SearchResult[]>(() => {
    if (activeTag) {
      return tagEntries.map(e => ({
        entry: e,
        snippet: e.body.replace(/(?:\s*#[a-zA-Z0-9_-]+)+$/g, '').trim() || e.body,
        rank: 0,
      }));
    }
    return textResults;
  }, [activeTag, tagEntries, textResults]);

  const isFetching = activeTag ? isFetchingTag : isFetchingText;
  const showHint = !activeTag && query.trim().length < 2;

  const renderItem = useCallback(({ item }: { item: SearchResult }) => {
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
          {item.entry.title ? <Text style={styles.cardTitle}>{item.entry.title}</Text> : null}
          <Text style={styles.cardSnippet} numberOfLines={3}>
            {item.snippet.replace(/<[^>]+>/g, '')}
          </Text>
        </View>
      </TouchableOpacity>
    );
  }, [handleResultPress]);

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
          {activeTag ? (
            <View style={styles.activeTagBadge}>
              <Text style={styles.activeTagBadgeText}>#{activeTag}</Text>
            </View>
          ) : null}
          <TextInput
            style={styles.searchInput}
            placeholder={activeTag ? '' : 'Search your journal...'}
            placeholderTextColor={COLORS.outline + '80'}
            value={query}
            onChangeText={handleQueryChange}
            autoCapitalize="none"
            autoCorrect={false}
            returnKeyType="search"
            onSubmitEditing={() => saveRecent(query)}
          />
          {(query.length > 0 || activeTag !== null) && (
            <TouchableOpacity onPress={handleClear} style={styles.clearBtn} activeOpacity={0.7}>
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

          {/* Tags in Vault */}
          {allTags.length > 0 && (
            <View style={styles.sectionCard}>
              <View style={styles.sectionCardHeader}>
                <MaterialIcons name="label-outline" size={16} color={COLORS.outline} />
                <Text style={styles.sectionCardLabel}>TAGS IN VAULT</Text>
              </View>
              <View style={styles.chipRow}>
                {allTags.map(tag => (
                  <TouchableOpacity
                    key={tag}
                    style={styles.tagChip}
                    onPress={() => handleSelectTag(tag)}
                    activeOpacity={0.7}
                  >
                    <Text style={styles.tagChipText}>#{tag}</Text>
                  </TouchableOpacity>
                ))}
              </View>
            </View>
          )}

          {/* Recent searches */}
          {recent.length > 0 && (
            <View style={styles.sectionCard}>
              <View style={styles.sectionCardHeader}>
                <MaterialIcons name="history" size={16} color={COLORS.outline} />
                <Text style={styles.sectionCardLabel}>RECENT SEARCHES</Text>
              </View>
              <View style={styles.chipRow}>
                {recent.map(term => (
                  <TouchableOpacity
                    key={term}
                    style={styles.recentChip}
                    onPress={() => { setQuery(term); saveRecent(term); }}
                    activeOpacity={0.7}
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
          data={displayResults}
          keyExtractor={r => r.entry.id}
          renderItem={renderItem}
          contentContainerStyle={styles.list}
          initialNumToRender={10}
          maxToRenderPerBatch={10}
          windowSize={5}
          removeClippedSubviews={true}
          ListEmptyComponent={
            !isFetching ? (
              <View style={styles.empty}>
                <Text style={styles.emptyText}>
                  {activeTag ? `No memories found with #${activeTag}` : `No results for "${query}"`}
                </Text>
              </View>
            ) : null
          }
        />
      )}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe:          { flex: 1, backgroundColor: COLORS.background },

  topBar:        {
    height: 56,
    justifyContent: 'center',
    alignItems: 'center',
    borderBottomWidth: 1,
    borderBottomColor: COLORS.outlineVariant + '25',
  },
  appName:       { fontSize: 14, fontWeight: '500', color: COLORS.outline, letterSpacing: 8 },

  searchBarWrap: { paddingHorizontal: 20, paddingVertical: 12 },
  searchBar:     {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
    paddingHorizontal: 12,
    height: 48,
  },
  searchIcon:    { marginRight: 8 },
  searchInput:   { flex: 1, height: '100%', color: COLORS.onSurface, fontSize: 15 },
  clearBtn:      { padding: 6 },

  activeTagBadge: {
    backgroundColor: COLORS.surfaceContainerHigh,
    borderRadius: 6,
    paddingHorizontal: 8,
    paddingVertical: 3,
    marginRight: 6,
    borderWidth: 1,
    borderColor: COLORS.primary + '40',
  },
  activeTagBadgeText: {
    fontSize: 13,
    fontWeight: '600',
    color: COLORS.primary,
  },

  hintArea:      { flex: 1, paddingHorizontal: 20, paddingTop: 28 },
  hintMain:      {
    fontSize: 18,
    fontWeight: '500',
    color: COLORS.onSurface,
    marginBottom: 8,
    lineHeight: 26,
  },
  hintSub:       {
    fontSize: 14,
    color: COLORS.onSurfaceVariant,
    lineHeight: 20,
  },
  hintCodeRow:   { flexDirection: 'row', alignItems: 'center', marginTop: 4 },
  hintCode:      {
    backgroundColor: COLORS.surfaceContainerHigh,
    borderRadius: 4,
    paddingHorizontal: 8,
    paddingVertical: 2,
    marginRight: 4,
  },
  hintCodeText:  {
    fontFamily: 'monospace',
    fontSize: 13,
    color: COLORS.onSurface,
  },

  // Sections
  sectionCard:   {
    marginTop: 24,
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    padding: 16,
  },
  sectionCardHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    marginBottom: 12,
  },
  sectionCardLabel:  {
    fontSize: 11,
    fontWeight: '600',
    color: COLORS.outline,
    letterSpacing: 2,
  },
  chipRow:       {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 8,
  },
  tagChip:       {
    backgroundColor: COLORS.surfaceContainerHigh,
    borderRadius: 16,
    paddingHorizontal: 12,
    paddingVertical: 6,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
  },
  tagChipText:   {
    fontSize: 13,
    fontWeight: '500',
    color: COLORS.primary,
  },
  recentChip:    {
    backgroundColor: COLORS.surfaceContainer,
    borderRadius: 16,
    paddingHorizontal: 12,
    paddingVertical: 6,
  },
  recentChipText:{
    fontSize: 13,
    color: COLORS.onSurface,
  },

  // Results
  list:          { paddingHorizontal: 20, paddingBottom: 40 },
  card:          {
    flexDirection: 'row',
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    padding: 16,
    marginBottom: 10,
    alignItems: 'center',
  },
  cardMeta:      { flexDirection: 'row', alignItems: 'center', marginBottom: 6 },
  cardDate:      { fontSize: 12, color: COLORS.outline, fontFamily: 'monospace' },
  cardTitle:     { fontSize: 16, fontWeight: '600', color: COLORS.primary, marginBottom: 4 },
  cardSnippet:   { fontSize: 14, color: COLORS.onSurfaceVariant, lineHeight: 20 },
  empty:         { alignItems: 'center', paddingTop: 40 },
  emptyText:     { fontSize: 15, color: COLORS.onSurfaceVariant },
});
