package com.nil.behisebe.ui.screens.addedit

import android.app.Application
import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.nil.behisebe.BehisebeApp
import com.nil.behisebe.data.model.Category
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.data.repository.CategoryRepository
import com.nil.behisebe.data.repository.ExpenseRepository
import com.nil.behisebe.utils.sanitizeAmountInput
import com.nil.behisebe.utils.toAmountMinorOrNull
import com.nil.behisebe.utils.toIso
import com.nil.behisebe.utils.toLocalDateOrNull
import com.nil.behisebe.utils.toPlainAmount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

private const val KEY_FORM = "form"
private const val KEY_ORIGINAL = "original"
private const val KEY_SAVED = "saved"

data class AddEditUiState(
    val amountText: String = "",
    val note: String = "",
    val selectedCategoryId: Long? = null,
    val date: LocalDate = LocalDate.now(),
    val isLoading: Boolean = false,
    /** The expense to edit is gone, or no longer the one that was opened. */
    val isMissing: Boolean = false,
    /** A save or delete has started; further ones are ignored. */
    val isSubmitting: Boolean = false,
    /** The save or delete has finished and the screen can close. */
    val isDone: Boolean = false,
    /** Month (yyyy-MM) of the saved expense, once done; null after a delete. */
    val savedMonth: String? = null,
) {
    val canSubmit: Boolean get() = !isLoading && !isMissing && !isSubmitting
    val canSave: Boolean get() = canSubmit && amountText.toAmountMinorOrNull() != null
}

/** Keeps the form in [handle], so it survives Android closing the app in the background. */
class AddEditViewModel(app: Application, private val handle: SavedStateHandle) : AndroidViewModel(app) {
    private val appInstance: BehisebeApp = app as BehisebeApp
    private val expenseRepo: ExpenseRepository = appInstance.expenseRepository
    private val categoryRepo: CategoryRepository = appInstance.categoryRepository

    val categories: StateFlow<List<Category>> = categoryRepo.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(savedForm())
    val uiState: StateFlow<AddEditUiState> = _uiState.asStateFlow()

    private var requestedId: Long? = null

    /** The expense as it was when editing began. */
    private var original: Expense?
        get() = handle.get<Bundle>(KEY_ORIGINAL)?.toExpense()
        set(value) = handle.set(KEY_ORIGINAL, value?.toBundle())

    /**
     * Loads the expense once. Repeated calls, e.g. after rotation, and a restored form keep the
     * user's edits, provided the stored expense is still the one those edits were made to.
     */
    fun loadExpense(id: Long) {
        if (requestedId == id) return
        requestedId = id
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val stored = expenseRepo.getById(id)
            val opened = original
            when {
                stored == null || (opened != null && opened != stored) ->
                    _uiState.update { it.copy(isLoading = false, isMissing = true) }
                opened != null -> _uiState.update { it.copy(isLoading = false) }
                else -> {
                    original = stored
                    edit {
                        it.copy(
                            amountText = stored.amountMinor.toPlainAmount(),
                            note = stored.note,
                            selectedCategoryId = stored.categoryId,
                            date = stored.date.toLocalDateOrNull() ?: it.date,
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun onAmountChange(value: String) =
        edit { it.copy(amountText = sanitizeAmountInput(value, it.amountText)) }

    fun onNoteChange(value: String) = edit { it.copy(note = value) }
    fun onCategorySelected(id: Long?) = edit { it.copy(selectedCategoryId = id) }
    fun onDateChange(date: LocalDate) = edit { it.copy(date = date) }

    fun save(existingId: Long?) {
        val state = _uiState.value
        val amountMinor = state.amountText.toAmountMinorOrNull() ?: return
        val expense = Expense(
            amountMinor = amountMinor,
            note = state.note.trim(),
            categoryId = state.selectedCategoryId,
            date = state.date.toIso(),
        )
        val month = YearMonth.from(state.date).toString()
        if (existingId == null) {
            submit(month) {
                expenseRepo.insert(expense)
                true
            }
        } else {
            val opened = original ?: return
            submit(month) { expenseRepo.update(opened, expense) }
        }
    }

    fun delete() {
        val expense = original ?: return
        submit(savedMonth = null) { expenseRepo.delete(expense) }
    }

    /** [write] returns false if the expense was no longer the one being edited. */
    private fun submit(savedMonth: String?, write: suspend () -> Boolean) {
        // Set before launching, so a second tap cannot get in while the first is being written.
        if (!_uiState.value.canSubmit) return
        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            if (write()) {
                handle[KEY_SAVED] = true
                _uiState.update { it.copy(isDone = true, savedMonth = savedMonth) }
            } else {
                _uiState.update { it.copy(isSubmitting = false, isMissing = true) }
            }
        }
    }

    private fun edit(change: (AddEditUiState) -> AddEditUiState) {
        _uiState.update(change)
        val state = _uiState.value
        handle[KEY_FORM] = bundleOf(
            "amountText" to state.amountText,
            "note" to state.note,
            "categoryId" to state.selectedCategoryId,
            "date" to state.date.toIso(),
        )
    }

    private fun savedForm(): AddEditUiState {
        // Android closed the app after the save but before the screen: it must not be saved again.
        if (handle.get<Boolean>(KEY_SAVED) == true) return AddEditUiState(isDone = true)
        val form = handle.get<Bundle>(KEY_FORM) ?: return AddEditUiState()
        return AddEditUiState(
            amountText = form.getString("amountText").orEmpty(),
            note = form.getString("note").orEmpty(),
            selectedCategoryId = form.getLongOrNull("categoryId"),
            date = form.getString("date")?.toLocalDateOrNull() ?: LocalDate.now(),
        )
    }
}

private fun Expense.toBundle(): Bundle = bundleOf(
    "id" to id,
    "amountMinor" to amountMinor,
    "note" to note,
    "categoryId" to categoryId,
    "date" to date,
)

private fun Bundle.toExpense() = Expense(
    id = getLong("id"),
    amountMinor = getLong("amountMinor"),
    note = getString("note").orEmpty(),
    categoryId = getLongOrNull("categoryId"),
    date = getString("date").orEmpty(),
)

/** bundleOf stores a null Long as a null entry, which getLong would read as 0. */
private fun Bundle.getLongOrNull(key: String): Long? = getLong(key, 0).takeIf { it != 0L }
