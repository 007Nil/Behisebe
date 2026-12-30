package com.nil.behisebe.ui.screens.find

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.nil.behisebe.BehisebeApp
import com.nil.behisebe.data.db.ANY_CATEGORY
import com.nil.behisebe.data.db.NO_CATEGORY
import com.nil.behisebe.data.model.ExpenseWithCategory
import com.nil.behisebe.ui.components.displayName
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

const val FIND_MONTH = "month"
const val FIND_CATEGORY = "categoryId"
private const val KEY_QUERY = "query"

data class FindUiState(
    /** yyyy-MM, or empty when results are not limited to a month. */
    val month: String = "",
    /** Name of the category that results are limited to, if any. */
    val categoryName: String? = null,
    /** Null while nothing has been asked for, or until the first results arrive. */
    val results: List<ExpenseWithCategory>? = null,
    /** Nothing has been asked for. */
    val isIdle: Boolean = false,
)

private data class Request(val month: String, val categoryId: Long, val text: String) {
    val isEmpty: Boolean get() = month.isEmpty() && categoryId == ANY_CATEGORY && text.isBlank()
}

/** The month and category to start with arrive in [handle], as arguments of the navigation route. */
@OptIn(ExperimentalCoroutinesApi::class)
class FindViewModel(app: Application, private val handle: SavedStateHandle) : AndroidViewModel(app) {
    private val expenses = (app as BehisebeApp).expenseRepository
    private val categories = (app as BehisebeApp).categoryRepository

    val query: StateFlow<String> = handle.getStateFlow(KEY_QUERY, "")

    /** Whether the screen was opened to type a search rather than to see a category. */
    val opensForTyping: Boolean =
        handle.get<String>(FIND_MONTH).isNullOrEmpty() &&
            (handle.get<Long>(FIND_CATEGORY) ?: ANY_CATEGORY) == ANY_CATEGORY

    val uiState: StateFlow<FindUiState> = combine(
        handle.getStateFlow(FIND_MONTH, ""),
        handle.getStateFlow(FIND_CATEGORY, ANY_CATEGORY),
        query,
        ::Request,
    ).flatMapLatest { request ->
        if (request.isEmpty) {
            flowOf(FindUiState(isIdle = true))
        } else {
            combine(
                expenses.find(request.month, request.categoryId, request.text),
                categoryName(request.categoryId),
            ) { results, categoryName -> FindUiState(request.month, categoryName, results) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FindUiState())

    fun onQueryChange(text: String) {
        handle[KEY_QUERY] = text
    }

    fun clearMonth() {
        handle[FIND_MONTH] = ""
    }

    fun clearCategory() {
        handle[FIND_CATEGORY] = ANY_CATEGORY
    }

    private fun categoryName(id: Long) = when (id) {
        ANY_CATEGORY -> flowOf(null)
        NO_CATEGORY -> flowOf(null.displayName)
        else -> categories.getAll().map { all ->
            all.find { it.id == id }?.name ?: "Deleted category"
        }
    }
}
