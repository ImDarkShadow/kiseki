package com.kiseki.app.ui.screens.pixels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.DayPixel
import com.kiseki.app.domain.model.MoodLevel
import com.kiseki.app.ui.components.KisekiButton
import com.kiseki.app.ui.components.KisekiSegmentedControl
import com.kiseki.app.ui.components.KisekiTopHeader
import com.kiseki.app.ui.theme.LocalIsDarkTheme
import com.kiseki.app.ui.theme.MoodColors
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.util.DateUtils
import com.kiseki.app.util.TextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.roundToInt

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
    val dataVersion by viewModel.vaultDataVersion.collectAsState()
    var selectedYear by remember { mutableIntStateOf(currentYear) }
    var viewMode by remember { mutableStateOf(PixelViewMode.MONTHLY) }
    var pixelMap by remember { mutableStateOf<Map<String, DayPixel>>(emptyMap()) }

    val yearMonths = remember(selectedYear) {
        val yearPrefix = selectedYear.toString().padStart(4, '0')
        val cal = Calendar.getInstance()
        (0 until 12).map { monthIndex ->
            cal.set(selectedYear, monthIndex, 1)
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val monthStr = (monthIndex + 1).toString().padStart(2, '0')
            List(daysInMonth) { dayIdx ->
                "$yearPrefix-$monthStr-${(dayIdx + 1).toString().padStart(2, '0')}"
            }
        }
    }
    val allYearDays = remember(yearMonths) { yearMonths.flatten() }

    // Selected Day Sheet preview
    var previewDate by remember { mutableStateOf<String?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(selectedYear, dataVersion) {
        val map = withContext(Dispatchers.IO) {
            try {
                viewModel.summaryRepo.getYearPixelMap(selectedYear.toString())
            } catch (_: Exception) {
                emptyMap()
            }
        }
        pixelMap = map
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Unified pinned header matching Home, Storyline, Search, and Settings
        KisekiTopHeader(
            eyebrow = "KISEKI · PIXELS",
            title = "Year in Pixels",
            subtitle = "Your mood across the year.",
            modifier = Modifier.padding(horizontal = 20.dp),
            trailing = {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(26.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { selectedYear -= 1 },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous Year",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = selectedYear.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { selectedYear += 1 },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next Year",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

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

            if (viewMode == PixelViewMode.MONTHLY) {
                MonthlyPixelsView(
                    yearMonths = yearMonths,
                    today = today,
                    isDark = isDark,
                    pixelMap = pixelMap,
                    onDayClick = { previewDate = it }
                )
            } else {
                ContinuousPixelsView(
                    allDays = allYearDays,
                    year = selectedYear,
                    today = today,
                    isDark = isDark,
                    pixelMap = pixelMap,
                    onDayClick = { previewDate = it }
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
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
    yearMonths: List<List<String>>,
    today: String,
    isDark: Boolean,
    pixelMap: Map<String, DayPixel>,
    onDayClick: (String) -> Unit
) {
    val emptyCellColor = if (isDark) Color(0xFF222630) else Color(0xFFE0E3E8)
    val todayRingColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        yearMonths.forEachIndexed { monthIndex, days ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = MONTH_LABELS[monthIndex],
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                PixelGridCanvas(
                    days = days,
                    today = today,
                    isDark = isDark,
                    pixelMap = pixelMap,
                    emptyCellColor = emptyCellColor,
                    todayRingColor = todayRingColor,
                    accessibilityLabel = "${MONTH_LABELS[monthIndex]} mood grid",
                    onDayClick = onDayClick
                )
            }
        }
    }
}

@Composable
private fun ContinuousPixelsView(
    allDays: List<String>,
    year: Int,
    today: String,
    isDark: Boolean,
    pixelMap: Map<String, DayPixel>,
    onDayClick: (String) -> Unit
) {
    val emptyCellColor = if (isDark) Color(0xFF222630) else Color(0xFFE0E3E8)
    val todayRingColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)

    PixelGridCanvas(
        days = allDays,
        today = today,
        isDark = isDark,
        pixelMap = pixelMap,
        emptyCellColor = emptyCellColor,
        todayRingColor = todayRingColor,
        accessibilityLabel = "$year continuous mood grid",
        onDayClick = onDayClick
    )
}

/**
 * Draws an entire month or year grid on a single Canvas with O(1) tap hit-testing
 * to avoid composing hundreds of individual Material clickable boxes on tab entry.
 */
@Composable
private fun PixelGridCanvas(
    days: List<String>,
    today: String,
    isDark: Boolean,
    pixelMap: Map<String, DayPixel>,
    emptyCellColor: Color,
    todayRingColor: Color,
    accessibilityLabel: String,
    onDayClick: (String) -> Unit,
    columns: Int = 19,
    gap: Dp = 4.dp,
    cornerRadius: Dp = 3.dp
) {
    val rows = (days.size + columns - 1) / columns
    val ringWidth = 1.5.dp

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val width = constraints.maxWidth
                val gapPx = gap.toPx()
                val cellSize = ((width - gapPx * (columns - 1)) / columns).coerceAtLeast(1f)
                val height = (rows * cellSize + (rows - 1) * gapPx).roundToInt().coerceAtLeast(1)
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(width, height) {
                    placeable.placeRelative(0, 0)
                }
            }
            .semantics { contentDescription = accessibilityLabel }
            .pointerInput(days, pixelMap, today, columns) {
                detectTapGestures { offset ->
                    val gapPx = gap.toPx()
                    val cellSize = (size.width - gapPx * (columns - 1)) / columns
                    val step = cellSize + gapPx
                    if (step <= 0f) return@detectTapGestures
                    val col = (offset.x / step).toInt()
                    val row = (offset.y / step).toInt()
                    if (col !in 0 until columns || row !in 0 until rows) return@detectTapGestures
                    if (offset.x - col * step > cellSize || offset.y - row * step > cellSize) return@detectTapGestures
                    val index = row * columns + col
                    if (index !in days.indices) return@detectTapGestures
                    val dateStr = days[index]
                    if (dateStr <= today || pixelMap[dateStr] != null) {
                        onDayClick(dateStr)
                    }
                }
            }
    ) {
        val gapPx = gap.toPx()
        val cellSize = (size.width - gapPx * (columns - 1)) / columns
        val step = cellSize + gapPx
        val corner = CornerRadius(cornerRadius.toPx())
        val ringStrokePx = ringWidth.toPx()
        val halfStroke = ringStrokePx / 2f

        for (index in days.indices) {
            val row = index / columns
            val col = index % columns
            val left = col * step
            val top = row * step
            val dateStr = days[index]
            val pixel = pixelMap[dateStr]
            val isFuture = dateStr > today
            val baseColor = pixel?.mood?.let { MoodColors.getColor(it, isDark) } ?: emptyCellColor
            val fillColor = if (isFuture && pixel?.mood == null) baseColor.copy(alpha = 0.45f) else baseColor

            drawRoundRect(
                color = fillColor,
                topLeft = Offset(left, top),
                size = Size(cellSize, cellSize),
                cornerRadius = corner
            )
            if (dateStr == today) {
                drawRoundRect(
                    color = todayRingColor,
                    topLeft = Offset(left + halfStroke, top + halfStroke),
                    size = Size(cellSize - ringStrokePx, cellSize - ringStrokePx),
                    cornerRadius = corner,
                    style = Stroke(width = ringStrokePx)
                )
            }
        }
    }
}
