package com.tabby.app.ui

import com.tabby.app.ui.screens.pickedDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PickedDayTest {
    @Test fun `a date picked in India stays on that day at noon local time`() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val utcMidnight = 1_765_152_000_000L // 8 Dec 2025 00:00 UTC
        val c = Calendar.getInstance(ist).apply { timeInMillis = pickedDay(utcMidnight, ist) }
        assertEquals(listOf(2025, Calendar.DECEMBER, 8, 12), listOf(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.HOUR_OF_DAY)))
    }

    @Test fun `west of UTC the day does not slip back`() {
        val ny = TimeZone.getTimeZone("America/New_York")
        val c = Calendar.getInstance(ny).apply { timeInMillis = pickedDay(1_765_152_000_000L, ny) }
        assertEquals(8, c.get(Calendar.DAY_OF_MONTH))
    }
}
