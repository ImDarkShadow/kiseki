package com.kiseki.app.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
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
import com.kiseki.app.ui.components.MoodSelectorRow
import com.kiseki.app.ui.components.StackedMediaCarousel
import com.kiseki.app.ui.theme.getFontFamily
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.util.DateUtils
import com.kiseki.app.util.QuotesManager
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
                top = 16.dp,
                bottom = 96.dp
            )
        ) {
            // App Brand Wordmark
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "KISEKI · 軌跡",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 4.sp
                        )
                    )
                    if (streakStats.currentStreak > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = Color(0xFFFF9800),
                                    modifier = Modifier.size(16.dp)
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
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Dynamic Editorial Greeting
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
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }

            // Interactive Mood Selector
            item {
                Column(modifier = Modifier.padding(bottom = 28.dp)) {
                    Text(
                        text = "HOW ARE YOU FEELING?",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 1.5.sp
                        ),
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

            // Daily Inspiration & Streak Card
            item {
                KisekiCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 32.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left streak column
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(76.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = streakStats.currentStreak.toString(),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.Light,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                )
                                if (streakStats.currentStreak > 0) {
                                    Icon(
                                        imageVector = Icons.Default.LocalFireDepartment,
                                        contentDescription = "Streak Fire",
                                        tint = if (writtenToday) Color(0xFFFF9800) else MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (streakStats.currentStreak == 1) "DAY STREAK" else "DAYS STREAK",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    letterSpacing = 0.5.sp
                                )
                            )
                            if (writtenToday) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.padding(top = 6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(10.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "LOGGED",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                letterSpacing = 0.5.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // Vertical separator
                        Box(
                            modifier = Modifier
                                .height(56.dp)
                                .width(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        )

                        Spacer(modifier = Modifier.width(16.dp))

                        // Daily quote
                        dailyQuote?.let { quote ->
                            Column(modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Default.FormatQuote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .size(18.dp)
                                        .rotate(180f)
                                )
                                Text(
                                    text = quote.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 20.sp
                                    )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "— ${quote.author}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.align(Alignment.End)
                                )
                            }
                        }
                    }
                }
            }

            // Recent Memories Header
            item {
                KisekiSectionHeader(
                    title = "RECENT MEMORIES",
                    actionText = "View Archive",
                    onActionClick = onNavigateToStoryline,
                    modifier = Modifier.padding(bottom = 14.dp)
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
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
            } else {
                items(recentEntries, key = { it.id }) { entry ->
                    HomeMemoryCard(
                        entry = entry,
                        customFont = customFont,
                        vaultStorage = viewModel.storage,
                        masterKey = viewModel.sessionKeyHolder.masterKey,
                        onClick = { onNavigateToDay(entry.date) },
                        onTagClick = { onNavigateToSearchWithTag(it) },
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }
            }
        }

        // Floating Action Button
        FloatingActionButton(
            onClick = { onNavigateToEditor(today, null) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .size(56.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "New Entry",
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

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
    val cleanBody = entry.body.replace("""(?:\s*#[a-zA-Z0-9_\u0080-\uFFFF-]+)+$""".toRegex(), "").trim()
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
                    onCardClick = onClick
                )
            }

            Column(modifier = Modifier.padding(18.dp)) {
                // Date & time meta row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Text(
                        text = DateUtils.formatDate(entry.date),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace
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
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }
                }

                if (!entry.title.isNullOrBlank()) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = customFont,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                if (cleanBody.isNotEmpty()) {
                    Text(
                        text = cleanBody,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = customFont,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 22.sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                // Tags
                if (entry.tags.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        for (t in entry.tags) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(9999.dp),
                                modifier = Modifier.clickable { onTagClick(t.name) }
                            ) {
                                Text(
                                    text = "#${t.name.lowercase()}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                        letterSpacing = 0.5.sp
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
