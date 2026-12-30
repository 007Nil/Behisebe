package com.nil.behisebe.ui.screens.investments

import com.nil.behisebe.data.model.Investment
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class InvestmentTotalsTest {
    private val december = YearMonth.of(2026, 12)

    private fun investment(amountMinor: Long, date: String = "2026-12-05", name: String = "") =
        Investment(amountMinor = amountMinor, name = name, date = date)

    @Test
    fun `adds up what was put in, taken out and added this month`() {
        val totals = investmentTotals(
            listOf(
                investment(500_00),
                investment(-200_00),
                investment(100_00, "2026-11-30"),
                investment(50_00, "2025-12-05"),
            ),
            december,
        )
        assertEquals(InvestmentTotals(650_00, 200_00, 500_00), totals)
        assertEquals(450_00L, totals.net)
    }

    @Test
    fun `the net amount can be negative`() {
        assertEquals(-50_00L, investmentTotals(listOf(investment(-50_00)), december).net)
    }

    @Test
    fun `suggests up to six earlier names, latest first and each once`() {
        val names = listOf("PPF", "", "Gold", "ppf", "A", "B", "C", "D", "E")
        assertEquals(
            listOf("PPF", "Gold", "A", "B", "C", "D"),
            nameSuggestions(names.map { investment(1, name = it) }),
        )
    }

    @Test
    fun `money taken out is edited as a positive amount`() {
        assertEquals("1250.75", investment(1250_75).amountText())
        assertEquals("1250.75", investment(-1250_75).amountText())
    }
}
