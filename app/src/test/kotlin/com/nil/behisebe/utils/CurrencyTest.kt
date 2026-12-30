package com.nil.behisebe.utils

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class CurrencyTest {
    private val expected = mapOf(
        0L to "₹ 0.00",
        5L to "₹ 0.05",
        99999L to "₹ 999.99",
        100000L to "₹ 1,000.00",
        10000000L to "₹ 1,00,000.00",
        12345600L to "₹ 1,23,456.00",
        123456789012L to "₹ 1,23,45,67,890.12",
        -5L to "−₹ 0.05",
        -50000L to "−₹ 500.00",
    )

    @Test
    fun `groups digits the Indian way`() {
        expected.forEach { (minor, text) -> assertEquals(text, minor.toCurrency()) }
    }

    @Test
    fun `does not depend on the device language`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("bn-IN-u-nu-beng"))
            expected.forEach { (minor, text) -> assertEquals(text, minor.toCurrency()) }
        } finally {
            Locale.setDefault(original)
        }
    }
}
