// src/domain/usecases/mood/SetMoodUseCase.ts
import type { IMoodRepository } from '@domain/repositories/IMoodRepository';
import type { IDailySummaryRepository } from '@domain/repositories/IDailySummaryRepository';
import type { MoodRecord, MoodLevel } from '@domain/entities';
import { MOOD_PALETTE } from '@domain/entities';
import { generateId } from '@shared/utils/uuid';
import { nowISO } from '@shared/utils/dateHelpers';

export interface SetMoodInput {
  date: string;
  mood: MoodLevel;
  note?: string;
  color?: string;  // optional custom color; defaults to palette
  entryId?: string;
}

export class SetMoodUseCase {
  constructor(
    private readonly moodRepo: IMoodRepository,
    private readonly summary: IDailySummaryRepository,
  ) {}

  async execute(input: SetMoodInput): Promise<MoodRecord> {
    const existing = await this.moodRepo.findByDate(input.date);
    const now = nowISO();

    const record: MoodRecord = {
      id:        existing?.id ?? generateId(),
      date:      input.date,
      mood:      input.mood,
      color:     input.color ?? MOOD_PALETTE[input.mood],
      note:      input.note?.trim() ?? null,
      entryId:   input.entryId ?? null,
      createdAt: existing?.createdAt ?? now,
      updatedAt: now,
      deletedAt: null,
    };
    await this.moodRepo.save(record);
    await this.summary.refresh(input.date);
    return record;
  }
}
