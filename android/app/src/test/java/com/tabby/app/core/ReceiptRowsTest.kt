package com.tabby.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ReceiptRowsTest {
    @Test fun `names and prices read as separate columns are joined back into rows`() {
        val boxes = listOf(
            Receipt.Box("Paneer Tikka", left = 10, top = 100, bottom = 120),
            Receipt.Box("Butter Naan", left = 10, top = 130, bottom = 150),
            Receipt.Box("320.00", left = 300, top = 102, bottom = 121),
            Receipt.Box("240.00", left = 300, top = 131, bottom = 149),
        )
        assertEquals(listOf("Paneer Tikka 320.00", "Butter Naan 240.00"), Receipt.rows(boxes))
    }
}
