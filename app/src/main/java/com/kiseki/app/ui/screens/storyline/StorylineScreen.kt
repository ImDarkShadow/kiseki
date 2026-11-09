package com.kiseki.app.ui.screens.storyline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.kiseki.app.domain.model.*
import com.kiseki.app.ui.components.DecryptedMediaThumbnail
import com.kiseki.app.ui.theme.*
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
        containerColor = AmoledBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigateToEditor(DateUtils.todayLocalDate(), null) },
                containerColor = PureWhite,
                contentColor = AmoledBlack,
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
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STORYLINE",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                )
                if (entries.isNotEmpty()) {
                    Text(
                        text = "${entries.size} memories",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                    )
                }
            }

            if (isLoading && entries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Accent)
                }
            } else if (entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No memories yet",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = PureWhite,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Every day holds something worth remembering.\nTap + to write your first story.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TextMuted,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        )
                    }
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
                color = PureWhite
            )
        )
        Spacer(modifier = Modifier.width(16.dp))
        HorizontalDivider(
            color = SurfaceDark,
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
            color = if (isCurrent) PureWhite else SurfaceDark,
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = monthName.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = if (isCurrent) AmoledBlack else TextMuted
                ),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        HorizontalDivider(
            color = SurfaceDark.copy(alpha = 0.5f),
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
                    .background(BorderDark)
            )

            // Timeline dot
            Box(
                modifier = Modifier
                    .padding(top = 18.dp)
                    .size(if (isFirstEntry) 12.dp else 8.dp)
                    .then(
                        if (isFirstEntry) Modifier.border(2.dp, PureWhite, CircleShape)
                        else Modifier
                    )
                    .background(if (isFirstEntry) PureWhite else SurfaceElevated, CircleShape)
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
                    color = TextMuted,
                    fontSize = 11.sp
                ),
                modifier = Modifier.padding(bottom = 6.dp)
            )

            // Card Container
            Surface(
                color = SurfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClick() }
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
                                                colors = listOf(Color.Transparent, AmoledBlack.copy(alpha = 0.85f))
                                            )
                                        )
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = PureWhite,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Card Body Content
                    Column(modifier = Modifier.padding(14.dp)) {
                        // Title (if no hero media overlay)
                        if (heroMedia == null && !entry.title.isNullOrBlank()) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = PureWhite,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        // Quote block or body text
                        if (isQuote) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SurfaceDark)
                                    .padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FormatQuote,
                                    contentDescription = null,
                                    tint = Accent,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .padding(top = 2.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = entry.body.trim().trim('"', '“', '”'),
                                    style = getDiaryTextStyle(diaryFont).copy(
                                        color = TextPrimary,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp
                                    ),
                                    maxLines = 6,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = entry.body.trim(),
                                style = getDiaryTextStyle(diaryFont).copy(
                                    color = TextSecondary,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                ),
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Extra media thumbnails row if more than 1 media
                        if (extraMedia.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                extraMedia.take(4).forEach { media ->
                                    DecryptedMediaThumbnail(
                                        media = media,
                                        sessionKeyHolder = viewModel.sessionKeyHolder,
                                        storage = viewModel.storage,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                if (extraMedia.size > 4) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(SurfaceDark),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "+${extraMedia.size - 4}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = PureWhite,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // Tags Row
                        if (entry.tags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                entry.tags.take(4).forEach { tag ->
                                    Surface(
                                        color = SurfaceDark,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            text = "#${tag.name}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Accent,
                                                fontSize = 11.sp
                                            ),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
