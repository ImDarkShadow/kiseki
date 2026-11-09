// src/domain/entities/index.ts
// All domain entity types — pure TypeScript, no RN imports.
// SQLCipher encrypts the entire DB; title/body are plain TEXT inside it.

export type UUID        = string;
export type ISODate     = string; // "YYYY-MM-DD"
export type ISODateTime = string; // ISO 8601 UTC

export type MoodLevel = 1 | 2 | 3 | 4 | 5;
export type EntryType = 'journal' | 'note' | 'memory' | 'quote';
export type MediaType  = 'photo' | 'video' | 'audio' | 'document';

// ─── Base mixin (MVP) ────────────────────────────────────────────────────────
export interface BaseEntity {
  id:        UUID;
  createdAt: ISODateTime; // immutable after creation
  updatedAt: ISODateTime; // stamped on every mutation
  deletedAt: ISODateTime | null; // null = live; timestamp = tombstone
}

// ─── Vault Meta ──────────────────────────────────────────────────────────────
export interface VaultMeta {
  vaultVersion: number;
  appVersion:   string;
  vaultId:      UUID;
  createdAt:    ISODateTime;
  kdf: {
    algorithm:   'argon2id';
    version:     number;
    memoryCost:  number;
    timeCost:    number;
    parallelism: number;
    saltHex:     string;
  };
  dbCipher: {
    algorithm: 'sqlcipher-aes-256-cbc';
    hmac:      'sha512';
  };
  mediaEncryption: {
    algorithm:  'aes-256-gcm';
    keySource:  'hkdf-from-master';
  };
  features: string[];
}

// ─── Journal Entry ───────────────────────────────────────────────────────────
export interface JournalEntry extends BaseEntity {
  date:       ISODate;
  title:      string | null;
  body:       string;
  wordCount:  number;
  entryType:  EntryType;
  localDate:  ISODate;
  mood?:      MoodRecord;
  media:      MediaAttachment[];
  tags:       Tag[];
}

// ─── Mood Record ─────────────────────────────────────────────────────────────
export interface MoodRecord extends BaseEntity {
  date:    ISODate;
  mood:    MoodLevel;
  color:   string;     // hex
  note:    string | null;
  entryId: UUID | null;
}

// ─── Daily Summary ───────────────────────────────────────────────────────────
// Pre-aggregated per-day stats. Primary source for Year in Pixels.
export interface DailySummary {
  date:       ISODate;
  mood:       MoodLevel | null;
  color:      string | null;
  entryCount: number;
  mediaCount: number;
  wordCount:  number;
  updatedAt:  ISODateTime;
}

// ─── Media Attachment ────────────────────────────────────────────────────────
export interface MediaAttachment extends BaseEntity {
  entryId:           UUID;
  mediaType:         MediaType;
  mimeType:          string;
  fileName:          string;
  fileSizeBytes:     number;
  originalSizeBytes: number;
  width:             number | null;
  height:            number | null;
  durationMs:        number | null;
  thumbnailId:       UUID | null;
  sortOrder:         number;
}

// ─── Tag ─────────────────────────────────────────────────────────────────────
export interface Tag extends BaseEntity {
  name:  string;
  color: string | null;
}

// ─── Year in Pixels ──────────────────────────────────────────────────────────
// Directly mapped from DailySummary
export interface DayPixel {
  date:       ISODate;
  mood:       MoodLevel | null;
  color:      string | null;
  entryCount: number;
  wordCount:  number;
  mediaCount: number;
}

export type YearPixelMap = Map<ISODate, DayPixel>;

// ─── Storyline ───────────────────────────────────────────────────────────────
export type StorylineItem =
  | { type: 'year-header';  year: number }
  | { type: 'month-header'; year: number; month: number }
  | { type: 'entry';        entry: JournalEntry }
  | { type: 'load-more';    cursor: string };

// ─── Search ──────────────────────────────────────────────────────────────────
export interface SearchResult {
  entry:   JournalEntry;
  snippet: string;  // HTML-highlighted excerpt from FTS5 snippet()
  rank:    number;  // BM25 score (negative; lower = better)
}

export interface SearchQuery {
  text:       string;
  dateFrom?:  ISODate;
  dateTo?:    ISODate;
  moodFilter?: MoodLevel[];
  tagIds?:    UUID[];
  mediaOnly?: boolean;
  limit:      number;
  cursor?:    string; // last seen date for cursor pagination
}

// ─── Export ──────────────────────────────────────────────────────────────────
export interface ExportManifest {
  exportVersion: 1;
  vaultId:       UUID;
  exportedAt:    ISODateTime;
  dateRange?:    { from: ISODate; to: ISODate };
  entryCount:    number;
  moodCount:     number;
  mediaCount:    number;
  schemaVersion: number;
  isEncrypted:   boolean;
}

// ─── Mood Palette ────────────────────────────────────────────────────────────
export const MOOD_PALETTE: Record<MoodLevel, string> = {
  1: '#E53E3E', // Terrible
  2: '#ED8936', // Bad
  3: '#ECC94B', // Neutral
  4: '#68D391', // Good
  5: '#4299E1', // Amazing
};
