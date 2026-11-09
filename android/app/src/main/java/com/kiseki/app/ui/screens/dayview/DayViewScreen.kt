package com.kiseki.app.ui.screens.dayview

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.DailySummary
import com.kiseki.app.domain.model.JournalEntry
import com.kiseki.app.ui.components.DecryptedThumbnail
import com.kiseki.app.ui.theme.KisekiColors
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
            .background(KisekiColors.Background)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(KisekiColors.Surface)
                .border(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.25f))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Back", tint = KisekiColors.OnSurface)
            }

            // Date Nav Row
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { currentDate = DateUtils.addDays(currentDate, -1) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Day", tint = KisekiColors.Outline)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable(enabled = currentDate != today) { currentDate = today }
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = DateUtils.formatDate(currentDate),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KisekiColors.OnSurface
                    )
                    if (currentDate == today) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(KisekiColors.SurfaceContainerHigh, RoundedCornerShape(3.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "TODAY",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = KisekiColors.Primary,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { if (canGoNext) currentDate = DateUtils.addDays(currentDate, 1) },
                    enabled = canGoNext,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Next Day",
                        tint = if (canGoNext) KisekiColors.Outline else KisekiColors.Outline.copy(alpha = 0.3f)
                    )
                }
            }

            if (currentDate != today) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(KisekiColors.SurfaceContainerLow)
                        .border(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                        .clickable { currentDate = today }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text("Today", fontSize = 12.sp, color = KisekiColors.Primary, fontWeight = FontWeight.Medium)
                }
            } else {
                Spacer(modifier = Modifier.width(40.dp))
            }
        }

        // Mood Badge if set
        summary?.mood?.let { moodLevel ->
            val moodColor = summary?.color?.let { Color(android.graphics.Color.parseColor(it)) } ?: KisekiColors.Primary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(KisekiColors.SurfaceContainerLow)
                    .border(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(moodColor, CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = Constants.getMoodLabel(moodLevel),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KisekiColors.OnSurface,
                    modifier = Modifier.weight(1f)
                )
                if ((summary?.wordCount ?: 0) > 0) {
                    Text(
                        text = "${summary?.wordCount} words",
                        fontSize = 13.sp,
                        color = KisekiColors.Outline,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // Main List Content
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = 48.dp
            )
        ) {
            if (entries.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 64.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .background(KisekiColors.SurfaceContainerLow, CircleShape)
                                .border(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.3f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null, tint = KisekiColors.Outline, modifier = Modifier.size(40.dp))
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Nothing written yet.",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = KisekiColors.OnSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Capture your thoughts for this day.",
                            fontSize = 14.sp,
                            color = KisekiColors.Outline
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = { onNavigateToEditor(currentDate, null) },
                            colors = ButtonDefaults.buttonColors(containerColor = KisekiColors.Primary, contentColor = KisekiColors.OnPrimary),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Write something", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                items(entries, key = { it.id }) { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(KisekiColors.SurfaceContainerLow)
                            .border(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                            .clickable { onNavigateToEditor(currentDate, entry.id) }
                            .padding(18.dp)
                    ) {
                        if (!entry.title.isNullOrBlank()) {
                            Text(
                                text = entry.title,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = customFont,
                                color = KisekiColors.Primary,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        val cleanBody = entry.body.replace("""(?:\s*#[a-zA-Z0-9_\u0080-\uFFFF-]+)+$""".toRegex(), "").trim()
                        if (cleanBody.isNotEmpty()) {
                            Text(
                                text = cleanBody,
                                fontSize = 15.sp,
                                fontFamily = customFont,
                                color = KisekiColors.OnSurfaceVariant,
                                lineHeight = 22.sp,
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
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(9999.dp))
                                            .background(KisekiColors.SurfaceContainer)
                                            .border(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.3f), RoundedCornerShape(9999.dp))
                                            .clickable { onNavigateToSearchWithTag(t.name) }
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "#${t.name.lowercase()}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = KisekiColors.Secondary
                                        )
                                    }
                                }
                            }
                        }

                        // Metadata
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "${entry.wordCount} words" +
                                    (if (entry.media.isNotEmpty()) " · 📷 ${entry.media.size}" else "") +
                                    " · ${entry.entryType.value}",
                            fontSize = 12.sp,
                            color = KisekiColors.Outline,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                item {
                    // Add Another Entry Button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .clickable { onNavigateToEditor(currentDate, null) }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = KisekiColors.Primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add another entry", fontSize = 14.sp, color = KisekiColors.Primary, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}
