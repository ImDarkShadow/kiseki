package com.kiseki.app.ui.screens.home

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.data.storage.VaultStorage
import com.kiseki.app.domain.model.JournalEntry
import com.kiseki.app.domain.model.MoodLevel
import com.kiseki.app.domain.model.Quote
import com.kiseki.app.domain.model.StreakStats
import com.kiseki.app.ui.components.KisekiCard
import com.kiseki.app.ui.components.KisekiEmptyState
import com.kiseki.app.ui.components.KisekiSectionHeader
import com.kiseki.app.ui.components.KisekiTagChip
import com.kiseki.app.ui.components.KisekiTopHeader
import com.kiseki.app.ui.components.MoodSelectorRow
import com.kiseki.app.ui.components.StackedMediaCarousel
import com.kiseki.app.ui.theme.LocalIsDarkTheme
import com.kiseki.app.ui.theme.MoodColors
import com.kiseki.app.ui.theme.getFontFamily
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.util.DateUtils
import com.kiseki.app.util.MarkdownFormatter
import com.kiseki.app.util.QuotesManager
import com.kiseki.app.util.TextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    viewModel: VaultViewModel,
    onNavigateToDay: (String) -> Unit,
    onNavigateToEditor: (String, String?) -> Unit,
    onNavigateToStoryline: () -> Unit,
    onNavigateToSearchWithTag: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { DateUtils.todayLocalDate() }
    val diaryFont by viewModel.diaryFont.collectAsState()
    val customFont = getFontFamily(diaryFont)

    var todayMood by remember { mutableStateOf<MoodLevel?>(null) }
    var streakStats by remember { mutableStateOf(StreakStats(0, 0)) }
    var writtenToday by remember { mutableStateOf(false) }
    var recentEntries by remember { mutableStateOf<List<JournalEntry>>(emptyList()) }
    var dailyQuote by remember { mutableStateOf<Quote?>(null) }

    fun refreshData() {
        scope.launch(Dispatchers.IO) {
            val moodRec = viewModel.moodRepo.findByDate(today)
            val summary = viewModel.summaryRepo.findByDate(today)
            val streak = viewModel.summaryRepo.getStreakStats(today)
            val recents = viewModel.journalRepo.findPage(null, 5)
            val quote = QuotesManager.getDailyQuote(context, today)

            withContext(Dispatchers.Main) {
                todayMood = moodRec?.mood
                writtenToday = (summary?.entryCount ?: 0) > 0
                streakStats = streak
                recentEntries = recents
                dailyQuote = quote
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshData()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                bottom = 100.dp
            )
        ) {
            // App Brand Wordmark & Streak Badge
            item {
                KisekiTopHeader(
                    eyebrow = "KISEKI · 軌跡",
                    trailing = if (streakStats.currentStreak > 0) {
                        {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = MoodColors.Bad,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${streakStats.currentStreak}d",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    )
                                }
                            }
                        }
                    } else null
                )
            }

            // Editorial Greeting
            item {
                Column(modifier = Modifier.padding(bottom = 24.dp)) {
                    Text(
                        text = DateUtils.getTodayGreeting(),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = DateUtils.formatFullDate(today),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }

            // Interactive Mood Selector
            item {
                Column(modifier = Modifier.padding(bottom = 24.dp)) {
                    KisekiSectionHeader(
                        title = "Today's Mood",
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    MoodSelectorRow(
                        selectedMood = todayMood,
                        onMoodSelected = { level ->
                            scope.launch(Dispatchers.IO) {
                                viewModel.moodRepo.setMood(today, level)
                                viewModel.summaryRepo.refresh(today)
                                refreshData()
                            }
                        }
                    )
                }
            }

            // Daily Reflection / Streak Inspiration Card
            item {
                dailyQuote?.let { quote ->
                    KisekiCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 28.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FormatQuote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .size(18.dp)
                                        .rotate(180f)
                                )
                                if (streakStats.currentStreak > 0) {
                                    val isDark = LocalIsDarkTheme.current
                                    Text(
                                        text = if (writtenToday) "Logged today" else "Keep your streak",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (writtenToday) MoodColors.getColor(MoodLevel.GOOD, isDark) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = quote.text,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 22.sp
                                )
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "— ${quote.author}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
            }

            // Recent Memories Header
            item {
                KisekiSectionHeader(
                    title = "Recent Memories",
                    actionText = if (recentEntries.isNotEmpty()) "View Archive" else null,
                    onActionClick = onNavigateToStoryline,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // Entries or Empty State
            if (recentEntries.isEmpty()) {
                item {
                    KisekiEmptyState(
                        title = "Your story starts here",
                        message = "Capture your thoughts, reflections, and moments. Completely encrypted and offline.",
                        actionText = "Write your first entry",
                        onActionClick = { onNavigateToEditor(today, null) },
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else {
                items(recentEntries, key = { it.id }) { entry ->
                    HomeMemoryCard(
                        entry = entry,
                        customFont = customFont,
                        vaultStorage = viewModel.storage,
                        masterKey = viewModel.sessionKeyHolder.masterKeyOrNull(),
                        onClick = { onNavigateToDay(entry.date) },
                        onTagClick = { onNavigateToSearchWithTag(it) },
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
            }
        }

        // Floating Action Button (only shown when entries exist, preventing collision with empty state CTA)
        if (recentEntries.isNotEmpty()) {
            FloatingActionButton(
                onClick = { onNavigateToEditor(today, null) },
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
                    contentDescription = "New Entry",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeMemoryCard(
    entry: JournalEntry,
    customFont: FontFamily,
    vaultStorage: VaultStorage,
    masterKey: ByteArray?,
    onClick: () -> Unit,
    onTagClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cleanBody = TextUtils.stripTrailingTags(entry.body)
    val timeStr = DateUtils.formatEntryTime(entry.createdAt)

    KisekiCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            if (entry.media.isNotEmpty()) {
                StackedMediaCarousel(
                    media = entry.media,
                    vaultStorage = vaultStorage,
                    masterKey = masterKey,
                    onCardClick = onClick,
                    modifier = Modifier.clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                )
            }

            Column(modifier = Modifier.padding(16.dp)) {
                // Date & time meta row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    Text(
                        text = DateUtils.formatDate(entry.date),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    )
                    if (timeStr.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(3.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        )
                        Text(
                            text = timeStr,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        )
                    }
                }

                if (!entry.title.isNullOrBlank()) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = customFont,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                if (cleanBody.isNotEmpty()) {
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
                    Text(
                        text = formattedPreview,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = customFont,
                            color = onSurfaceVariant,
                            lineHeight = 22.sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                // Tags (wrapping cleanly with FlowRow)
                if (entry.tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        for (t in entry.tags) {
                            KisekiTagChip(
                                name = t.name.lowercase(),
                                onClick = { onTagClick(t.name) }
                            )
                        }
                    }
                }
            }
        }
    }
}
