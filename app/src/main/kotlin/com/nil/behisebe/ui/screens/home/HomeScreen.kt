package com.nil.behisebe.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nil.behisebe.R
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.ui.components.EmptyMonthMessage
import com.nil.behisebe.ui.components.EmptyState
import com.nil.behisebe.ui.components.ExpenseItem
import com.nil.behisebe.ui.components.FittingText
import com.nil.behisebe.ui.components.GroupedRowGap
import com.nil.behisebe.ui.components.groupedRowShape
import com.nil.behisebe.ui.components.rememberToday
import com.nil.behisebe.ui.theme.tabular
import com.nil.behisebe.utils.toCurrency
import com.nil.behisebe.utils.toDayLabel
import com.nil.behisebe.utils.toDisplayMonth
import com.nil.behisebe.utils.withNoun
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onAddExpense: () -> Unit,
    onEditExpense: (Long) -> Unit,
    onSearch: () -> Unit,
    /** Month of an expense saved just now, to be shown and then reported as handled. */
    savedMonth: String?,
    onSavedMonthShown: () -> Unit,
    viewModel: HomeViewModel = viewModel(),
    backupViewModel: BackupViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val today = rememberToday()
    LaunchedEffect(today) {
        viewModel.setToday(today)
        backupViewModel.refresh()
    }
    LaunchedEffect(savedMonth) {
        if (savedMonth != null) {
            viewModel.selectMonth(savedMonth)
            onSavedMonthShown()
        }
    }
    val backupState by backupViewModel.uiState.collectAsState()
    val backupPickers = rememberBackupPickers(backupViewModel)
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Showing a message also dismisses a pending Undo, which a restore has made meaningless.
    backupState.message?.let { message ->
        LaunchedEffect(message) {
            snackbarHostState.currentSnackbarData?.dismiss()
            backupViewModel.onMessageShown()
            scope.launch {
                snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Long)
            }
        }
    }

    fun deleteWithUndo(expense: Expense) {
        val undo = viewModel.deleteExpense(expense)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Expense deleted",
                actionLabel = "Undo",
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_logo),
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text("Behisebe")
                    }
                },
                actions = {
                    IconButton(onClick = onSearch) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search expenses")
                    }
                    BackupMenu(backupState, backupPickers, backupViewModel::openUndo)
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddExpense,
                // The button hides its text from TalkBack, so the icon carries the label.
                icon = { Icon(Icons.Filled.Add, contentDescription = "Add expense") },
                text = { Text("Add expense") },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> Unit
            !state.hasExpenses -> EmptyState(
                icon = ImageVector.vectorResource(R.drawable.ic_logo),
                title = "No expenses yet",
                message = "Add your first one and it will show up here.",
                modifier = Modifier.padding(padding),
            )
            else -> ExpenseList(
                state = state,
                today = today,
                backupReminder = backupState.reminder,
                isBackupEnabled = !backupState.isWorking,
                onBackUp = backupPickers.backUp,
                onSnoozeBackup = backupViewModel::snoozeReminder,
                onSelectMonth = viewModel::selectMonth,
                onEditExpense = onEditExpense,
                onDeleteExpense = ::deleteWithUndo,
                modifier = Modifier.padding(padding),
            )
        }
    }

    BackupDialogs(backupState, backupViewModel)
}

@Composable
private fun ExpenseList(
    state: HomeUiState,
    today: LocalDate,
    backupReminder: String?,
    isBackupEnabled: Boolean,
    onBackUp: () -> Unit,
    onSnoozeBackup: () -> Unit,
    onSelectMonth: (String) -> Unit,
    onEditExpense: (Long) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        // The bottom space lets the last row scroll clear of the floating button.
        contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(GroupedRowGap),
    ) {
        item(key = "total") {
            MonthTotalCard(
                month = state.selectedMonth,
                total = state.monthTotal,
                expenseCount = state.expenseCount,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item(key = "months") {
            MonthChips(
                months = state.months,
                selectedMonth = state.selectedMonth,
                onSelectMonth = onSelectMonth,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        if (backupReminder != null) {
            item(key = "backup") {
                BackupReminderRow(
                    text = backupReminder,
                    enabled = isBackupEnabled,
                    onBackUp = onBackUp,
                    onDismiss = onSnoozeBackup,
                    modifier = Modifier
                        .animateItem()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                )
            }
        }
        if (state.days.isEmpty()) {
            item(key = "empty") { EmptyMonthMessage(state.selectedMonth) }
        }
        state.days.forEach { day ->
            item(key = "day-${day.date}", contentType = "day") {
                DayHeader(
                    label = day.date.toDayLabel(today),
                    total = day.total,
                    modifier = Modifier
                        .animateItem()
                        .padding(start = 20.dp, end = 32.dp, top = 20.dp, bottom = 8.dp),
                )
            }
            itemsIndexed(
                items = day.expenses,
                key = { _, item -> item.expense.id },
                contentType = { _, _ -> "expense" },
            ) { index, item ->
                ExpenseItem(
                    item = item,
                    shape = groupedRowShape(index, day.expenses.size),
                    onClick = { onEditExpense(item.expense.id) },
                    onDelete = { onDeleteExpense(item.expense) },
                    modifier = Modifier
                        .animateItem()
                        .padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun MonthChips(
    months: List<String>,
    selectedMonth: String,
    onSelectMonth: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(months, selectedMonth) {
        // The selection can change without a tap here, so bring its chip into view.
        val layout = listState.layoutInfo
        val isVisible = layout.visibleItemsInfo.any {
            it.key == selectedMonth &&
                it.offset >= layout.viewportStartOffset &&
                it.offset + it.size <= layout.viewportEndOffset
        }
        if (!isVisible) listState.animateScrollToItem(months.indexOf(selectedMonth).coerceAtLeast(0))
    }
    LazyRow(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(months, key = { it }) { month ->
            FilterChip(
                selected = month == selectedMonth,
                onClick = { onSelectMonth(month) },
                label = { Text(month.toDisplayMonth()) },
            )
        }
    }
}

@Composable
private fun MonthTotalCard(
    month: String,
    total: Long,
    expenseCount: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.primaryContainer, MaterialTheme.shapes.extraLarge)
            .semantics(mergeDescendants = true) {}
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Spent in ${month.toDisplayMonth()}",
            style = MaterialTheme.typography.titleSmall,
            color = colors.onPrimaryContainer,
        )
        FittingText(
            text = total.toCurrency(),
            style = MaterialTheme.typography.displayMedium.tabular,
            color = colors.onPrimaryContainer,
        )
        Text(
            text = expenseCount.withNoun("expense"),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onPrimaryContainer,
        )
    }
}

@Composable
private fun DayHeader(label: String, total: Long, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = total.toCurrency(),
            style = MaterialTheme.typography.titleSmall.tabular,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
