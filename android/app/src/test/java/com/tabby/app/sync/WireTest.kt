package com.tabby.app.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class WireTest {
    @Test fun `push body is the shape the relay expects`() {
        assertEquals("""{"events":[{"id":"e1","data":"v1.abc"}]}""", Wire.pushBody(listOf(Relay.Item("e1", "v1.abc"))))
    }

    @Test fun `reads a page from the relay`() {
        val page = Wire.page("""{"events":[{"seq":3,"id":"e3","data":"v1.x","at":1}],"next":3,"more":true}""")
        assertEquals(Relay.Page(listOf(Relay.Item("e3", "v1.x")), next = 3, more = true), page)
    }
}

class NotifyPlanTest {
    private val state = GroupState(
        name = "Goa trip",
        members = listOf(
            Member("you", "Saurabh", null, "me@x.test"),
            Member("asha", "Asha", null, "asha@x.test"),
            Member("meera", "Meera", null, null),
            Member("kabir", "Kabir", null, "kabir@x.test"),
        ),
        expenses = emptyList(), payments = emptyList(),
    )

    @Test fun `an expense emails everyone who shares it, except the person who added it`() {
        val e = EventBody.ExpenseAdded("x1", "Dinner", 180000, paidBy = "asha", shares = mapOf("you" to 60000, "asha" to 60000, "meera" to 60000))
        val n = NotifyPlan.forEvent(state, author = "asha", body = e)!!
        assertEquals(listOf("me@x.test"), n.to.map { it.address })
        assertEquals("Asha added Dinner", n.title)
        assertEquals("You owe ₹600 in Goa trip. Total ₹1,800.", n.bodyFor("you"))
    }

    @Test fun `a recorded payment emails the person who was paid so they can confirm`() {
        val p = EventBody.PaymentRecorded("p1", from = "you", to = "kabir", amount = 50000)
        val n = NotifyPlan.forEvent(state, author = "you", body = p)!!
        assertEquals(listOf("kabir@x.test"), n.to.map { it.address })
        assertEquals("Saurabh paid you ₹500", n.title)
    }

    @Test fun `people who switched off expense emails do not get them`() {
        val muted = state.copy(members = state.members.map { if (it.id == "you") it.copy(notify = listOf("settle")) else it })
        val e = EventBody.ExpenseAdded("x1", "Dinner", 180000, paidBy = "asha", shares = mapOf("you" to 90000, "kabir" to 90000))
        assertEquals(listOf("kabir@x.test"), NotifyPlan.forEvent(muted, "asha", e)!!.to.map { it.address })
        val p = EventBody.PaymentRecorded("p1", from = "kabir", to = "you", amount = 100)
        assertEquals(listOf("me@x.test"), NotifyPlan.forEvent(muted, "kabir", p)!!.to.map { it.address })
    }

    @Test fun `quiet events send nothing`() {
        assertEquals(null, NotifyPlan.forEvent(state, "you", EventBody.ExpenseDeleted("x1")))
    }
}
