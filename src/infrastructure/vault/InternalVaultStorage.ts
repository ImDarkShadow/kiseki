import RNFS from 'react-native-fs';

export class InternalVaultStorage {
  readonly displayName = 'On This Device';
  private readonly root = `${RNFS.DocumentDirectoryPath}/vault`;

  async getVaultRoot()    { return this.root; }
  async getMetaPath()     { return `${this.root}/vault.meta`; }
  async getDbPath()       { return `${this.root}/vault.db`; }
  async getOriginalsDir() { return `${this.root}/media/originals`; }
  async isAccessible()    { return true; }

  async vaultExists(): Promise<boolean> {
    return RNFS.exists(`${this.root}/vault.meta`);
  }

  async ensureMediaDir(): Promise<string> {
    const dir = `${this.root}/media/originals`;
    const exists = await RNFS.exists(dir);
    if (!exists) {
      await RNFS.mkdir(dir);
    }
    return dir;
  }

  async getMediaFilePath(fileName: string): Promise<string> {
    const dir = await this.ensureMediaDir();
    return `${dir}/${fileName}`;
  }

  async deleteEncryptedMediaFile(fileName: string): Promise<void> {
    const path = await this.getMediaFilePath(fileName);
    if (await RNFS.exists(path)) {
      await RNFS.unlink(path);
    }
  }

  async initialize(): Promise<void> {
    await RNFS.mkdir(this.root);
    await this.ensureMediaDir();
  }
}
