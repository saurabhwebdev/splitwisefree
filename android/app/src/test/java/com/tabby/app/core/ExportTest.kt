package com.tabby.app.core

import com.tabby.app.sync.Expense
import com.tabby.app.sync.GroupState
import com.tabby.app.sync.Member
import com.tabby.app.sync.Payment
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class ExportTest {
    private val s = GroupState("Goa", listOf(Member("you", "Saurabh", null, null), Member("asha", "Asha", null, null)),
        listOf(Expense("x1", "Dinner, \"beach\"", 100000, "asha", mapOf("you" to 50000, "asha" to 50000), "food", 1765000000000, "asha")),
        listOf(Payment("p1", "you", "asha", 50000, true, 1765100000000)))

    @Test fun `a group exports every expense and payment as csv rows, quoted safely`() {
        val lines = Export.csv(s, TimeZone.getTimeZone("UTC")).lines()
        assertEquals("Date,What,Category,Amount,Paid by,Saurabh,Asha", lines[0])
        assertEquals("2025-12-06,\"Dinner, \"\"beach\"\"\",food,1000.00,Asha,500.00,500.00", lines[1])
        assertEquals("2025-12-07,Payment to Asha,settle,500.00,Saurabh,,", lines[2])
    }

    @Test fun `the summary lists what each person paid, their share and where they stand`() {
        val rows = Export.summary(s)
        assertEquals(listOf("Saurabh" to 0L, "Asha" to 0L), rows.map { it.name to it.net })
        assertEquals(50000L, rows[0].share)
        assertEquals(100000L, rows[1].paid)
    }
}
