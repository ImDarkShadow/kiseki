package com.kiseki.app.ui.screens.pixels

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.domain.model.Constants
import com.kiseki.app.domain.model.DayPixel
import com.kiseki.app.domain.model.MoodLevel
import com.kiseki.app.ui.theme.*
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

private val MONTH_LABELS = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")

private enum class PixelViewMode {
    MONTHLY, CONTINUOUS
}

@Composable
fun YearInPixelsScreen(
    viewModel: VaultViewModel,
    onNavigateToDay: (String) -> Unit
) {
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    var selectedYear by remember { mutableIntStateOf(currentYear) }
    var viewMode by remember { mutableStateOf(PixelViewMode.MONTHLY) }
    var pixelMap by remember { mutableStateOf<Map<String, DayPixel>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }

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

    Scaffold(
        containerColor = AmoledBlack
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // App Name Top Bar
            Text(
                text = "KISEKI",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = PureWhite,
                    letterSpacing = 3.sp
                )
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Title & Subtitle
            Text(
                text = "Year in Pixels",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = PureWhite
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Reflect on the colors of your year, one day at a time.",
                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Year picker row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedYear -= 1 }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous Year",
                        tint = PureWhite
                    )
                }

                Text(
                    text = selectedYear.toString(),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    ),
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                IconButton(onClick = { selectedYear += 1 }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next Year",
                        tint = PureWhite
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // View Mode Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceDark)
                        .padding(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (viewMode == PixelViewMode.MONTHLY) PureWhite else Color.Transparent)
                            .clickable { viewMode = PixelViewMode.MONTHLY }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Monthly",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (viewMode == PixelViewMode.MONTHLY) AmoledBlack else TextSecondary
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (viewMode == PixelViewMode.CONTINUOUS) PureWhite else Color.Transparent)
                            .clickable { viewMode = PixelViewMode.CONTINUOUS }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Continuous",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (viewMode == PixelViewMode.CONTINUOUS) AmoledBlack else TextSecondary
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Mood Legend
            Surface(
                color = SurfaceCard,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MoodLevel.entries.reversed().forEach { level ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Constants.getMoodColorCompose(level), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = Constants.getMoodLabel(level).uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    color = TextMuted
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Accent)
                }
            } else {
                if (viewMode == PixelViewMode.MONTHLY) {
                    MonthlyPixelsView(
                        year = selectedYear,
                        pixelMap = pixelMap,
                        onDayClick = onNavigateToDay
                    )
                } else {
                    ContinuousPixelsView(
                        year = selectedYear,
                        pixelMap = pixelMap,
                        onDayClick = onNavigateToDay
                    )
                }
            }

            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}

@Composable
private fun MonthlyPixelsView(
    year: Int,
    pixelMap: Map<String, DayPixel>,
    onDayClick: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (monthIndex in 0 until 12) {
            val monthNum = monthIndex + 1
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, monthIndex)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Month Label
                Text(
                    text = MONTH_LABELS[monthIndex],
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextMuted,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    modifier = Modifier.width(36.dp)
                )

                Spacer(modifier = Modifier.width(4.dp))

                // Days
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (day in 1..daysInMonth) {
                        val dateStr = String.format("%04d-%02d-%02d", year, monthNum, day)
                        val pixel = pixelMap[dateStr]
                        val cellColor = if (pixel?.color != null) {
                            try {
                                Color(android.graphics.Color.parseColor(pixel.color))
                            } catch (_: Exception) {
                                SurfaceElevated
                            }
                        } else {
                            SurfaceDark
                        }

                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(cellColor)
                                .clickable { onDayClick(dateStr) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinuousPixelsView(
    year: Int,
    pixelMap: Map<String, DayPixel>,
    onDayClick: (String) -> Unit
) {
    // Generate all days of year in order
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

    // Grid layout with 19 columns
    val columns = 19
    val rows = (allDays.size + columns - 1) / columns

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (row in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (col in 0 until columns) {
                    val index = row * columns + col
                    if (index < allDays.size) {
                        val dateStr = allDays[index]
                        val pixel = pixelMap[dateStr]
                        val cellColor = if (pixel?.color != null) {
                            try {
                                Color(android.graphics.Color.parseColor(pixel.color))
                            } catch (_: Exception) {
                                SurfaceElevated
                            }
                        } else {
                            SurfaceDark
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(cellColor)
                                .clickable { onDayClick(dateStr) }
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
