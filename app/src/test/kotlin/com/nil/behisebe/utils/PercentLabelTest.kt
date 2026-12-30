package com.nil.behisebe.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class PercentLabelTest {
    @Test
    fun `rounds to whole percent`() {
        assertEquals("0%", 0f.toPercentLabel())
        assertEquals("33%", 0.333f.toPercentLabel())
        assertEquals("100%", 1f.toPercentLabel())
    }

    @Test
    fun `never rounds a real share to nothing or an incomplete one to everything`() {
        assertEquals("<1%", 0.001f.toPercentLabel())
        assertEquals(">99%", 0.998f.toPercentLabel())
    }
}
