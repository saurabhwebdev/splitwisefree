package com.tabby.app.data

import com.tabby.app.sync.Expense
import com.tabby.app.sync.GroupState
import com.tabby.app.sync.Member
import org.junit.Assert.assertEquals
import org.junit.Test

class FriendsTest {
    private fun group(id: String, vararg ex: Expense) =
        GroupState(id, listOf("me", "a", "b").map { Member(it, it.uppercase(), null, null) }, ex.toList(), emptyList())
            .let { GroupView(id, it, it.net()["me"] ?: 0L, 0) }

    @Test fun `friend balances follow the simplified settle-up plan so every screen shows the same amount`() {
        // a paid 900 for three; I paid 300 for three. Net: a +500, me -100, b -400. Plan: b pays a 400, I pay a 100.
        val g = group("Goa",
            Expense("1", "Hotel", 900, "a", mapOf("me" to 300L, "a" to 300L, "b" to 300L), "stay", 1, "a"),
            Expense("2", "Food", 300, "me", mapOf("me" to 100L, "a" to 100L, "b" to 100L), "food", 2, "me"))
        val f = friendsOf("me", listOf(g)).associate { it.id to it.net }
        assertEquals(mapOf("a" to -100L, "b" to 0L), f)
    }

    @Test fun `balances add up across groups`() {
        val g1 = group("g1", Expense("1", "Cab", 200, "a", mapOf("me" to 100L, "a" to 100L), "travel", 1, "a"))
        val g2 = group("g2", Expense("2", "Tea", 60, "me", mapOf("me" to 30L, "a" to 30L), "food", 1, "me"))
        assertEquals(-70L, friendsOf("me", listOf(g1, g2)).first { it.id == "a" }.net)
    }
}
