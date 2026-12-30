package com.nil.behisebe.data.db

import com.nil.behisebe.data.model.Category
import com.nil.behisebe.data.model.Expense
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AppDatabaseTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = AppDatabase.create(RuntimeEnvironment.getApplication())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `a new database has the seven default categories`() = runBlocking {
        val expected = listOf(
            Category(name = "Bills", icon = "⚡", color = 0xFF60A5FA.toInt()),
            Category(name = "Entertainment", icon = "🎬", color = 0xFFFB923C.toInt()),
            Category(name = "Food", icon = "🍔", color = 0xFFFF6B6B.toInt()),
            Category(name = "Health", icon = "💊", color = 0xFF34D399.toInt()),
            Category(name = "Other", icon = "📦", color = 0xFF94A3B8.toInt()),
            Category(name = "Shopping", icon = "🛍️", color = 0xFFA78BFA.toInt()),
            Category(name = "Transport", icon = "🚌", color = 0xFF4ECDC4.toInt()),
        )
        assertEquals(expected, db.categoryDao().getAll().first().map { it.copy(id = 0) })
    }

    @Test
    fun `reopening does not seed again`() = runBlocking {
        db.categoryDao().getAll().first().forEach { db.categoryDao().delete(it) }
        db.close()
        db = AppDatabase.create(RuntimeEnvironment.getApplication())
        assertEquals(emptyList<Category>(), db.categoryDao().getAll().first())
    }

    @Test
    fun `deleting a category keeps its expenses as uncategorised`() = runBlocking {
        val category = db.categoryDao().getAll().first().first()
        val id = db.expenseDao().insert(
            Expense(amountMinor = 1250, note = "Lunch", categoryId = category.id, date = "2026-03-03")
        )
        assertEquals(category, db.expenseDao().getByIdWithCategory(id)?.category)

        db.categoryDao().delete(category)

        val item = db.expenseDao().getByIdWithCategory(id)
        assertNull(item?.category)
        assertEquals(
            Expense(id = id, amountMinor = 1250, note = "Lunch", categoryId = null, date = "2026-03-03"),
            item?.expense,
        )
    }
}
