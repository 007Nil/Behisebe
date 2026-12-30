package com.nil.behisebe.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nil.behisebe.utils.toDisplayDate
import com.nil.behisebe.utils.toIso
import com.nil.behisebe.utils.toUtcMillis
import com.nil.behisebe.utils.utcMillisToLocalDate
import java.time.LocalDate

/** Picks a day: today, yesterday, or any other one from a calendar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DateSection(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    allowFuture: Boolean = true,
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    val yesterday = today.minusDays(1)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle("Date")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = date == today,
                onClick = { onDateChange(today) },
                label = { Text("Today") },
            )
            FilterChip(
                selected = date == yesterday,
                onClick = { onDateChange(yesterday) },
                label = { Text("Yesterday") },
            )
            FilterChip(
                selected = date != today && date != yesterday,
                onClick = { showPicker = true },
                label = { Text(date.toIso().toDisplayDate()) },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.CalendarToday,
                        contentDescription = "Pick a date",
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                },
            )
        }
    }

    if (showPicker) {
        DayPickerDialog(
            date = date,
            latest = if (allowFuture) null else today,
            onConfirm = {
                onDateChange(it)
                showPicker = false
            },
            onDismiss = { showPicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPickerDialog(
    date: LocalDate,
    latest: LocalDate?,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val selectableDates = remember(latest) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) =
                latest == null || utcTimeMillis <= latest.toUtcMillis()

            override fun isSelectableYear(year: Int) = latest == null || year <= latest.year
        }
    }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = date.toUtcMillis(),
        selectableDates = selectableDates,
    )
    val selectedMillis = pickerState.selectedDateMillis?.takeIf(selectableDates::isSelectableDate)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { selectedMillis?.let { onConfirm(it.utcMillisToLocalDate()) } },
                enabled = selectedMillis != null,
            ) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

/** Heading of one part of a form. */
@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { heading() },
    )
}
