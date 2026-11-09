package com.kiseki.app.ui.screens.editor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.kiseki.app.data.crypto.CryptoEngine
import com.kiseki.app.domain.model.*
import com.kiseki.app.ui.components.DecryptedMediaThumbnail
import com.kiseki.app.ui.components.MarkdownView
import com.kiseki.app.ui.components.StackedMediaCarousel
import com.kiseki.app.ui.theme.*
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

private val SUGGESTED_TAGS = listOf("gratitude", "reflection", "memory", "idea", "daily", "growth", "life", "goals")

private enum class ViewMode {
    EDIT, PREVIEW
}

@OptIn(ExperimentalMaterial3Api::class)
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

    // Camera permission launcher
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(context, "Camera permission is required to capture media", Toast.LENGTH_SHORT).show()
        }
    }

    fun createTempUri(extension: String): Uri {
        val tempFile = File(context.cacheDir, "camera_${System.currentTimeMillis()}.$extension")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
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
                        selectedTags = entry.tags.map { it.name }
                        existingMedia = entry.media
                    }
                    if (mood != null) {
                        selectedMood = mood.mood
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
                    }
                    isLoading = false
                }
            }
        }
    }

    fun hasUnsavedChanges(): Boolean {
        return title != initialTitle ||
                bodyValue.text != initialBody ||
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

    fun applyInlineFormat(prefix: String, suffix: String, defaultPlaceholder: String) {
        val currentText = bodyValue.text
        val selection = bodyValue.selection
        val selectedText = if (selection.start != selection.end) {
            currentText.substring(selection.min, selection.max)
        } else {
            defaultPlaceholder
        }
        val formatted = "$prefix$selectedText$suffix"
        val newText = currentText.substring(0, selection.min) + formatted + currentText.substring(selection.max)
        val cursorAfter = selection.min + formatted.length
        bodyValue = TextFieldValue(
            text = newText,
            selection = androidx.compose.ui.text.TextRange(cursorAfter)
        )
    }

    fun executeSave() {
        if (title.isBlank() && bodyValue.text.isBlank() && pendingUris.isEmpty() && existingMedia.isEmpty()) {
            Toast.makeText(context, "Entry cannot be empty", Toast.LENGTH_SHORT).show()
            return
        }

        isSaving = true
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val masterKey = viewModel.sessionKeyHolder.masterKey
                    ?: throw IllegalStateException("Session locked")

                val targetEntryId = entryId ?: UUID.randomUUID().toString()

                // 1. Process and encrypt pending media
                val newlySavedMedia = mutableListOf<MediaAttachment>()
                val activeExistingCount = existingMedia.count { !deletedMediaIds.contains(it.id) }

                for ((idx, uri) in pendingUris.withIndex()) {
                    val mediaId = UUID.randomUUID().toString()
                    val fileName = "$mediaId.enc"
                    val destFile = File(viewModel.storage.mediaDir, fileName)

                    val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val isVideo = mimeType.startsWith("video")

                    // Stream encrypt into media storage
                    CryptoEngine.encryptFile(context, uri, destFile, masterKey)

                    val encSize = destFile.length()
                    val attachment = MediaAttachment(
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
                    viewModel.mediaRepo.save(attachment)
                    newlySavedMedia.add(attachment)
                }

                // 2. Remove deleted media
                for (delId in deletedMediaIds) {
                    val media = existingMedia.find { it.id == delId }
                    if (media != null) {
                        viewModel.mediaRepo.delete(media.id)
                        val f = File(viewModel.storage.mediaDir, media.fileName)
                        if (f.exists()) f.delete()
                    }
                }

                // 3. Save or update entry
                val cleanTitle = title.trim().ifBlank { null }
                val cleanBody = bodyValue.text.trim()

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

                // 4. Update mood
                selectedMood?.let {
                    viewModel.moodRepo.setMood(date, it)
                }

                // 5. Refresh daily summary
                viewModel.summaryRepo.refresh(date)

                withContext(Dispatchers.Main) {
                    isSaving = false
                    onNavigateBack()
                }
            } catch (e: Exception) {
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
                // Delete attached media files
                for (m in existingMedia) {
                    val f = File(viewModel.storage.mediaDir, m.fileName)
                    if (f.exists()) f.delete()
                }
                viewModel.journalRepo.deleteEntry(entryId)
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
                .background(AmoledBlack),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = Accent)
        }
        return
    }

    Scaffold(
        containerColor = AmoledBlack,
        topBar = {
            TopAppBar(
                title = {
                    // Segmented Edit / Preview control
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(SurfaceDark)
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (viewMode == ViewMode.EDIT) PureWhite else Color.Transparent)
                                .clickable { viewMode = ViewMode.EDIT }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (viewMode == ViewMode.EDIT) AmoledBlack else TextSecondary
                                )
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (viewMode == ViewMode.PREVIEW) PureWhite else Color.Transparent)
                                .clickable { viewMode = ViewMode.PREVIEW }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Preview",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (viewMode == ViewMode.PREVIEW) AmoledBlack else TextSecondary
                                )
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { handleBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = PureWhite
                        )
                    }
                },
                actions = {
                    if (entryId != null) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = Danger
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
                                color = PureWhite,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Save",
                                tint = PureWhite
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AmoledBlack
                )
            )
        },
        bottomBar = {
            if (viewMode == ViewMode.EDIT) {
                // Formatting toolbar
                Surface(
                    color = SurfaceDark,
                    tonalElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { showMediaSheet = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = "Attach Media",
                                    tint = Accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { applyInlineFormat("**", "**", "bold") },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FormatBold,
                                    contentDescription = "Bold",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { applyInlineFormat("*", "*", "italic") },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FormatItalic,
                                    contentDescription = "Italic",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { applyInlineFormat("~~", "~~", "text") },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FormatStrikethrough,
                                    contentDescription = "Strikethrough",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { applyInlineFormat("\n## ", "\n", "Heading") },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Title,
                                    contentDescription = "Heading",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { applyInlineFormat("\n> ", "\n", "Quote") },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FormatQuote,
                                    contentDescription = "Quote",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { applyInlineFormat("\n- ", "\n", "List item") },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                    contentDescription = "Bullet List",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        val words = DateUtils.countWords(bodyValue.text)
                        Text(
                            text = "$words w",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted),
                            modifier = Modifier.padding(end = 8.dp)
                        )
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
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Text(
                    text = "${DateUtils.formatLongDate(date)} • ${DateUtils.countWords(bodyValue.text)} words",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
                )

                if (selectedMood != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = SurfaceDark,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(Constants.getMoodColorCompose(selectedMood!!), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Mood: ${Constants.getMoodLabel(selectedMood!!)}",
                                style = MaterialTheme.typography.labelMedium.copy(color = PureWhite)
                            )
                        }
                    }
                }

                if (selectedTags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        selectedTags.forEach { tag ->
                            Surface(
                                color = SurfaceCard,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall.copy(color = Accent),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                if (activeExisting.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    StackedMediaCarousel(
                        mediaList = activeExisting,
                        sessionKeyHolder = viewModel.sessionKeyHolder,
                        storage = viewModel.storage
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                MarkdownView(
                    content = bodyValue.text,
                    diaryFont = diaryFont
                )
            }
        } else {
            // Edit Mode
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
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
                        style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary)
                    )
                    Text(
                        text = "$wc words • $readTime min read",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Mood selector row
                Text(
                    text = "MOOD FOR TODAY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextMuted,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MoodLevel.entries.forEach { level ->
                        val isSelected = selectedMood == level
                        val moodColor = Constants.getMoodColorCompose(level)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    selectedMood = if (selectedMood == level) null else level
                                }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .then(
                                        if (isSelected) Modifier.border(2.dp, PureWhite, CircleShape)
                                        else Modifier
                                    )
                                    .padding(if (isSelected) 3.dp else 0.dp)
                                    .background(moodColor, CircleShape)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = Constants.getMoodLabel(level),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    color = if (isSelected) PureWhite else TextMuted
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tags Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TAGS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextMuted,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "+ Add Tag",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Accent,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.clickable { showTagDialog = true }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                // Active Tags & Suggestions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedTags.forEach { tag ->
                        Surface(
                            color = Accent.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Accent)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall.copy(color = PureWhite)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove tag",
                                    tint = TextSecondary,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable {
                                            selectedTags = selectedTags.filter { it != tag }
                                        }
                                )
                            }
                        }
                    }

                    SUGGESTED_TAGS.filter { !selectedTags.contains(it) }.forEach { suggestion ->
                        Surface(
                            color = SurfaceDark,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                text = "+ #$suggestion",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted),
                                modifier = Modifier
                                    .clickable {
                                        selectedTags = selectedTags + suggestion
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Media section if any
                val activeExistingMedia = existingMedia.filter { !deletedMediaIds.contains(it.id) }
                if (activeExistingMedia.isNotEmpty() || pendingUris.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "ATTACHED MEDIA (${activeExistingMedia.size + pendingUris.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextMuted,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .background(AmoledBlack.copy(alpha = 0.8f), CircleShape)
                                        .clickable {
                                            deletedMediaIds = deletedMediaIds + media.id
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove",
                                        tint = Danger,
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
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SurfaceDark)
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .background(AmoledBlack.copy(alpha = 0.8f), CircleShape)
                                        .clickable {
                                            pendingUris = pendingUris.toMutableList().also { it.removeAt(index) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove",
                                        tint = Danger,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Title Input
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    ),
                    cursorBrush = SolidColor(PureWhite),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { innerTextField ->
                        if (title.isEmpty()) {
                            Text(
                                text = "Title (optional)",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = TextMuted,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        innerTextField()
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = SurfaceDark, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))

                // Body Input
                val textStyle = getDiaryTextStyle(diaryFont).copy(
                    color = TextPrimary,
                    fontSize = 16.sp,
                    lineHeight = 24.sp
                )

                BasicTextField(
                    value = bodyValue,
                    onValueChange = { bodyValue = it },
                    textStyle = textStyle,
                    cursorBrush = SolidColor(Accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 250.dp),
                    decorationBox = { innerTextField ->
                        if (bodyValue.text.isEmpty()) {
                            Text(
                                text = "Write your thoughts... Markdown supported",
                                style = textStyle.copy(color = TextMuted)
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
            title = { Text("Discard Changes?", color = PureWhite) },
            text = { Text("You have unsaved edits in this entry. Are you sure you want to discard them?", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onNavigateBack()
                }) {
                    Text("Discard", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep Editing", color = PureWhite)
                }
            },
            containerColor = SurfaceDark
        )
    }

    // Delete Confirmation Dialog
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Entry?", color = PureWhite) },
            text = { Text("Are you sure you want to delete this memory? This cannot be undone.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    executeDelete()
                }) {
                    Text("Delete", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel", color = PureWhite)
                }
            },
            containerColor = SurfaceDark
        )
    }

    // Add Tag Dialog
    if (showTagDialog) {
        AlertDialog(
            onDismissRequest = {
                showTagDialog = false
                newTagInput = ""
            },
            title = { Text("Add Tag", color = PureWhite) },
            text = {
                OutlinedTextField(
                    value = newTagInput,
                    onValueChange = { newTagInput = it.trim().replace("#", "") },
                    placeholder = { Text("e.g. gratitude", color = TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = SurfaceCard
                    )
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
                    Text("Add", color = PureWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    newTagInput = ""
                    showTagDialog = false
                }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = SurfaceDark
        )
    }

    // Media Picker Bottom Sheet
    if (showMediaSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMediaSheet = false },
            containerColor = SurfaceDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "Attach Media",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                )
                Spacer(modifier = Modifier.height(16.dp))

                ListItem(
                    headlineContent = { Text("Choose from Gallery", color = PureWhite) },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            tint = PureWhite
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable {
                        showMediaSheet = false
                        galleryPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    }
                )

                ListItem(
                    headlineContent = { Text("Take Photo", color = PureWhite) },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = PureWhite
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable {
                        showMediaSheet = false
                        if (hasCameraPermission()) {
                            val uri = createTempUri("jpg")
                            tempCameraUri = uri
                            takePhotoLauncher.launch(uri)
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }
                )

                ListItem(
                    headlineContent = { Text("Record Video", color = PureWhite) },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = null,
                            tint = PureWhite
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable {
                        showMediaSheet = false
                        if (hasCameraPermission()) {
                            val uri = createTempUri("mp4")
                            tempCameraUri = uri
                            captureVideoLauncher.launch(uri)
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
