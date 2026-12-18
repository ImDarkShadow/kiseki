package com.kiseki.app.ui.screens.storyline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import com.kiseki.app.ui.components.KisekiTagChip
import com.kiseki.app.ui.components.KisekiTopHeader
import com.kiseki.app.ui.theme.getDiaryTextStyle
import com.kiseki.app.ui.theme.getFontFamily
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.util.DateUtils
import com.kiseki.app.util.MarkdownFormatter
import com.kiseki.app.util.TextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

@Composable
fun StorylineScreen(
    viewModel: VaultViewModel,
    onNavigateToDay: (String) -> Unit,
    onNavigateToEditor: (date: String, entryId: String?) -> Unit,
    onNavigateToSearchWithTag: (String) -> Unit = {}
) {
    val coroutineScope = rememberCoroutineScope()
    val diaryFont by viewModel.diaryFont.collectAsState()
    val dataVersion by viewModel.vaultDataVersion.collectAsState()
    var entries by remember { mutableStateOf<List<JournalEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()
    val pageSize = 50

    fun loadInitial() {
        isLoading = true
        coroutineScope.launch(Dispatchers.IO) {
            val list = try {
                viewModel.journalRepo.findPage(null, pageSize)
            } catch (_: Exception) {
                emptyList()
            }
            withContext(Dispatchers.Main) {
                entries = list
                hasMore = list.size >= pageSize
                isLoading = false
            }
        }
    }

    fun loadMore() {
        if (isLoading || isLoadingMore || !hasMore || entries.isEmpty()) return
        val last = entries.last()
        isLoadingMore = true
        coroutineScope.launch(Dispatchers.IO) {
            val more = try {
                viewModel.journalRepo.findPage(last.date, pageSize, last.createdAt)
            } catch (_: Exception) {
                emptyList()
            }
            withContext(Dispatchers.Main) {
                val existingIds = entries.asSequence().map { it.id }.toSet()
                val appended = more.filterNot { existingIds.contains(it.id) }
                entries = entries + appended
                hasMore = more.size >= pageSize && appended.isNotEmpty()
                isLoadingMore = false
            }
        }
    }

    LaunchedEffect(dataVersion) {
        loadInitial()
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 5
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            loadMore()
        }
    }

    // Convert entries into StorylineItem hierarchy with correct month number
    val storylineItems = remember(entries) {
        val items = mutableListOf<StorylineItem>()
        var lastYear = -1
        var lastMonth = -1

        for (entry in entries) {
            val y = DateUtils.yearNumber(entry.date)
            val m = DateUtils.monthNumber(entry.date)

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Unified Screen Header
            KisekiTopHeader(
                eyebrow = "KISEKI · ARCHIVE",
                title = "Storyline",
                modifier = Modifier.padding(horizontal = 20.dp),
                trailing = if (entries.isNotEmpty()) {
                    {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = TextUtils.pluralize(entries.size, "memory", "memories"),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                } else null
            )

            if (isLoading && entries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(32.dp)
                    )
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
                        message = "Every day holds something worth remembering. Capture your thoughts to begin your story.",
                        actionText = "Write a memory",
                        onActionClick = { onNavigateToEditor(DateUtils.todayLocalDate(), null) }
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 100.dp)
                ) {
                    itemsIndexed(
                        items = storylineItems,
                        key = { idx, item ->
                            when (item) {
                                is StorylineItem.YearHeader -> "year_${item.year}_$idx"
                                is StorylineItem.MonthHeader -> "month_${item.year}_${item.month}_$idx"
                                is StorylineItem.EntryItem -> "entry_${item.entry.id}"
                            }
                        }
                    ) { index, item ->
                        when (item) {
                            is StorylineItem.YearHeader -> {
                                YearHeaderItem(year = item.year)
                            }
                            is StorylineItem.MonthHeader -> {
                                MonthHeaderItem(year = item.year, month = item.month)
                            }
                            is StorylineItem.EntryItem -> {
                                val hasPrevEntry = storylineItems.getOrNull(index - 1) is StorylineItem.EntryItem
                                val hasNextEntry = storylineItems.getOrNull(index + 1) is StorylineItem.EntryItem
                                StorylineEntryCard(
                                    entry = item.entry,
                                    isFirstEntry = item.entry.id == firstEntryId,
                                    connectTop = hasPrevEntry,
                                    connectBottom = hasNextEntry,
                                    diaryFont = diaryFont,
                                    viewModel = viewModel,
                                    onClick = { onNavigateToDay(item.entry.date) },
                                    onTagClick = onNavigateToSearchWithTag
                                )
                            }
                        }
                    }

                    if (isLoadingMore) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (entries.isNotEmpty()) {
            FloatingActionButton(
                onClick = { onNavigateToEditor(DateUtils.todayLocalDate(), null) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .size(54.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "New Memory",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun YearHeaderItem(year: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = year.toString(),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        )
        Spacer(modifier = Modifier.width(14.dp))
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            thickness = 0.8.dp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MonthHeaderItem(year: Int, month: Int) {
    val currentCal = Calendar.getInstance()
    val isCurrent = currentCal.get(Calendar.YEAR) == year && (currentCal.get(Calendar.MONTH) + 1) == month
    val monthName = DateUtils.monthName(String.format(Locale.US, "%04d-%02d-01", year, month))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 28.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = if (isCurrent) MaterialTheme.colorScheme.surfaceBright else MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = monthName.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
            thickness = 0.8.dp,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorylineEntryCard(
    entry: JournalEntry,
    isFirstEntry: Boolean,
    connectTop: Boolean,
    connectBottom: Boolean,
    diaryFont: Constants.DiaryFont,
    viewModel: VaultViewModel,
    onClick: () -> Unit,
    onTagClick: (String) -> Unit
) {
    val customFont = getFontFamily(diaryFont)
    val trimmedBody = entry.body.trimStart()
    val isQuote = entry.entryType == EntryType.QUOTE ||
        trimmedBody.startsWith("\"") ||
        trimmedBody.startsWith("“") ||
        trimmedBody.startsWith("> ")
    val hasMedia = entry.media.isNotEmpty()
    val heroMedia = if (hasMedia) entry.media.first() else null
    val extraMedia = if (hasMedia && entry.media.size > 1) entry.media.drop(1) else emptyList()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = 20.dp)
    ) {
        // Timeline vertical line & node dot aligned cleanly with card
        Box(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (connectTop) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .height(20.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                )
            }
            if (connectBottom) {
                Box(
                    modifier = Modifier
                        .padding(top = 20.dp)
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                )
            }

            Box(
                modifier = Modifier
                    .padding(top = 16.dp)
                    .size(if (isFirstEntry) 10.dp else 8.dp)
                    .background(
                        if (isFirstEntry) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        CircleShape
                    )
            )
        }

        // Content Column
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 6.dp, bottom = 16.dp)
        ) {
            // Timestamp header
            Text(
                text = DateUtils.formatRelativeTime(entry.date),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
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
                                .height(160.dp)
                        ) {
                            DecryptedMediaThumbnail(
                                media = heroMedia,
                                sessionKeyHolder = viewModel.sessionKeyHolder,
                                storage = viewModel.storage,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                onClick = onClick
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
                                            fontFamily = customFont,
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
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = customFont,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }

                        // Body preview
                        val cleanBody = TextUtils.stripTrailingTags(entry.body)
                        if (cleanBody.isNotBlank()) {
                            val primary = MaterialTheme.colorScheme.primary
                            val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
                            val outline = MaterialTheme.colorScheme.outline
                            val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
                            val formattedPreview = remember(cleanBody, primary, onSurfaceVariant, outline, surfaceHigh) {
                                MarkdownFormatter.formatMarkdownPreview(
                                    text = cleanBody,
                                    primaryColor = primary,
                                    onSurfaceVariant = onSurfaceVariant,
                                    outline = outline,
                                    surfaceHigh = surfaceHigh
                                )
                            }
                            if (isQuote) {
                                Row(
                                    modifier = Modifier.padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FormatQuote,
                                        contentDescription = "Quote",
                                        tint = onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = formattedPreview,
                                        style = getDiaryTextStyle(diaryFont).copy(
                                            fontStyle = FontStyle.Italic,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 14.sp,
                                            lineHeight = 20.sp
                                        ),
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Text(
                                    text = formattedPreview,
                                    style = getDiaryTextStyle(diaryFont).copy(
                                        color = onSurfaceVariant,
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
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                if (extraMedia.size > 3) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.size(44.dp)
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

                        // Tags & word count footer
                        val words = DateUtils.countWords(entry.body)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (entry.tags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    for (tag in entry.tags.take(3)) {
                                        KisekiTagChip(
                                            name = tag.name.lowercase(),
                                            onClick = { onTagClick(tag.name) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                            Text(
                                text = TextUtils.pluralize(words, "word"),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.outline,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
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
