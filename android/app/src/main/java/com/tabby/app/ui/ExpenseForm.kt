package com.tabby.app.ui

import com.tabby.app.core.Ledger
import com.tabby.app.core.Money
import com.tabby.app.core.Split
import com.tabby.app.core.SplitError
import com.tabby.app.sync.Expense
import com.tabby.app.sync.GroupState

/** The add-expense form's rules, kept out of the UI so they can be tested. */
object ExpenseForm {
    enum class Mode(val label: String) { Equal("Equally"), Exact("Exact"), Percent("%"), Shares("Shares") }
    sealed interface Out {
        data class Ok(val amount: Long, val shares: Map<String, Long>) : Out
        data class Err(val msg: String) : Out
    }
    data class Prefill(val amount: String, val mode: Mode, val people: List<String>, val inputs: Map<String, String>)

    fun build(amountText: String, mode: Mode, people: List<String>, inputs: Map<String, String>): Out {
        val total = Money.parse(amountText)?.takeIf { it > 0 } ?: return Out.Err("Enter an amount")
        if (people.isEmpty()) return Out.Err("Pick at least one person")
        fun box(p: String) = inputs[p].orEmpty().trim()
        val split = when (mode) {
            Mode.Equal -> Split.Equal(people)
            Mode.Exact -> Split.Exact(people.associateWith { Money.parse(box(it)) ?: 0L })
            Mode.Percent -> Split.Percent(people.associateWith { box(it).toDoubleOrNull() ?: 0.0 })
            Mode.Shares -> Split.Shares(people.associateWith { box(it).toIntOrNull() ?: 0 })
        }
        return try { Out.Ok(total, split.amounts(total)) } catch (e: SplitError) { Out.Err(e.message ?: "Check the split") }
    }

    /** Reopens an expense in the simplest mode that reproduces it exactly. */
    fun prefill(e: Expense): Prefill {
        val people = e.shares.keys.toList()
        val even = runCatching { Split.Equal(people).amounts(e.amount) == e.shares }.getOrDefault(false)
        return if (even) Prefill(rupees(e.amount), Mode.Equal, people, emptyMap())
        else Prefill(rupees(e.amount), Mode.Exact, people, e.shares.mapValues { rupees(it.value) })
    }

    /** Plain rupees for a text box: "10" or "10.50", no symbol or commas. */
    private fun rupees(paise: Long) = if (paise % 100 == 0L) "${paise / 100}" else "${paise / 100}.${(paise % 100).toString().padStart(2, '0')}"

    /** The simplified settle-up payments that involve [me]. Only confirmed payments count. */
    fun suggestionsFor(s: GroupState, me: String): List<Ledger.Payment> =
        Ledger.simplify(s.net()).filter { it.from == me || it.to == me }

    /** The save button says what this expense means for me. */
    fun saveLabel(me: String, paidBy: String, amount: Long, shares: Map<String, Long>): String {
        val mine = shares[me] ?: 0L
        return when {
            paidBy == me && amount - mine > 0 -> "Save · you lent ${Money.format(amount - mine, true)}"
            paidBy != me && mine > 0 -> "Save · you owe ${Money.format(mine, true)}"
            else -> "Save"
        }
    }
}
