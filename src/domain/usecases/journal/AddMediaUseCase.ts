// src/domain/usecases/journal/AddMediaUseCase.ts
import { v4 as uuidv4 } from 'uuid';
import type { IMediaRepository } from '../../repositories/IMediaRepository';
import type { MediaAttachment, MediaType, UUID } from '../../entities';

export interface AddMediaRequest {
  entryId: UUID;
  mediaType: MediaType;
  mimeType: string;
  fileName: string;
  fileSizeBytes: number;
  originalSizeBytes: number;
  width?: number | null;
  height?: number | null;
  durationMs?: number | null;
  sortOrder?: number | null;
}

export class AddMediaUseCase {
  constructor(private readonly mediaRepo: IMediaRepository) {}

  async execute(request: AddMediaRequest): Promise<MediaAttachment> {
    const now = new Date().toISOString();
    
    const media: MediaAttachment = {
      id: uuidv4(),
      entryId: request.entryId,
      mediaType: request.mediaType,
      mimeType: request.mimeType,
      fileName: request.fileName,
      fileSizeBytes: request.fileSizeBytes,
      originalSizeBytes: request.originalSizeBytes,
      width: request.width ?? null,
      height: request.height ?? null,
      durationMs: request.durationMs ?? null,
      thumbnailId: null,
      sortOrder: request.sortOrder ?? 0,
      createdAt: now,
      updatedAt: now,
      deletedAt: null,
    };

    await this.mediaRepo.save(media);
    return media;
  }
}
