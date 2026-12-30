package com.nil.behisebe.data.db

import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import com.nil.behisebe.data.model.Expense
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.io.RandomAccessFile

@RunWith(RobolectricTestRunner::class)
class DamagedDatabaseTest {
    private val context = RuntimeEnvironment.getApplication()
    private val file = context.getDatabasePath("behisebe.db")
    private val notice = DamagedDatabaseNotice(context)
    private var db: AppDatabase? = null

    @Before
    fun setUp() {
        file.parentFile!!.mkdirs()
    }

    @After
    fun tearDown() {
        db?.close()
    }

    private fun open() = AppDatabase.create(context).also { db = it }

    private fun copies(): List<File> =
        context.noBackupFilesDir.listFiles { f -> f.name.startsWith("damaged-") }!!.toList()

    private fun assertUsable(db: AppDatabase) = runBlocking {
        assertEquals(7, db.categoryDao().getAll().first().size)
        val id = db.expenseDao().insert(Expense(amountMinor = 100, categoryId = null, date = "2026-03-03"))
        assertEquals(id, db.expenseDao().getAllOnce().single().id)
    }

    @Test
    fun `a file that is not a database is copied before the app starts afresh`() {
        val garbage = ByteArray(20_000) { (it * 31).toByte() }
        file.writeBytes(garbage)
        assertFalse(notice.isPending)

        assertUsable(open())

        val copy = copies().single()
        assertArrayEquals(garbage, File(copy, "behisebe.db").readBytes())
        assertTrue(notice.isPending)
        notice.clear()
        assertFalse(notice.isPending)
    }

    @Test
    fun `a damaged version 1 file is copied before the app starts afresh`() {
        createVersion1(file) {
            repeat(2_000) {
                execSQL("INSERT INTO expenses (amount, note, date) VALUES (1.5, 'some note $it', '2026-03-03')")
            }
        }
        // Overwrite pages in the middle, so the file opens but cannot be read to the end.
        RandomAccessFile(file, "rw").use {
            it.seek(it.length() / 2 / 4096 * 4096)
            it.write(ByteArray(8 * 4096) { 0x55 })
        }
        val damaged = file.readBytes()

        assertUsable(open())

        // SQLite itself updates the header page while opening the file, before damage is found.
        val copy = File(copies().single(), "behisebe.db").readBytes()
        assertEquals(damaged.size, copy.size)
        assertArrayEquals(damaged.drop(4096).toByteArray(), copy.drop(4096).toByteArray())
        assertTrue(notice.isPending)
    }

    @Test
    fun `damage found while the database is open keeps changes that are only in the wal file`() {
        val db = open()
        assertUsable(db)
        val wal = File(file.path + "-wal").readBytes()
        assertTrue(wal.isNotEmpty())

        val room = object : SupportSQLiteOpenHelper.Callback(2) {
            override fun onCreate(db: SupportSQLiteDatabase) = Unit
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        KeepDamagedCallback(context, room).onCorruption(db.openHelper.writableDatabase)

        assertArrayEquals(wal, File(copies().single(), "behisebe.db-wal").readBytes())
        assertFalse(file.exists())
    }

    @Test
    fun `a damaged file that cannot be copied is not deleted`() {
        val garbage = ByteArray(20_000) { 7 }
        file.writeBytes(garbage)
        val folder = context.noBackupFilesDir
        folder.deleteRecursively()
        folder.writeText("not a folder")
        try {
            assertThrows(Exception::class.java) { assertUsable(open()) }
            assertArrayEquals(garbage, file.readBytes())
            assertFalse(notice.isPending)
        } finally {
            folder.delete()
        }
    }

    @Test
    fun `a failed migration is not treated as damage`() {
        createVersion1(file) { execSQL("CREATE TABLE investments (x TEXT)") }

        assertThrows(Exception::class.java) { assertUsable(open()) }

        assertEquals(emptyList<File>(), copies())
        assertFalse(notice.isPending)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use {
            assertEquals(1, it.version)
        }
    }
}
