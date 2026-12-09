package com.tabby.app.sync

import java.util.Calendar
import java.util.TimeZone

/** Works out which monthly copies of a repeating expense are due. */
object Recurring {
    data class Due(val ruleId: String, val expenseId: String, val title: String, val amount: Long, val paidBy: String, val shares: Map<String, Long>, val category: String, val date: Long)

    /** At most this many months are filled in at once, so a long-closed app never floods the group. */
    private const val MAX_BACK = 12

    fun due(state: GroupState, now: Long, tz: TimeZone = TimeZone.getDefault()): List<Due> {
        val have = state.expenses.map { it.id }.toSet() + state.deleted
        return state.recurring.flatMap { r ->
            val cal = Calendar.getInstance(tz).apply { timeInMillis = r.start; set(Calendar.DAY_OF_MONTH, 1) }
            val out = ArrayList<Due>()
            while (true) {
                val at = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, r.day); set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                if (at > now) break
                val id = "%s-%04d%02d".format(r.id, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
                if (at >= r.start - 12 * 3600_000L && id !in have) out += Due(r.id, id, r.title, r.amount, r.paidBy, r.shares, r.category, at)
                cal.add(Calendar.MONTH, 1)
            }
            out.takeLast(MAX_BACK)
        }
    }
}
