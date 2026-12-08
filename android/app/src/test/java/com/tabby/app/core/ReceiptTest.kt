package com.tabby.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReceiptTest {
    private val dinner = """
        THE BEACH SHACK
        GSTIN: 30ABCDE1234F1Z5
        Bill No: 2231   Table: 7
        Date: 08/12/26  Time: 21:40
        Item              Qty  Rate   Amount
        Paneer Tikka       1  320.00  320.00
        Butter Naan        4   60.00  240.00
        Dal Makhani        1  280.00  280.00
        Fresh Lime Soda    2   90.00  180.00
        Sub Total                    1,020.00
        Service Charge 5%              51.00
        CGST @2.5%                     26.78
        SGST @2.5%                     26.78
        Round Off                      -0.56
        Grand Total               ₹ 1,124.00
        Thank you! Visit again
    """.trimIndent().lines()

    @Test fun `reads each dish and its amount`() {
        val r = Receipt.parse(dinner)
        assertEquals(listOf("Paneer Tikka", "Butter Naan", "Dal Makhani", "Fresh Lime Soda"), r.items.map { it.name })
        assertEquals(listOf(32000L, 24000L, 28000L, 18000L), r.items.map { it.amount })
    }

    @Test fun `reads tax, service charge and round off as extras`() {
        val r = Receipt.parse(dinner)
        assertEquals(listOf("Service Charge 5%", "CGST @2.5%", "SGST @2.5%", "Round Off"), r.extras.map { it.name })
        assertEquals(listOf(5100L, 2678L, 2678L, -56L), r.extras.map { it.amount })
    }

    @Test fun `reads the grand total and it adds up`() {
        val r = Receipt.parse(dinner)
        assertEquals(112400L, r.total)
        assertEquals(0L, r.gap)
    }

    @Test fun `without a total line the total is items plus extras`() {
        val r = Receipt.parse(listOf("Coffee 150", "Sandwich 220.50", "GST 18.53"))
        assertEquals(38903L, r.total)
        assertEquals(0L, r.gap)
    }

    @Test fun `a missing line shows up as a gap`() {
        val r = Receipt.parse(listOf("Coffee 150", "Total 400"))
        assertEquals(25000L, r.gap)
    }

    @Test fun `a discount lowers the bill`() {
        val r = Receipt.parse(listOf("Pizza 500", "Discount 10% -50.00", "Total 450"))
        assertEquals(listOf(-5000L), r.extras.map { it.amount })
        assertEquals(0L, r.gap)
    }

    @Test fun `text with no prices gives nothing`() {
        val r = Receipt.parse(listOf("Hello", "world"))
        assertEquals(0, r.items.size)
        assertNull(r.total.takeIf { it > 0 })
    }

    @Test fun `common camera misreads in prices are fixed`() {
        val r = Receipt.parse(listOf("Dal Makhani 280.0O", "Fresh Lime Soda x2 180.0e", "Chai 2O"))
        assertEquals(listOf(28000L, 18000L, 2000L), r.items.map { it.amount })
    }

    @Test fun `a quantity like X4 is not part of the dish name`() =
        assertEquals("Butter Naan", Receipt.parse(listOf("Butter Naan X4 240.00")).items.single().name)
}
