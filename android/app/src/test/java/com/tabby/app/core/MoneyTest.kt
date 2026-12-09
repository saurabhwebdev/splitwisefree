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

    private fun <T> inCurrency(c: Currency, f: () -> T): T { val old = Money.currency; Money.currency = c; try { return f() } finally { Money.currency = old } }

    @Test fun `other currencies use their symbol and thousands grouping`() = inCurrency(Currency.USD) {
        assertEquals("$1,234,567.89", Money.format(123456789))
        assertEquals("−$9.05", Money.format(-905))
        assertEquals("$450", Money.format(45000, compact = true))
    }

    @Test fun `euro and pound symbols`() {
        assertEquals("€1,800", inCurrency(Currency.EUR) { Money.format(180000, true) })
        assertEquals("£1,800", inCurrency(Currency.GBP) { Money.format(180000, true) })
    }

    @Test fun `the number pad groups digits the same way as the currency`() {
        assertEquals("1,234,567.5", inCurrency(Currency.USD) { Money.group("1234567.5") })
        assertEquals("12,34,567.5", Money.group("1234567.5"))
    }

    @Test fun `currency codes round trip and unknown codes fall back to rupees`() {
        assertEquals(Currency.EUR, Currency.of("EUR"))
        assertEquals(Currency.INR, Currency.of("XYZ"))
    }

    @Test fun `only rupees can be paid with UPI`() {
        assertEquals(true, Currency.INR.upi)
        assertEquals(false, Currency.USD.upi)
    }

    @Test fun `plain amounts for text boxes and CSV have no symbol or commas`() {
        assertEquals("1800", Money.plain(180000))
        assertEquals("1800.50", Money.plain(180050))
        assertEquals("1800", inCurrency(Currency.USD) { Money.plain(180000) })
    }

    @Test fun `a group's own currency wins inside it, and only there`() {
        Money.currency = Currency.INR
        assertEquals("€1,234,567", Money.format(123456700, true, "EUR"))
        val t = Any(); Money.enter(t, Currency.USD)
        assertEquals("$5", Money.format(500, true))
        Money.leave(t)
        assertEquals("₹5", Money.format(500, true))
    }
}
