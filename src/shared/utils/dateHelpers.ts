// src/shared/utils/dateHelpers.ts

/**
 * Returns today's date as "YYYY-MM-DD" in the device's local timezone.
 */
export function todayLocalDate(): string {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

/**
 * Returns the current UTC time as an ISO 8601 string.
 */
export function nowISO(): string {
  return new Date().toISOString();
}

/**
 * Extracts the "YYYY" year string from a "YYYY-MM-DD" date.
 */
export function yearOf(date: string): string {
  return date.slice(0, 4);
}

/**
 * Extracts the "YYYY-MM" month string from a "YYYY-MM-DD" date.
 */
export function monthOf(date: string): string {
  return date.slice(0, 7);
}

/**
 * Returns an array of all unique years spanned by a sorted list of dates.
 */
export function yearsIn(dates: string[]): number[] {
  const set = new Set(dates.map(d => parseInt(yearOf(d), 10)));
  return Array.from(set).sort();
}

/**
 * Counts words in a string (split on whitespace).
 * Used to maintain entries.wordCount without re-reading the body.
 */
export function countWords(text: string): number {
  if (!text.trim()) return 0;
  return text.trim().split(/\s+/).length;
}

/**
 * Format a "YYYY-MM-DD" date for display.
 * Returns e.g. "June 10, 2026"
 */
export function formatDate(isoDate: string): string {
  const parts = isoDate.split('-');
  const y = Number(parts[0]!);
  const m = Number(parts[1]!);
  const d = Number(parts[2]!);
  return new Date(y, m - 1, d).toLocaleDateString(undefined, {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
  });
}

/**
 * Returns the month name (e.g. "June") for a "YYYY-MM-DD" date.
 */
export function monthName(isoDate: string): string {
  const parts = isoDate.split('-');
  const y = Number(parts[0]!);
  const m = Number(parts[1]!);
  return new Date(y, m - 1, 1).toLocaleDateString(undefined, { month: 'long' });
}
