package com.nil.behisebe.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartMathTest {
    @Test
    fun `bars are relative to the largest day`() {
        assertEquals(listOf(0f, 0.5f, 1f), barFractions(listOf(0L, 50L, 100L)))
    }

    @Test
    fun `amounts that cannot be drawn are zero and do not affect the others`() {
        assertEquals(listOf(0f, 0.5f, 1f), barFractions(listOf(-500L, 50L, 100L)))
        assertEquals(listOf(0f, 0f), barFractions(listOf(0L, -1L)))
    }

    @Test
    fun `a single slice is the full circle`() {
        assertEquals(listOf(360f), donutSweeps(listOf(1f)))
        assertEquals(emptyList<Float>(), donutSweeps(emptyList()))
    }

    @Test
    fun `slices are proportional when all are large enough`() {
        val sweeps = donutSweeps(listOf(0.5f, 0.3f, 0.2f))
        listOf(180f, 108f, 72f).zip(sweeps) { expected, actual ->
            assertEquals(expected, actual, 0.01f)
        }
    }

    @Test
    fun `tiny slices are raised to a visible size and the ring still adds up`() {
        val sweeps = donutSweeps(listOf(0.998f, 0.001f, 0.001f))
        assertEquals(sweeps[1], sweeps[2], 0f)
        assertTrue(sweeps[1] >= 5f)
        assertEquals(360f, sweeps.sum(), 0.01f)
    }

    @Test
    fun `many slices still fit the ring`() {
        assertEquals(360f, donutSweeps(List(100) { 0.01f }).sum(), 0.01f)
    }
}
