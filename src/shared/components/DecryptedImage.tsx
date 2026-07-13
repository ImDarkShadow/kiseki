// src/shared/components/DecryptedImage.tsx
import React, { useEffect, useState } from 'react';
import { Image, ActivityIndicator, View, StyleSheet, type StyleProp, type ImageStyle } from 'react-native';
import { vaultStorage, cryptoService, keychainService } from '@di/container';

import type { ImageResizeMode, StyleProp, ImageStyle } from 'react-native';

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
        const encryptedBlob = await vaultStorage.readEncryptedMediaFile(fileName);
        const plaintextBuffer = await cryptoService.decryptMedia(encryptedBlob, keychainService.mediaKey);
        const base64 = plaintextBuffer.toString('base64');
        if (mounted) {
          setUri(`data:${mimeType};base64,${base64}`);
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
        {/* Placeholder for broken image */}
      </View>
    );
  }

  if (!uri) {
    return (
      <View style={[styles.fallback, style]}>
        <ActivityIndicator size="small" />
      </View>
    );
  }

  return <Image source={{ uri }} style={style} resizeMode={resizeMode} />;
}

const styles = StyleSheet.create({
  fallback: {
    backgroundColor: '#333',
    justifyContent: 'center',
    alignItems: 'center',
  },
});
