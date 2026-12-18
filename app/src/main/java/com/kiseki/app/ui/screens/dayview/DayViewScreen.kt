package com.kiseki.app.ui.screens.dayview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.DailySummary
import com.kiseki.app.domain.model.JournalEntry
import com.kiseki.app.domain.model.MoodLevel
import com.kiseki.app.ui.components.DecryptedBitmapCache
import com.kiseki.app.ui.components.DecryptedThumbnail
import com.kiseki.app.ui.components.KisekiButton
import com.kiseki.app.ui.components.KisekiCard
import com.kiseki.app.ui.components.KisekiEmptyState
import com.kiseki.app.ui.components.KisekiOutlinedButton
import com.kiseki.app.ui.components.KisekiTagChip
import com.kiseki.app.ui.components.MarkdownView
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayViewScreen(
    initialDate: String,
    viewModel: VaultViewModel,
    onBack: () -> Unit,
    onNavigateToEditor: (String, String?) -> Unit,
    onNavigateToSearchWithTag: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val today = remember { DateUtils.todayLocalDate() }
    var currentDate by remember(initialDate) { mutableStateOf(initialDate.ifBlank { today }) }
    val canGoNext = currentDate < today
    val isDark = LocalIsDarkTheme.current

    val diaryFont by viewModel.diaryFont.collectAsState()
    val dataVersion by viewModel.vaultDataVersion.collectAsState()
    val customFont = getFontFamily(diaryFont)

    var entries by remember { mutableStateOf<List<JournalEntry>>(emptyList()) }
    var dayMood by remember { mutableStateOf<MoodLevel?>(null) }
    var summary by remember { mutableStateOf<DailySummary?>(null) }

    var entryToDelete by remember { mutableStateOf<JournalEntry?>(null) }

    fun refreshDay() {
        scope.launch(Dispatchers.IO) {
            try {
                val list = viewModel.journalRepo.findByDate(currentDate)
                val sum = viewModel.summaryRepo.findByDate(currentDate)
                val moodRecord = viewModel.moodRepo.findByDate(currentDate)
                withContext(Dispatchers.Main) {
                    entries = list
                    summary = sum
                    dayMood = moodRecord?.mood ?: sum?.mood
                }
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(currentDate, dataVersion) {
        refreshDay()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(64.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Date Navigation Center
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { currentDate = DateUtils.addDays(currentDate, -1) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronLeft,
                            contentDescription = "Previous Day",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable(enabled = currentDate != today) { currentDate = today }
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = DateUtils.formatDate(currentDate),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        if (currentDate == today) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceBright,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = "TODAY",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        letterSpacing = 0.6.sp
                                    ),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { if (canGoNext) currentDate = DateUtils.addDays(currentDate, 1) },
                        enabled = canGoNext,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Next Day",
                            tint = if (canGoNext) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Balanced trailing slot (48dp width matches back IconButton)
                Box(
                    modifier = Modifier.width(52.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    if (currentDate != today) {
                        Surface(
                            onClick = { currentDate = today },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                }
                HorizontalDivider(
                    thickness = 0.6.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
            }
        }

        // Daily Summary Pill Bar
        if (dayMood != null || (summary?.wordCount ?: 0) > 0 || entries.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Mood
                    if (dayMood != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(MoodColors.getColor(dayMood!!, isDark), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = Constants.getMoodLabel(dayMood!!),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    } else {
                        Text(
                            text = "No mood logged",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.outline
                            )
                        )
                    }

                    // Words & Entries stats
                    val totalWords = entries.sumOf { it.wordCount }
                    Text(
                        text = "${TextUtils.pluralize(entries.size, "entry", "entries")} · ${TextUtils.pluralize(totalWords, "word")}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }

        // Main Content List
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = 36.dp
            )
        ) {
            if (entries.isEmpty()) {
                item {
                    KisekiEmptyState(
                        title = "Nothing written for this day",
                        message = "Capture your thoughts, reflections, or moments for this date.",
                        actionText = "Write an entry",
                        onActionClick = { onNavigateToEditor(currentDate, null) },
                        modifier = Modifier.padding(vertical = 40.dp)
                    )
                }
            } else {
                items(entries, key = { it.id }) { entry ->
                    val timeStr = DateUtils.formatEntryTime(entry.createdAt)

                    KisekiCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            // Card Top Bar: Timestamp and Actions
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (timeStr.isNotEmpty()) {
                                    Text(
                                        text = timeStr,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp
                                        )
                                    )
                                } else {
                                    Spacer(modifier = Modifier.width(1.dp))
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { onNavigateToEditor(currentDate, entry.id) },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit entry",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { entryToDelete = entry },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete entry",
                                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // Title if present
                            if (!entry.title.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = customFont,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }

                            // Body
                            val cleanBody = TextUtils.stripTrailingTags(entry.body)
                            if (cleanBody.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                MarkdownView(
                                    content = cleanBody,
                                    diaryFont = diaryFont
                                )
                            }

                            // Media Carousel if present
                            if (entry.media.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(entry.media, key = { it.id }) { m ->
                                        DecryptedThumbnail(
                                            media = m,
                                            vaultStorage = viewModel.storage,
                                            masterKey = viewModel.sessionKeyHolder.masterKeyOrNull(),
                                            size = 80.dp
                                        )
                                    }
                                }
                            }

                            // Tags (wrapping cleanly with FlowRow)
                            if (entry.tags.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    for (t in entry.tags) {
                                        KisekiTagChip(
                                            name = t.name.lowercase(),
                                            onClick = { onNavigateToSearchWithTag(t.name) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    KisekiOutlinedButton(
                        text = "Add another entry",
                        icon = Icons.Default.Add,
                        onClick = { onNavigateToEditor(currentDate, null) }
                    )
                }
            }
        }
    }

    // Delete Confirmation Dialog
    if (entryToDelete != null) {
        val entry = entryToDelete!!
        AlertDialog(
            onDismissRequest = { entryToDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Delete Memory?", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = { Text("Are you sure you want to delete this memory? This cannot be undone.", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            for (m in entry.media) {
                                viewModel.storage.deleteMediaFile(m.fileName)
                                DecryptedBitmapCache.remove(m.id)
                            }
                            viewModel.journalRepo.permanentDelete(entry.id)
                            viewModel.summaryRepo.refresh(currentDate)
                            withContext(Dispatchers.Main) {
                                entryToDelete = null
                                viewModel.notifyVaultDataChanged()
                            }
                        }
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { entryToDelete = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}
