package com.nil.behisebe.ui.screens.stats

import com.nil.behisebe.data.model.Expense
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WeekTotalsTest {
    private fun expense(amountMinor: Long, date: String) =
        Expense(amountMinor = amountMinor, categoryId = null, date = date)

    @Test
    fun `covers seven days across a year boundary and nothing outside them`() {
        val week = weekTotals(
            listOf(
                expense(10L, "2026-01-02"),
                expense(5L, "2026-01-02"),
                expense(7L, "2025-12-27"),
                expense(99L, "2025-12-26"),
                expense(99L, "2026-01-03"),
            ),
            today = LocalDate.of(2026, 1, 2),
        )
        assertEquals(LocalDate.of(2025, 12, 27), week.first().date)
        assertEquals(LocalDate.of(2026, 1, 2), week.last().date)
        assertEquals(listOf(7L, 0L, 0L, 0L, 0L, 0L, 15L), week.map { it.total })
    }

    @Test
    fun `includes the leap day`() {
        val week = weekTotals(listOf(expense(3L, "2028-02-29")), LocalDate.of(2028, 3, 2))
        assertEquals(3L, week.single { it.date == LocalDate.of(2028, 2, 29) }.total)
    }

    @Test
    fun `has every day even without expenses`() {
        assertEquals(List(7) { 0L }, weekTotals(emptyList(), LocalDate.of(2026, 3, 3)).map { it.total })
    }

    @Test
    fun `keeps negative amounts`() {
        val week = weekTotals(
            listOf(
                expense(4L, "2026-03-03"),
                expense(-5L, "2026-03-02"),
            ),
            today = LocalDate.of(2026, 3, 3),
        )
        assertEquals(listOf(-5L, 4L), week.takeLast(2).map { it.total })
    }
}
