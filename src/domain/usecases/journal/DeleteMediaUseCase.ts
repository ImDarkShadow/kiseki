// src/domain/usecases/journal/DeleteMediaUseCase.ts
import type { IMediaRepository } from '../../repositories/IMediaRepository';
import type { UUID } from '../../entities';
import type { IVaultStorage } from '../../../infrastructure/vault/IVaultStorage';

export class DeleteMediaUseCase {
  constructor(
    private readonly mediaRepo: IMediaRepository,
    private readonly vaultStorage: IVaultStorage
  ) {}

  async execute(mediaId: UUID): Promise<void> {
    const media = await this.mediaRepo.findById(mediaId);
    if (!media) return;

    const now = new Date().toISOString();
    await this.mediaRepo.softDelete(mediaId, now);

    // Physically delete the file from the vault to save space
    try {
      await this.vaultStorage.deleteMediaFile(media.fileName);
    } catch (e) {
      console.warn('Failed to delete physical media file', e);
    }
  }
}
