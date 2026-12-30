package com.nil.behisebe.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Money put into savings, funds or shares. A separate table, so it can never count as spending. */
@Entity(tableName = "investments")
data class Investment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Paise. Positive is money put in, negative is money taken out. */
    val amountMinor: Long,
    val name: String = "",
    val date: String, // ISO date: yyyy-MM-dd
)

/** [netMinor] is money put in minus money taken out, in paise. */
data class InvestmentSummary(val count: Int, val netMinor: Long)
