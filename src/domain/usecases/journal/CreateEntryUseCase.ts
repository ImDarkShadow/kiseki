// src/domain/usecases/journal/CreateEntryUseCase.ts
import type { IJournalRepository } from '@domain/repositories/IJournalRepository';
import type { IDailySummaryRepository } from '@domain/repositories/IDailySummaryRepository';
import type { JournalEntry, EntryType } from '@domain/entities';
import { generateId } from '@shared/utils/uuid';
import { nowISO, todayLocalDate, countWords } from '@shared/utils/dateHelpers';

export interface CreateEntryInput {
  date: string;
  title?: string;
  body: string;
  entryType?: EntryType;
}

export class CreateEntryUseCase {
  constructor(
    private readonly journal: IJournalRepository,
    private readonly summary: IDailySummaryRepository,
  ) {}

  async execute(input: CreateEntryInput): Promise<JournalEntry> {
    const now = nowISO();
    const entry: JournalEntry = {
      id: generateId(),
      date: input.date,
      title: input.title?.trim() || null,
      body: input.body,
      wordCount: countWords(input.body),
      entryType: input.entryType ?? 'journal',
      localDate: todayLocalDate(),
      createdAt: now,
      updatedAt: now,
      deletedAt: null,
      media: [],
      tags: [],
    };
    await this.journal.save(entry);
    await this.summary.refresh(entry.date);
    return entry;
  }
}
