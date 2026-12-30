package com.nil.behisebe.data.backup

import android.net.Uri
import com.nil.behisebe.data.db.AppDatabase
import com.nil.behisebe.data.model.Category
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.data.model.Investment
import com.nil.behisebe.data.repository.ExpenseRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class BackupRepositoryTest {
    private val context = RuntimeEnvironment.getApplication()
    private val file = File(context.cacheDir, "backup.json")
    private val uri = Uri.fromFile(file)
    private val safetyCopy = File(context.noBackupFilesDir, "before-restore.json")
    private lateinit var db: AppDatabase
    private lateinit var repo: BackupRepository

    private data class Contents(
        val categories: List<Category>,
        val expenses: List<Expense>,
        val investments: List<Investment>,
    )

    private fun contents() = runBlocking {
        Contents(
            db.categoryDao().getAllOnce(),
            db.expenseDao().getAllOnce(),
            db.investmentDao().getAllOnce(),
        )
    }

    @Before
    fun setUp() = runBlocking {
        db = AppDatabase.create(context)
        repo = BackupRepository(context, db)
        val food = db.categoryDao().getAll().first().single { it.name == "Food" }.id
        db.expenseDao().insertAll(
            listOf(
                Expense(3, 25050, "Lunch 🍜 \"with\" Ma,\n\\ and / তো", food, "2026-12-30"),
                Expense(4, 100, "", null, "2024-02-29"),
                Expense(9, 0, "old zero", null, "2026-01-01"),
                Expense(10, -500, "old refund", food, "2027-01-01"),
            )
        )
        db.investmentDao().insertAll(
            listOf(
                Investment(1, 500000, "Index fund", "2026-12-05"),
                Investment(5, -100000, "", "2026-12-06"),
            )
        )
    }

    @After
    fun tearDown() = db.close()

    private fun changeEverything() = runBlocking {
        db.expenseDao().getAllOnce().firstOrNull()?.let { db.expenseDao().delete(it) }
        db.expenseDao().insert(Expense(amountMinor = 777, note = "new", categoryId = null, date = "2027-02-02"))
        db.categoryDao().getAllOnce().forEach { db.categoryDao().delete(it) }
        db.categoryDao().insert(Category(name = "Only", icon = "🎁", color = 1))
        db.investmentDao().deleteAll()
    }

    @Test
    fun `a backup restores everything exactly`() = runBlocking {
        val original = contents()
        val written = repo.backUp(uri)
        assertEquals(BackupCounts(expenses = 4, categories = 7, investments = 2), written.counts)
        assertEquals(written.exportedAt.toInstant().toEpochMilli(), repo.lastBackupAt)

        changeEverything()
        assertNotEquals(original, contents())
        repo.restore(repo.read(uri))

        assertEquals(original, contents())
        val newId = db.expenseDao().insert(Expense(amountMinor = 1, categoryId = null, date = "2027-01-01"))
        assertTrue(newId > original.expenses.maxOf { it.id })
    }

    @Test
    fun `an empty database can be backed up and restored`() = runBlocking {
        db.expenseDao().deleteAll()
        db.categoryDao().deleteAll()
        db.investmentDao().deleteAll()
        val empty = contents()
        repo.backUp(uri)
        changeEverything()
        repo.restore(repo.read(uri))
        assertEquals(empty, contents())
    }

    @Test
    fun `a failed backup throws and is not remembered`() {
        val full = Uri.fromFile(File("/dev/full"))
        assertThrows(IOException::class.java) { runBlocking { repo.backUp(full) } }
        assertNull(repo.lastBackupAt)
    }

    @Test
    fun `a backup that does not read back intact is a failure`() {
        // Accepts every write and keeps nothing.
        val nowhere = Uri.fromFile(File("/dev/null"))
        assertThrows(IOException::class.java) { runBlocking { repo.backUp(nowhere) } }
        assertNull(repo.lastBackupAt)
    }

    @Test
    fun `an invalid file is rejected before anything changes`() {
        val before = contents()
        runBlocking { repo.backUp(uri) }
        val good = file.readBytes()
        val invalidUtf8 = good.copyOf().also { it[good.size / 2] = 0xFF.toByte() }
        val tooLarge = good + ByteArray(20 * 1024 * 1024) { ' '.code.toByte() }
        listOf(ByteArray(0), good.copyOf(good.size - 1), invalidUtf8, tooLarge).forEach { bytes ->
            file.writeBytes(bytes)
            assertThrows(BackupFormatException::class.java) { runBlocking { repo.read(uri) } }
        }
        assertEquals(before, contents())
        assertFalse(safetyCopy.exists())
    }

    @Test
    fun `undo brings back the replaced data and can itself be undone`() = runBlocking {
        val original = contents()
        repo.backUp(uri)
        changeEverything()
        val changed = contents()
        assertFalse(repo.canUndoRestore(System.currentTimeMillis()))

        repo.restore(repo.read(uri))
        assertTrue(repo.canUndoRestore(System.currentTimeMillis()))
        repo.restore(repo.readSafetyCopy())
        assertEquals(changed, contents())
        repo.restore(repo.readSafetyCopy())
        assertEquals(original, contents())
    }

    @Test
    fun `undo is offered for seven days`() = runBlocking {
        repo.backUp(uri)
        repo.restore(repo.read(uri))
        val restoredAt = safetyCopy.lastModified()
        assertTrue(repo.canUndoRestore(restoredAt + TimeUnit.DAYS.toMillis(7) - 1))
        assertFalse(repo.canUndoRestore(restoredAt + TimeUnit.DAYS.toMillis(7)))
    }

    /** Fails on the very last insert, after everything else has been replaced. */
    private fun failOnInvestments() = db.openHelper.writableDatabase.execSQL(
        "CREATE TRIGGER fail BEFORE INSERT ON investments WHEN NEW.id = 5 " +
            "BEGIN SELECT RAISE(ABORT, 'forced'); END"
    )

    @Test
    fun `a failure in the middle of a restore changes nothing`() {
        runBlocking { repo.backUp(uri) }
        val backup = runBlocking { repo.read(uri) }
        changeEverything()
        val before = contents()
        failOnInvestments()

        assertThrows(Exception::class.java) { runBlocking { repo.restore(backup) } }

        assertEquals(before, contents())
        assertFalse(repo.canUndoRestore(System.currentTimeMillis()))
    }

    @Test
    fun `a failed restore keeps the undo of the restore before it`() {
        runBlocking { repo.backUp(uri) }
        val backup = runBlocking { repo.read(uri) }
        changeEverything()
        val replaced = contents()
        runBlocking { repo.restore(backup) }
        failOnInvestments()

        assertThrows(Exception::class.java) { runBlocking { repo.restore(backup) } }

        val undo = runBlocking { repo.readSafetyCopy() }
        assertEquals(replaced, Contents(undo.categories, undo.expenses, undo.investments))
    }

    @Test
    fun `a failed safety copy stops the restore`() {
        runBlocking { repo.backUp(uri) }
        val backup = runBlocking { repo.read(uri) }
        changeEverything()
        val before = contents()
        // A directory in its place makes writing the copy fail.
        File(context.noBackupFilesDir, "before-restore.tmp").mkdirs()

        assertThrows(IOException::class.java) { runBlocking { repo.restore(backup) } }

        assertEquals(before, contents())
        assertFalse(safetyCopy.exists())
    }

    @Test
    fun `a deleted expense cannot be undone into restored data`() = runBlocking {
        repo.backUp(uri)
        val expenses = ExpenseRepository(db)
        val deleted = Expense(amountMinor = 42, categoryId = null, date = "2027-03-03")
            .let { it.copy(id = expenses.insert(it)) }
        val generation = expenses.generation
        expenses.delete(deleted)

        repo.restore(repo.read(uri))
        val restored = contents()
        expenses.undoDelete(deleted, generation)

        assertEquals(restored, contents())
    }

    @Test
    fun `a deleted expense can still be undone after a failed restore`() {
        val expenses = ExpenseRepository(db)
        runBlocking { repo.backUp(uri) }
        val backup = runBlocking { repo.read(uri) }
        val before = contents()
        val generation = expenses.generation
        val deleted = before.expenses.first()
        runBlocking { expenses.delete(deleted) }
        failOnInvestments()
        assertThrows(Exception::class.java) { runBlocking { repo.restore(backup) } }

        runBlocking { expenses.undoDelete(deleted, generation) }

        assertEquals(before, contents())
    }
}
