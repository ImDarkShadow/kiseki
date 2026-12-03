package com.kiseki.app.ui.screens.editor

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.kiseki.app.data.crypto.CryptoEngine
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.MediaAttachment
import com.kiseki.app.domain.model.MediaType
import com.kiseki.app.domain.model.MoodLevel
import com.kiseki.app.ui.components.DecryptedBitmapCache
import com.kiseki.app.ui.components.DecryptedMediaThumbnail
import com.kiseki.app.ui.components.KisekiSegmentedControl
import com.kiseki.app.ui.components.KisekiTagChip
import com.kiseki.app.ui.components.MarkdownView
import com.kiseki.app.ui.components.MoodSelectorRow
import com.kiseki.app.ui.components.StackedMediaCarousel
import com.kiseki.app.ui.theme.LocalIsDarkTheme
import com.kiseki.app.ui.theme.MoodColors
import com.kiseki.app.ui.theme.getDiaryTextStyle
import com.kiseki.app.ui.theme.getFontFamily
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.util.DateUtils
import com.kiseki.app.util.TextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private enum class ViewMode {
    EDIT, PREVIEW
}

private enum class PendingCameraAction {
    NONE, PHOTO, VIDEO
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryEditorScreen(
    date: String,
    entryId: String? = null,
    viewModel: VaultViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val diaryFont by viewModel.diaryFont.collectAsState()
    val isDark = LocalIsDarkTheme.current
    val customFont = getFontFamily(diaryFont)

    var viewMode by remember { mutableStateOf(ViewMode.EDIT) }
    var title by remember { mutableStateOf("") }
    var bodyValue by remember { mutableStateOf(TextFieldValue("")) }
    var selectedMood by remember { mutableStateOf<MoodLevel?>(null) }
    var selectedTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var existingMedia by remember { mutableStateOf<List<MediaAttachment>>(emptyList()) }
    var deletedMediaIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    var initialTitle by remember { mutableStateOf("") }
    var initialBody by remember { mutableStateOf("") }
    var initialTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var initialMood by remember { mutableStateOf<MoodLevel?>(null) }

    var isLoading by remember { mutableStateOf(entryId != null) }
    var isSaving by remember { mutableStateOf(false) }

    // Dialog states
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var newTagInput by remember { mutableStateOf("") }
    var showMediaSheet by remember { mutableStateOf(false) }

    // Temporary URI holders for camera capture
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraAction by remember { mutableStateOf(PendingCameraAction.NONE) }

    // Photo picker launcher
    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingUris = pendingUris + uris
        }
    }

    // Photo capture launcher
    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            tempCameraUri?.let { pendingUris = pendingUris + it }
        }
    }

    // Video capture launcher
    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        if (success) {
            tempCameraUri?.let { pendingUris = pendingUris + it }
        }
    }

    fun createTempUri(extension: String): Uri {
        val tempFile = File(context.cacheDir, "camera_${System.currentTimeMillis()}.$extension")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
    }

    // Camera permission launcher (automatically continues pending capture once granted)
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingCameraAction
        pendingCameraAction = PendingCameraAction.NONE
        if (granted) {
            when (action) {
                PendingCameraAction.PHOTO -> {
                    val uri = createTempUri("jpg")
                    tempCameraUri = uri
                    takePhotoLauncher.launch(uri)
                }
                PendingCameraAction.VIDEO -> {
                    val uri = createTempUri("mp4")
                    tempCameraUri = uri
                    captureVideoLauncher.launch(uri)
                }
                PendingCameraAction.NONE -> {}
            }
        } else {
            Toast.makeText(context, "Camera permission is required to capture media", Toast.LENGTH_SHORT).show()
        }
    }

    fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    // Load entry if editing
    LaunchedEffect(entryId) {
        if (entryId != null) {
            withContext(Dispatchers.IO) {
                val entry = viewModel.journalRepo.findById(entryId)
                val mood = viewModel.moodRepo.findByDate(date)
                withContext(Dispatchers.Main) {
                    if (entry != null) {
                        title = entry.title ?: ""
                        bodyValue = TextFieldValue(entry.body)
                        initialTitle = entry.title ?: ""
                        initialBody = entry.body
                        val loadedTags = entry.tags.map { it.name }
                        selectedTags = loadedTags
                        initialTags = loadedTags
                        existingMedia = entry.media
                    }
                    if (mood != null) {
                        selectedMood = mood.mood
                        initialMood = mood.mood
                    }
                    isLoading = false
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                val mood = viewModel.moodRepo.findByDate(date)
                withContext(Dispatchers.Main) {
                    if (mood != null) {
                        selectedMood = mood.mood
                        initialMood = mood.mood
                    }
                    isLoading = false
                }
            }
        }
    }

    fun hasUnsavedChanges(): Boolean {
        return title != initialTitle ||
                bodyValue.text != initialBody ||
                selectedTags != initialTags ||
                selectedMood != initialMood ||
                pendingUris.isNotEmpty() ||
                deletedMediaIds.isNotEmpty()
    }

    fun handleBack() {
        if (hasUnsavedChanges()) {
            showDiscardDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler {
        handleBack()
    }

    fun applyInlineFormat(prefix: String, suffix: String, defaultPlaceholder: String, isBlockPrefix: Boolean = false) {
        val currentText = bodyValue.text
        val selection = bodyValue.selection
        val selectedText = if (selection.start != selection.end) {
            currentText.substring(selection.min, selection.max)
        } else {
            defaultPlaceholder
        }
        val effectivePrefix = if (isBlockPrefix) {
            val needsNewline = selection.min > 0 && currentText[selection.min - 1] != '\n'
            if (needsNewline) "\n$prefix" else prefix
        } else {
            prefix
        }
        val formatted = "$effectivePrefix$selectedText$suffix"
        val newText = currentText.substring(0, selection.min) + formatted + currentText.substring(selection.max)
        val cursorAfter = selection.min + formatted.length
        bodyValue = TextFieldValue(
            text = newText,
            selection = androidx.compose.ui.text.TextRange(cursorAfter)
        )
    }

    fun executeSave() {
        val activeExistingCount = existingMedia.count { !deletedMediaIds.contains(it.id) }
        if (title.isBlank() && bodyValue.text.isBlank() && pendingUris.isEmpty() && activeExistingCount == 0) {
            Toast.makeText(context, "Entry cannot be empty", Toast.LENGTH_SHORT).show()
            return
        }

        isSaving = true
        coroutineScope.launch(Dispatchers.IO) {
            val encryptedFiles = mutableListOf<File>()
            try {
                val masterKey = viewModel.sessionKeyHolder.masterKeyOrNull()
                    ?: throw IllegalStateException("Session locked")

                val targetEntryId = entryId ?: UUID.randomUUID().toString()
                val cleanTitle = title.trim().ifBlank { null }
                val cleanBody = bodyValue.text.trim()

                // Encrypt pending media files before entering DB transaction
                val pendingAttachments = pendingUris.mapIndexed { idx, uri ->
                    val mediaId = UUID.randomUUID().toString()
                    val fileName = "$mediaId.enc"
                    val destFile = File(viewModel.storage.mediaDir, fileName)
                    val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val isVideo = mimeType.startsWith("video")

                    CryptoEngine.encryptFile(context, uri, destFile, masterKey)
                    encryptedFiles.add(destFile)

                    val encSize = destFile.length()
                    MediaAttachment(
                        id = mediaId,
                        entryId = targetEntryId,
                        mediaType = if (isVideo) MediaType.VIDEO else MediaType.PHOTO,
                        mimeType = mimeType,
                        fileName = fileName,
                        fileSizeBytes = encSize,
                        originalSizeBytes = encSize,
                        sortOrder = activeExistingCount + idx,
                        createdAt = DateUtils.nowISO(),
                        updatedAt = DateUtils.nowISO()
                    )
                }

                // Atomic DB persistence for entry, tags, media, mood, and daily summary
                val db = viewModel.dbManager.getDb()
                db.beginTransaction()
                try {
                    if (entryId != null) {
                        viewModel.journalRepo.updateEntry(
                            id = entryId,
                            title = cleanTitle,
                            body = cleanBody,
                            tags = selectedTags
                        )
                    } else {
                        viewModel.journalRepo.createEntry(
                            date = date,
                            title = cleanTitle,
                            body = cleanBody,
                            tags = selectedTags,
                            customId = targetEntryId
                        )
                    }

                    for (attachment in pendingAttachments) {
                        viewModel.mediaRepo.save(attachment)
                    }

                    for (delId in deletedMediaIds) {
                        viewModel.mediaRepo.delete(delId)
                        DecryptedBitmapCache.remove(delId)
                    }

                    selectedMood?.let {
                        viewModel.moodRepo.setMood(date, it)
                    }

                    viewModel.summaryRepo.refresh(date)
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }

                // Delete removed media files from disk after transaction succeeds
                for (delId in deletedMediaIds) {
                    val media = existingMedia.find { it.id == delId }
                    if (media != null) {
                        viewModel.storage.deleteMediaFile(media.fileName)
                    }
                }

                withContext(Dispatchers.Main) {
                    isSaving = false
                    onNavigateBack()
                }
            } catch (e: Exception) {
                // Clean up newly encrypted files if save failed
                for (f in encryptedFiles) {
                    try {
                        if (f.exists()) f.delete()
                    } catch (_: Exception) {}
                }
                withContext(Dispatchers.Main) {
                    isSaving = false
                    Toast.makeText(context, "Failed to save: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun executeDelete() {
        if (entryId == null) return
        isSaving = true
        coroutineScope.launch(Dispatchers.IO) {
            try {
                for (m in existingMedia) {
                    viewModel.storage.deleteMediaFile(m.fileName)
                    DecryptedBitmapCache.remove(m.id)
                }
                viewModel.journalRepo.permanentDelete(entryId)
                viewModel.summaryRepo.refresh(date)
                withContext(Dispatchers.Main) {
                    isSaving = false
                    onNavigateBack()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    isSaving = false
                    Toast.makeText(context, "Failed to delete: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    KisekiSegmentedControl(
                        options = listOf("Edit", "Preview"),
                        selectedIndex = if (viewMode == ViewMode.EDIT) 0 else 1,
                        onOptionSelected = { idx ->
                            viewMode = if (idx == 0) ViewMode.EDIT else ViewMode.PREVIEW
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { handleBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    if (entryId != null) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    IconButton(
                        onClick = { executeSave() },
                        enabled = !isSaving
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onSurface,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Save",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (viewMode == ViewMode.EDIT) {
                // Formatting toolbar anchored cleanly above keyboard or navigation bar (without double gap)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { showMediaSheet = true },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Attach Media",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { applyInlineFormat("**", "**", "bold") },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatBold,
                                contentDescription = "Bold",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { applyInlineFormat("*", "*", "italic") },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatItalic,
                                contentDescription = "Italic",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { applyInlineFormat("~~", "~~", "text") },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatStrikethrough,
                                contentDescription = "Strikethrough",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { applyInlineFormat("## ", "\n", "Heading", isBlockPrefix = true) },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Title,
                                contentDescription = "Heading",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { applyInlineFormat("> ", "\n", "Quote", isBlockPrefix = true) },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatQuote,
                                contentDescription = "Quote",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { applyInlineFormat("- ", "\n", "List item", isBlockPrefix = true) },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                contentDescription = "Bullet List",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (viewMode == ViewMode.PREVIEW) {
            // Live Markdown preview
            val activeExisting = existingMedia.filter { !deletedMediaIds.contains(it.id) }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = customFont,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Text(
                    text = "${DateUtils.formatLongDate(date)} · ${TextUtils.pluralize(DateUtils.countWords(bodyValue.text), "word")}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )

                if (selectedMood != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(MoodColors.getColor(selectedMood!!, isDark), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Mood: ${Constants.getMoodLabel(selectedMood!!)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }
                }

                if (selectedTags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        selectedTags.forEach { tag ->
                            KisekiTagChip(name = tag)
                        }
                    }
                }

                if (activeExisting.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    StackedMediaCarousel(
                        mediaList = activeExisting,
                        sessionKeyHolder = viewModel.sessionKeyHolder,
                        storage = viewModel.storage,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                    )
                }

                if (pendingUris.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pendingUris.forEach { uri ->
                            AsyncImage(
                                model = uri,
                                contentDescription = "Pending media",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                if (bodyValue.text.isBlank()) {
                    Text(
                        text = "Nothing written yet.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.outline
                        )
                    )
                } else {
                    MarkdownView(
                        content = bodyValue.text,
                        diaryFont = diaryFont
                    )
                }
            }
        } else {
            // Edit Mode
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                // Date & word count header
                val wc = DateUtils.countWords(bodyValue.text)
                val readTime = DateUtils.estimateReadingTime(wc)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = DateUtils.formatLongDate(date),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Text(
                        text = "${TextUtils.pluralize(wc, "word")} · $readTime min read",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.outline
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Mood selector row
                Text(
                    text = "MOOD FOR TODAY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                MoodSelectorRow(
                    selectedMood = selectedMood,
                    onMoodSelected = { level ->
                        selectedMood = if (selectedMood == level) null else level
                    }
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Tags Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TAGS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "+ Add Tag",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.clickable { showTagDialog = true }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                // Active Tags & Suggestions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    selectedTags.forEach { tag ->
                        KisekiTagChip(
                            name = tag,
                            isSelected = true,
                            onRemove = {
                                selectedTags = selectedTags.filter { it != tag }
                            }
                        )
                    }

                    Constants.SUGGESTED_TAGS.filter { !selectedTags.contains(it) }.forEach { suggestion ->
                        KisekiTagChip(
                            name = suggestion,
                            onClick = {
                                selectedTags = selectedTags + suggestion
                            }
                        )
                    }
                }

                // Media section if any
                val activeExistingMedia = existingMedia.filter { !deletedMediaIds.contains(it.id) }
                if (activeExistingMedia.isNotEmpty() || pendingUris.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "ATTACHED MEDIA (${activeExistingMedia.size + pendingUris.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Existing encrypted media
                        activeExistingMedia.forEach { media ->
                            Box(modifier = Modifier.size(80.dp)) {
                                DecryptedMediaThumbnail(
                                    media = media,
                                    sessionKeyHolder = viewModel.sessionKeyHolder,
                                    storage = viewModel.storage,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(22.dp)
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape)
                                        .clickable {
                                            deletedMediaIds = deletedMediaIds + media.id
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        // Pending captured/picked URIs
                        pendingUris.forEachIndexed { index, uri ->
                            Box(modifier = Modifier.size(80.dp)) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Pending media",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(22.dp)
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape)
                                        .clickable {
                                            pendingUris = pendingUris.toMutableList().also { it.removeAt(index) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Title Input
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = customFont,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { innerTextField ->
                        if (title.isEmpty()) {
                            Text(
                                text = "Title (optional)",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = customFont,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            )
                        }
                        innerTextField()
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    thickness = 1.dp
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Body Input
                val textStyle = getDiaryTextStyle(diaryFont).copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    lineHeight = 24.sp
                )

                BasicTextField(
                    value = bodyValue,
                    onValueChange = { bodyValue = it },
                    textStyle = textStyle,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 250.dp),
                    decorationBox = { innerTextField ->
                        if (bodyValue.text.isEmpty()) {
                            Text(
                                text = "Write your thoughts... Markdown supported",
                                style = textStyle.copy(color = MaterialTheme.colorScheme.outline)
                            )
                        }
                        innerTextField()
                    }
                )

                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }

    // Unsaved Changes Alert Dialog
    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Discard Changes?", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = { Text("You have unsaved edits in this entry. Are you sure you want to discard them?", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onNavigateBack()
                }) {
                    Text("Discard", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep Editing", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    // Delete Confirmation Dialog
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Delete Entry?", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = { Text("Are you sure you want to delete this memory? This cannot be undone.", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    executeDelete()
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    // Add Tag Dialog
    if (showTagDialog) {
        AlertDialog(
            onDismissRequest = {
                showTagDialog = false
                newTagInput = ""
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Add Tag", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = {
                OutlinedTextField(
                    value = newTagInput,
                    onValueChange = { newTagInput = it.trim().replace("#", "") },
                    placeholder = { Text("e.g. gratitude") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = newTagInput.trim().lowercase()
                    if (clean.isNotEmpty() && !selectedTags.contains(clean)) {
                        selectedTags = selectedTags + clean
                    }
                    newTagInput = ""
                    showTagDialog = false
                }) {
                    Text("Add", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    newTagInput = ""
                    showTagDialog = false
                }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    // Media Picker Bottom Sheet
    if (showMediaSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMediaSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Attach Media",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                Spacer(modifier = Modifier.height(16.dp))

                ListItem(
                    headlineContent = { Text("Choose from Gallery") },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            showMediaSheet = false
                            galleryPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                )

                ListItem(
                    headlineContent = { Text("Take Photo") },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            showMediaSheet = false
                            if (hasCameraPermission()) {
                                val uri = createTempUri("jpg")
                                tempCameraUri = uri
                                takePhotoLauncher.launch(uri)
                            } else {
                                pendingCameraAction = PendingCameraAction.PHOTO
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                )

                ListItem(
                    headlineContent = { Text("Record Video") },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            showMediaSheet = false
                            if (hasCameraPermission()) {
                                val uri = createTempUri("mp4")
                                tempCameraUri = uri
                                captureVideoLauncher.launch(uri)
                            } else {
                                pendingCameraAction = PendingCameraAction.VIDEO
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
