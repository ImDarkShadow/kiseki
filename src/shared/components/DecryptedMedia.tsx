// src/shared/components/DecryptedMedia.tsx
import React, { useState, useEffect, useCallback, memo } from 'react';
import {
  View,
  Text,
  Image,
  StyleSheet,
  TouchableOpacity,
  ActivityIndicator,
  Modal,
  Alert,
  useWindowDimensions,
  type StyleProp,
  type ViewStyle,
  type ImageStyle,
} from 'react-native';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import RNFS from 'react-native-fs';
import type { MediaAttachment } from '@domain/entities';
import type { Asset } from 'react-native-image-picker';
import { NativeCrypto } from '@infra/crypto/NativeCryptoBridge';
import { keychainService, vaultStorage } from '@di/container';
import { COLORS } from '@presentation/theme/colors';

// In-memory volatile cache for decrypted base64 image strings (bounded to 25 items max)
const MAX_CACHE_ENTRIES = 25;
const memoryImageCache = new Map<string, string>();

function setCachedImage(id: string, base64: string): void {
  if (memoryImageCache.has(id)) {
    memoryImageCache.delete(id);
  } else if (memoryImageCache.size >= MAX_CACHE_ENTRIES) {
    const oldestKey = memoryImageCache.keys().next().value;
    if (oldestKey) memoryImageCache.delete(oldestKey);
  }
  memoryImageCache.set(id, base64);
}

export function clearMediaMemoryCache(): void {
  memoryImageCache.clear();
}

/**
 * Cleans temporary decrypted video files in the app's cache directory.
 * Call this when locking the vault or during app teardown.
 */
export async function cleanDecryptedVideoCache(): Promise<void> {
  try {
    const files = await RNFS.readDir(RNFS.CachesDirectoryPath);
    for (const f of files) {
      if (f.name.startsWith('kiseki_vid_')) {
        await RNFS.unlink(f.path).catch(() => {});
      }
    }
  } catch {
    // Ignore cache cleanup errors
  }
}

export interface DecryptedMediaProps {
  media?: MediaAttachment | undefined;
  pendingAsset?: Asset | undefined;
  style?: StyleProp<ViewStyle> | undefined;
  imageStyle?: StyleProp<ImageStyle> | undefined;
  size?: number | undefined;
  width?: number | string | undefined;
  height?: number | string | undefined;
  onPress?: (() => void) | undefined;
  onRemove?: (() => void) | undefined;
  showPlayIcon?: boolean | undefined;
}

function formatDuration(durationMs: number | null | undefined): string {
  if (!durationMs || durationMs <= 0) return '';
  const totalSeconds = Math.floor(durationMs / 1000);
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${minutes}:${seconds < 10 ? '0' : ''}${seconds}`;
}

export const DecryptedMedia = memo(function DecryptedMedia({
  media,
  pendingAsset,
  style,
  imageStyle,
  size = 110,
  width,
  height,
  onPress,
  onRemove,
  showPlayIcon = true,
}: DecryptedMediaProps) {
  const { width: screenWidth, height: screenHeight } = useWindowDimensions();
  const itemWidth = (width !== undefined ? width : size) as any;
  const itemHeight = (height !== undefined ? height : size) as any;

  const [base64Uri, setBase64Uri] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [playingVideo, setPlayingVideo] = useState(false);
  const [fullscreenVisible, setFullscreenVisible] = useState(false);
  const [loadError, setLoadError] = useState(false);

  const isVideo =
    (media && media.mediaType === 'video') ||
    (pendingAsset && (pendingAsset.type?.startsWith('video/') || pendingAsset.duration !== undefined));

  // Load and decrypt photo if it is a saved vault attachment
  useEffect(() => {
    if (!media || media.mediaType !== 'photo') return;

    if (memoryImageCache.has(media.id)) {
      setBase64Uri(memoryImageCache.get(media.id)!);
      return;
    }

    let isMounted = true;
    setLoading(true);
    setLoadError(false);

    (async () => {
      try {
        if (!keychainService.isUnlocked) return;
        const keyHex = keychainService.masterKey.toString('hex');
        const filePath = await vaultStorage.getMediaFilePath(media.fileName);
        const base64 = await NativeCrypto.decryptToMemory(filePath, keyHex);
        if (isMounted) {
          setCachedImage(media.id, base64);
          setBase64Uri(base64);
        }
      } catch (err) {
        console.warn('DecryptedMedia decryption error:', err);
        if (isMounted) setLoadError(true);
      } finally {
        if (isMounted) setLoading(false);
      }
    })();

    return () => {
      isMounted = false;
    };
  }, [media]);

  // Handle Video Playback
  const handlePlayVideo = useCallback(async () => {
    if (pendingAsset?.uri) {
      try {
        await NativeCrypto.viewFile(pendingAsset.uri, pendingAsset.type || 'video/mp4');
      } catch (err: any) {
        Alert.alert('Unable to play video', err?.message || String(err));
      }
      return;
    }

    if (!media) return;

    try {
      setPlayingVideo(true);
      const keyHex = keychainService.masterKey.toString('hex');
      const sourcePath = await vaultStorage.getMediaFilePath(media.fileName);
      const ext = media.mimeType?.includes('webm') ? 'webm' : 'mp4';
      const tempDest = `${RNFS.CachesDirectoryPath}/kiseki_vid_${media.id}.${ext}`;

      // Decrypt to cache if not already decrypted
      const exists = await RNFS.exists(tempDest);
      if (!exists) {
        await NativeCrypto.decryptFile(sourcePath, tempDest, keyHex);
      }

      await NativeCrypto.viewFile(tempDest, media.mimeType || 'video/mp4');
    } catch (err: any) {
      Alert.alert('Unable to play video', err?.message || String(err));
    } finally {
      setPlayingVideo(false);
    }
  }, [media, pendingAsset]);

  const handlePress = useCallback(() => {
    if (onPress) {
      onPress();
      return;
    }

    if (isVideo) {
      handlePlayVideo();
    } else {
      setFullscreenVisible(true);
    }
  }, [onPress, isVideo, handlePlayVideo]);

  const imageSource = pendingAsset?.uri
    ? { uri: pendingAsset.uri }
    : base64Uri
    ? { uri: `data:${media?.mimeType || 'image/jpeg'};base64,${base64Uri}` }
    : null;

  const durationStr = isVideo
    ? formatDuration(media?.durationMs ?? (pendingAsset?.duration ? pendingAsset.duration * 1000 : null))
    : '';

  return (
    <View style={[styles.container, { width: itemWidth, height: itemHeight }, style]}>
      <TouchableOpacity
        style={styles.touchable}
        onPress={handlePress}
        activeOpacity={0.85}
        accessibilityRole={isVideo ? 'button' : 'image'}
        accessibilityLabel={
          isVideo
            ? `Play video attachment${durationStr ? `, duration ${durationStr}` : ''}`
            : 'View photo attachment'
        }
      >
        {isVideo ? (
          /* Video Thumbnail Container */
          <View style={[styles.videoContainer, { width: itemWidth, height: itemHeight }]}>
            {/* If there's a pending video asset with a uri or poster */}
            {pendingAsset?.uri ? (
              <Image
                source={{ uri: pendingAsset.uri }}
                style={[styles.image, { width: itemWidth, height: itemHeight }, imageStyle]}
                resizeMode="cover"
              />
            ) : null}

            <View style={styles.videoOverlay}>
              {playingVideo ? (
                <ActivityIndicator size="small" color={COLORS.primary} />
              ) : (
                showPlayIcon && (
                  <View style={styles.playIconBadge}>
                    <MaterialIcons name="play-arrow" size={typeof itemWidth === 'number' && itemWidth > 100 ? 28 : 20} color="#ffffff" />
                  </View>
                )
              )}

              {durationStr ? (
                <View style={styles.durationBadge}>
                  <Text style={styles.durationText}>{durationStr}</Text>
                </View>
              ) : (
                <View style={styles.videoTagBadge}>
                  <MaterialIcons name="videocam" size={12} color="#ffffff" />
                </View>
              )}
            </View>
          </View>
        ) : (
          /* Photo Container */
          <View style={[styles.photoContainer, { width: itemWidth, height: itemHeight }]}>
            {loading && (
              <View style={[styles.centerPlaceholder, { width: itemWidth, height: itemHeight }]}>
                <ActivityIndicator size="small" color={COLORS.primary} />
              </View>
            )}

            {loadError && !loading && (
              <View style={[styles.centerPlaceholder, { width: itemWidth, height: itemHeight }]}>
                <MaterialIcons name="broken-image" size={24} color={COLORS.error} />
                <Text style={styles.errorText}>Failed</Text>
              </View>
            )}

            {imageSource && !loadError && (
              <Image
                source={imageSource}
                style={[styles.image, { width: itemWidth, height: itemHeight }, imageStyle]}
                resizeMode="cover"
              />
            )}
          </View>
        )}
      </TouchableOpacity>

      {/* Remove Button for Editor */}
      {onRemove && (
        <TouchableOpacity
          style={styles.removeBtn}
          onPress={onRemove}
          activeOpacity={0.7}
          accessibilityLabel="Remove media"
        >
          <MaterialIcons name="close" size={14} color="#ffffff" />
        </TouchableOpacity>
      )}

      {/* Fullscreen Photo Modal */}
      {fullscreenVisible && imageSource && (
        <Modal
          visible={fullscreenVisible}
          transparent
          animationType="fade"
          onRequestClose={() => setFullscreenVisible(false)}
        >
          <View style={styles.fullscreenBackdrop}>
            <TouchableOpacity
              style={styles.fullscreenCloseBtn}
              onPress={() => setFullscreenVisible(false)}
              accessibilityLabel="Close full screen image"
            >
              <MaterialIcons name="close" size={26} color="#ffffff" />
            </TouchableOpacity>

            <Image
              source={imageSource}
              style={[styles.fullscreenImage, { width: screenWidth, height: screenHeight * 0.85 }]}
              resizeMode="contain"
            />
          </View>
        </Modal>
      )}
    </View>
  );
});

const styles = StyleSheet.create({
  container: {
    borderRadius: 12,
    overflow: 'hidden',
    backgroundColor: COLORS.surfaceContainer,
    marginRight: 10,
    position: 'relative',
  },
  touchable: {
    flex: 1,
  },
  photoContainer: {
    flex: 1,
    justifyContent: 'center',
    alignItems: 'center',
    backgroundColor: COLORS.surfaceContainer,
  },
  videoContainer: {
    flex: 1,
    backgroundColor: '#1a1829',
    justifyContent: 'center',
    alignItems: 'center',
    position: 'relative',
  },
  image: {
    borderRadius: 12,
  },
  centerPlaceholder: {
    position: 'absolute',
    justifyContent: 'center',
    alignItems: 'center',
    backgroundColor: COLORS.surfaceContainer,
  },
  errorText: {
    fontSize: 10,
    color: COLORS.error,
    marginTop: 2,
    fontWeight: '500',
  },
  videoOverlay: {
    ...StyleSheet.absoluteFill,
    backgroundColor: 'rgba(10, 8, 20, 0.45)',
    justifyContent: 'center',
    alignItems: 'center',
    borderRadius: 12,
  },
  playIconBadge: {
    width: 38,
    height: 38,
    borderRadius: 19,
    backgroundColor: 'rgba(0, 0, 0, 0.65)',
    justifyContent: 'center',
    alignItems: 'center',
    borderWidth: 1.5,
    borderColor: 'rgba(255, 255, 255, 0.4)',
  },
  durationBadge: {
    position: 'absolute',
    bottom: 6,
    right: 6,
    backgroundColor: 'rgba(0, 0, 0, 0.75)',
    paddingHorizontal: 6,
    paddingVertical: 2,
    borderRadius: 6,
  },
  durationText: {
    color: '#ffffff',
    fontSize: 10,
    fontWeight: '700',
    letterSpacing: 0.3,
  },
  videoTagBadge: {
    position: 'absolute',
    bottom: 6,
    right: 6,
    backgroundColor: 'rgba(0, 0, 0, 0.75)',
    padding: 4,
    borderRadius: 6,
  },
  removeBtn: {
    position: 'absolute',
    top: 5,
    right: 5,
    width: 22,
    height: 22,
    borderRadius: 11,
    backgroundColor: 'rgba(20, 18, 30, 0.85)',
    justifyContent: 'center',
    alignItems: 'center',
    borderWidth: 1,
    borderColor: 'rgba(255, 255, 255, 0.3)',
    elevation: 3,
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 1 },
    shadowOpacity: 0.3,
    shadowRadius: 2,
  },
  fullscreenBackdrop: {
    flex: 1,
    backgroundColor: 'rgba(0, 0, 0, 0.95)',
    justifyContent: 'center',
    alignItems: 'center',
  },
  fullscreenCloseBtn: {
    position: 'absolute',
    top: 40,
    right: 20,
    zIndex: 10,
    padding: 10,
    backgroundColor: 'rgba(30, 30, 30, 0.7)',
    borderRadius: 20,
  },
  fullscreenImage: {
    maxWidth: '100%',
    maxHeight: '100%',
  },
});
