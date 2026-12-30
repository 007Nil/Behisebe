package com.nil.behisebe.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountTest {
    @Test
    fun `typing a valid amount is accepted`() {
        listOf("1", "12", "12.", "12.5", "12.50", ".5").zipWithNext { current, input ->
            assertEquals(input, sanitizeAmountInput(input, current))
        }
        assertEquals("", sanitizeAmountInput("", "1"))
    }

    @Test
    fun `comma is a decimal separator, or groups digits next to a dot`() {
        assertEquals("12.5", sanitizeAmountInput("12,5", "12"))
        assertEquals("1234.50", sanitizeAmountInput("1,234.50", ""))
    }

    @Test
    fun `anything that is not an amount is refused`() {
        listOf("abc", "1.2.3", "-5", "1e5", "NaN", "1,234", "₹5").forEach {
            assertEquals("7", sanitizeAmountInput(it, "7"))
        }
        assertEquals("12.50", sanitizeAmountInput("abc", "12.50"))
    }

    @Test
    fun `limits are ten whole digits and two decimals`() {
        assertEquals("1234567890", sanitizeAmountInput("12345678901", "1234567890"))
        assertEquals("1.23", sanitizeAmountInput("1.234", "1.23"))
    }

    @Test
    fun `a paste shorter than the current text still cannot have more than two decimals`() {
        assertEquals("1234567.89", sanitizeAmountInput("1.2345", "1234567.89"))
    }

    @Test
    fun `an existing value outside the rules can be corrected step by step`() {
        assertEquals("12345678901", sanitizeAmountInput("12345678901", "123456789012"))
        assertEquals("123456789012", sanitizeAmountInput("1234567890123", "123456789012"))
        assertEquals("-5", sanitizeAmountInput("-5", "-50"))
        assertEquals("50", sanitizeAmountInput("50", "-50"))
    }

    @Test
    fun `typed amounts become exact paise`() {
        assertEquals(1L, "0.01".toAmountMinorOrNull())
        assertEquals(500L, "5.".toAmountMinorOrNull())
        assertEquals(50L, ".5".toAmountMinorOrNull())
        assertEquals(1999L, "19.99".toAmountMinorOrNull())
        assertEquals(999999999999L, "9999999999.99".toAmountMinorOrNull())
    }

    @Test
    fun `amounts that are not above zero or not within the limits cannot be saved`() {
        listOf("", ".", "0", "0.00", "-5", "NaN", "1e5", "1.234", "12345678901")
            .forEach { assertNull(it, it.toAmountMinorOrNull()) }
    }

    @Test
    fun `paise load as plain text for editing and parse back unchanged`() {
        mapOf(1L to "0.01", 25050L to "250.5", 1000000000L to "10000000", 0L to "0", -50L to "-0.5")
            .forEach { (minor, text) -> assertEquals(text, minor.toPlainAmount()) }
        listOf(1L, 10L, 99L, 100L, 1999L, 999999999999L).forEach {
            assertEquals(it, it.toPlainAmount().toAmountMinorOrNull())
        }
    }
}
