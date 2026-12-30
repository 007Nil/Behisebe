package com.nil.behisebe.data.repository

import com.nil.behisebe.data.db.ANY_CATEGORY
import com.nil.behisebe.data.db.AppDatabase
import com.nil.behisebe.data.db.NO_CATEGORY
import com.nil.behisebe.data.model.Expense
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class FindExpensesTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: ExpenseRepository
    private var food = 0L

    @Before
    fun setUp() = runBlocking {
        db = AppDatabase.create(RuntimeEnvironment.getApplication())
        repo = ExpenseRepository(db)
        food = db.categoryDao().getAll().first().single { it.name == "Food" }.id
        val bills = db.categoryDao().getAll().first().single { it.name == "Bills" }.id
        db.expenseDao().insertAll(
            listOf(
                Expense(1, 25000, "Lunch", food, "2026-12-30"),
                Expense(2, 25050, "50% off sale", food, "2026-11-30"),
                Expense(3, 250, "a_b", bills, "2026-12-01"),
                Expense(4, 500, "path\\file", null, "2026-12-30"),
                Expense(5, 125000, "axb 50 percent off", null, "2027-01-01"),
            )
        )
    }

    @After
    fun tearDown() = db.close()

    private fun find(text: String = "", month: String = "", categoryId: Long = ANY_CATEGORY) =
        runBlocking { repo.find(month, categoryId, text).first().map { it.expense.id } }

    @Test
    fun `finds notes and category names in any case, newest first`() {
        assertEquals(listOf(1L), find("lunch"))
        assertEquals(listOf(1L, 2L), find("  FOOD "))
        assertEquals(listOf(5L, 4L, 1L, 3L, 2L), find())
        assertEquals(emptyList<Long>(), find("nothing like it"))
    }

    @Test
    fun `wildcards and backslashes are ordinary text`() {
        assertEquals(listOf(2L), find("50%"))
        assertEquals(listOf(2L), find("%"))
        assertEquals(listOf(3L), find("a_b"))
        assertEquals(listOf(3L), find("_"))
        assertEquals(listOf(4L), find("\\"))
        assertEquals(listOf(4L), find("h\\f"))
        assertEquals(emptyList<Long>(), find("\\%"))
    }

    @Test
    fun `amounts match exactly`() {
        assertEquals(listOf(1L), find("250"))
        assertEquals(listOf(1L), find("250.00"))
        assertEquals(listOf(2L), find("250.50"))
        assertEquals(listOf(2L), find("250.5"))
        assertEquals(listOf(3L), find("2.5"))
        assertEquals(listOf(5L), find("₹ 1,250.00"))
    }

    @Test
    fun `month and category narrow the results together`() {
        assertEquals(listOf(4L, 1L, 3L), find(month = "2026-12"))
        assertEquals(listOf(1L), find(month = "2026-12", categoryId = food))
        assertEquals(listOf(1L, 2L), find(categoryId = food))
        assertEquals(listOf(5L, 4L), find(categoryId = NO_CATEGORY))
        assertEquals(listOf(4L), find(month = "2026-12", categoryId = NO_CATEGORY))
        assertEquals(emptyList<Long>(), find("lunch", month = "2026-11", categoryId = food))
    }

    @Test
    fun `counts the expenses of a category`() = runBlocking {
        assertEquals(2, db.categoryDao().countExpenses(food))
        assertEquals(0, db.categoryDao().countExpenses(9999))
    }
}
