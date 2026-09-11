// src/shared/utils/mediaCache.ts
/**
 * In-Memory Session Media Cache.
 *
 * Plaintext media is NEVER written to non-volatile disk/flash storage.
 * Decrypted data URIs are stored strictly in volatile RAM (Map) during the active
 * unlocked session and are completely purged upon vault lock.
 */

const inMemoryCache = new Map<string, string>();

/**
 * Retrieve decrypted in-memory data URI if available.
 */
export async function getCachedDecryptedUri(fileName: string): Promise<string | null> {
  return inMemoryCache.get(fileName) ?? null;
}

/**
 * Cache decrypted data URI in volatile RAM.
 */
export async function cacheDecryptedMemory(fileName: string, dataUri: string): Promise<string> {
  inMemoryCache.set(fileName, dataUri);
  return dataUri;
}

/**
 * Purge all in-memory decrypted media (called when vault is locked).
 */
export async function purgeMediaCache(): Promise<void> {
  inMemoryCache.clear();
}
