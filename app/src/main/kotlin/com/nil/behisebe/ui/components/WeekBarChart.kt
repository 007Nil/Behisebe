package com.nil.behisebe.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nil.behisebe.utils.toCurrency
import com.nil.behisebe.utils.toDayLabel
import com.nil.behisebe.utils.toIso
import com.nil.behisebe.utils.toWeekdayLabel
import java.time.LocalDate

/** [total] is in paise. */
data class DayTotal(val date: LocalDate, val total: Long)

private val PlotHeight = 120.dp
private val MaxBarWidth = 24.dp
private val BarCornerRadius = 4.dp
private val MinBarHeight = 8.dp
private val EmptyDayHeight = 3.dp

/** Bar heights from 0 to 1, relative to the largest. Zero and negative totals are 0. */
internal fun barFractions(totals: List<Long>): List<Float> {
    val largest = totals.maxOrNull()?.takeIf { it > 0 } ?: return totals.map { 0f }
    return totals.map { if (it > 0) (it.toDouble() / largest).toFloat() else 0f }
}

/**
 * One tappable bar per day, with the last day of [days] being today. It has no value labels:
 * the caller shows the exact amount of [selectedDay].
 */
@Composable
fun WeekBarChart(
    days: List<DayTotal>,
    selectedDay: DayTotal?,
    onDayClick: (DayTotal) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = days.last().date
    val fractions = remember(days) { barFractions(days.map { it.total }) }

    // Saved, so the bars do not grow again each time the chart scrolls back into view.
    var hasGrown by rememberSaveable { mutableStateOf(false) }
    val growth = remember { Animatable(if (hasGrown) 1f else 0f) }
    LaunchedEffect(growth) {
        hasGrown = true
        growth.animateTo(1f, tween(durationMillis = 500, easing = FastOutSlowInEasing))
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // One size for all labels: small enough for the widest, whatever the font scale.
        val labelWidth = (constraints.maxWidth / days.size * 0.9f).toInt()
        var labelStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
        days.forEach {
            labelStyle = rememberFittingStyle(it.date.toWeekdayLabel(), labelStyle, labelWidth)
        }

        Row {
            days.forEachIndexed { index, day ->
                DayColumn(
                    day = day,
                    today = today,
                    fraction = fractions[index],
                    growth = { growth.value },
                    selected = day == selectedDay,
                    labelStyle = labelStyle,
                    onClick = { onDayClick(day) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DayColumn(
    day: DayTotal,
    today: LocalDate,
    fraction: Float,
    growth: () -> Float,
    selected: Boolean,
    labelStyle: TextStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isToday = day.date == today
    val barColor = if (isToday) colors.primary else colors.outline
    val baselineColor = colors.outlineVariant
    val shape = MaterialTheme.shapes.small
    val amount = if (day.total == 0L) "no spending" else day.total.toCurrency()
    val description = "${day.date.toIso().toDayLabel(today)}, $amount"

    Column(
        modifier = modifier
            .clip(shape)
            .then(
                if (selected) {
                    Modifier
                        .background(colors.surfaceContainerHighest)
                        .border(2.dp, colors.primary, shape)
                } else {
                    Modifier
                }
            )
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(PlotHeight),
        ) {
            val barWidth = minOf(MaxBarWidth.toPx(), size.width * 0.7f)
            val barHeight = if (day.total > 0) {
                maxOf(size.height * fraction, MinBarHeight.toPx())
            } else {
                EmptyDayHeight.toPx()
            } * growth()
            val corner = CornerRadius(minOf(BarCornerRadius.toPx(), barHeight))
            val bar = Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = Rect(
                            offset = Offset((size.width - barWidth) / 2f, size.height - barHeight),
                            size = Size(barWidth, barHeight),
                        ),
                        topLeft = corner,
                        topRight = corner,
                    )
                )
            }
            drawPath(bar, barColor)
            drawLine(
                color = baselineColor,
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height),
                strokeWidth = 1.dp.toPx(),
            )
        }
        Text(
            text = day.date.toWeekdayLabel(),
            style = labelStyle,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
            color = if (isToday) colors.onSurface else colors.onSurfaceVariant,
            softWrap = false,
            maxLines = 1,
            modifier = Modifier
                .padding(top = 8.dp)
                .clearAndSetSemantics {},
        )
    }
}
