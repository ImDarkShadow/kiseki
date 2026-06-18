// src/domain/repositories/IMoodRepository.ts
import type { MoodRecord, ISODate, UUID } from '../entities';

export interface IMoodRepository {
  findByDate(date: ISODate): Promise<MoodRecord | null>;
  findByYear(year: string): Promise<MoodRecord[]>;
  save(mood: MoodRecord): Promise<void>;
  softDelete(id: UUID, deletedAt: string): Promise<void>;
}
