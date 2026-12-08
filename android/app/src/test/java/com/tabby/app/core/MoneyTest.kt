package com.tabby.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun `formats rupees with Indian grouping`() {
        assertEquals("₹1,800.00", Money.format(180000))
        assertEquals("₹12,34,567.89", Money.format(123456789))
        assertEquals("₹450", Money.format(45000, compact = true))
        assertEquals("−₹9.05", Money.format(-905))
    }

    @Test fun `parses keypad text into paise`() {
        assertEquals(180000L, Money.parse("1800"))
        assertEquals(180050L, Money.parse("1800.5"))
        assertEquals(5L, Money.parse("0.05"))
        assertNull(Money.parse("12.345"))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse(""))
    }
}
