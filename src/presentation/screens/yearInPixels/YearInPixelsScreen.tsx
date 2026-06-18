// src/presentation/screens/yearInPixels/YearInPixelsScreen.tsx
import React, { useCallback, useMemo, useState } from 'react';
import {
  View, Text, StyleSheet, TouchableOpacity,
  ScrollView, Dimensions,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { MainStackParamList } from '@app/navigation/MainNavigator';
import { getDailySummaryRepo } from '@di/container';
import type { DayPixel } from '@domain/entities';
import { COLORS } from '@presentation/theme/colors';
import { useQuery } from '@tanstack/react-query';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';

const { width: SCREEN_W } = Dimensions.get('window');
const MONTHS = ['JAN','FEB','MAR','APR','MAY','JUN','JUL','AUG','SEP','OCT','NOV','DEC'];

// Smaller pixel size: fixed 14px with 3px gap
const H_PAD = 40; // paddingHorizontal * 2
const GAP = 3;
const CELL = 14;

type Nav = NativeStackNavigationProp<MainStackParamList>;

// Mood legend items
const MOOD_LEGEND = [
  { label: 'AMAZING',  color: COLORS.mood5 },
  { label: 'GOOD',     color: COLORS.mood4 },
  { label: 'NEUTRAL',  color: COLORS.mood3 },
  { label: 'BAD',      color: COLORS.mood2 },
  { label: 'TERRIBLE', color: COLORS.mood1 },
];

function PixelCell({ date, pixel, onPress }: {
  date: string;
  pixel: DayPixel | undefined;
  onPress: (date: string) => void;
}) {
  const bg = pixel?.color ?? COLORS.surfaceContainerHigh + '80';
  return (
    <TouchableOpacity
      style={[styles.cell, { backgroundColor: bg }]}
      onPress={() => onPress(date)}
      activeOpacity={0.7}
    />
  );
}

type ViewMode = 'monthly' | 'continuous';

export function YearInPixelsScreen() {
  const nav = useNavigation<Nav>();
  const currentYear = String(new Date().getFullYear());
  const [selectedYear, setSelectedYear] = useState(currentYear);
  const [viewMode, setViewMode] = useState<ViewMode>('monthly');

  const { data: pixelMap = new Map<string, DayPixel>() } = useQuery({
    queryKey: ['yearPixels', selectedYear],
    queryFn: () => getDailySummaryRepo().getYearPixelMap(selectedYear),
    staleTime: 30_000,
  });

  const handleDayPress = useCallback((date: string) => {
    nav.navigate('DayView', { date });
  }, [nav]);

  // Build months data for monthly view
  const months = useMemo(() => {
    return Array.from({ length: 12 }, (_, mi) => {
      const monthNum = mi + 1;
      const daysInMonth = new Date(Number(selectedYear), monthNum, 0).getDate();
      const firstDow = new Date(Number(selectedYear), mi, 1).getDay();
      const days = Array.from({ length: daysInMonth }, (_, di) => {
        const dd = String(di + 1).padStart(2, '0');
        const mm = String(monthNum).padStart(2, '0');
        return `${selectedYear}-${mm}-${dd}`;
      });
      return { name: MONTHS[mi], days, firstDow };
    });
  }, [selectedYear]);

  // All days flat for continuous view
  const allDays = useMemo(() => {
    const days: string[] = [];
    for (let mi = 0; mi < 12; mi++) {
      const monthNum = mi + 1;
      const daysInMonth = new Date(Number(selectedYear), monthNum, 0).getDate();
      for (let di = 1; di <= daysInMonth; di++) {
        const dd = String(di).padStart(2, '0');
        const mm = String(monthNum).padStart(2, '0');
        days.push(`${selectedYear}-${mm}-${dd}`);
      }
    }
    return days;
  }, [selectedYear]);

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
            A digital archive of your emotional landscape.{'\n'}Every day is a pixel in the canvas of your life.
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
            onPress={() => setViewMode('monthly')}
          >
            <Text style={[styles.toggleText, viewMode === 'monthly' && styles.toggleTextActive]}>
              Monthly
            </Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={[styles.toggleBtn, viewMode === 'continuous' && styles.toggleBtnActive]}
            onPress={() => setViewMode('continuous')}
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

        {/* Pixel grid */}
        {viewMode === 'continuous' ? (
          // Continuous: flat grid, all 365 days, no month separators
          <View style={styles.dayGrid}>
            {allDays.map(date => (
              <PixelCell
                key={date}
                date={date}
                pixel={pixelMap.get(date)}
                onPress={handleDayPress}
              />
            ))}
          </View>
        ) : (
          // Monthly: grouped by month with label
          months.map(({ name, days, firstDow }) => (
            <View key={name} style={styles.monthBlock}>
              <Text style={styles.monthLabel}>{name}</Text>
              <View style={styles.dayGrid}>
                {/* Empty cells for day-of-week offset */}
                {Array.from({ length: firstDow }, (_, i) => (
                  <View key={`empty-${i}`} style={[styles.cell, { backgroundColor: 'transparent' }]} />
                ))}
                {days.map(date => (
                  <PixelCell
                    key={date}
                    date={date}
                    pixel={pixelMap.get(date)}
                    onPress={handleDayPress}
                  />
                ))}
              </View>
            </View>
          ))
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
  titleSection:  { paddingTop: 28, marginBottom: 20 },
  title:         {
    fontSize: 28,
    fontWeight: '700',
    color: COLORS.primary,
    letterSpacing: -0.5,
    marginBottom: 8,
  },
  subtitle:      {
    fontSize: 14,
    color: COLORS.onSurfaceVariant,
    lineHeight: 20,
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

  // Toggle
  toggleRow:     {
    flexDirection: 'row',
    gap: 4,
    marginBottom: 20,
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 8,
    padding: 4,
    alignSelf: 'flex-start',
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
    gap: 10,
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
  cell:          { width: CELL, height: CELL, borderRadius: 3 },
});
