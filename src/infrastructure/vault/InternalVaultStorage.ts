// src/infrastructure/vault/InternalVaultStorage.ts
import RNFS from 'react-native-fs';
import type { IVaultStorage } from './IVaultStorage';
import { VaultLocation } from './VaultLocation';

export class InternalVaultStorage implements IVaultStorage {
  readonly location = VaultLocation.InternalPrivate;
  readonly displayName = 'On This Device';

  private readonly root = `${RNFS.DocumentDirectoryPath}/vault`;

  async getVaultRoot()    { return this.root; }
  async getMetaPath()     { return `${this.root}/vault.meta`; }
  async getDbPath()       { return `${this.root}/vault.db`; }
  async getMediaRoot()    { return `${this.root}/media`; }
  async getOriginalsDir() { return `${this.root}/media/originals`; }
  async getThumbnailsDir(){ return `${this.root}/media/thumbnails`; }
  async isAccessible()    { return true; }

  async vaultExists(): Promise<boolean> {
    return RNFS.exists(`${this.root}/vault.meta`);
  }

  async initialize(): Promise<void> {
    await RNFS.mkdir(`${this.root}/media/originals`);
    await RNFS.mkdir(`${this.root}/media/thumbnails`);
  }

  async writeMediaFile(fileName: string, sourcePath: string): Promise<string> {
    const dest = `${this.root}/media/originals/${fileName}`;
    await RNFS.copyFile(sourcePath, dest);
    return dest;
  }

  async readMediaFile(fileName: string): Promise<string> {
    return `${this.root}/media/originals/${fileName}`;
  }

  async deleteMediaFile(fileName: string): Promise<void> {
    const path = `${this.root}/media/originals/${fileName}`;
    const exists = await RNFS.exists(path);
    if (exists) await RNFS.unlink(path);
  }

  async listMediaFiles(): Promise<string[]> {
    const dir = `${this.root}/media/originals`;
    const exists = await RNFS.exists(dir);
    if (!exists) return [];
    const items = await RNFS.readDir(dir);
    return items.map(i => i.name);
  }
}
