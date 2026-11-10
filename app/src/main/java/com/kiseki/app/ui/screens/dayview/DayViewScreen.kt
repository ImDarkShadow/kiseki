package com.kiseki.app.ui.screens.dayview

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.DailySummary
import com.kiseki.app.domain.model.JournalEntry
import com.kiseki.app.ui.components.DecryptedThumbnail
import com.kiseki.app.ui.components.KisekiCard
import com.kiseki.app.ui.components.KisekiEmptyState
import com.kiseki.app.ui.theme.getFontFamily
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var currentDate by remember { mutableStateOf(initialDate) }
    val today = remember { DateUtils.todayLocalDate() }
    val canGoNext = currentDate < today

    val diaryFont by viewModel.diaryFont.collectAsState()
    val customFont = getFontFamily(diaryFont)

    var entries by remember { mutableStateOf<List<JournalEntry>>(emptyList()) }
    var summary by remember { mutableStateOf<DailySummary?>(null) }

    fun refreshDay() {
        scope.launch(Dispatchers.IO) {
            val list = viewModel.journalRepo.findByDate(currentDate)
            val sum = viewModel.summaryRepo.findByDate(currentDate)
            withContext(Dispatchers.Main) {
                entries = list
                summary = sum
            }
        }
    }

    LaunchedEffect(currentDate) {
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
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(60.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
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
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable(enabled = currentDate != today) { currentDate = today }
                            .padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = DateUtils.formatDate(currentDate),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        if (currentDate == today) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "TODAY",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        letterSpacing = 0.5.sp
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
                            tint = if (canGoNext) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }

                if (currentDate != today) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable { currentDate = today }
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }
            }
        }

        // Mood Badge if set
        summary?.mood?.let { moodLevel ->
            val moodColor = summary?.color?.let {
                try {
                    Color(android.graphics.Color.parseColor(it))
                } catch (_: Exception) {
                    MaterialTheme.colorScheme.primary
                }
            } ?: MaterialTheme.colorScheme.primary

            KisekiCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(moodColor, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = Constants.getMoodLabel(moodLevel),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    if ((summary?.wordCount ?: 0) > 0) {
                        Text(
                            text = "${summary?.wordCount} words",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }
                }
            }
        }

        // Main List Content
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = 48.dp
            )
        ) {
            if (entries.isEmpty()) {
                item {
                    KisekiEmptyState(
                        title = "Nothing written yet",
                        message = "Capture your thoughts, reflections, or moments for this day.",
                        actionText = "Write something",
                        onActionClick = { onNavigateToEditor(currentDate, null) },
                        modifier = Modifier.padding(vertical = 48.dp)
                    )
                }
            } else {
                items(entries, key = { it.id }) { entry ->
                    KisekiCard(
                        onClick = { onNavigateToEditor(currentDate, entry.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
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

                            val cleanBody = entry.body.replace("""(?:\s*#[a-zA-Z0-9_\u0080-\uFFFF-]+)+$""".toRegex(), "").trim()
                            if (cleanBody.isNotEmpty()) {
                                Text(
                                    text = cleanBody,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = customFont,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 22.sp
                                    ),
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Attached Media Row
                            if (entry.media.isNotEmpty()) {
                                LazyRow(
                                    modifier = Modifier.padding(top = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(entry.media, key = { it.id }) { m ->
                                        DecryptedThumbnail(
                                            media = m,
                                            vaultStorage = viewModel.storage,
                                            masterKey = viewModel.sessionKeyHolder.masterKey,
                                            size = 84.dp
                                        )
                                    }
                                }
                            }

                            // Tags
                            if (entry.tags.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.padding(top = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    for (t in entry.tags) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = RoundedCornerShape(9999.dp),
                                            modifier = Modifier.clickable { onNavigateToSearchWithTag(t.name) }
                                        ) {
                                            Text(
                                                text = "#${t.name.lowercase()}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.primary
                                                ),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Metadata
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "${entry.wordCount} words" +
                                        (if (entry.media.isNotEmpty()) " · 📷 ${entry.media.size}" else "") +
                                        " · ${entry.entryType.value}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.outline,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                }

                item {
                    // Add Another Entry Button
                    OutlinedButton(
                        onClick = { onNavigateToEditor(currentDate, null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Add another entry",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }
    }
}
