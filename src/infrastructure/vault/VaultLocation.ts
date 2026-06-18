// src/infrastructure/vault/VaultLocation.ts

export enum VaultLocation {
  /** Default: Android app private storage */
  InternalPrivate = 'internal_private',
  /** Android Storage Access Framework — user-picked folder */
  SAF = 'saf',
  /** Syncthing-managed folder */
  Syncthing = 'syncthing',
  /** Nextcloud Desktop Sync folder */
  Nextcloud = 'nextcloud',
  /** Google Drive local cache folder */
  GoogleDrive = 'google_drive',
  /** External SD card */
  ExternalSD = 'external_sd',
}
