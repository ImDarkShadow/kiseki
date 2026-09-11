// src/shared/components/DecryptedImage.tsx
import React, { useEffect, useState } from 'react';
import {
  Image,
  ActivityIndicator,
  View,
  StyleSheet,
  type StyleProp,
  type ImageStyle,
  type ImageResizeMode,
} from 'react-native';
import { vaultStorage, cryptoService, keychainService } from '@di/container';
import { getCachedDecryptedUri, cacheDecryptedMemory } from '@shared/utils/mediaCache';

interface Props {
  fileName: string;
  mimeType: string;
  style?: StyleProp<ImageStyle>;
  resizeMode?: ImageResizeMode;
}

export function DecryptedImage({ fileName, mimeType, style, resizeMode }: Props) {
  const [uri, setUri] = useState<string | null>(null);
  const [error, setError] = useState(false);

  useEffect(() => {
    let mounted = true;

    async function load() {
      try {
        // 1. Check session decrypted file/memory cache first
        const cached = await getCachedDecryptedUri(fileName);
        if (cached && mounted) {
          setUri(cached);
          return;
        }

        // 2. Cache miss: Decrypt directly into volatile RAM via CryptoService
        const originalsDir = await vaultStorage.getOriginalsDir();
        const filePath = `${originalsDir}/${fileName}`;
        const base64 = await cryptoService.decryptFileToMemory(filePath, keychainService.mediaKey);
        const dataUri = `data:${mimeType};base64,${base64}`;

        // 3. Store in volatile in-memory cache (never touches disk)
        await cacheDecryptedMemory(fileName, dataUri);
        if (mounted) {
          setUri(dataUri);
        }
      } catch (e) {
        console.warn('Failed to decrypt image', fileName, e);
        if (mounted) setError(true);
      }
    }

    load();
    return () => { mounted = false; };
  }, [fileName, mimeType]);

  if (error) {
    return (
      <View style={[styles.fallback, style]}>
        {/* Placeholder for broken/tampered image */}
      </View>
    );
  }

  if (!uri) {
    return (
      <View style={[styles.fallback, style]}>
        <ActivityIndicator size="small" color="#8e9192" />
      </View>
    );
  }

  return <Image source={{ uri }} style={style} resizeMode={resizeMode} />;
}

const styles = StyleSheet.create({
  fallback: {
    backgroundColor: '#1c1b1b',
    justifyContent: 'center',
    alignItems: 'center',
  },
});
