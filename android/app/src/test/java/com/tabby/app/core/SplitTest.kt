package com.tabby.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SplitTest {
    private val people = listOf("you", "asha", "meera", "kabir")

    @Test fun `equal split shares the total evenly`() {
        assertEquals(mapOf("you" to 45000L, "asha" to 45000L, "meera" to 45000L, "kabir" to 45000L),
            Split.Equal(people).amounts(180000))
    }

    @Test fun `equal split hands leftover paise to the first people so it always adds up`() {
        val r = Split.Equal(listOf("a", "b", "c")).amounts(100)
        assertEquals(mapOf("a" to 34L, "b" to 33L, "c" to 33L), r)
        assertEquals(100L, r.values.sum())
    }

    @Test fun `exact split must add up to the total`() {
        assertEquals(mapOf("a" to 600L, "b" to 400L), Split.Exact(mapOf("a" to 600L, "b" to 400L)).amounts(1000))
        val e = assertThrows(SplitError::class.java) { Split.Exact(mapOf("a" to 600L, "b" to 300L)).amounts(1000) }
        assertEquals("Amounts add up to ₹9.00, not ₹10.00", e.message)
    }

    @Test fun `percent split must add up to 100 and rounds to the paisa`() {
        val r = Split.Percent(mapOf("a" to 25.0, "b" to 40.0, "c" to 35.0)).amounts(180000)
        assertEquals(mapOf("a" to 45000L, "b" to 72000L, "c" to 63000L), r)
        assertThrows(SplitError::class.java) { Split.Percent(mapOf("a" to 50.0, "b" to 40.0)).amounts(100) }
    }

    @Test fun `share split weights by share count and still adds up`() {
        val r = Split.Shares(mapOf("you" to 1, "asha" to 2, "meera" to 1, "kabir" to 1)).amounts(180000)
        assertEquals(mapOf("you" to 36000L, "asha" to 72000L, "meera" to 36000L, "kabir" to 36000L), r)
        val odd = Split.Shares(mapOf("a" to 1, "b" to 1, "c" to 1)).amounts(1000)
        assertEquals(1000L, odd.values.sum())
    }

    @Test fun `a split needs at least one person and a positive total`() {
        assertThrows(SplitError::class.java) { Split.Equal(emptyList()).amounts(100) }
        assertThrows(SplitError::class.java) { Split.Equal(listOf("a")).amounts(0) }
        assertThrows(SplitError::class.java) { Split.Shares(mapOf("a" to 0)).amounts(100) }
    }
}
