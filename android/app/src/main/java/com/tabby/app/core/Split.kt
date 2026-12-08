package com.tabby.app.core

import kotlin.math.abs
import kotlin.math.floor

class SplitError(message: String) : IllegalArgumentException(message)

/** How one expense is divided between people. Amounts are in paise and always add up to the total. */
sealed interface Split {
    fun amounts(total: Long): Map<String, Long>

    data class Equal(val people: List<String>) : Split {
        override fun amounts(total: Long) = byWeights(total, people.associateWith { 1.0 })
    }

    data class Exact(val byPerson: Map<String, Long>) : Split {
        override fun amounts(total: Long): Map<String, Long> {
            check(total, byPerson.keys)
            val sum = byPerson.values.sum()
            if (sum != total) throw SplitError("Amounts add up to ${Money.format(sum)}, not ${Money.format(total)}")
            if (byPerson.values.any { it < 0 }) throw SplitError("Amounts can't be negative")
            return byPerson
        }
    }

    data class Percent(val byPerson: Map<String, Double>) : Split {
        override fun amounts(total: Long): Map<String, Long> {
            if (abs(byPerson.values.sum() - 100.0) > 0.001) throw SplitError("Percentages add up to ${byPerson.values.sum()}%, not 100%")
            return byWeights(total, byPerson)
        }
    }

    data class Shares(val byPerson: Map<String, Int>) : Split {
        override fun amounts(total: Long): Map<String, Long> {
            if (byPerson.values.any { it <= 0 }) throw SplitError("Everyone needs at least one share")
            return byWeights(total, byPerson.mapValues { it.value.toDouble() })
        }
    }
}

private fun check(total: Long, people: Collection<String>) {
    if (people.isEmpty()) throw SplitError("Pick at least one person")
    if (total <= 0) throw SplitError("Enter an amount above zero")
}

/** Largest-remainder rounding: floor each share, then give the leftover paise out in order of biggest fraction. */
private fun byWeights(total: Long, weights: Map<String, Double>): Map<String, Long> {
    check(total, weights.keys)
    val sum = weights.values.sum()
    if (sum <= 0) throw SplitError("Nothing to split by")
    val exact = weights.mapValues { total * it.value / sum }
    val base = exact.mapValues { floor(it.value + 1e-9).toLong() }.toMutableMap()
    var left = total - base.values.sum()
    val order = weights.keys.sortedByDescending { exact.getValue(it) - base.getValue(it) }
    var i = 0
    while (left > 0) { val k = order[i % order.size]; base[k] = base.getValue(k) + 1; left--; i++ }
    return weights.keys.associateWith { base.getValue(it) }
}
