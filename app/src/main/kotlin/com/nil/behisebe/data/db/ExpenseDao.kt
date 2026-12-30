package com.nil.behisebe.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.data.model.ExpenseWithCategory
import kotlinx.coroutines.flow.Flow

/** Category filters for [ExpenseDao.find]; real category ids start at 1. */
const val ANY_CATEGORY = -1L
const val NO_CATEGORY = 0L

@Dao
interface ExpenseDao {
    @Transaction
    @Query("SELECT * FROM expenses WHERE date LIKE :monthPrefix || '%' ORDER BY date DESC, id DESC")
    fun getByMonthWithCategory(monthPrefix: String): Flow<List<ExpenseWithCategory>>

    @Transaction
    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getByIdWithCategory(id: Long): ExpenseWithCategory?

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: Long): Expense?

    /**
     * Expenses that meet every condition given. An empty [month] (yyyy-MM) and a [categoryId] of
     * [ANY_CATEGORY] match everything, and [NO_CATEGORY] matches uncategorised ones. [text] is a
     * LIKE pattern part, already escaped with a backslash, found in the note or the category name;
     * alternatively the amount equals [amountMinor].
     */
    @Transaction
    @Query(
        """
        SELECT e.* FROM expenses e LEFT JOIN categories c ON c.id = e.categoryId
        WHERE (:month = '' OR e.date LIKE :month || '%')
          AND (:categoryId = -1 OR (:categoryId = 0 AND e.categoryId IS NULL)
               OR e.categoryId = :categoryId)
          AND (:text = '' OR e.note LIKE '%' || :text || '%' ESCAPE '\'
               OR c.name LIKE '%' || :text || '%' ESCAPE '\' OR e.amountMinor = :amountMinor)
        ORDER BY e.date DESC, e.id DESC
        """
    )
    fun find(
        month: String,
        categoryId: Long,
        text: String,
        amountMinor: Long?,
    ): Flow<List<ExpenseWithCategory>>

    /** Expenses from [from] to [to], both ISO dates and both included. */
    @Query("SELECT * FROM expenses WHERE date BETWEEN :from AND :to")
    fun getBetween(from: String, to: String): Flow<List<Expense>>

    @Query("SELECT DISTINCT substr(date, 1, 7) FROM expenses ORDER BY date DESC")
    fun getDistinctMonths(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: Expense): Long

    @Update
    suspend fun update(expense: Expense)

    @Delete
    suspend fun delete(expense: Expense)

    @Query("SELECT COUNT(*) FROM expenses")
    fun count(): Flow<Int>

    // For backup and restore.

    @Query("SELECT * FROM expenses ORDER BY id")
    suspend fun getAllOnce(): List<Expense>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(expenses: List<Expense>)

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()
}
