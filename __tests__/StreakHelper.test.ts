import { calculateStreakStats, dateStringToDays } from '../src/shared/utils/streakHelper';

describe('StreakHelper', () => {
  it('converts date strings to correct integer days', () => {
    const days1 = dateStringToDays('2026-09-22');
    const days2 = dateStringToDays('2026-09-23');
    expect(days2 - days1).toBe(1);
  });

  it('returns 0 for empty active dates', () => {
    const stats = calculateStreakStats([], '2026-09-22');
    expect(stats.currentStreak).toBe(0);
    expect(stats.longestStreak).toBe(0);
  });

  it('returns 1 streak if only today has an entry', () => {
    const stats = calculateStreakStats(['2026-09-22'], '2026-09-22');
    expect(stats.currentStreak).toBe(1);
    expect(stats.longestStreak).toBe(1);
  });

  it('keeps streak alive if yesterday is logged but today is not yet', () => {
    const stats = calculateStreakStats(['2026-09-21'], '2026-09-22');
    expect(stats.currentStreak).toBe(1);
    expect(stats.longestStreak).toBe(1);
  });

  it('calculates multi-day streak ending today', () => {
    const dates = ['2026-09-19', '2026-09-20', '2026-09-21', '2026-09-22'];
    const stats = calculateStreakStats(dates, '2026-09-22');
    expect(stats.currentStreak).toBe(4);
    expect(stats.longestStreak).toBe(4);
  });

  it('calculates multi-day streak ending yesterday (today still unwritten)', () => {
    const dates = ['2026-09-19', '2026-09-20', '2026-09-21'];
    const stats = calculateStreakStats(dates, '2026-09-22');
    expect(stats.currentStreak).toBe(3);
    expect(stats.longestStreak).toBe(3);
  });

  it('breaks current streak if gap is 2 or more days', () => {
    const dates = ['2026-09-18', '2026-09-19', '2026-09-20']; // Ended on 20th, today is 22nd
    const stats = calculateStreakStats(dates, '2026-09-22');
    expect(stats.currentStreak).toBe(0);
    expect(stats.longestStreak).toBe(3);
  });

  it('preserves all-time longest streak even if current streak is smaller', () => {
    const dates = [
      // 7-day streak in January
      '2026-01-01', '2026-01-02', '2026-01-03', '2026-01-04', '2026-01-05', '2026-01-06', '2026-01-07',
      // Current 2-day streak in September
      '2026-09-21', '2026-09-22'
    ];
    const stats = calculateStreakStats(dates, '2026-09-22');
    expect(stats.currentStreak).toBe(2);
    expect(stats.longestStreak).toBe(7);
  });
});
