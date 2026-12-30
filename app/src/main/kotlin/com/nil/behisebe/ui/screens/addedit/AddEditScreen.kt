package com.nil.behisebe.ui.screens.addedit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nil.behisebe.data.model.Category
import com.nil.behisebe.ui.components.AmountField
import com.nil.behisebe.ui.components.CategoryChip
import com.nil.behisebe.ui.components.ConfirmDialog
import com.nil.behisebe.ui.components.DateSection
import com.nil.behisebe.ui.components.EmptyState
import com.nil.behisebe.ui.components.SectionTitle
import com.nil.behisebe.ui.components.TonalTextField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditScreen(
    expenseId: Long?,
    /** Closes the screen; gets the month (yyyy-MM) of an expense that was saved. */
    onDone: (savedMonth: String?) -> Unit,
    viewModel: AddEditViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val categories by viewModel.categories.collectAsState()
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(expenseId) {
        if (expenseId != null) viewModel.loadExpense(expenseId)
    }

    LaunchedEffect(state.isDone) {
        if (state.isDone) onDone(state.savedMonth)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (expenseId != null) "Edit expense" else "New expense") },
                navigationIcon = {
                    IconButton(onClick = { onDone(null) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (expenseId != null) {
                        IconButton(
                            onClick = { confirmingDelete = true },
                            enabled = state.canSubmit,
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete expense")
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!state.isMissing) {
                Button(
                    onClick = { viewModel.save(expenseId) },
                    enabled = state.canSave,
                    modifier = Modifier
                        // safeDrawing includes the keyboard, so the button sits right above it.
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                ) {
                    Text(
                        text = if (expenseId != null) "Save changes" else "Save expense",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        },
    ) { padding ->
        if (state.isMissing) {
            EmptyState(
                icon = Icons.Outlined.SearchOff,
                title = "Expense not found",
                message = "It has been changed or deleted since you opened it.",
                modifier = Modifier.padding(padding),
            )
        } else if (!state.isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                AmountField(
                    value = state.amountText,
                    onValueChange = viewModel::onAmountChange,
                    requestFocus = expenseId == null,
                )
                if (categories.isNotEmpty()) {
                    CategorySection(
                        categories = categories,
                        selectedId = state.selectedCategoryId,
                        onSelect = viewModel::onCategorySelected,
                    )
                }
                DateSection(date = state.date, onDateChange = viewModel::onDateChange)
                TonalTextField(
                    value = state.note,
                    onValueChange = viewModel::onNoteChange,
                    label = "Note (optional)",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                )
            }
        }
    }

    if (confirmingDelete) {
        ConfirmDialog(
            title = "Delete this expense?",
            message = "This can't be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmingDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmingDelete = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategorySection(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("Category")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { category ->
                val selected = category.id == selectedId
                CategoryChip(
                    category = category,
                    selected = selected,
                    onClick = { onSelect(if (selected) null else category.id) },
                )
            }
        }
    }
}
