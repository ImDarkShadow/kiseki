// src/presentation/screens/yearInPixels/YearInPixelsScreen.tsx
import React, { useCallback, useMemo, useState, memo, useTransition, useEffect } from 'react';
import {
  View, Text, StyleSheet, TouchableOpacity,
  ScrollView, Dimensions, Pressable, InteractionManager,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation, useFocusEffect } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { MainStackParamList } from '@app/navigation/MainNavigator';
import { getDailySummaryRepo } from '@di/container';
import type { DayPixel } from '@domain/entities';
import { COLORS } from '@presentation/theme/colors';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';

const { width: SCREEN_W } = Dimensions.get('window');
const MONTHS = ['JAN','FEB','MAR','APR','MAY','JUN','JUL','AUG','SEP','OCT','NOV','DEC'];

const H_PAD = 40; // paddingHorizontal * 2
const GAP = 3;
const COLS = 19;
const CELL = Math.floor((SCREEN_W - H_PAD - (COLS - 1) * GAP) / COLS);

type Nav = NativeStackNavigationProp<MainStackParamList>;

// Mood legend items
const MOOD_LEGEND = [
  { label: 'AMAZING',  color: COLORS.mood5 },
  { label: 'GOOD',     color: COLORS.mood4 },
  { label: 'NEUTRAL',  color: COLORS.mood3 },
  { label: 'BAD',      color: COLORS.mood2 },
  { label: 'TERRIBLE', color: COLORS.mood1 },
];

// Memoized cell — only re-renders if date/color/size change
const PixelCell = memo(function PixelCell({ date, color, onPress, size = CELL }: {
  date: string;
  color: string;
  onPress: (date: string) => void;
  size?: number;
}) {
  return (
    <Pressable
      style={[styles.cell, { backgroundColor: color, width: size, height: size }]}
      onPress={() => onPress(date)}
      android_ripple={{ color: 'rgba(255,255,255,0.15)', borderless: false }}
      accessibilityRole="button"
      accessibilityLabel={`Journal entry for ${date}`}
      hitSlop={{ top: 6, bottom: 6, left: 6, right: 6 }}
    />
  );
});

type ViewMode = 'monthly' | 'continuous';

const EMPTY_PIXEL_COLOR = COLORS.surfaceContainerHigh + '80';

export function YearInPixelsScreen() {
  const nav = useNavigation<Nav>();
  const currentYear = String(new Date().getFullYear());
  const [selectedYear, setSelectedYear] = useState(currentYear);
  const [viewMode, setViewMode] = useState<ViewMode>('monthly');
  const [, startTransition] = useTransition();
  // Lazily mount the alternate view after the screen is interactive
  const [bothMounted, setBothMounted] = useState(false);

  useEffect(() => {
    const task = InteractionManager.runAfterInteractions(() => {
      setBothMounted(true);
    });
    return () => task.cancel();
  }, []);

  const queryClient = useQueryClient();
  const { data: pixelMap = new Map<string, DayPixel>() } = useQuery({
    queryKey: ['yearPixels', selectedYear],
    queryFn: () => getDailySummaryRepo().getYearPixelMap(selectedYear),
    staleTime: 10_000,
  });

  useFocusEffect(
    useCallback(() => {
      queryClient.invalidateQueries({ queryKey: ['yearPixels', selectedYear] });
    }, [queryClient, selectedYear])
  );

  const handleDayPress = useCallback((date: string) => {
    nav.navigate('DayView', { date });
  }, [nav]);

  // Wrap mode switch in transition so the toggle responds instantly
  const handleSetViewMode = useCallback((mode: ViewMode) => {
    startTransition(() => setViewMode(mode));
  }, []);

  // Build months data — pre-resolve colors so PixelCell memo works on primitives
  const months = useMemo(() => {
    return Array.from({ length: 12 }, (_, mi) => {
      const monthNum = mi + 1;
      const daysInMonth = new Date(Number(selectedYear), monthNum, 0).getDate();
      const days = Array.from({ length: daysInMonth }, (_, di) => {
        const dd = String(di + 1).padStart(2, '0');
        const mm = String(monthNum).padStart(2, '0');
        const date = `${selectedYear}-${mm}-${dd}`;
        return { date, color: pixelMap.get(date)?.color ?? EMPTY_PIXEL_COLOR };
      });
      return { name: MONTHS[mi], days };
    });
  }, [selectedYear, pixelMap]);

  // All days flat for continuous view — pre-resolve colors
  const allDays = useMemo(() => {
    const days: { date: string; color: string }[] = [];
    for (let mi = 0; mi < 12; mi++) {
      const monthNum = mi + 1;
      const daysInMonth = new Date(Number(selectedYear), monthNum, 0).getDate();
      for (let di = 1; di <= daysInMonth; di++) {
        const dd = String(di).padStart(2, '0');
        const mm = String(monthNum).padStart(2, '0');
        const date = `${selectedYear}-${mm}-${dd}`;
        days.push({ date, color: pixelMap.get(date)?.color ?? EMPTY_PIXEL_COLOR });
      }
    }
    return days;
  }, [selectedYear, pixelMap]);

  return (
    <SafeAreaView style={styles.safe}>
      {/* Header */}
      <View style={styles.topBar}>
        <Text style={styles.appName}>KISEKI</Text>
      </View>

      <ScrollView contentContainerStyle={styles.scroll} showsVerticalScrollIndicator={false}>
        {/* Title */}
        <View style={styles.titleSection}>
          <Text style={styles.title}>Year in Pixels</Text>
          <Text style={styles.subtitle}>
            Reflect on the colors of your year, one day at a time.
          </Text>
        </View>

        {/* Year picker */}
        <View style={styles.yearRow}>
          <TouchableOpacity
            onPress={() => setSelectedYear(y => String(Number(y) - 1))}
            style={styles.yearBtn}
          >
            <MaterialIcons name="chevron-left" size={22} color={COLORS.onSurface} />
          </TouchableOpacity>
          <Text style={styles.yearText}>{selectedYear}</Text>
          <TouchableOpacity
            onPress={() => setSelectedYear(y => String(Number(y) + 1))}
            style={styles.yearBtn}
          >
            <MaterialIcons name="chevron-right" size={22} color={COLORS.onSurface} />
          </TouchableOpacity>
        </View>

        {/* Monthly / Continuous toggle */}
        <View style={styles.toggleRow}>
          <TouchableOpacity
            style={[styles.toggleBtn, viewMode === 'monthly' && styles.toggleBtnActive]}
            onPress={() => handleSetViewMode('monthly')}
          >
            <Text style={[styles.toggleText, viewMode === 'monthly' && styles.toggleTextActive]}>
              Monthly
            </Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={[styles.toggleBtn, viewMode === 'continuous' && styles.toggleBtnActive]}
            onPress={() => handleSetViewMode('continuous')}
          >
            <Text style={[styles.toggleText, viewMode === 'continuous' && styles.toggleTextActive]}>
              Continuous
            </Text>
          </TouchableOpacity>
        </View>

        {/* Legend */}
        <View style={styles.legend}>
          {MOOD_LEGEND.map(({ label, color }) => (
            <View key={label} style={styles.legendItem}>
              <View style={[styles.legendSquare, { backgroundColor: color }]} />
              <Text style={styles.legendLabel}>{label}</Text>
            </View>
          ))}
        </View>

        {/* Pixel grid
            Strategy: render active view immediately for fast first load.
            After interactions settle, mount the alternate view silently.
            Once both are mounted, toggling is instant (display:none swap). */}

        {/* Monthly view — always rendered first since it's the default */}
        <View style={viewMode !== 'monthly' && styles.hidden}>
          {months.map(({ name, days }) => (
            <View key={name} style={styles.monthBlock}>
              <Text style={styles.monthLabel}>{name}</Text>
              <View style={styles.dayGrid}>
                {days.map(({ date, color }) => (
                  <PixelCell
                    key={date}
                    date={date}
                    color={color}
                    onPress={handleDayPress}
                  />
                ))}
              </View>
            </View>
          ))}
        </View>

        {/* Continuous view — lazily mounted after first render */}
        {bothMounted && (
          <View style={[styles.dayGrid, viewMode !== 'continuous' && styles.hidden]}>
            {allDays.map(({ date, color }) => (
              <PixelCell
                key={date}
                date={date}
                color={color}
                onPress={handleDayPress}
              />
            ))}
          </View>
        )}
      </ScrollView>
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

  scroll:        { paddingHorizontal: 20, paddingBottom: 60 },

  // Title section
  titleSection:  { paddingTop: 28, marginBottom: 20, alignItems: 'center' },
  title:         {
    fontSize: 28,
    fontWeight: '700',
    color: COLORS.primary,
    letterSpacing: -0.5,
    marginBottom: 8,
    textAlign: 'center',
  },
  subtitle:      {
    fontSize: 14,
    color: COLORS.onSurfaceVariant,
    lineHeight: 20,
    textAlign: 'center',
  },

  // Year picker
  yearRow:       {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: 16,
  },
  yearBtn:       { padding: 4, marginHorizontal: 4 },
  yearText:      {
    fontSize: 18,
    fontWeight: '600',
    color: COLORS.primary,
    marginHorizontal: 12,
    minWidth: 56,
    textAlign: 'center',
  },

  toggleRow:     {
    flexDirection: 'row',
    gap: 4,
    marginBottom: 20,
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 8,
    padding: 4,
    alignSelf: 'center',
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '20',
  },
  toggleBtn:     {
    paddingHorizontal: 16,
    paddingVertical: 6,
    borderRadius: 6,
  },
  toggleBtnActive: {
    backgroundColor: COLORS.primary,
  },
  toggleText:    { fontSize: 14, color: COLORS.outline, fontWeight: '500' },
  toggleTextActive: { color: COLORS.onPrimary },

  // Legend
  legend:        {
    flexDirection: 'row',
    flexWrap: 'wrap',
    justifyContent: 'space-between',
    width: '100%',
    marginBottom: 24,
  },
  legendItem:    { flexDirection: 'row', alignItems: 'center', gap: 5 },
  legendSquare:  { width: 12, height: 12, borderRadius: 2 },
  legendLabel:   {
    fontSize: 11,
    color: COLORS.outline,
    fontFamily: 'monospace',
    fontWeight: '500',
    letterSpacing: 0.5,
  },

  // Month grid
  monthBlock:    { marginBottom: 24 },
  monthLabel:    {
    fontSize: 11,
    fontWeight: '600',
    color: COLORS.outline,
    marginBottom: 8,
    letterSpacing: 2,
  },
  dayGrid:       {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: GAP,
  },
  cell:          { borderRadius: 3 }, // width and height applied via inline style for dynamic sizing
  hidden:        { display: 'none' },
});
