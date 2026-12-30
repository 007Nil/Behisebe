package com.nil.behisebe.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.nil.behisebe.data.model.Category
import com.nil.behisebe.data.model.Expense
import com.nil.behisebe.data.model.Investment

private val defaultCategories = listOf(
    Category(name = "Food",          icon = "🍔", color = 0xFFFF6B6B.toInt()),
    Category(name = "Transport",     icon = "🚌", color = 0xFF4ECDC4.toInt()),
    Category(name = "Shopping",      icon = "🛍️", color = 0xFFA78BFA.toInt()),
    Category(name = "Health",        icon = "💊", color = 0xFF34D399.toInt()),
    Category(name = "Entertainment", icon = "🎬", color = 0xFFFB923C.toInt()),
    Category(name = "Bills",         icon = "⚡", color = 0xFF60A5FA.toInt()),
    Category(name = "Other",         icon = "📦", color = 0xFF94A3B8.toInt()),
)

/**
 * Runs inside the transaction that creates the database, so a new database either has all the
 * default categories or does not exist yet. That rules out the DAO, which needs an open database.
 */
private object SeedDefaultCategories : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        defaultCategories.forEach { category ->
            db.execSQL(
                "INSERT INTO categories (name, icon, color) VALUES (?, ?, ?)",
                arrayOf<Any>(category.name, category.icon, category.color),
            )
        }
    }
}

@Database(entities = [Category::class, Expense::class, Investment::class], version = 2, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun investmentDao(): InvestmentDao

    /**
     * Changes whenever a restore replaces all data. Something kept from before, such as a deleted
     * expense that can be undone, must not be written back once this differs.
     */
    @Volatile
    var generation = 0
        private set

    /** Call inside the transaction that replaces the data. */
    internal fun markReplaced() {
        generation++
    }

    companion object {
        /** Opens a separate instance on every call; the app's only one is in BehisebeApp. */
        internal fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "behisebe.db",
            )
                .openHelperFactory(KeepDamagedDatabaseFactory())
                .addCallback(SeedDefaultCategories)
                // Never fallbackToDestructiveMigration: it would delete the user's records.
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
