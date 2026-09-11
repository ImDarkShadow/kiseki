import { getCachedDecryptedUri, cacheDecryptedMemory, purgeMediaCache } from '../src/shared/utils/mediaCache';

describe('mediaCache (In-Memory Only)', () => {
  beforeEach(async () => {
    await purgeMediaCache();
  });

  test('caches decrypted data URI in memory and returns it on hit', async () => {
    const fileName = 'photo_123.enc';
    const dataUri = 'data:image/jpeg;base64,dGVzdGRhdGE=';

    // Initially null
    const initial = await getCachedDecryptedUri(fileName);
    expect(initial).toBeNull();

    // Cache in volatile memory
    const cached = await cacheDecryptedMemory(fileName, dataUri);
    expect(cached).toBe(dataUri);

    // Subsequent retrieval is a cache hit
    const hit = await getCachedDecryptedUri(fileName);
    expect(hit).toBe(dataUri);
  });

  test('purgeMediaCache clears all volatile in-memory entries on vault lock', async () => {
    await cacheDecryptedMemory('photo_456.enc', 'data:image/jpeg;base64,YWJj');
    await purgeMediaCache();

    const afterPurge = await getCachedDecryptedUri('photo_456.enc');
    expect(afterPurge).toBeNull();
  });
});
