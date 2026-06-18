// src/domain/usecases/journal/UpdateEntryUseCase.ts
import type { IJournalRepository } from '@domain/repositories/IJournalRepository';
import type { IDailySummaryRepository } from '@domain/repositories/IDailySummaryRepository';
import type { JournalEntry } from '@domain/entities';
import { nowISO, countWords } from '@shared/utils/dateHelpers';

export interface UpdateEntryInput {
  id: string;
  title?: string | null;
  body?: string;
}

export class UpdateEntryUseCase {
  constructor(
    private readonly journal: IJournalRepository,
    private readonly summary: IDailySummaryRepository,
  ) {}

  async execute(input: UpdateEntryInput): Promise<JournalEntry> {
    const existing = await this.journal.findById(input.id);
    if (!existing) throw new Error(`Entry ${input.id} not found`);

    const body = input.body ?? existing.body;
    const updated: JournalEntry = {
      ...existing,
      title:     input.title !== undefined ? (input.title?.trim() || null) : existing.title,
      body,
      wordCount: countWords(body),
      updatedAt: nowISO(),
    };
    await this.journal.save(updated);
    await this.summary.refresh(updated.date);
    return updated;
  }
}
