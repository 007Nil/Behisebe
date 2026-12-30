package com.nil.behisebe.data.repository

import androidx.room.withTransaction
import com.nil.behisebe.data.db.AppDatabase
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.data.model.ExpenseWithCategory
import com.nil.behisebe.utils.escapeLike
import com.nil.behisebe.utils.toIso
import com.nil.behisebe.utils.toSearchAmountOrNull
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Writes take the expense as the caller last saw it and do nothing if the stored one differs. An
 * id alone is not enough: after a restore the same id can belong to another expense.
 */
class ExpenseRepository(private val db: AppDatabase) {
    private val dao = db.expenseDao()

    /** Changes when a restore replaces all data; see [undoDelete]. */
    val generation: Int get() = db.generation

    fun getByMonthWithCategory(yearMonth: String): Flow<List<ExpenseWithCategory>> =
        dao.getByMonthWithCategory(yearMonth)

    fun getBetween(from: LocalDate, to: LocalDate): Flow<List<Expense>> =
        dao.getBetween(from.toIso(), to.toIso())

    fun getDistinctMonths(): Flow<List<String>> = dao.getDistinctMonths()

    /** See [com.nil.behisebe.data.db.ExpenseDao.find]; [text] is what the user typed. */
    fun find(month: String, categoryId: Long, text: String): Flow<List<ExpenseWithCategory>> {
        val query = text.trim()
        return dao.find(month, categoryId, query.escapeLike(), query.toSearchAmountOrNull())
    }

    suspend fun getById(id: Long): Expense? = dao.getById(id)

    suspend fun insert(expense: Expense): Long = db.withTransaction {
        dao.insert(expense.withExistingCategory())
    }

    /** Returns false, without writing, if [original] has changed or is gone. */
    suspend fun update(original: Expense, updated: Expense): Boolean = db.withTransaction {
        val isCurrent = dao.getById(original.id) == original
        if (isCurrent) dao.update(updated.copy(id = original.id).withExistingCategory())
        isCurrent
    }

    /** Returns false, without writing, if [expense] has changed or is gone. */
    suspend fun delete(expense: Expense): Boolean = db.withTransaction {
        val isCurrent = dao.getById(expense.id) == expense
        if (isCurrent) dao.delete(expense)
        isCurrent
    }

    /**
     * Puts [expense] back under its original id, unless a restore has replaced the data since it
     * was deleted at [deletedInGeneration]. Checked in a transaction, so a restore cannot come
     * between the check and the write.
     */
    suspend fun undoDelete(expense: Expense, deletedInGeneration: Int) = db.withTransaction {
        if (db.generation == deletedInGeneration && dao.getById(expense.id) == null) {
            dao.insert(expense.withExistingCategory())
        }
    }

    /** The form shows a category that no longer exists as not selected, so save it that way. */
    private suspend fun Expense.withExistingCategory(): Expense =
        if (categoryId == null || db.categoryDao().exists(categoryId)) this else copy(categoryId = null)
}
