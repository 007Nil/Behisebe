package com.nil.behisebe.ui.screens.investments

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nil.behisebe.BehisebeApp
import com.nil.behisebe.data.model.Investment
import com.nil.behisebe.data.repository.InvestmentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

private const val MAX_NAME_SUGGESTIONS = 6

/** All in paise; [takenOut] is a positive number. */
data class InvestmentTotals(val putIn: Long, val takenOut: Long, val addedThisMonth: Long) {
    val net: Long get() = putIn - takenOut
}

internal fun investmentTotals(investments: List<Investment>, month: YearMonth): InvestmentTotals {
    val added = investments.filter { it.amountMinor > 0 }
    return InvestmentTotals(
        putIn = added.sumOf { it.amountMinor },
        takenOut = -investments.filter { it.amountMinor < 0 }.sumOf { it.amountMinor },
        addedThisMonth = added.filter { it.date.startsWith("$month-") }.sumOf { it.amountMinor },
    )
}

/** Names used before, most recent first, treating "PPF" and "ppf" as the same. */
internal fun nameSuggestions(newestFirst: List<Investment>): List<String> = newestFirst
    .map { it.name }
    .filter { it.isNotBlank() }
    .distinctBy { it.lowercase() }
    .take(MAX_NAME_SUGGESTIONS)

data class InvestmentsUiState(
    val isLoading: Boolean = true,
    /** Newest first. */
    val investments: List<Investment> = emptyList(),
    val totals: InvestmentTotals = InvestmentTotals(0, 0, 0),
    val nameSuggestions: List<String> = emptyList(),
    val message: String? = null,
)

class InvestmentsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo: InvestmentRepository = (app as BehisebeApp).investmentRepository
    private val today = MutableStateFlow(LocalDate.now())
    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<InvestmentsUiState> = combine(
        repo.getAll(),
        today,
        message,
    ) { investments, date, message ->
        InvestmentsUiState(
            isLoading = false,
            investments = investments,
            totals = investmentTotals(investments, YearMonth.from(date)),
            nameSuggestions = nameSuggestions(investments),
            message = message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InvestmentsUiState())

    fun setToday(date: LocalDate) {
        today.value = date
    }

    fun onMessageShown() = message.update { null }

    /** Adds [investment], or replaces [original] with it when editing. */
    fun save(original: Investment?, investment: Investment) {
        viewModelScope.launch {
            if (original == null) {
                repo.insert(investment)
            } else if (!repo.update(original, investment)) {
                message.value = "That investment has changed. Nothing was saved."
            }
        }
    }

    /** Deletes [investment] and returns a function that undoes it. */
    fun delete(investment: Investment): () -> Unit {
        val generation = repo.generation
        viewModelScope.launch { repo.delete(investment) }
        return { viewModelScope.launch { repo.undoDelete(investment, generation) } }
    }
}
