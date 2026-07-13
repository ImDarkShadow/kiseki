// src/domain/repositories/IMediaRepository.ts
import type { MediaAttachment, UUID } from '../entities';

export interface IMediaRepository {
  findByEntryId(entryId: UUID): Promise<MediaAttachment[]>;
  findById(id: UUID): Promise<MediaAttachment | null>;
  save(media: MediaAttachment): Promise<void>;
  softDelete(id: UUID, deletedAt: string): Promise<void>;
}
