package com.nil.behisebe.ui.screens.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nil.behisebe.ui.components.DayTotal
import com.nil.behisebe.ui.components.FittingText
import com.nil.behisebe.ui.components.WeekBarChart
import com.nil.behisebe.ui.theme.tabular
import com.nil.behisebe.utils.toCurrency
import com.nil.behisebe.utils.toDayLabel
import com.nil.behisebe.utils.toIso

/** Spending over the last seven days. [days] is oldest first and ends today. */
@Composable
internal fun WeekCard(days: List<DayTotal>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large)
            .padding(vertical = 20.dp),
    ) {
        if (days.all { it.total == 0L }) {
            WeekCardTitle("Last 7 days")
            Text(
                text = "No spending in the last 7 days",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
            )
        } else {
            WeekSpending(days)
        }
    }
}

@Composable
private fun WeekSpending(days: List<DayTotal>) {
    // Kept as a date, so the selection clears once that day leaves the window.
    var selectedIso by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = days.find { it.date.toIso() == selectedIso }

    WeekCardTitle(selected?.date?.toIso()?.toDayLabel(today = days.last().date) ?: "Last 7 days")
    FittingText(
        text = (selected?.total ?: days.sumOf { it.total }).toCurrency(),
        style = MaterialTheme.typography.headlineLarge.tabular,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
    WeekBarChart(
        days = days,
        selectedDay = selected,
        onDayClick = { day -> selectedIso = if (day == selected) null else day.date.toIso() },
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 16.dp),
    )
}

@Composable
private fun WeekCardTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .semantics { heading() },
    )
}
