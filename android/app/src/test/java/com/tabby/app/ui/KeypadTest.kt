package com.tabby.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class KeypadTest {
    private fun type(vararg keys: String) = keys.fold("") { acc, k -> Keypad.press(acc, k) }

    @Test fun `digits append`() = assertEquals("180", type("1", "8", "0"))
    @Test fun `a leading zero is replaced by the next digit`() = assertEquals("5", type("0", "5"))
    @Test fun `a dot on empty starts with zero`() = assertEquals("0.5", type(".", "5"))
    @Test fun `only one dot`() = assertEquals("1.2", type("1", ".", ".", "2"))
    @Test fun `at most two decimals`() = assertEquals("1.25", type("1", ".", "2", "5", "9"))
    @Test fun `backspace removes the last character`() = assertEquals("1", type("1", "2", Keypad.DEL))
    @Test fun `backspace on empty stays empty`() = assertEquals("", type(Keypad.DEL))
    @Test fun `no more than seven rupee digits`() = assertEquals("1234567", type("1", "2", "3", "4", "5", "6", "7", "8"))
    @Test fun `shows rupees with Indian commas`() = assertEquals("1,23,456.5", Keypad.show("123456.5"))
    @Test fun `shows zero when empty`() = assertEquals("0", Keypad.show(""))
}

class SaveLabelTest {
    @Test fun `I paid so I lent the others their shares`() =
        assertEquals("Save · you lent ₹1,350", ExpenseForm.saveLabel("me", "me", 180000, mapOf("me" to 45000L, "a" to 135000L)))
    @Test fun `someone else paid so I owe my share`() =
        assertEquals("Save · you owe ₹450", ExpenseForm.saveLabel("me", "a", 180000, mapOf("me" to 45000L, "a" to 135000L)))
    @Test fun `not involved just says save`() =
        assertEquals("Save", ExpenseForm.saveLabel("me", "a", 1000, mapOf("a" to 500L, "b" to 500L)))
}
