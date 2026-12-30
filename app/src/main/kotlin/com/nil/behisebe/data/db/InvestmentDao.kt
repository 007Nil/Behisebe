package com.nil.behisebe.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nil.behisebe.data.model.Investment
import com.nil.behisebe.data.model.InvestmentSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface InvestmentDao {
    @Query("SELECT * FROM investments ORDER BY date DESC, id DESC")
    fun getAll(): Flow<List<Investment>>

    @Query("SELECT COUNT(*) AS count, COALESCE(SUM(amountMinor), 0) AS netMinor FROM investments")
    fun getSummary(): Flow<InvestmentSummary>

    @Query("SELECT * FROM investments WHERE id = :id")
    suspend fun getById(id: Long): Investment?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(investment: Investment): Long

    @Update
    suspend fun update(investment: Investment)

    @Delete
    suspend fun delete(investment: Investment)

    // For backup and restore.

    @Query("SELECT * FROM investments ORDER BY id")
    suspend fun getAllOnce(): List<Investment>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(investments: List<Investment>)

    @Query("DELETE FROM investments")
    suspend fun deleteAll()
}
