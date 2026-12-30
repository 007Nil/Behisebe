package com.nil.behisebe.ui.screens.investments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nil.behisebe.data.model.Investment
import com.nil.behisebe.ui.components.AmountField
import com.nil.behisebe.ui.components.DateSection
import com.nil.behisebe.ui.components.EditorSheet
import com.nil.behisebe.ui.components.TonalTextField
import com.nil.behisebe.utils.sanitizeAmountInput
import com.nil.behisebe.utils.toAmountMinorOrNull
import com.nil.behisebe.utils.toIso
import com.nil.behisebe.utils.toLocalDateOrNull
import com.nil.behisebe.utils.toPlainAmount
import java.time.LocalDate

/** Amount as typed, always positive, for an investment that may have been taken out. */
internal fun Investment.amountText(): String =
    (if (amountMinor < 0) -amountMinor else amountMinor).toPlainAmount()

/** Bottom sheet that edits [investment], or records a new one when it is null. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InvestmentEditorSheet(
    investment: Investment?,
    nameSuggestions: List<String>,
    onSave: (Investment) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var isTakenOut by rememberSaveable { mutableStateOf(investment != null && investment.amountMinor < 0) }
    var amountText by rememberSaveable { mutableStateOf(investment?.amountText().orEmpty()) }
    var name by rememberSaveable { mutableStateOf(investment?.name.orEmpty()) }
    var isoDate by rememberSaveable { mutableStateOf(investment?.date ?: LocalDate.now().toIso()) }
    val amountMinor = amountText.toAmountMinorOrNull()

    EditorSheet(
        title = if (investment == null) "New investment" else "Edit investment",
        confirmLabel = if (investment == null) "Add investment" else "Save changes",
        canConfirm = amountMinor != null,
        onConfirm = {
            if (amountMinor != null) {
                onSave(
                    Investment(
                        amountMinor = if (isTakenOut) -amountMinor else amountMinor,
                        name = name.trim(),
                        date = isoDate,
                    )
                )
            }
        },
        onDismiss = onDismiss,
    ) { closeWith ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !isTakenOut,
                onClick = { isTakenOut = false },
                label = { Text("Put in") },
            )
            FilterChip(
                selected = isTakenOut,
                onClick = { isTakenOut = true },
                label = { Text("Taken out") },
            )
        }
        AmountField(
            value = amountText,
            onValueChange = { amountText = sanitizeAmountInput(it, amountText) },
            requestFocus = investment == null,
        )
        Column {
            TonalTextField(
                value = name,
                onValueChange = { name = it },
                label = "Name (optional)",
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                nameSuggestions.forEach { suggestion ->
                    SuggestionChip(
                        onClick = { name = suggestion },
                        label = {
                            Text(suggestion, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                    )
                }
            }
        }
        DateSection(
            date = isoDate.toLocalDateOrNull() ?: LocalDate.now(),
            onDateChange = { isoDate = it.toIso() },
            allowFuture = false,
        )
        if (investment != null) {
            TextButton(
                onClick = { closeWith(onDelete) },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) { Text("Delete") }
        }
    }
}
