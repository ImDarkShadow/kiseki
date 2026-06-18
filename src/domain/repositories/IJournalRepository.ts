// src/domain/repositories/IJournalRepository.ts
import type { JournalEntry, SearchQuery, SearchResult, ISODate, UUID } from '../entities';

export interface IJournalRepository {
  findById(id: UUID): Promise<JournalEntry | null>;
  findByDate(date: ISODate): Promise<JournalEntry[]>;
  findPage(cursor: string | null, limit: number): Promise<JournalEntry[]>;
  search(query: SearchQuery): Promise<SearchResult[]>;
  save(entry: JournalEntry): Promise<void>;
  softDelete(id: UUID, deletedAt: string): Promise<void>;
  /** Rebuild FTS5 index — call after bulk import */
  rebuildFts(): Promise<void>;
}
