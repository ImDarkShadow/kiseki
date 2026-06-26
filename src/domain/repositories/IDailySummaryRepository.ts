// src/domain/repositories/IDailySummaryRepository.ts
import type { DailySummary, DayPixel, ISODate, YearPixelMap } from '../entities';

export interface IDailySummaryRepository {
  findByDate(date: ISODate): Promise<DailySummary | null>;
  findByYear(year: string): Promise<DailySummary[]>;
  refresh(date: ISODate): Promise<void>;
  bulkRefresh(dates: ISODate[]): Promise<void>;
  getYearPixelMap(year: string): Promise<YearPixelMap>;
  countTotalDays(): Promise<number>;
}
