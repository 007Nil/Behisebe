package com.nil.behisebe.data.repository

import com.nil.behisebe.data.db.AppDatabase
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.data.model.Investment
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** After a restore, an id that was kept from before may belong to a different record. */
@RunWith(RobolectricTestRunner::class)
class StaleRecordTest {
    private val expense = Expense(1, 100, "Lunch", null, "2026-12-30")
    private val otherExpense = expense.copy(note = "Rent")
    private val investment = Investment(1, 100, "PPF", "2026-12-30")
    private val otherInvestment = investment.copy(name = "Shares")
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private lateinit var investments: InvestmentRepository

    @Before
    fun setUp() {
        db = AppDatabase.create(RuntimeEnvironment.getApplication())
        expenses = ExpenseRepository(db)
        investments = InvestmentRepository(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `an expense is changed only while it is the one that was opened`() = runBlocking {
        expenses.insert(otherExpense)

        assertFalse(expenses.update(expense, expense.copy(amountMinor = 5)))
        assertFalse(expenses.delete(expense))
        expenses.undoDelete(expense, expenses.generation)
        assertEquals(otherExpense, expenses.getById(1))

        assertTrue(expenses.update(otherExpense, Expense(amountMinor = 5, categoryId = null, date = "2026-01-01")))
        assertEquals(Expense(1, 5, "", null, "2026-01-01"), expenses.getById(1))
    }

    @Test
    fun `an investment is changed only while it is the one that was opened`() = runBlocking {
        investments.insert(otherInvestment)

        assertFalse(investments.update(investment, investment.copy(amountMinor = 5)))
        assertFalse(investments.delete(investment))
        investments.undoDelete(investment, investments.generation)
        assertEquals(otherInvestment, db.investmentDao().getById(1))
    }

    @Test
    fun `undo puts back the same investment, but not after a restore`() = runBlocking {
        investments.insert(investment)
        val generation = investments.generation
        assertTrue(investments.delete(investment))
        investments.undoDelete(investment, generation)
        assertEquals(investment, db.investmentDao().getById(1))

        investments.delete(investment)
        db.markReplaced()
        investments.undoDelete(investment, generation)
        assertNull(db.investmentDao().getById(1))
    }

    @Test
    fun `an expense is saved as uncategorised when its category is gone`() = runBlocking {
        val id = expenses.insert(expense.copy(id = 0, categoryId = 9999))
        assertNull(expenses.getById(id)?.categoryId)
    }
}
