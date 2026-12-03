package com.kiseki.app.ui.screens.pixels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.DayPixel
import com.kiseki.app.domain.model.MoodLevel
import com.kiseki.app.ui.components.KisekiButton
import com.kiseki.app.ui.components.KisekiSegmentedControl
import com.kiseki.app.ui.theme.LocalIsDarkTheme
import com.kiseki.app.ui.theme.MoodColors
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.util.DateUtils
import com.kiseki.app.util.TextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

private val MONTH_LABELS = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")

private enum class PixelViewMode {
    MONTHLY, CONTINUOUS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YearInPixelsScreen(
    viewModel: VaultViewModel,
    onNavigateToDay: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val today = remember { DateUtils.todayLocalDate() }
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    var selectedYear by remember { mutableIntStateOf(currentYear) }
    var viewMode by remember { mutableStateOf(PixelViewMode.MONTHLY) }
    var pixelMap by remember { mutableStateOf<Map<String, DayPixel>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }

    // Selected Day Sheet preview
    var previewDate by remember { mutableStateOf<String?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(selectedYear) {
        isLoading = true
        withContext(Dispatchers.IO) {
            val map = viewModel.summaryRepo.getYearPixelMap(selectedYear.toString())
            withContext(Dispatchers.Main) {
                pixelMap = map
                isLoading = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // Top KISEKI Wordmark
        Text(
            text = "KISEKI",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                letterSpacing = 4.sp
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 10.dp)
        )

            // Title & Subtitle (Centered, editorial matching design)
            Text(
                text = "Year in Pixels",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Your mood across the year.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Year selector (Minimal, clean chevrons matching design)
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                IconButton(
                    onClick = { selectedYear -= 1 },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous Year",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = selectedYear.toString(),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = 1.sp
                    )
                )

                IconButton(
                    onClick = { selectedYear += 1 },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next Year",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // View Mode Switcher
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                KisekiSegmentedControl(
                    options = listOf("Monthly", "Continuous"),
                    selectedIndex = if (viewMode == PixelViewMode.MONTHLY) 0 else 1,
                    onOptionSelected = { idx ->
                        viewMode = if (idx == 0) PixelViewMode.MONTHLY else PixelViewMode.CONTINUOUS
                    }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Mood Legend (Directly on canvas with exact uppercase labels from design)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendItem(MoodLevel.AMAZING, "EXCELLENT")
                    LegendItem(MoodLevel.GOOD, "GOOD")
                    LegendItem(MoodLevel.NEUTRAL, "NEUTRAL")
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendItem(MoodLevel.BAD, "BAD")
                    LegendItem(MoodLevel.TERRIBLE, "AWFUL")
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Hairline separator below legend matching mockup
            HorizontalDivider(
                modifier = Modifier.fillMaxWidth(),
                thickness = 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )

            Spacer(modifier = Modifier.height(26.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(32.dp)
                    )
                }
            } else {
                if (viewMode == PixelViewMode.MONTHLY) {
                    MonthlyPixelsView(
                        year = selectedYear,
                        today = today,
                        isDark = isDark,
                        pixelMap = pixelMap,
                        onDayClick = { previewDate = it }
                    )
                } else {
                    ContinuousPixelsView(
                        year = selectedYear,
                        today = today,
                        isDark = isDark,
                        pixelMap = pixelMap,
                        onDayClick = { previewDate = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
    }

    // Day Preview Bottom Sheet
    if (previewDate != null) {
        val date = previewDate!!
        val pixel = pixelMap[date]
        val moodLevel = pixel?.mood

        ModalBottomSheet(
            onDismissRequest = { previewDate = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Text(
                    text = DateUtils.formatFullDate(date),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (moodLevel != null) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(MoodColors.getColor(moodLevel, isDark), CircleShape)
                        )
                        Text(
                            text = "Mood: ${Constants.getMoodLabel(moodLevel)}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        )
                        Text(
                            text = "No mood logged",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }

                val entryCount = pixel?.entryCount ?: 0
                if (entryCount > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${TextUtils.pluralize(entryCount, "memory", "memories")} · ${TextUtils.pluralize(pixel?.wordCount ?: 0, "word")}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace
                        )
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                KisekiButton(
                    text = if (entryCount > 0) "View Day Details" else "Open Day",
                    onClick = {
                        previewDate = null
                        onNavigateToDay(date)
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LegendItem(level: MoodLevel, label: String) {
    val isDark = LocalIsDarkTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MoodColors.getColor(level, isDark))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

/**
 * Monthly Pixels View:
 * Matches Continuous view square size with 19 columns and 4.dp spacing,
 * using slightly rounded corners (3.dp) for an elegant, cohesive tile look.
 */
@Composable
private fun MonthlyPixelsView(
    year: Int,
    today: String,
    isDark: Boolean,
    pixelMap: Map<String, DayPixel>,
    onDayClick: (String) -> Unit
) {
    val emptyCellColor = if (isDark) Color(0xFF222630) else Color(0xFFE0E3E8)
    val todayRingColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
    val columns = 19
    val gap = 4.dp
    val cellShape = RoundedCornerShape(3.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        for (monthIndex in 0 until 12) {
            val monthNum = monthIndex + 1
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.MONTH, monthIndex)
            }
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val numRows = (daysInMonth + columns - 1) / columns

            Column(modifier = Modifier.fillMaxWidth()) {
                // Month Label (JAN, FEB...)
                Text(
                    text = MONTH_LABELS[monthIndex],
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                // Grid of slightly rounded pixel squares matching Continuous size across 2 rows
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    for (row in 0 until numRows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (col in 0 until columns) {
                                val dayNumber = row * columns + col + 1
                                if (dayNumber <= daysInMonth) {
                                    val dateStr = String.format("%04d-%02d-%02d", year, monthNum, dayNumber)
                                    val pixel = pixelMap[dateStr]
                                    val isFuture = dateStr > today
                                    val isToday = dateStr == today
                                    val cellColor = pixel?.mood?.let { MoodColors.getColor(it, isDark) }
                                        ?: emptyCellColor

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(cellShape)
                                            .background(if (isFuture && pixel?.mood == null) cellColor.copy(alpha = 0.45f) else cellColor)
                                            .then(
                                                if (isToday) {
                                                    Modifier.border(1.5.dp, todayRingColor, cellShape)
                                                } else Modifier
                                            )
                                            .clickable(enabled = !isFuture || pixel != null) { onDayClick(dateStr) }
                                    )
                                } else {
                                    // Empty slot maintaining grid alignment
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinuousPixelsView(
    year: Int,
    today: String,
    isDark: Boolean,
    pixelMap: Map<String, DayPixel>,
    onDayClick: (String) -> Unit
) {
    val emptyCellColor = if (isDark) Color(0xFF222630) else Color(0xFFE0E3E8)
    val todayRingColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)

    val allDays = remember(year) {
        val days = mutableListOf<String>()
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.DAY_OF_YEAR, 1)
        }
        val totalDays = if (cal.getActualMaximum(Calendar.DAY_OF_YEAR) == 366) 366 else 365
        for (i in 1..totalDays) {
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH) + 1
            val d = cal.get(Calendar.DAY_OF_MONTH)
            days.add(String.format("%04d-%02d-%02d", y, m, d))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        days
    }

    val columns = 19
    val gap = 4.dp
    val cellShape = RoundedCornerShape(3.dp)
    val rows = (allDays.size + columns - 1) / columns

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        for (row in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                for (col in 0 until columns) {
                    val index = row * columns + col
                    if (index < allDays.size) {
                        val dateStr = allDays[index]
                        val pixel = pixelMap[dateStr]
                        val isFuture = dateStr > today
                        val isToday = dateStr == today
                        val cellColor = pixel?.mood?.let { MoodColors.getColor(it, isDark) }
                            ?: emptyCellColor

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(cellShape)
                                .background(if (isFuture && pixel?.mood == null) cellColor.copy(alpha = 0.45f) else cellColor)
                                .then(
                                    if (isToday) {
                                        Modifier.border(1.5.dp, todayRingColor, cellShape)
                                    } else Modifier
                                )
                                .clickable(enabled = !isFuture || pixel != null) { onDayClick(dateStr) }
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
