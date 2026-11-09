// src/shared/utils/streakHelper.ts
/**
 * Streak and Vault Statistics calculation utilities.
 * Uses UTC-based day numbers for rock-solid date difference calculation across DST.
 */

export interface StreakStats {
  currentStreak: number;
  longestStreak: number;
}

export interface VaultStats {
  currentStreak: number;
  longestStreak: number;
  totalDays: number;
  totalEntries: number;
  totalWords: number;
}

/**
 * Converts YYYY-MM-DD into integer day count since Unix epoch.
 */
export function dateStringToDays(isoDate: string): number {
  const parts = isoDate.split('-');
  if (parts.length !== 3) return 0;
  const y = Number(parts[0]);
  const m = Number(parts[1]);
  const d = Number(parts[2]);
  if (isNaN(y) || isNaN(m) || isNaN(d)) {
    return 0;
  }
  return Math.floor(Date.UTC(y, m - 1, d) / 86_400_000);
}

/**
 * Given a list of YYYY-MM-DD dates that have at least one journal entry,
 * calculates the active unbroken consecutive streak and the all-time longest streak.
 *
 * @param activeDates Array of 'YYYY-MM-DD' strings
 * @param referenceDate Today's date in 'YYYY-MM-DD' format
 */
export function calculateStreakStats(
  activeDates: string[],
  referenceDate: string,
): StreakStats {
  if (!activeDates || activeDates.length === 0) {
    return { currentStreak: 0, longestStreak: 0 };
  }

  // Convert to unique sorted ascending day numbers
  const daySet = new Set<number>();
  for (const d of activeDates) {
    const days = dateStringToDays(d);
    if (days > 0) daySet.add(days);
  }

  if (daySet.size === 0) {
    return { currentStreak: 0, longestStreak: 0 };
  }

  const sortedDays = Array.from(daySet).sort((a, b) => a - b);

  // 1. Calculate all-time longest streak
  let longestStreak = 1;
  let currentRun = 1;

  for (let i = 1; i < sortedDays.length; i++) {
    const prev = sortedDays[i - 1]!;
    const curr = sortedDays[i]!;
    if (curr === prev + 1) {
      currentRun++;
      if (currentRun > longestStreak) {
        longestStreak = currentRun;
      }
    } else {
      currentRun = 1;
    }
  }

  // 2. Calculate current active streak
  const refDays = dateStringToDays(referenceDate);
  const hasToday = daySet.has(refDays);
  const hasYesterday = daySet.has(refDays - 1);

  let currentStreak = 0;
  if (hasToday) {
    currentStreak = 1;
    let checkDay = refDays - 1;
    while (daySet.has(checkDay)) {
      currentStreak++;
      checkDay--;
    }
  } else if (hasYesterday) {
    // User hasn't logged today yet, but streak from yesterday is still alive!
    currentStreak = 1;
    let checkDay = refDays - 2;
    while (daySet.has(checkDay)) {
      currentStreak++;
      checkDay--;
    }
  } else {
    // Neither today nor yesterday has an entry -> streak is broken
    currentStreak = 0;
  }

  return {
    currentStreak,
    longestStreak: Math.max(longestStreak, currentStreak),
  };
}
