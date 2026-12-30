package com.nil.behisebe.ui.screens.categories

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nil.behisebe.BehisebeApp
import com.nil.behisebe.data.model.Category
import com.nil.behisebe.data.repository.CategoryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CategoriesViewModel(app: Application) : AndroidViewModel(app) {
    private val repo: CategoryRepository = (app as BehisebeApp).categoryRepository

    /** Null until loaded. */
    val categories: StateFlow<List<Category>?> = repo.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    suspend fun countExpenses(category: Category): Int = repo.countExpenses(category.id)

    fun addCategory(name: String, icon: String, color: Int) {
        viewModelScope.launch {
            repo.insert(Category(name = name, icon = icon, color = color))
        }
    }

    fun updateCategory(category: Category) {
        viewModelScope.launch { repo.update(category) }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch { repo.delete(category) }
    }
}
