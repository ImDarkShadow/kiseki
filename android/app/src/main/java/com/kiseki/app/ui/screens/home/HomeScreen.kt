package com.kiseki.app.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.data.storage.VaultStorage
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.JournalEntry
import com.kiseki.app.domain.model.MoodLevel
import com.kiseki.app.domain.model.Quote
import com.kiseki.app.domain.model.StreakStats
import com.kiseki.app.ui.components.StackedMediaCarousel
import com.kiseki.app.ui.theme.KisekiColors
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
            .background(KisekiColors.Background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = 100.dp
            )
        ) {
            // Header Top Bar
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "KISEKI",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = KisekiColors.Outline,
                        letterSpacing = 8.sp
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Dynamic Greeting
            item {
                Column(modifier = Modifier.padding(bottom = 28.dp)) {
                    Text(
                        text = "${DateUtils.getTodayGreeting()},\n${DateUtils.formatFullDate(today)}",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = KisekiColors.Primary,
                        lineHeight = 40.sp,
                        letterSpacing = (-0.5).sp
                    )
                }
            }

            // Mood Selector
            item {
                Column(modifier = Modifier.padding(bottom = 32.dp)) {
                    Text(
                        text = "TODAY'S MOOD",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = KisekiColors.Outline,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val moodLevels = listOf(
                            MoodLevel.TERRIBLE to KisekiColors.Mood1,
                            MoodLevel.BAD to KisekiColors.Mood2,
                            MoodLevel.NEUTRAL to KisekiColors.Mood3,
                            MoodLevel.GOOD to KisekiColors.Mood4,
                            MoodLevel.AMAZING to KisekiColors.Mood5
                        )

                        for ((level, color) in moodLevels) {
                            val isSelected = todayMood == level
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color.White else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        scope.launch(Dispatchers.IO) {
                                            viewModel.moodRepo.setMood(today, level)
                                            viewModel.summaryRepo.refresh(today)
                                            refreshData()
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Streak & Quote Card
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(KisekiColors.SurfaceContainerLow)
                        .border(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                        .padding(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left streak
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(72.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = streakStats.currentStreak.toString(),
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Light,
                                color = KisekiColors.Primary,
                                letterSpacing = (-1.5).sp
                            )
                            if (streakStats.currentStreak > 0) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = "Streak Fire",
                                    tint = if (writtenToday) Color(0xFFFF9800) else KisekiColors.Outline,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = if (streakStats.currentStreak == 1) "DAY STREAK" else "DAYS STREAK",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KisekiColors.Outline,
                            letterSpacing = 1.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        if (writtenToday) {
                            Row(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .background(KisekiColors.SurfaceContainerHigh, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = KisekiColors.Primary,
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "LOGGED",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KisekiColors.Primary,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    }

                    // Vertical Divider
                    Box(
                        modifier = Modifier
                            .height(56.dp)
                            .width(1.dp)
                            .background(KisekiColors.OutlineVariant.copy(alpha = 0.4f))
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    // Right quote
                    dailyQuote?.let { quote ->
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "“${quote.text}”",
                                fontSize = 14.sp,
                                fontStyle = FontStyle.Italic,
                                color = KisekiColors.OnSurfaceVariant,
                                lineHeight = 22.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "— ${quote.author}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = KisekiColors.Primary,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(36.dp))
            }

            // Recent Memories Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECENT MEMORIES",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = KisekiColors.Outline,
                        letterSpacing = 2.sp
                    )

                    Text(
                        text = "View Archive",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = KisekiColors.Primary,
                        modifier = Modifier.clickable { onNavigateToStoryline() }
                    )
                }
            }

            // Entries or Empty State
            if (recentEntries.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Your story starts here.",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KisekiColors.Primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Capture your thoughts, reflections, and moments.",
                            fontSize = 14.sp,
                            color = KisekiColors.Outline,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Box(
                            modifier = Modifier
                                .border(1.dp, KisekiColors.OutlineVariant, RoundedCornerShape(8.dp))
                                .clickable { onNavigateToEditor(today, null) }
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Write your first entry",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = KisekiColors.Primary
                            )
                        }
                    }
                }
            } else {
                items(recentEntries, key = { it.id }) { entry ->
                    MemoryCard(
                        entry = entry,
                        customFont = customFont,
                        vaultStorage = viewModel.storage,
                        masterKey = viewModel.sessionKeyHolder.masterKey,
                        onClick = { onNavigateToDay(entry.date) },
                        onTagClick = { onNavigateToSearchWithTag(it) },
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }
            }
        }

        // Floating Action Button
        FloatingActionButton(
            onClick = { onNavigateToEditor(today, null) },
            containerColor = Color.White,
            contentColor = Color.Black,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .size(56.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add Entry", modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
fun MemoryCard(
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(KisekiColors.SurfaceContainerLow)
            .border(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
    ) {
        if (entry.media.isNotEmpty()) {
            StackedMediaCarousel(
                media = entry.media,
                vaultStorage = vaultStorage,
                masterKey = masterKey,
                onCardClick = onClick
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(20.dp)
        ) {
            // Date & time meta row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Text(
                    text = DateUtils.formatDate(entry.date),
                    fontSize = 13.sp,
                    color = KisekiColors.Outline,
                    fontFamily = FontFamily.Monospace
                )
                if (timeStr.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(3.dp)
                            .background(KisekiColors.OutlineVariant, CircleShape)
                    )
                    Text(
                        text = timeStr,
                        fontSize = 13.sp,
                        color = KisekiColors.Outline,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            if (!entry.title.isNullOrBlank()) {
                Text(
                    text = entry.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = customFont,
                    color = KisekiColors.Primary,
                    lineHeight = 26.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            if (cleanBody.isNotEmpty()) {
                Text(
                    text = cleanBody,
                    fontSize = 15.sp,
                    fontFamily = customFont,
                    color = KisekiColors.OnSurfaceVariant,
                    lineHeight = 22.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // Tags
            if (entry.tags.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    for (t in entry.tags) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9999.dp))
                                .background(KisekiColors.SurfaceContainer)
                                .border(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.3f), RoundedCornerShape(9999.dp))
                                .clickable { onTagClick(t.name) }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "#${t.name.lowercase()}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = KisekiColors.Outline,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
