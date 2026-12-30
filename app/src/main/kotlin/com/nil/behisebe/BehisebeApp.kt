package com.nil.behisebe

import android.app.Application
import com.nil.behisebe.data.backup.BackupRepository
import com.nil.behisebe.data.db.AppDatabase
import com.nil.behisebe.data.repository.CategoryRepository
import com.nil.behisebe.data.repository.ExpenseRepository
import com.nil.behisebe.data.repository.InvestmentRepository

class BehisebeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        publishAddExpenseShortcut(this)
    }

    val database by lazy { AppDatabase.create(this) }
    val expenseRepository by lazy { ExpenseRepository(database) }
    val categoryRepository by lazy { CategoryRepository(database.categoryDao()) }
    val investmentRepository by lazy { InvestmentRepository(database) }
    val backupRepository by lazy { BackupRepository(this, database) }
}
