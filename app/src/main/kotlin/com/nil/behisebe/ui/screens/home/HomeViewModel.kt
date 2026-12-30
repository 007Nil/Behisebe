package com.nil.behisebe.ui.screens.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nil.behisebe.BehisebeApp
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.data.model.ExpenseWithCategory
import com.nil.behisebe.data.repository.ExpenseRepository
import com.nil.behisebe.utils.activeMonth
import com.nil.behisebe.utils.monthSelection
import com.nil.behisebe.utils.withMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

/** The expenses of one day; [date] is ISO yyyy-MM-dd, [total] is in paise. */
data class ExpenseDay(
    val date: String,
    val total: Long,
    val expenses: List<ExpenseWithCategory>,
)

data class HomeUiState(
    val isLoading: Boolean = true,
    /** False only when no expense has ever been recorded. */
    val hasExpenses: Boolean = false,
    /** Newest first: every month with expenses, and always the current one. */
    val months: List<String> = emptyList(),
    val selectedMonth: String = "",
    val days: List<ExpenseDay> = emptyList(),
    val monthTotal: Long = 0,
    val expenseCount: Int = 0,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val repo: ExpenseRepository = (app as BehisebeApp).expenseRepository

    private val selectedMonth = MutableStateFlow("")
    private val today = MutableStateFlow(LocalDate.now())

    val uiState: StateFlow<HomeUiState> = combine(
        repo.getDistinctMonths(),
        selectedMonth,
        today,
    ) { usedMonths, selected, date ->
        val current = YearMonth.from(date)
        val months = usedMonths.withMonth(current)
        HomeUiState(
            isLoading = false,
            hasExpenses = usedMonths.isNotEmpty(),
            months = months,
            selectedMonth = months.activeMonth(selected, current),
        )
    }.flatMapLatest { state ->
        if (!state.hasExpenses) {
            flowOf(state)
        } else {
            repo.getByMonthWithCategory(state.selectedMonth).map { expenses ->
                state.copy(
                    days = expenses.groupBy { it.expense.date }.map { (date, items) ->
                        ExpenseDay(date, items.sumOf { it.expense.amountMinor }, items)
                    },
                    monthTotal = expenses.sumOf { it.expense.amountMinor },
                    expenseCount = expenses.size,
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** Keeps the default month right; called with the current local date. */
    fun setToday(date: LocalDate) {
        today.value = date
    }

    fun selectMonth(month: String) {
        selectedMonth.value = monthSelection(month, today.value)
    }

    /** Deletes [expense] and returns a function that undoes it. */
    fun deleteExpense(expense: Expense): () -> Unit {
        val generation = repo.generation
        viewModelScope.launch { repo.delete(expense) }
        return { viewModelScope.launch { repo.undoDelete(expense, generation) } }
    }
}
