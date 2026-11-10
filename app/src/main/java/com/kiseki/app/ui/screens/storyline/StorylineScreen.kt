package com.kiseki.app.ui.screens.storyline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.EntryType
import com.kiseki.app.domain.model.JournalEntry
import com.kiseki.app.domain.model.StorylineItem
import com.kiseki.app.ui.components.DecryptedMediaThumbnail
import com.kiseki.app.ui.components.KisekiCard
import com.kiseki.app.ui.components.KisekiEmptyState
import com.kiseki.app.ui.theme.getDiaryTextStyle
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

@Composable
fun StorylineScreen(
    viewModel: VaultViewModel,
    onNavigateToDay: (String) -> Unit,
    onNavigateToEditor: (date: String, entryId: String?) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val diaryFont by viewModel.diaryFont.collectAsState()
    var entries by remember { mutableStateOf<List<JournalEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()

    fun loadStoryline() {
        isLoading = true
        coroutineScope.launch(Dispatchers.IO) {
            val list = viewModel.journalRepo.findPage(null, 100)
            withContext(Dispatchers.Main) {
                entries = list
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadStoryline()
    }

    // Convert entries into StorylineItem hierarchy
    val storylineItems = remember(entries) {
        val items = mutableListOf<StorylineItem>()
        var lastYear = -1
        var lastMonth = -1

        for (entry in entries) {
            val y = DateUtils.yearOf(entry.date).toIntOrNull() ?: 0
            val m = DateUtils.monthOf(entry.date).toIntOrNull() ?: 0

            if (y != lastYear) {
                items.add(StorylineItem.YearHeader(y))
                lastYear = y
                lastMonth = -1
            }

            if (m != lastMonth) {
                items.add(StorylineItem.MonthHeader(y, m))
                lastMonth = m
            }

            items.add(StorylineItem.EntryItem(entry))
        }
        items
    }

    val firstEntryId = remember(storylineItems) {
        storylineItems.filterIsInstance<StorylineItem.EntryItem>().firstOrNull()?.entry?.id
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigateToEditor(DateUtils.todayLocalDate(), null) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "New Memory",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Screen Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STORYLINE",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                )
                if (entries.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "${entries.size} memories",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (isLoading && entries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    KisekiEmptyState(
                        title = "No memories yet",
                        message = "Every day holds something worth remembering. Tap + to write your first story.",
                        actionText = "Write a memory",
                        onActionClick = { onNavigateToEditor(DateUtils.todayLocalDate(), null) }
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    itemsIndexed(storylineItems) { _, item ->
                        when (item) {
                            is StorylineItem.YearHeader -> {
                                YearHeaderItem(year = item.year)
                            }
                            is StorylineItem.MonthHeader -> {
                                MonthHeaderItem(year = item.year, month = item.month)
                            }
                            is StorylineItem.EntryItem -> {
                                StorylineEntryCard(
                                    entry = item.entry,
                                    isFirstEntry = item.entry.id == firstEntryId,
                                    diaryFont = diaryFont,
                                    viewModel = viewModel,
                                    onClick = { onNavigateToDay(item.entry.date) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YearHeaderItem(year: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = year.toString(),
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        )
        Spacer(modifier = Modifier.width(16.dp))
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            thickness = 1.dp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MonthHeaderItem(year: Int, month: Int) {
    val currentCal = Calendar.getInstance()
    val isCurrent = currentCal.get(Calendar.YEAR) == year && (currentCal.get(Calendar.MONTH) + 1) == month
    val monthName = DateUtils.monthName(String.format("%04d-%02d-01", year, month))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 28.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = monthName.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
            thickness = 1.dp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StorylineEntryCard(
    entry: JournalEntry,
    isFirstEntry: Boolean,
    diaryFont: Constants.DiaryFont,
    viewModel: VaultViewModel,
    onClick: () -> Unit
) {
    val isQuote = entry.entryType == EntryType.QUOTE || entry.body.startsWith("\"") || entry.body.startsWith("“")
    val hasMedia = entry.media.isNotEmpty()
    val heroMedia = if (hasMedia) entry.media.first() else null
    val extraMedia = if (hasMedia && entry.media.size > 1) entry.media.drop(1) else emptyList()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        // Continuous Timeline vertical line & dot column
        Box(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            // Timeline line
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            )

            // Timeline dot
            Box(
                modifier = Modifier
                    .padding(top = 18.dp)
                    .size(if (isFirstEntry) 12.dp else 8.dp)
                    .then(
                        if (isFirstEntry) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        else Modifier
                    )
                    .background(
                        if (isFirstEntry) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        CircleShape
                    )
            )
        }

        // Content Column
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 20.dp)
        ) {
            // Timestamp header
            Text(
                text = DateUtils.formatRelativeTime(entry.date),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                ),
                modifier = Modifier.padding(bottom = 6.dp)
            )

            // Card Container using KisekiCard
            KisekiCard(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    // Hero Media Banner if present
                    if (heroMedia != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                        ) {
                            DecryptedMediaThumbnail(
                                media = heroMedia,
                                sessionKeyHolder = viewModel.sessionKeyHolder,
                                storage = viewModel.storage,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )

                            // Title overlay gradient if title is present
                            if (!entry.title.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomStart)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                                            )
                                        )
                                        .padding(16.dp)
                                ) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.padding(16.dp)) {
                        // Title if no media hero banner
                        if (heroMedia == null && !entry.title.isNullOrBlank()) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        // Body preview
                        val cleanBody = entry.body.replace(Regex("(?:\\s*#[a-zA-Z0-9_-]+)+$"), "").trim()
                        if (cleanBody.isNotBlank()) {
                            if (isQuote) {
                                Row(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FormatQuote,
                                        contentDescription = "Quote",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = cleanBody,
                                        style = getDiaryTextStyle(diaryFont).copy(
                                            fontStyle = FontStyle.Italic,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 15.sp,
                                            lineHeight = 22.sp
                                        ),
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Text(
                                    text = cleanBody,
                                    style = getDiaryTextStyle(diaryFont).copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp
                                    ),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Extra media strip if more than 1 image
                        if (extraMedia.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                extraMedia.take(3).forEach { extra ->
                                    DecryptedMediaThumbnail(
                                        media = extra,
                                        sessionKeyHolder = viewModel.sessionKeyHolder,
                                        storage = viewModel.storage,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                if (extraMedia.size > 3) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "+${extraMedia.size - 3}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Tags & stats row
                        if (entry.tags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                entry.tags.take(3).forEach { tag ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            text = "#${tag.name}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 10.sp
                                            ),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                val words = DateUtils.countWords(entry.body)
                                Text(
                                    text = "$words words",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.outline,
                                        fontSize = 10.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
