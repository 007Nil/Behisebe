package com.nil.behisebe.ui.screens.stats

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nil.behisebe.BehisebeApp
import com.nil.behisebe.data.model.Category
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.data.model.ExpenseWithCategory
import com.nil.behisebe.data.model.InvestmentSummary
import com.nil.behisebe.data.repository.ExpenseRepository
import com.nil.behisebe.ui.components.DayTotal
import com.nil.behisebe.utils.activeMonth
import com.nil.behisebe.utils.monthSelection
import com.nil.behisebe.utils.toIso
import com.nil.behisebe.utils.withMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

/** Totals are in paise. [fraction] is the category's share of the month's total, from 0 to 1. */
data class CategoryTotal(val category: Category?, val total: Long, val fraction: Float)

data class StatsUiState(
    val isLoading: Boolean = true,
    /** The last seven days, oldest first and today last, whatever month is selected. */
    val week: List<DayTotal> = emptyList(),
    /** False only when no expense has ever been recorded. */
    val hasExpenses: Boolean = false,
    /** Newest first: every month with expenses, and always the current one. */
    val months: List<String> = emptyList(),
    val selectedMonth: String = "",
    val categoryTotals: List<CategoryTotal> = emptyList(),
    val grandTotal: Long = 0,
)

private const val WEEK_DAYS = 7

/** Totals for [today] and the six days before it, oldest first, including days without expenses. */
internal fun weekTotals(expenses: List<Expense>, today: LocalDate): List<DayTotal> {
    val totals = expenses
        .groupBy({ it.date }, { it.amountMinor })
        .mapValues { (_, amounts) -> amounts.sum() }
    return List(WEEK_DAYS) { index ->
        val date = today.minusDays((WEEK_DAYS - 1 - index).toLong())
        DayTotal(date, totals[date.toIso()] ?: 0L)
    }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class StatsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo: ExpenseRepository = (app as BehisebeApp).expenseRepository
    private val selectedMonth = MutableStateFlow("")
    private val today = MutableStateFlow(LocalDate.now())

    private val week: Flow<List<DayTotal>> = today.flatMapLatest { date ->
        repo.getBetween(date.minusDays(WEEK_DAYS - 1L), date).map { weekTotals(it, date) }
    }

    private val monthState: Flow<StatsUiState> = combine(
        repo.getDistinctMonths(),
        selectedMonth,
        today,
    ) { usedMonths, selected, date ->
        val current = YearMonth.from(date)
        val months = usedMonths.withMonth(current)
        StatsUiState(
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
                val grandTotal = expenses.sumOf { it.expense.amountMinor }
                state.copy(
                    categoryTotals = categoryTotals(expenses, grandTotal),
                    grandTotal = grandTotal,
                )
            }
        }
    }

    val uiState: StateFlow<StatsUiState> = combine(monthState, week) { state, days ->
        state.copy(week = days)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    /** Kept apart from [uiState], which is only about spending. Null until loaded. */
    val invested: StateFlow<InvestmentSummary?> = (app as BehisebeApp).investmentRepository.getSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Moves the seven-day window and keeps the default month right; called with the current local date. */
    fun setToday(date: LocalDate) {
        today.value = date
    }

    fun selectMonth(month: String) {
        selectedMonth.value = monthSelection(month, today.value)
    }

    private fun categoryTotals(
        expenses: List<ExpenseWithCategory>,
        grandTotal: Long,
    ): List<CategoryTotal> = expenses
        .groupBy { it.category }
        .map { (category, items) ->
            val total = items.sumOf { it.expense.amountMinor }
            // Older versions accepted zero and negative amounts, which have no share.
            val fraction = if (grandTotal > 0) total.toDouble() / grandTotal else 0.0
            CategoryTotal(category, total, fraction.toFloat().coerceIn(0f, 1f))
        }
        .sortedByDescending { it.total }
}
