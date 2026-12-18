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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.kiseki.app.util.InlineStyle
import com.kiseki.app.util.MarkdownFormatter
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
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val diaryFont by viewModel.diaryFont.collectAsState()
    val isDark = LocalIsDarkTheme.current
    val customFont = getFontFamily(diaryFont)
    val bodyFocusRequester = remember { FocusRequester() }
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val surfaceHighColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val bodyVisualTransformation = remember(
        primaryColor,
        onSurfaceColor,
        onSurfaceVariantColor,
        outlineColor,
        surfaceHighColor
    ) {
        MarkdownFormatter.createVisualTransformation(
            primaryColor = primaryColor,
            onSurface = onSurfaceColor,
            onSurfaceVariant = onSurfaceVariantColor,
            outline = outlineColor,
            surfaceHigh = surfaceHighColor
        )
    }

    var viewMode by remember { mutableStateOf(ViewMode.EDIT) }
    var title by remember { mutableStateOf("") }
    var bodyValue by remember { mutableStateOf(TextFieldValue("")) }
    var selectedMood by remember { mutableStateOf<MoodLevel?>(null) }
    var selectedTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var vaultTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var existingMedia by remember { mutableStateOf<List<MediaAttachment>>(emptyList()) }
    var deletedMediaIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    var initialTitle by remember { mutableStateOf("") }
    var initialBody by remember { mutableStateOf("") }
    var initialTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var initialMood by remember { mutableStateOf<MoodLevel?>(null) }

    var isLoading by remember { mutableStateOf(entryId != null) }
    var isSaving by remember { mutableStateOf(false) }

    // Inline drawer & sheet states
    var showMoodPicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showTagSheet by remember { mutableStateOf(false) }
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
            viewModel.ignoreNextBackgroundLock()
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

    // Load entry & vault tags if editing
    LaunchedEffect(entryId) {
        withContext(Dispatchers.IO) {
            val allVaultTags = try {
                viewModel.journalRepo.getAllTags()
            } catch (_: Exception) {
                emptyList()
            }
            if (entryId != null) {
                val entry = viewModel.journalRepo.findById(entryId)
                val mood = viewModel.moodRepo.findByDate(date)
                withContext(Dispatchers.Main) {
                    vaultTags = allVaultTags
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
            } else {
                val mood = viewModel.moodRepo.findByDate(date)
                withContext(Dispatchers.Main) {
                    vaultTags = allVaultTags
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

    val activeFormats = remember(bodyValue) {
        MarkdownFormatter.detectActiveMarkdownState(bodyValue)
    }

    fun applyFormattingAction(action: () -> TextFieldValue) {
        try {
            bodyFocusRequester.requestFocus()
        } catch (_: Exception) {
        }
        showMoodPicker = false
        bodyValue = action()
    }

    fun executeSave() {
        if (isSaving) return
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

                    val mood = selectedMood
                    if (mood != null) {
                        viewModel.moodRepo.setMood(date, mood)
                    } else if (initialMood != null) {
                        viewModel.moodRepo.deleteMood(date)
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
                    viewModel.notifyVaultDataChanged()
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
        if (entryId == null || isSaving) return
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
                    viewModel.notifyVaultDataChanged()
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

    val activeExistingMedia = existingMedia.filter { !deletedMediaIds.contains(it.id) }
    val mediaCount = activeExistingMedia.size + pendingUris.size
    val canSaveEntry = title.isNotBlank() || bodyValue.text.isNotBlank() || mediaCount > 0
    val imeVisible = WindowInsets.isImeVisible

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
                            if (idx == 1) focusManager.clearFocus()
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
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Button(
                        onClick = { executeSave() },
                        enabled = canSaveEntry && !isSaving,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .height(34.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "Save",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.2.sp
                                )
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
                // Focused accessory bar: Media & Tags pinned left, formatting scrollable, Keyboard Hide pinned right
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
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Attach Media action with count indicator
                        Box {
                            IconButton(
                                onClick = { showMediaSheet = true },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = "Attach Media",
                                    tint = if (mediaCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (mediaCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(7.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                )
                            }
                        }

                        // Manage Tags action with dot indicator
                        Box {
                            IconButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    showTagSheet = true
                                },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tag,
                                    contentDescription = "Manage Tags",
                                    tint = if (selectedTags.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (selectedTags.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(7.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                )
                            }
                        }

                        VerticalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            thickness = 1.dp,
                            modifier = Modifier
                                .height(20.dp)
                                .padding(horizontal = 4.dp)
                        )

                        // Scrollable Markdown format actions (Bold, Italic, Strikethrough, Quote, Bullet List)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            FormatToolbarButton(
                                icon = Icons.Default.FormatBold,
                                contentDescription = "Bold",
                                isActive = activeFormats.isBold,
                                onClick = {
                                    applyFormattingAction {
                                        MarkdownFormatter.toggleInlineFormat(bodyValue, InlineStyle.BOLD)
                                    }
                                }
                            )
                            FormatToolbarButton(
                                icon = Icons.Default.FormatItalic,
                                contentDescription = "Italic",
                                isActive = activeFormats.isItalic,
                                onClick = {
                                    applyFormattingAction {
                                        MarkdownFormatter.toggleInlineFormat(bodyValue, InlineStyle.ITALIC)
                                    }
                                }
                            )
                            FormatToolbarButton(
                                icon = Icons.Default.FormatStrikethrough,
                                contentDescription = "Strikethrough",
                                isActive = activeFormats.isStrikethrough,
                                onClick = {
                                    applyFormattingAction {
                                        MarkdownFormatter.toggleInlineFormat(bodyValue, InlineStyle.STRIKETHROUGH)
                                    }
                                }
                            )
                            FormatToolbarButton(
                                icon = Icons.Default.FormatQuote,
                                contentDescription = "Quote",
                                isActive = activeFormats.isQuote,
                                onClick = {
                                    applyFormattingAction {
                                        MarkdownFormatter.toggleLinePrefix(bodyValue, "> ")
                                    }
                                }
                            )
                            FormatToolbarButton(
                                icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                                contentDescription = "Bullet List",
                                isActive = activeFormats.isBullet,
                                onClick = {
                                    applyFormattingAction {
                                        MarkdownFormatter.toggleLinePrefix(bodyValue, "- ")
                                    }
                                }
                            )
                        }

                        if (imeVisible) {
                            IconButton(
                                onClick = { focusManager.clearFocus() },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardHide,
                                    contentDescription = "Hide Keyboard",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (viewMode == ViewMode.PREVIEW) {
            // Live Markdown preview
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = DateUtils.formatLongDate(date),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    val wc = DateUtils.countWords(bodyValue.text)
                    if (wc > 0) {
                        Text(
                            text = "· ${TextUtils.pluralize(wc, "word")}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.outline,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }
                }

                if (title.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = customFont,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }

                if (selectedMood != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(16.dp)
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
                                text = Constants.getMoodLabel(selectedMood!!),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }
                }

                if (activeExistingMedia.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    StackedMediaCarousel(
                        mediaList = activeExistingMedia,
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

                Spacer(modifier = Modifier.height(18.dp))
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

                if (selectedTags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(20.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        selectedTags.forEach { tag ->
                            KisekiTagChip(name = tag)
                        }
                    }
                }
            }
        } else {
            // Focused Writing Canvas: Date + Mood pill -> Title -> Body -> (Optional Tags & Media below)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Compact Top Meta Strip: Date (+ word count if writing) + Interactive Mood Pill
                val wc = DateUtils.countWords(bodyValue.text)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = DateUtils.formatLongDate(date),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        if (wc > 0) {
                            Text(
                                text = "· ${TextUtils.pluralize(wc, "word")}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.outline,
                                    fontFamily = FontFamily.Monospace
                                )
                            )
                        }
                    }

                    // Compact Mood Trigger Pill
                    Surface(
                        onClick = { showMoodPicker = !showMoodPicker },
                        color = if (showMoodPicker || selectedMood != null) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = 0.8.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .background(
                                        color = selectedMood?.let { MoodColors.getColor(it, isDark) }
                                            ?: MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                            )
                            Text(
                                text = selectedMood?.let { Constants.getMoodLabel(it) } ?: "Mood",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    color = if (selectedMood != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Icon(
                                imageVector = if (showMoodPicker) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (showMoodPicker) "Collapse mood picker" else "Select mood",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // Expandable Inline Mood Drawer (tucks cleanly away when collapsed or typing)
                AnimatedVisibility(
                    visible = showMoodPicker,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        MoodSelectorRow(
                            selectedMood = selectedMood,
                            onMoodSelected = { level ->
                                selectedMood = if (selectedMood == level) null else level
                            },
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Title Input (clean, distraction-free, directly above body)
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = customFont,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) showMoodPicker = false },
                    decorationBox = { innerTextField ->
                        if (title.isEmpty()) {
                            Text(
                                text = "Title",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = customFont,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                                )
                            )
                        }
                        innerTextField()
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Body Input (generous writing canvas right near top of screen)
                val textStyle = getDiaryTextStyle(diaryFont).copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    lineHeight = 25.sp
                )

                BasicTextField(
                    value = bodyValue,
                    onValueChange = { next ->
                        bodyValue = MarkdownFormatter.handleMarkdownNewline(bodyValue, next)
                    },
                    textStyle = textStyle,
                    visualTransformation = bodyVisualTransformation,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 160.dp)
                        .focusRequester(bodyFocusRequester)
                        .onFocusChanged { if (it.isFocused) showMoodPicker = false },
                    decorationBox = { innerTextField ->
                        if (bodyValue.text.isEmpty()) {
                            Text(
                                text = "Start writing...",
                                style = textStyle.copy(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                            )
                        }
                        innerTextField()
                    }
                )

                // Attached Media Strip (below writing canvas so photos never shove text off-screen)
                if (mediaCount > 0) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        activeExistingMedia.forEach { media ->
                            Box(modifier = Modifier.size(92.dp)) {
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
                                        .padding(5.dp)
                                        .size(24.dp)
                                        .background(Color.Black.copy(alpha = 0.72f), CircleShape)
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                        .clickable { deletedMediaIds = deletedMediaIds + media.id },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        pendingUris.forEachIndexed { index, uri ->
                            Box(modifier = Modifier.size(92.dp)) {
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
                                        .padding(5.dp)
                                        .size(24.dp)
                                        .background(Color.Black.copy(alpha = 0.72f), CircleShape)
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                        .clickable {
                                            pendingUris = pendingUris.toMutableList().also { it.removeAt(index) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Selected Tags (quietly displayed only when tags exist, with quick + Tag pill)
                if (selectedTags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        selectedTags.forEach { tag ->
                            KisekiTagChip(
                                name = tag,
                                isSelected = true,
                                modifier = Modifier.align(Alignment.CenterVertically),
                                onRemove = {
                                    selectedTags = selectedTags.filter { it != tag }
                                }
                            )
                        }
                        Surface(
                            onClick = {
                                focusManager.clearFocus()
                                showTagSheet = true
                            },
                            color = Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add tag",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Tag",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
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

    // Multi-select Tag Sheet
    if (showTagSheet) {
        val tagSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val combinedTags = remember(selectedTags, vaultTags) {
            (selectedTags + vaultTags + Constants.SUGGESTED_TAGS)
                .map { it.lowercase() }
                .distinct()
        }

        fun addCustomTag() {
            val clean = newTagInput.trim().replace("#", "").lowercase()
            if (clean.isNotEmpty() && !selectedTags.contains(clean)) {
                selectedTags = selectedTags + clean
            }
            newTagInput = ""
        }

        ModalBottomSheet(
            onDismissRequest = {
                newTagInput = ""
                showTagSheet = false
            },
            sheetState = tagSheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tags",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    TextButton(
                        onClick = {
                            if (newTagInput.isNotBlank()) addCustomTag()
                            showTagSheet = false
                        }
                    ) {
                        Text(
                            text = "Done",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = newTagInput,
                    onValueChange = { newTagInput = it.replace("#", "").replace(" ", "") },
                    placeholder = { Text("Create new tag...") },
                    trailingIcon = {
                        if (newTagInput.isNotBlank()) {
                            IconButton(onClick = { addCustomTag() }) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add tag",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addCustomTag() }),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedBorderColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(18.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    combinedTags.forEach { tag ->
                        val isSelected = selectedTags.contains(tag)
                        KisekiTagChip(
                            name = tag,
                            isSelected = isSelected,
                            onClick = {
                                selectedTags = if (isSelected) {
                                    selectedTags.filter { it != tag }
                                } else {
                                    selectedTags + tag
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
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
                            viewModel.ignoreNextBackgroundLock()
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
                            viewModel.ignoreNextBackgroundLock()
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
                            viewModel.ignoreNextBackgroundLock()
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

@Composable
private fun FormatToolbarButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isActive) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
    }
}
