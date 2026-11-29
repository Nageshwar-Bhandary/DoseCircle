package com.nagi.dosecircle.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nagi.dosecircle.util.DailyAdherence
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

// Status chip pastel palette matching HistoryScreen
private val TakenColor = Color(0xFF2E9F63)
private val SkippedColor = Color(0xFF7B8794)
private val MissedColor = Color(0xFFE05368)
private val EmptyBarColor = Color(0xFFEBE7F7)

/**
 * 7-day adherence stacked bar chart.
 *
 * Displays seven bars from oldest to today, with weekday labels derived dynamically from each date.
 * Bars stack Taken (green), Skipped (grey), and Missed (red).
 * Empty days display a light-coloured placeholder bar.
 * Adherence percentages are shown above bars that contain data.
 */
@Composable
fun AdherenceChart(
    dailyData: List<DailyAdherence>,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now()
) {
    val days = if (dailyData.size == 7) dailyData else emptyList()

    val accessibilityDescription = buildString {
        append("Weekly adherence chart: ")
        days.forEach { day ->
            val dayName = day.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
            if (day.hasData) {
                append("$dayName ${day.adherencePercentage}% adherence, ${day.takenCount} taken, ${day.skippedCount} skipped, ${day.missedCount} missed; ")
            } else {
                append("$dayName no recorded doses; ")
            }
        }
    }

    Column(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = accessibilityDescription
        }
    ) {
        // Chart title
        Text(
            text = "Weekly Adherence",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF24213A),
            modifier = Modifier.padding(bottom = 6.dp)
        )

        // 7 Bars Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            days.forEach { day ->
                DayBarColumn(
                    day = day,
                    isToday = day.date == today,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Legend
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem(color = TakenColor, label = "Taken")
            Spacer(modifier = Modifier.width(14.dp))
            LegendItem(color = SkippedColor, label = "Skipped")
            Spacer(modifier = Modifier.width(14.dp))
            LegendItem(color = MissedColor, label = "Missed")
        }
    }
}

@Composable
private fun DayBarColumn(
    day: DailyAdherence,
    isToday: Boolean,
    modifier: Modifier = Modifier
) {
    // Derive weekday initial dynamically from each DailyAdherence.date
    val dayLetter = when (day.date.dayOfWeek) {
        DayOfWeek.MONDAY -> "M"
        DayOfWeek.TUESDAY -> "T"
        DayOfWeek.WEDNESDAY -> "W"
        DayOfWeek.THURSDAY -> "T"
        DayOfWeek.FRIDAY -> "F"
        DayOfWeek.SATURDAY -> "S"
        DayOfWeek.SUNDAY -> "S"
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Percentage above bar with data
        Box(
            modifier = Modifier.height(16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (day.hasData) {
                Text(
                    text = "${day.adherencePercentage}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.Bold,
                    color = if (day.adherencePercentage >= 80) {
                        TakenColor
                    } else if (day.adherencePercentage >= 50) {
                        Color(0xFFD97706)
                    } else {
                        MissedColor
                    },
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Stacked Bar Canvas
        Canvas(
            modifier = Modifier
                .width(18.dp)
                .height(68.dp)
        ) {
            val cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            val path = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = size.height,
                        cornerRadius = cornerRadius
                    )
                )
            }

            if (!day.hasData || (day.takenCount == 0 && day.skippedCount == 0 && day.missedCount == 0)) {
                // Empty light-coloured placeholder bar
                drawRoundRect(
                    color = EmptyBarColor,
                    cornerRadius = cornerRadius
                )
            } else {
                val total = day.takenCount + day.skippedCount + day.missedCount
                val takenFrac = day.takenCount.toFloat() / total
                val skippedFrac = day.skippedCount.toFloat() / total
                val missedFrac = day.missedCount.toFloat() / total

                clipPath(path) {
                    drawRect(color = EmptyBarColor)

                    var currentY = 0f
                    // Stack from top to bottom: Missed (red), Skipped (grey), Taken (green at bottom)
                    if (missedFrac > 0f) {
                        val h = size.height * missedFrac
                        drawRect(
                            color = MissedColor,
                            topLeft = Offset(0f, currentY),
                            size = Size(size.width, h)
                        )
                        currentY += h
                    }
                    if (skippedFrac > 0f) {
                        val h = size.height * skippedFrac
                        drawRect(
                            color = SkippedColor,
                            topLeft = Offset(0f, currentY),
                            size = Size(size.width, h)
                        )
                        currentY += h
                    }
                    if (takenFrac > 0f) {
                        val h = size.height - currentY
                        drawRect(
                            color = TakenColor,
                            topLeft = Offset(0f, currentY),
                            size = Size(size.width, h)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Weekday initial dynamically derived from day.date
        Text(
            text = dayLetter,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (isToday) Color(0xFF6554F0) else Color(0xFF6B6687),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, shape = RoundedCornerShape(2.dp))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = Color(0xFF6B6687),
            fontWeight = FontWeight.Medium
        )
    }
}
