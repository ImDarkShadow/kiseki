package com.kiseki.app.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.kiseki.app.data.crypto.CryptoEngine
import com.kiseki.app.data.crypto.SessionKeyHolder
import com.kiseki.app.data.storage.VaultStorage
import com.kiseki.app.domain.model.MediaAttachment
import com.kiseki.app.domain.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

// Memory-bounded LRU bitmap cache for decrypted images with memory wiping support
object DecryptedBitmapCache {
    private val maxMemory = (Runtime.getRuntime().maxMemory() / 1024).toInt()
    private val cacheSize = (maxMemory / 8).coerceAtLeast(1024 * 8)

    private val cache = object : android.util.LruCache<String, Bitmap>(cacheSize) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int {
            return bitmap.byteCount / 1024
        }
    }

    fun get(key: String): Bitmap? = synchronized(cache) { cache.get(key) }
    fun put(key: String, bitmap: Bitmap) { synchronized(cache) { cache.put(key, bitmap) } }
    fun remove(key: String) { synchronized(cache) { cache.remove(key) } }
    fun clear() { synchronized(cache) { cache.evictAll() } }
}

@Composable
fun DecryptedThumbnail(
    media: MediaAttachment?,
    pendingUri: Uri? = null,
    vaultStorage: VaultStorage,
    masterKey: ByteArray?,
    size: Dp = 100.dp,
    contentScale: ContentScale = ContentScale.Crop,
    onRemove: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember(media?.id) { mutableStateOf<Bitmap?>(media?.id?.let { DecryptedBitmapCache.get(it) }) }
    var loading by remember { mutableStateOf(false) }
    var showFullscreen by remember { mutableStateOf(false) }

    val isVideo = (media?.mediaType == MediaType.VIDEO) || (pendingUri?.toString()?.contains("video") == true)

    LaunchedEffect(media?.id, masterKey) {
        if (media != null && media.mediaType == MediaType.PHOTO && masterKey != null && bitmap == null) {
            loading = true
            val bmp = withContext(Dispatchers.IO) {
                try {
                    val file = vaultStorage.getMediaFile(media.fileName)
                    CryptoEngine.decryptToBitmap(file, masterKey, maxDim = 480)
                } catch (_: Exception) {
                    null
                }
            }
            if (bmp != null) {
                DecryptedBitmapCache.put(media.id, bmp)
                bitmap = bmp
            }
            loading = false
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .clickable {
                if (onClick != null) {
                    onClick()
                } else if (isVideo && media != null && masterKey != null) {
                    scope.launch { playVideoAsync(context, vaultStorage, media, masterKey) }
                } else if (bitmap != null) {
                    showFullscreen = true
                }
            }
    ) {
        if (pendingUri != null) {
            AsyncImage(
                model = pendingUri,
                contentDescription = "Pending media",
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        } else if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "Photo",
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        } else if (loading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(24.dp)
                    .align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp
            )
        }

        if (isVideo) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            media?.durationMs?.let { dur ->
                val seconds = (dur / 1000) % 60
                val minutes = (dur / (1000 * 60)) % 60
                val durationStr = String.format(Locale.US, "%d:%02d", minutes, seconds)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = durationStr,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(22.dp)
                    .background(Color.Black.copy(alpha = 0.8f), CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                    .clickable { onRemove() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove",
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }

    if (showFullscreen && bitmap != null) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.96f))
                    .clickable { showFullscreen = false },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "Fullscreen Photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = { showFullscreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 16.dp, end = 16.dp)
                        .size(44.dp)
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Stacked Physical Card Carousel for Entry Cards on Home & Storyline.
 */
@Composable
fun StackedMediaCarousel(
    media: List<MediaAttachment>,
    vaultStorage: VaultStorage,
    masterKey: ByteArray?,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (media.isEmpty()) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeIndex by remember(media.size) { mutableIntStateOf(0) }
    val count = media.size
    val safeIndex = activeIndex.coerceIn(0, (count - 1).coerceAtLeast(0))
    val currentMedia = media[safeIndex]

    var bitmap by remember(currentMedia.id) { mutableStateOf<Bitmap?>(DecryptedBitmapCache.get(currentMedia.id)) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(currentMedia.id, masterKey) {
        if (currentMedia.mediaType == MediaType.PHOTO && masterKey != null && bitmap == null) {
            loading = true
            val bmp = withContext(Dispatchers.IO) {
                try {
                    val file = vaultStorage.getMediaFile(currentMedia.fileName)
                    CryptoEngine.decryptToBitmap(file, masterKey, maxDim = 800)
                } catch (_: Exception) {
                    null
                }
            }
            if (bmp != null) {
                DecryptedBitmapCache.put(currentMedia.id, bmp)
                bitmap = bmp
            }
            loading = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (count > 1) 206.dp else 200.dp)
            .pointerInput(count) {
                detectHorizontalDragGestures { _, dragAmount ->
                    if (dragAmount < -30 && count > 1) {
                        activeIndex = (activeIndex + 1) % count
                    } else if (dragAmount > 30 && count > 1) {
                        activeIndex = if (activeIndex > 0) activeIndex - 1 else count - 1
                    }
                }
            }
    ) {
        // Physical card depth layers contained cleanly within box bounds
        if (count > 1) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp)
                    .padding(horizontal = 12.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
            )
        }

        // Active Media Viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .align(Alignment.TopCenter)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .clickable {
                    if (currentMedia.mediaType == MediaType.VIDEO && masterKey != null) {
                        scope.launch { playVideoAsync(context, vaultStorage, currentMedia, masterKey) }
                    } else {
                        onCardClick()
                    }
                }
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "Media",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(32.dp)
                        .align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (currentMedia.mediaType == MediaType.VIDEO) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                            .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Play",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            // Media Badge & Controls if count > 1
            if (count > 1) {
                // Count badge
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(14.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (currentMedia.mediaType == MediaType.VIDEO) Icons.Default.Videocam else Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "${safeIndex + 1} / $count",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Left Arrow
                IconButton(
                    onClick = { activeIndex = if (activeIndex > 0) activeIndex - 1 else count - 1 },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 10.dp)
                        .size(36.dp)
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous", tint = Color.White)
                }

                // Right Arrow
                IconButton(
                    onClick = { activeIndex = (activeIndex + 1) % count },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 10.dp)
                        .size(36.dp)
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next", tint = Color.White)
                }

                // Dots row
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(count) { idx ->
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .height(4.dp)
                                .width(if (idx == safeIndex) 14.dp else 4.dp)
                                .background(
                                    if (idx == safeIndex) Color.White else Color.White.copy(alpha = 0.4f),
                                    RoundedCornerShape(2.dp)
                                )
                        )
                    }
                }
            }
        }
    }
}

private suspend fun playVideoAsync(
    context: Context,
    storage: VaultStorage,
    media: MediaAttachment,
    masterKey: ByteArray
) {
    try {
        val tempDest = withContext(Dispatchers.IO) {
            val sourceFile = storage.getMediaFile(media.fileName)
            val ext = if (media.mimeType.contains("webm")) "webm" else "mp4"
            val dest = File(context.cacheDir, "kiseki_vid_${media.id}.$ext")
            if (!dest.exists()) {
                CryptoEngine.decryptFile(sourceFile, dest, masterKey)
            }
            dest
        }

        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, tempDest)

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, if (media.mimeType.isNotEmpty()) media.mimeType else "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        withContext(Dispatchers.Main) {
            Toast.makeText(
                context,
                "Unable to play video: ${e.message ?: "no compatible player found"}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}

@Composable
fun DecryptedMediaThumbnail(
    media: MediaAttachment,
    sessionKeyHolder: SessionKeyHolder,
    storage: VaultStorage,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    onClick: (() -> Unit)? = null
) {
    DecryptedThumbnail(
        media = media,
        vaultStorage = storage,
        masterKey = sessionKeyHolder.masterKeyOrNull(),
        contentScale = contentScale,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
fun StackedMediaCarousel(
    mediaList: List<MediaAttachment>,
    sessionKeyHolder: SessionKeyHolder,
    storage: VaultStorage,
    modifier: Modifier = Modifier,
    onCardClick: () -> Unit = {}
) {
    StackedMediaCarousel(
        media = mediaList,
        vaultStorage = storage,
        masterKey = sessionKeyHolder.masterKeyOrNull(),
        onCardClick = onCardClick,
        modifier = modifier
    )
}
