package com.nil.behisebe.utils

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ActiveMonthTest {
    private val march = YearMonth.of(2026, 3)
    private val april = YearMonth.of(2026, 4)

    /** What the screens do: the months to list, and the one to show. */
    private fun show(used: List<String>, selected: String, current: YearMonth): String =
        used.withMonth(current).activeMonth(selected, current)

    @Test
    fun `lists the current month in its place`() {
        assertEquals(
            listOf("2026-05", "2026-03", "2026-01"),
            listOf("2026-05", "2026-01").withMonth(march),
        )
        assertEquals(listOf("2026-03"), listOf("2026-03").withMonth(march))
        assertEquals(listOf("2026-03"), emptyList<String>().withMonth(march))
    }

    @Test
    fun `keeps the selected month while it is listed, even in the future`() {
        val used = listOf("2026-05", "2026-03", "2026-02")
        assertEquals("2026-02", show(used, "2026-02", march))
        assertEquals("2026-05", show(used, "2026-05", march))
    }

    @Test
    fun `shows the empty current month on the first of a month`() {
        assertEquals("2026-04", show(listOf("2026-03", "2026-02"), "", april))
    }

    @Test
    fun `shows the current month when all expenses are in the future`() {
        assertEquals("2026-03", show(listOf("2026-05", "2026-04"), "", march))
    }

    @Test
    fun `falls back to the current month when the selected one has no more expenses`() {
        assertEquals("2026-03", show(listOf("2026-02"), "2026-01", march))
    }

    @Test
    fun `moves on with the calendar when the current month was picked`() {
        val selection = monthSelection("2026-03", LocalDate.of(2026, 3, 31))
        assertEquals("2026-03", show(listOf("2026-03"), selection, march))
        assertEquals("2026-04", show(listOf("2026-03"), selection, april))
    }

    @Test
    fun `stays on another month that was picked`() {
        val selection = monthSelection("2026-02", LocalDate.of(2026, 3, 31))
        assertEquals("2026-02", show(listOf("2026-03", "2026-02"), selection, april))
    }
}
