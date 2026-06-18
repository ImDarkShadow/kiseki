// src/domain/usecases/journal/DeleteEntryUseCase.ts
import type { IJournalRepository } from '@domain/repositories/IJournalRepository';
import type { IDailySummaryRepository } from '@domain/repositories/IDailySummaryRepository';
import { nowISO } from '@shared/utils/dateHelpers';

export class DeleteEntryUseCase {
  constructor(
    private readonly journal: IJournalRepository,
    private readonly summary: IDailySummaryRepository,
  ) {}

  async execute(id: string): Promise<void> {
    const entry = await this.journal.findById(id);
    if (!entry) return; // idempotent
    const deletedAt = nowISO();
    await this.journal.softDelete(id, deletedAt);
    await this.summary.refresh(entry.date);
  }
}
