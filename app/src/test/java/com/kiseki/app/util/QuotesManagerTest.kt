package com.kiseki.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuotesManagerTest {

    @Test
    fun computeStableIndexAlwaysWithinBoundsIncludingExtremeSeeds() {
        val seeds = listOf(
            "",
            "2026-12-16",
            "1970-01-01",
            "polygenelubricants", // Known String hashCode == Int.MIN_VALUE pattern
            "GydZG_\"Design\"",
            "long-seed-value-with-negative-hash-code-999999999999"
        )
        val sizes = listOf(1, 7, 50, 128)
        for (size in sizes) {
            for (seed in seeds) {
                val idx = QuotesManager.computeStableIndex(seed, size)
                assertTrue("Index $idx out of bounds for size $size", idx in 0 until size)
            }
        }
        assertEquals(0, QuotesManager.computeStableIndex("2026-12-16", 0))
    }
}
