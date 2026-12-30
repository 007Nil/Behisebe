package com.nil.behisebe.ui.screens.find

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nil.behisebe.data.model.ExpenseWithCategory
import com.nil.behisebe.ui.components.ExpenseRow
import com.nil.behisebe.ui.components.GroupedRowGap
import com.nil.behisebe.ui.components.TonalTextField
import com.nil.behisebe.ui.components.groupedRowShape
import com.nil.behisebe.ui.theme.tabular
import com.nil.behisebe.utils.toCurrency
import com.nil.behisebe.utils.toDisplayDate
import com.nil.behisebe.utils.toDisplayMonth
import com.nil.behisebe.utils.withNoun

/** Search over all expenses, also used to list one category in one month. */
@Composable
fun FindScreen(
    onBack: () -> Unit,
    onEditExpense: (Long) -> Unit,
    viewModel: FindViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val query by viewModel.query.collectAsState()

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                ),
            ) {
                SearchBar(
                    query = query,
                    onQueryChange = viewModel::onQueryChange,
                    focusOnOpen = viewModel.opensForTyping,
                    onBack = onBack,
                )
                FilterChips(state, viewModel::clearMonth, viewModel::clearCategory)
            }
        },
    ) { padding ->
        val results = state.results
        when {
            state.isIdle -> Hint("Search notes, categories or amounts", Modifier.padding(padding))
            results == null -> Unit
            results.isEmpty() -> Hint("No matching expenses", Modifier.padding(padding))
            else -> Results(results, onEditExpense, Modifier.padding(padding))
        }
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    focusOnOpen: Boolean,
    onBack: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var focusPending by rememberSaveable { mutableStateOf(focusOnOpen) }
    LaunchedEffect(Unit) {
        if (focusPending) {
            focusPending = false
            focusRequester.requestFocus()
        }
    }
    Row(
        modifier = Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        TonalTextField(
            value = query,
            onValueChange = onQueryChange,
            label = "Search expenses",
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            trailingIcon = if (query.isEmpty()) {
                null
            } else {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChips(state: FindUiState, onClearMonth: () -> Unit, onClearCategory: () -> Unit) {
    FlowRow(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.categoryName != null) RemovableChip(state.categoryName, onClearCategory)
        if (state.month.isNotEmpty()) RemovableChip(state.month.toDisplayMonth(), onClearMonth)
    }
}

@Composable
private fun RemovableChip(text: String, onRemove: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingIcon = {
            Icon(
                Icons.Filled.Close,
                contentDescription = null,
                modifier = Modifier.size(InputChipDefaults.IconSize),
            )
        },
        modifier = Modifier.semantics { contentDescription = "Remove filter $text" },
    )
}

@Composable
private fun Results(
    results: List<ExpenseWithCategory>,
    onEditExpense: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(GroupedRowGap),
    ) {
        item(key = "summary") {
            val total = results.sumOf { it.expense.amountMinor }
            Text(
                text = "${results.size.withNoun("expense")}, ${total.toCurrency()}",
                style = MaterialTheme.typography.titleMedium.tabular,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
        }
        itemsIndexed(results, key = { _, item -> item.expense.id }) { index, item ->
            val date = item.expense.date.toDisplayDate()
            ExpenseRow(
                item = item,
                supporting = if (item.expense.note.isBlank()) date else "$date · ${item.expense.note}",
                onClick = { onEditExpense(item.expense.id) },
                modifier = Modifier.clip(groupedRowShape(index, results.size)),
            )
        }
    }
}

@Composable
private fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
    )
}
