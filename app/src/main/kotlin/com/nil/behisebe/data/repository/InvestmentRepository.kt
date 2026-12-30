package com.nil.behisebe.data.repository

import androidx.room.withTransaction
import com.nil.behisebe.data.db.AppDatabase
import com.nil.behisebe.data.model.Investment
import com.nil.behisebe.data.model.InvestmentSummary
import kotlinx.coroutines.flow.Flow

/** Guards its writes against stale records in the same way as [ExpenseRepository]. */
class InvestmentRepository(private val db: AppDatabase) {
    private val dao = db.investmentDao()

    val generation: Int get() = db.generation

    fun getAll(): Flow<List<Investment>> = dao.getAll()

    fun getSummary(): Flow<InvestmentSummary> = dao.getSummary()

    suspend fun insert(investment: Investment): Long = dao.insert(investment)

    /** Returns false, without writing, if [original] has changed or is gone. */
    suspend fun update(original: Investment, updated: Investment): Boolean = db.withTransaction {
        val isCurrent = dao.getById(original.id) == original
        if (isCurrent) dao.update(updated.copy(id = original.id))
        isCurrent
    }

    /** Returns false, without writing, if [investment] has changed or is gone. */
    suspend fun delete(investment: Investment): Boolean = db.withTransaction {
        val isCurrent = dao.getById(investment.id) == investment
        if (isCurrent) dao.delete(investment)
        isCurrent
    }

    /** Puts [investment] back, unless a restore has replaced the data since it was deleted. */
    suspend fun undoDelete(investment: Investment, deletedInGeneration: Int) = db.withTransaction {
        if (db.generation == deletedInGeneration && dao.getById(investment.id) == null) {
            dao.insert(investment)
        }
    }
}
