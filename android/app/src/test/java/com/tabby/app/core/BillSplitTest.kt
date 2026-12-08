package com.tabby.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BillSplitTest {
    @Test fun `each person pays for what they had`() =
        assertEquals(mapOf("a" to 300L, "b" to 200L), BillSplit.shares(listOf(300L, 200L), listOf(setOf("a"), setOf("b")), total = 500L))

    @Test fun `a shared dish is split between the people who had it`() =
        assertEquals(mapOf("a" to 400L, "b" to 100L), BillSplit.shares(listOf(300L, 200L), listOf(setOf("a"), setOf("a", "b")), total = 500L))

    @Test fun `tax and service are shared in proportion to what each person ordered`() {
        // a ordered 750, b ordered 250; 100 of extras -> 75 and 25
        assertEquals(mapOf("a" to 825L, "b" to 275L), BillSplit.shares(listOf(750L, 250L), listOf(setOf("a"), setOf("b")), total = 1100L))
    }

    @Test fun `shares always add up to the bill, to the paisa`() {
        val s = BillSplit.shares(listOf(100L, 100L, 100L), listOf(setOf("a"), setOf("b"), setOf("c")), total = 401L)!!
        assertEquals(401L, s.values.sum())
    }

    @Test fun `a discount lowers everyone's share in proportion`() =
        assertEquals(mapOf("a" to 360L, "b" to 90L), BillSplit.shares(listOf(400L, 100L), listOf(setOf("a"), setOf("b")), total = 450L))

    @Test fun `an item nobody had cannot be split yet`() =
        assertNull(BillSplit.shares(listOf(300L, 200L), listOf(setOf("a"), emptySet()), total = 500L))
}
