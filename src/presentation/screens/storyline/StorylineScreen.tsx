// src/presentation/screens/storyline/StorylineScreen.tsx
import React, { useCallback, useState } from 'react';
import {
  View, Text, StyleSheet, TouchableOpacity, ScrollView, Image,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { FlashList } from '@shopify/flash-list';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { MainStackParamList } from '@app/navigation/MainNavigator';
import { getJournalRepo } from '@di/container';
import type { JournalEntry, StorylineItem } from '@domain/entities';
import { COLORS } from '@presentation/theme/colors';
import { yearOf, monthOf, monthName, formatDate } from '@shared/utils/dateHelpers';
import { todayLocalDate } from '@shared/utils/dateHelpers';
import { useQuery } from '@tanstack/react-query';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import { DecryptedImage } from '@shared/components/DecryptedImage';

const PAGE = 20;

type Nav = NativeStackNavigationProp<MainStackParamList>;

function formatEntryTimestamp(entry: JournalEntry): string {
  const timeStr = (entry as any).createdAt
    ? new Date((entry as any).createdAt).toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit', hour12: true })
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
    if (y !== lastYear) { items.push({ type: 'year-header', year: Number(y) }); lastYear = y; }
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
  return (entry as any).entryType === 'quote' || entry.body.startsWith('"') || entry.body.startsWith('"');
}

export function StorylineScreen() {
  const nav   = useNavigation<Nav>();
  const today = todayLocalDate();
  const [cursor, setCursor]       = useState<string | null>(null);
  const [allEntries, setAllEntries] = useState<JournalEntry[]>([]);

  const { isLoading } = useQuery({
    queryKey: ['storyline', cursor],
    queryFn: async () => {
      const page = await getJournalRepo().findPage(cursor, PAGE);
      setAllEntries(prev => cursor ? [...prev, ...page] : page);
      return page;
    },
    staleTime: 30_000,
    retry: false,
  });

  const items = React.useMemo(() => buildStorylineItems(allEntries), [allEntries]);

  const renderItem = useCallback(({ item }: { item: StorylineItem }) => {
    if (item.type === 'year-header') {
      return (
        <View style={styles.rowWrapper}>
          <View style={styles.timelineLeftColumn} />
          <Text style={styles.yearHeader}>{item.year}</Text>
        </View>
      );
    }
    if (item.type === 'month-header') {
      const isCurrentMonth = item.year === new Date().getFullYear() && item.month === new Date().getMonth() + 1;
      return (
        <View style={styles.rowWrapper}>
          <View style={styles.timelineLeftColumn}>
            {/* The line starts from here downwards */}
            <View style={[styles.timelineLine, { top: 12 }]} />
          </View>
          <View style={styles.contentColumn}>
            <View style={[styles.monthPill, isCurrentMonth ? styles.monthPillCurrent : styles.monthPillPast]}>
              <Text style={[styles.monthPillText, isCurrentMonth ? styles.monthPillTextCurrent : styles.monthPillTextPast]}>
                {monthName(`${item.year}-${String(item.month).padStart(2, '0')}-01`).toUpperCase()}
              </Text>
            </View>
          </View>
        </View>
      );
    }
    if (item.type === 'entry') {
      const { entry } = item;
      const tags: string[] = (entry as any).tags ?? [];
      const hasImage = entry.media && entry.media.length > 0;
      const firstMedia = hasImage ? entry.media![0] : null;
      const isQuote = isQuoteEntry(entry);
      const timestampStr = formatEntryTimestamp(entry);

      return (
        <View style={styles.rowWrapper}>
          {/* Timeline column */}
          <View style={styles.timelineLeftColumn}>
            <View style={styles.timelineLine} />
            <View style={styles.timelineDot} />
          </View>

          {/* Content column */}
          <View style={styles.contentColumn}>
            {/* Timestamp OUTSIDE the card */}
            <Text style={styles.entryTimestamp}>{timestampStr}</Text>

            {/* Card */}
            <TouchableOpacity
              style={styles.entryCard}
              onPress={() => nav.navigate('DayView', { date: entry.date })}
              activeOpacity={0.75}
            >
              {/* Image (No padding) */}
              {hasImage && firstMedia && (
                <View style={styles.imageWrap}>
                  <DecryptedImage
                    fileName={firstMedia.fileName}
                    mimeType={firstMedia.mimeType}
                    style={styles.entryImage}
                    resizeMode="cover"
                  />
                  {entry.title ? (
                    <View style={styles.imageOverlay}>
                      <Text style={styles.imageTitle}>{entry.title}</Text>
                    </View>
                  ) : null}
                </View>
              )}

              {/* Text content area */}
              <View style={styles.cardTextContent}>
                {/* Body or Quote */}
                {isQuote && !hasImage ? (
                  <View style={styles.quoteBlock}>
                    <Text style={styles.quoteIcon}>"</Text>
                    <Text style={styles.quoteText}>{entry.body}</Text>
                  </View>
                ) : (
                  <Text style={styles.entryBody} numberOfLines={hasImage ? 3 : 6}>
                    {entry.body}
                  </Text>
                )}

                {/* Tags */}
                {tags.length > 0 && (
                  <View style={styles.tagRow}>
                    {tags.map((t, i) => (
                      <View key={i} style={styles.tag}>
                        <Text style={styles.tagText}>#{t}</Text>
                      </View>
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
  }, [nav]);

  const getItemType = useCallback((item: StorylineItem) => item.type, []);

  const renderEmpty = useCallback(() => {
    if (isLoading) return null;
    return (
      <View style={styles.empty}>
        <Text style={styles.emptyTitle}>Your story starts here.</Text>
        <Text style={styles.emptyBody}>
          Begin writing your first memory. Every entry is encrypted and private.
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
      {/* Top bar */}
      <View style={styles.topBar}>
        <Text style={styles.appName}>KISEKI</Text>
      </View>

      <View style={styles.scroll}>
        <FlashList
          data={items}
          renderItem={renderItem}
          getItemType={getItemType}
          contentContainerStyle={styles.scrollContent}
          showsVerticalScrollIndicator={false}
          ListEmptyComponent={renderEmpty}
          onEndReached={() => {
            const last = allEntries[allEntries.length - 1];
            if (last) setCursor(last.date);
          }}
          onEndReachedThreshold={0.3}
        />
      </View>

      {/* FAB */}
      <TouchableOpacity
        style={styles.fab}
        onPress={() => nav.navigate('EntryEditor', { date: today })}
        activeOpacity={0.8}
      >
        <MaterialIcons name="add" size={28} color={COLORS.onPrimary} />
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

  // Timeline Layout
  rowWrapper: {
    flexDirection: 'row',
  },
  timelineLeftColumn: {
    width: 24,
    alignItems: 'center',
    marginRight: 16,
  },
  timelineLine: {
    position: 'absolute',
    top: 0,
    bottom: 0,
    width: 1,
    backgroundColor: COLORS.outlineVariant + '40', // Subtle dark grey line
  },
  timelineDot: {
    width: 8,
    height: 8,
    borderRadius: 4,
    backgroundColor: COLORS.outlineVariant,
    marginTop: 22, // align with the text block
    zIndex: 2,
  },
  contentColumn: {
    flex: 1,
    paddingBottom: 24, // spacing between items
  },

  // Year header
  yearHeader:  {
    fontSize: 32,
    fontWeight: '700',
    color: COLORS.primary,
    letterSpacing: -1,
    marginTop: 24,
    marginBottom: 24,
  },

  // Month pill
  monthPill:   {
    alignSelf: 'flex-start',
    borderRadius: 4,
    paddingHorizontal: 12,
    paddingVertical: 6,
    marginBottom: 8,
    marginTop: 8,
  },
  monthPillCurrent: {
    backgroundColor: COLORS.primary,
  },
  monthPillPast: {
    backgroundColor: COLORS.surfaceContainerHigh,
  },
  monthPillText: {
    fontSize: 11,
    fontWeight: '700',
    letterSpacing: 2,
  },
  monthPillTextCurrent: {
    color: COLORS.onPrimary,
  },
  monthPillTextPast: {
    color: COLORS.outline,
  },

  // Entry Card
  entryTimestamp: {
    fontSize: 12,
    color: COLORS.outline,
    fontFamily: 'monospace',
    marginBottom: 8,
    marginTop: 16,
  },
  entryCard:   {
    backgroundColor: COLORS.surfaceContainerLow,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
    borderRadius: 20,
    overflow: 'hidden',
  },
  cardTextContent: {
    padding: 16,
  },
  entryBody:   {
    fontSize: 15,
    color: COLORS.onSurface,
    lineHeight: 24,
  },

  // Image in card
  imageWrap:   { overflow: 'hidden' },
  entryImage:  { width: '100%', height: 180 },
  imageOverlay:{
    position: 'absolute',
    bottom: 0,
    left: 0,
    right: 0,
    backgroundColor: 'rgba(0,0,0,0.55)',
    paddingHorizontal: 16,
    paddingVertical: 12,
  },
  imageTitle:  { fontSize: 16, fontWeight: '600', color: '#fff' },

  // Quote style
  quoteBlock:  { flexDirection: 'row', alignItems: 'flex-start', gap: 8 },
  quoteIcon:   { fontSize: 32, color: COLORS.outlineVariant, lineHeight: 36 },
  quoteText:   {
    flex: 1,
    fontSize: 16,
    fontStyle: 'italic',
    color: COLORS.onSurface,
    lineHeight: 26,
  },

  // Tags
  tagRow:      { flexDirection: 'row', gap: 6, flexWrap: 'wrap', marginTop: 12 },
  tag:         {
    backgroundColor: COLORS.surfaceContainer,
    borderRadius: 4,
    paddingHorizontal: 8,
    paddingVertical: 3,
  },
  tagText:     { fontSize: 11, color: COLORS.outline, fontFamily: 'monospace' },

  // Empty
  empty:       { paddingTop: 48, alignItems: 'flex-start' },
  emptyTitle:  { fontSize: 20, fontWeight: '500', color: COLORS.primary, marginBottom: 12 },
  emptyBody:   {
    fontSize: 15,
    color: COLORS.onSurfaceVariant,
    lineHeight: 22,
    marginBottom: 32,
    maxWidth: 280,
  },
  emptyBtn:    {
    borderWidth: 1,
    borderColor: COLORS.outlineVariant,
    borderRadius: 4,
    paddingHorizontal: 20,
    paddingVertical: 12,
  },
  emptyBtnText: { fontSize: 14, color: COLORS.primary, fontWeight: '500', letterSpacing: 0.5 },

  // FAB
  fab:         {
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
