// src/presentation/screens/storyline/StorylineScreen.tsx
import React, { useCallback, useState, useMemo } from 'react';
import {
  View, Text, StyleSheet, TouchableOpacity, FlatList, ScrollView,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation, useFocusEffect } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { MainStackParamList } from '@app/navigation/MainNavigator';
import { getJournalRepo } from '@di/container';
import type { JournalEntry, StorylineItem } from '@domain/entities';
import { COLORS } from '@presentation/theme/colors';
import { yearOf, monthOf, monthName } from '@shared/utils/dateHelpers';
import { todayLocalDate } from '@shared/utils/dateHelpers';
import { useInfiniteQuery, useQueryClient } from '@tanstack/react-query';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import { DecryptedMedia } from '@shared/components/DecryptedMedia';
import { useVault } from '@app/providers/VaultProvider';
import { FONT_CONFIG } from '@shared/components/MarkdownView';

const PAGE = 20;

type Nav = NativeStackNavigationProp<MainStackParamList>;

function formatEntryTimestamp(entry: JournalEntry): string {
  const timeStr = entry.createdAt
    ? new Date(entry.createdAt).toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit', hour12: true })
    : '';
  const d = new Date(entry.date + 'T00:00:00');
  const day = d.getDate();
  const month = d.toLocaleString('en-US', { month: 'long' });
  return `${timeStr ? timeStr + ' • ' : ''}${month} ${day}`;
}

function buildStorylineItems(entries: JournalEntry[]): StorylineItem[] {
  const items: StorylineItem[] = [];
  let lastYear = '', lastMonth = '';
  for (const entry of entries) {
    const y = yearOf(entry.date);
    const m = monthOf(entry.date);
    if (y !== lastYear) {
      items.push({ type: 'year-header', year: Number(y) });
      lastYear = y;
    }
    if (m !== lastMonth) {
      items.push({ type: 'month-header', year: Number(y), month: new Date(entry.date).getMonth() + 1 });
      lastMonth = m;
    }
    items.push({ type: 'entry', entry });
  }
  return items;
}

// Detect entry type for special rendering
function isQuoteEntry(entry: JournalEntry): boolean {
  return entry.entryType === 'quote' || entry.body.startsWith('"') || entry.body.startsWith('“');
}

export function StorylineScreen() {
  const nav   = useNavigation<Nav>();
  const today = todayLocalDate();
  const queryClient = useQueryClient();
  const { diaryFont } = useVault();
  const fontDef = FONT_CONFIG[diaryFont] || FONT_CONFIG.sans;
  const fontStyle = fontDef.fontFamily ? { fontFamily: fontDef.fontFamily } : null;

  const { data, isLoading, fetchNextPage, hasNextPage } = useInfiniteQuery({
    queryKey: ['storyline'],
    queryFn: ({ pageParam = null }: { pageParam: string | null }) =>
      getJournalRepo().findPage(pageParam, PAGE),
    initialPageParam: null as string | null,
    getNextPageParam: (lastPage: JournalEntry[]) => {
      if (!lastPage || lastPage.length < PAGE) return undefined;
      return lastPage[lastPage.length - 1]?.date;
    },
    staleTime: 10_000,
  });

  useFocusEffect(
    useCallback(() => {
      queryClient.invalidateQueries({ queryKey: ['storyline'] });
    }, [queryClient])
  );

  const allEntries = useMemo(() => {
    return data?.pages.flatMap(page => page) ?? [];
  }, [data]);

  const items = useMemo(() => buildStorylineItems(allEntries), [allEntries]);

  // Identify the first (most recent) entry to render active white dot
  const firstEntryId = useMemo(() => {
    const first = items.find(i => i.type === 'entry');
    return first && first.type === 'entry' ? first.entry.id : null;
  }, [items]);

  const renderItem = useCallback(({ item }: { item: StorylineItem }) => {
    if (item.type === 'year-header') {
      return (
        <View style={styles.yearContainer}>
          <Text style={styles.yearHeader}>{item.year}</Text>
          <View style={styles.yearDivider} />
        </View>
      );
    }

    if (item.type === 'month-header') {
      const isCurrentMonth =
        item.year === new Date().getFullYear() && item.month === new Date().getMonth() + 1;
      return (
        <View style={styles.monthContainer}>
          {/* Vertical line passing behind the month pill */}
          <View style={styles.monthTimelineLine} />
          <View
            style={[
              styles.monthPill,
              isCurrentMonth ? styles.monthPillCurrent : styles.monthPillPast,
            ]}
          >
            <Text
              style={[
                styles.monthPillText,
                isCurrentMonth ? styles.monthPillTextCurrent : styles.monthPillTextPast,
              ]}
            >
              {monthName(`${item.year}-${String(item.month).padStart(2, '0')}-01`).toUpperCase()}
            </Text>
          </View>
          <View style={styles.monthDividerLine} />
        </View>
      );
    }

    if (item.type === 'entry') {
      const { entry } = item;
      const isFirstEntry = entry.id === firstEntryId;
      const rawTags = entry.tags ?? [];
      const dbTags: string[] = rawTags.map(t => (typeof t === 'string' ? t : t?.name || '')).filter(Boolean);
      const bodyHashtags: string[] = (entry.body.match(/(?:^|\s)#([a-zA-Z0-9_\u0080-\uFFFF-]+)/g) || [])
        .map(h => h.trim().replace(/^#/, ''))
        .filter(Boolean);
      const tagMap = new Map<string, string>();
      for (const t of [...dbTags, ...bodyHashtags]) {
        const clean = t.replace(/^#+/, '').trim();
        if (clean && !tagMap.has(clean.toLowerCase())) tagMap.set(clean.toLowerCase(), clean);
      }
      const tags = Array.from(tagMap.values());
      const cleanBody = entry.body.replace(/(?:\s*#[a-zA-Z0-9_\u0080-\uFFFF-]+)+$/g, '').trim();
      const isQuote = isQuoteEntry(entry);
      const timestampStr = formatEntryTimestamp(entry);

      const hasMedia = entry.media && entry.media.length > 0;
      const heroMedia = hasMedia ? entry.media![0] : null;
      const extraMedia = hasMedia && entry.media!.length > 1 ? entry.media!.slice(1) : [];

      const quoteCleanText = isQuote
        ? cleanBody.replace(/^["“]\s*/, '').replace(/\s*["”]$/, '')
        : '';

      return (
        <View style={styles.rowWrapper}>
          {/* Continuous Timeline Column */}
          <View style={styles.timelineLeftColumn}>
            <View style={styles.timelineLine} />
            <View style={styles.timelineDotWrapper}>
              <View style={isFirstEntry ? styles.timelineDotActive : styles.timelineDot} />
            </View>
          </View>

          {/* Content Column */}
          <View style={styles.contentColumn}>
            {/* Timestamp Header aligned with timeline dot */}
            <View style={styles.timestampRow}>
              <Text style={styles.entryTimestamp}>{timestampStr}</Text>
            </View>

            {/* Entry Card */}
            <TouchableOpacity
              style={styles.entryCard}
              onPress={() => nav.navigate('DayView', { date: entry.date })}
              activeOpacity={0.8}
            >
              {/* Hero Banner for Media Entries */}
              {heroMedia ? (
                <View style={styles.heroContainer}>
                  <DecryptedMedia
                    media={heroMedia}
                    width="100%"
                    height={190}
                    imageStyle={styles.heroImage}
                  />
                  {entry.title ? (
                    <View style={styles.heroOverlay}>
                      <Text style={[styles.heroTitle, fontStyle]}>
                        {entry.title}
                      </Text>
                    </View>
                  ) : null}
                </View>
              ) : null}

              {/* Padded Text Content */}
              <View style={styles.cardTextContent}>
                {/* Title for non-media entries */}
                {!heroMedia && entry.title ? (
                  <Text style={[styles.entryTitle, fontStyle]}>{entry.title}</Text>
                ) : null}

                {/* Body or Quote */}
                {isQuote ? (
                  <View style={styles.quoteBlock}>
                    <Text style={styles.quoteIcon}>”</Text>
                    <Text style={[styles.quoteText, fontStyle]}>
                      "{quoteCleanText}"
                    </Text>
                  </View>
                ) : cleanBody ? (
                  <Text style={[styles.entryBody, fontStyle]} numberOfLines={6}>
                    {cleanBody}
                  </Text>
                ) : null}

                {/* Additional Media Thumbnails if more than 1 */}
                {extraMedia.length > 0 && (
                  <ScrollView
                    horizontal
                    showsHorizontalScrollIndicator={false}
                    style={styles.extraMediaScroll}
                    contentContainerStyle={styles.extraMediaContent}
                  >
                    {extraMedia.map(m => (
                      <DecryptedMedia
                        key={m.id}
                        media={m}
                        size={74}
                        style={styles.extraMediaThumb}
                      />
                    ))}
                  </ScrollView>
                )}

                {/* Tags */}
                {tags.length > 0 && (
                  <View style={styles.tagRow}>
                    {tags.map((t, i) => (
                      <TouchableOpacity
                        key={i}
                        style={styles.tag}
                        onPress={() => nav.navigate('Tabs', { screen: 'Search', params: { tag: t } })}
                        activeOpacity={0.7}
                      >
                        <Text style={styles.tagText}>#{t}</Text>
                      </TouchableOpacity>
                    ))}
                  </View>
                )}
              </View>
            </TouchableOpacity>
          </View>
        </View>
      );
    }
    return null;
  }, [nav, firstEntryId, fontStyle]);

  const renderEmpty = useCallback(() => {
    if (isLoading) return null;
    return (
      <View style={styles.empty}>
        <Text style={styles.emptyTitle}>Your story starts here.</Text>
        <Text style={styles.emptyBody}>
          Capture your thoughts, reflections, and moments.
        </Text>
        <TouchableOpacity
          style={styles.emptyBtn}
          onPress={() => nav.navigate('EntryEditor', { date: today })}
          activeOpacity={0.85}
        >
          <Text style={styles.emptyBtnText}>Write your first entry</Text>
        </TouchableOpacity>
      </View>
    );
  }, [isLoading, nav, today]);

  return (
    <SafeAreaView style={styles.safe}>
      {/* Top Bar */}
      <View style={styles.topBar}>
        <Text style={styles.appName}>KISEKI</Text>
      </View>

      <View style={styles.scroll}>
        <FlatList
          data={items}
          keyExtractor={(item, index) => item.type === 'entry' ? item.entry.id : `${item.type}-${index}`}
          renderItem={renderItem}
          contentContainerStyle={styles.scrollContent}
          showsVerticalScrollIndicator={false}
          ListEmptyComponent={renderEmpty}
          initialNumToRender={10}
          maxToRenderPerBatch={10}
          windowSize={5}
          removeClippedSubviews={true}
          onEndReached={() => {
            if (hasNextPage) fetchNextPage();
          }}
          onEndReachedThreshold={0.3}
        />
      </View>

      {/* Zen Floating Action Button */}
      <TouchableOpacity
        style={styles.fab}
        onPress={() => nav.navigate('EntryEditor', { date: today })}
        activeOpacity={0.8}
        accessibilityLabel="New Entry"
      >
        <MaterialIcons name="add" size={28} color="#000000" />
      </TouchableOpacity>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe:        { flex: 1, backgroundColor: COLORS.background },
  topBar:      {
    height: 56,
    justifyContent: 'center',
    alignItems: 'center',
    borderBottomWidth: 1,
    borderBottomColor: COLORS.outlineVariant + '25',
  },
  appName:     { fontSize: 14, fontWeight: '500', color: COLORS.outline, letterSpacing: 8 },
  scroll:      { flex: 1 },
  scrollContent: { paddingHorizontal: 20, paddingBottom: 120 },

  // Year Header & Divider
  yearContainer: {
    marginTop: 24,
    marginBottom: 16,
  },
  yearHeader: {
    fontSize: 32,
    fontWeight: '700',
    color: '#ffffff',
    letterSpacing: -0.5,
  },
  yearDivider: {
    height: 1,
    backgroundColor: '#26262c',
    marginTop: 14,
  },

  // Month Header Row with Line Extension
  monthContainer: {
    flexDirection: 'row',
    alignItems: 'center',
    marginTop: 14,
    marginBottom: 20,
    position: 'relative',
  },
  monthTimelineLine: {
    position: 'absolute',
    left: 11.5,
    top: 0,
    bottom: 0,
    width: 1,
    backgroundColor: '#26262c',
    zIndex: 1,
  },
  monthPill: {
    zIndex: 2,
    borderRadius: 4,
    paddingHorizontal: 12,
    paddingVertical: 5,
  },
  monthPillCurrent: {
    backgroundColor: '#ffffff',
  },
  monthPillPast: {
    backgroundColor: '#262626',
  },
  monthPillText: {
    fontSize: 11,
    fontWeight: '700',
    letterSpacing: 2,
  },
  monthPillTextCurrent: {
    color: '#000000',
  },
  monthPillTextPast: {
    color: '#8e9192',
  },
  monthDividerLine: {
    flex: 1,
    height: 1,
    backgroundColor: '#26262c',
    marginLeft: 14,
  },

  // Timeline Layout
  rowWrapper: {
    flexDirection: 'row',
  },
  timelineLeftColumn: {
    width: 24,
    alignItems: 'center',
    marginRight: 14,
  },
  timelineLine: {
    position: 'absolute',
    top: 0,
    bottom: 0,
    width: 1,
    backgroundColor: '#26262c',
  },
  timelineDotWrapper: {
    height: 20,
    justifyContent: 'center',
    alignItems: 'center',
    zIndex: 2,
  },
  timelineDotActive: {
    width: 10,
    height: 10,
    borderRadius: 5,
    backgroundColor: '#ffffff',
  },
  timelineDot: {
    width: 8,
    height: 8,
    borderRadius: 4,
    backgroundColor: '#52525b',
  },
  contentColumn: {
    flex: 1,
    paddingBottom: 8,
  },

  // Timestamp Header
  timestampRow: {
    height: 20,
    justifyContent: 'center',
    marginBottom: 12,
  },
  entryTimestamp: {
    fontSize: 12,
    fontWeight: '400',
    color: '#8e9192',
    letterSpacing: 0.2,
  },

  // Entry Card
  entryCard: {
    backgroundColor: '#161618',
    borderWidth: 1,
    borderColor: '#222226',
    borderRadius: 16,
    overflow: 'hidden',
    marginBottom: 28,
  },
  heroContainer: {
    width: '100%',
    height: 200,
    position: 'relative',
    backgroundColor: '#1c1c1f',
  },
  heroImage: {
    borderTopLeftRadius: 16,
    borderTopRightRadius: 16,
    borderRadius: 0,
  },
  heroOverlay: {
    position: 'absolute',
    bottom: 0,
    left: 0,
    right: 0,
    backgroundColor: 'rgba(0, 0, 0, 0.55)',
    paddingHorizontal: 20,
    paddingBottom: 14,
    paddingTop: 20,
  },
  heroTitle: {
    fontSize: 20,
    fontWeight: '700',
    color: '#ffffff',
    letterSpacing: -0.2,
  },
  cardTextContent: {
    padding: 20,
  },
  entryTitle: {
    fontSize: 18,
    fontWeight: '700',
    color: '#f4f4f5',
    marginBottom: 8,
    letterSpacing: -0.2,
  },
  entryBody: {
    fontSize: 15,
    color: '#e4e4e7',
    lineHeight: 24,
  },

  // Quote style
  quoteBlock: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: 12,
  },
  quoteIcon: {
    fontSize: 28,
    color: '#71717a',
    lineHeight: 32,
    marginTop: -2,
  },
  quoteText: {
    flex: 1,
    fontSize: 16,
    fontStyle: 'italic',
    color: '#e4e4e7',
    lineHeight: 26,
  },

  // Extra Media Thumbnails
  extraMediaScroll: {
    marginTop: 12,
    marginBottom: 4,
  },
  extraMediaContent: {
    gap: 8,
  },
  extraMediaThumb: {
    borderRadius: 8,
    overflow: 'hidden',
  },

  // Tags
  tagRow: {
    flexDirection: 'row',
    gap: 8,
    flexWrap: 'wrap',
    marginTop: 16,
  },
  tag: {
    backgroundColor: '#222227',
    borderRadius: 6,
    paddingHorizontal: 10,
    paddingVertical: 4,
  },
  tagText: {
    fontSize: 12,
    fontWeight: '500',
    color: '#9ca3af',
  },

  // Empty state
  empty: {
    paddingTop: 48,
    alignItems: 'flex-start',
  },
  emptyTitle: {
    fontSize: 20,
    fontWeight: '500',
    color: COLORS.primary,
    marginBottom: 12,
  },
  emptyBody: {
    fontSize: 15,
    color: COLORS.onSurfaceVariant,
    lineHeight: 22,
    marginBottom: 32,
    maxWidth: 280,
  },
  emptyBtn: {
    borderWidth: 1,
    borderColor: COLORS.outlineVariant,
    borderRadius: 4,
    paddingHorizontal: 20,
    paddingVertical: 12,
  },
  emptyBtnText: {
    fontSize: 14,
    color: COLORS.primary,
    fontWeight: '500',
    letterSpacing: 0.5,
  },

  // Floating Action Button
  fab: {
    position: 'absolute',
    bottom: 24,
    right: 20,
    width: 56,
    height: 56,
    borderRadius: 28,
    backgroundColor: '#ffffff',
    justifyContent: 'center',
    alignItems: 'center',
    shadowColor: '#000',
    shadowOpacity: 0.35,
    shadowRadius: 10,
    shadowOffset: { width: 0, height: 4 },
    elevation: 8,
  },
});
