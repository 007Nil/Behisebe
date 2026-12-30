package com.nil.behisebe.data.db

import android.database.sqlite.SQLiteDatabase
import com.nil.behisebe.data.model.Category
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.data.model.Investment
import com.nil.behisebe.data.model.InvestmentSummary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.math.BigDecimal
import java.math.RoundingMode

/** Opens version 1 files, created with the SQL in app/schemas/.../1.json, through the real app path. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = RuntimeEnvironment.getApplication()
    private var db: AppDatabase? = null

    @After
    fun tearDown() {
        db?.close()
    }

    private fun createVersion1(fill: SQLiteDatabase.() -> Unit = {}) =
        createVersion1(context.getDatabasePath("behisebe.db"), fill)

    private fun SQLiteDatabase.addExpense(
        id: Long,
        amount: Double,
        note: String = "",
        categoryId: Long? = null,
        date: String = "2026-03-03",
    ) = execSQL(
        "INSERT INTO expenses (id, amount, note, categoryId, date) VALUES (?, ?, ?, ?, ?)",
        arrayOf<Any?>(id, amount, note, categoryId, date),
    )

    private fun open(): AppDatabase = AppDatabase.create(context).also { db = it }

    private suspend fun AppDatabase.expensesById(): List<Expense> =
        expenseDao().getBetween("0000", "9999").first().sortedBy { it.id }

    @Test
    fun `every row survives with its id, note, category and date`() = runBlocking {
        createVersion1 {
            execSQL("INSERT INTO categories VALUES (3, 'Food', '🍔', -38037), (9, 'Côte \"d''Or\"', '🛍️', -1)")
            addExpense(1, 250.5, "Lunch 🍜 with \"Ma\"\nand tea", 3, "2024-02-29")
            addExpense(4, 0.1, "", null, "2025-12-31")
            addExpense(7, 19.99, "it's", 9, "2027-01-01")
        }
        val db = open()

        assertEquals(
            listOf(
                Expense(1, 25050, "Lunch 🍜 with \"Ma\"\nand tea", 3, "2024-02-29"),
                Expense(4, 10, "", null, "2025-12-31"),
                Expense(7, 1999, "it's", 9, "2027-01-01"),
            ),
            db.expensesById(),
        )
        assertEquals(
            listOf(Category(9, "Côte \"d'Or\"", "🛍️", -1), Category(3, "Food", "🍔", -38037)),
            db.categoryDao().getAll().first(),
        )
    }

    @Test
    fun `amounts become the paise that version 1 displayed`() = runBlocking {
        val amounts = listOf(
            0.1, 19.99, 0.29, 1.15, 4.35, 1.005, 12.345, 0.004, 1234567890.12, 9999999999.99,
            -5.0, -19.99, 0.0, 1.0E7,
        )
        createVersion1 { amounts.forEachIndexed { i, amount -> addExpense(i + 1L, amount) } }

        val expected = amounts.map {
            BigDecimal.valueOf(it).setScale(2, RoundingMode.HALF_UP).movePointRight(2).toLong()
        }
        val actual = open().expensesById().map { it.amountMinor }
        assertEquals(expected, actual)
        assertEquals(expected.sum(), actual.sum())
        assertEquals(listOf(10L, 1999L), actual.take(2))
        assertEquals(123456789012L, actual[8])
    }

    @Test
    fun `ten thousand ordinary amounts keep their exact total`() = runBlocking {
        val paise = List(10_000) { (it * 7919L) % 1_000_003 + 1 }
        createVersion1 {
            beginTransaction()
            paise.forEachIndexed { i, minor -> addExpense(i + 1L, minor / 100.0) }
            setTransactionSuccessful()
            endTransaction()
        }
        assertEquals(paise, open().expensesById().map { it.amountMinor })
    }

    @Test
    fun `infinite and absurd amounts become zero but keep their row`() = runBlocking {
        createVersion1 {
            addExpense(1, Double.POSITIVE_INFINITY, "a")
            addExpense(2, Double.NEGATIVE_INFINITY, "b")
            addExpense(3, 1e300, "c")
        }
        assertEquals(
            listOf("a" to 0L, "b" to 0L, "c" to 0L),
            open().expensesById().map { it.note to it.amountMinor },
        )
    }

    @Test
    fun `new expenses never reuse an old id, even that of a deleted expense`() = runBlocking {
        createVersion1 {
            addExpense(5, 1.0)
            addExpense(40, 2.0)
            execSQL("DELETE FROM expenses WHERE id = 40")
        }
        val newId = open().expenseDao().insert(newExpense())
        assertEquals(41L, newId)
    }

    @Test
    fun `ids continue even when every old expense was deleted`() = runBlocking {
        createVersion1 {
            addExpense(12, 1.0)
            execSQL("DELETE FROM expenses")
        }
        assertEquals(13L, open().expenseDao().insert(newExpense()))
    }

    @Test
    fun `deleting a category after the migration still keeps its expenses`() = runBlocking {
        createVersion1 {
            execSQL("INSERT INTO categories VALUES (3, 'Food', '🍔', -38037)")
            addExpense(1, 10.0, categoryId = 3)
        }
        val db = open()
        db.categoryDao().delete(db.categoryDao().getAll().first().single())
        assertNull(db.expensesById().single().categoryId)
    }

    @Test
    fun `an empty version 1 database migrates and is not seeded again`() = runBlocking {
        createVersion1()
        val db = open()
        assertEquals(emptyList<Expense>(), db.expensesById())
        assertEquals(emptyList<Category>(), db.categoryDao().getAll().first())
        assertEquals(1L, db.expenseDao().insert(newExpense()))
        assertEquals(InvestmentSummary(0, 0), db.investmentDao().getSummary().first())
    }

    @Test
    fun `an investment changes no expense query`() = runBlocking {
        createVersion1 { addExpense(1, 10.0) }
        val db = open()
        val before = db.expensesById()
        db.investmentDao().insert(Investment(amountMinor = 500000, name = "PPF", date = "2026-03-03"))
        db.investmentDao().insert(Investment(amountMinor = -100000, date = "2026-04-03"))

        assertEquals(before, db.expensesById())
        assertEquals(before, db.expenseDao().getByMonthWithCategory("2026-03").first().map { it.expense })
        assertEquals(listOf("2026-03"), db.expenseDao().getDistinctMonths().first())
        assertEquals(InvestmentSummary(2, 400000), db.investmentDao().getSummary().first())
    }

    @Test
    fun `a failing migration throws and leaves the version 1 file untouched`() {
        createVersion1 {
            addExpense(1, 19.99, "keep me")
            // Collides with the last step, after the expenses table has already been replaced.
            execSQL("CREATE TABLE investments (x TEXT)")
        }

        assertThrows(Exception::class.java) { runBlocking { open().expensesById() } }
        db?.close()

        val file = context.getDatabasePath("behisebe.db")
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { v1 ->
            assertEquals(1, v1.version)
            v1.rawQuery("SELECT id, amount, note FROM expenses", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertEquals(19.99, cursor.getDouble(1), 0.0)
                assertEquals("keep me", cursor.getString(2))
                assertEquals(1, cursor.count)
            }
            v1.execSQL("DROP TABLE investments")
        }

        // With the obstacle gone, the same file migrates normally.
        assertEquals(1999L, runBlocking { open().expensesById() }.single().amountMinor)
    }

    private fun newExpense() = Expense(amountMinor = 100, categoryId = null, date = "2026-03-04")
}
