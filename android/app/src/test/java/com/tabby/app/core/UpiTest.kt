package com.tabby.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class UpiTest {
    @Test fun `builds a upi pay link with amount in rupees and an encoded note`() {
        val link = Upi.payLink(vpa = "rohan@okaxis", name = "Rohan K", amountPaise = 90000, note = "Tabby: Flat 302")
        assertEquals("upi://pay?pa=rohan%40okaxis&pn=Rohan%20K&am=900.00&cu=INR&tn=Tabby%3A%20Flat%20302", link)
    }

    @Test fun `accepts real looking UPI IDs and rejects others`() {
        assertTrue(Upi.isValidVpa("saurabh@oksbi"))
        assertTrue(Upi.isValidVpa("9876543210@ybl"))
        assertTrue(Upi.isValidVpa("first.last-1@paytm"))
        assertFalse(Upi.isValidVpa("no-at-sign"))
        assertFalse(Upi.isValidVpa("a@"))
        assertFalse(Upi.isValidVpa("a b@okaxis"))
        assertFalse(Upi.isValidVpa("x@y&am=1"))
    }

    @Test fun `refuses to build a link for a bad UPI ID or a zero amount`() {
        assertThrows(IllegalArgumentException::class.java) { Upi.payLink("bad", "R", 100, "n") }
        assertThrows(IllegalArgumentException::class.java) { Upi.payLink("r@okaxis", "R", 0, "n") }
    }

    @Test fun `reads the result a UPI app hands back`() {
        assertEquals(Upi.Result.Success("ABC123"), Upi.parseResult("txnId=ABC123&responseCode=00&Status=SUCCESS&txnRef=T1"))
        assertEquals(Upi.Result.Failed, Upi.parseResult("Status=FAILURE&responseCode=ZD"))
        assertEquals(Upi.Result.Unknown, Upi.parseResult(null))
        assertEquals(Upi.Result.Unknown, Upi.parseResult("whatever"))
    }
}
