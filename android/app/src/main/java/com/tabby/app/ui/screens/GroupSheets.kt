package com.tabby.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tabby.app.core.Money
import com.tabby.app.core.Totals
import com.tabby.app.sync.Expense
import com.tabby.app.sync.GroupState
import com.tabby.app.sync.Member
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.pressable
import com.tabby.app.ui.theme.Tabby

/** "Trip total", unless the name says it's a home or an office. */
fun totalLabel(name: String) =
    if (listOf("flat", "home", "house", "rent", "room", "pg", "office", "lunch").any { it in name.lowercase().split(Regex("\\W+")) }) "Group total" else "Trip total"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Tabby.c.bg) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }

@Composable
private fun Label(text: String) = Text(text, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Tabby.c.ink2)

/** The whole group's spending: each person's part, then categories. */
@Composable
fun TotalsSheet(label: String, t: Totals.Group, me: String, onDismiss: () -> Unit) = Sheet(onDismiss) {
    val c = Tabby.c
    Text(label, style = MaterialTheme.typography.bodyLarge, color = c.ink2)
    Text(Money.format(t.total, true), style = MaterialTheme.typography.displayMedium, color = c.ink)
    Label("Each person")
    t.people.forEach { p ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.name, p.id, size = 40.dp, radius = 14.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (p.id == me) "You" else p.name, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1)
                Text("paid ${Money.format(p.paid, true)}", style = MaterialTheme.typography.bodySmall, color = c.ink2)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Money.format(p.share, true), style = MaterialTheme.typography.titleSmall, color = c.ink)
                Text("share", style = MaterialTheme.typography.bodySmall, color = c.ink2)
            }
        }
    }
    Label("Where it went")
    val names = categories.toMap()
    t.byCategory.forEach { (cat, v) ->
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(categoryIcon(cat), null, Modifier.size(16.dp), tint = c.ink2)
                Spacer(Modifier.width(8.dp))
                Text(names[cat] ?: cat.replaceFirstChar { it.uppercase() }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.ink)
                Text(Money.format(v, true), style = MaterialTheme.typography.bodyMedium, color = c.ink)
            }
            Spacer(Modifier.height(5.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(c.card)) {
                Box(Modifier.fillMaxWidth((v.toFloat() / t.total.coerceAtLeast(1)).coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape).background(c.brand))
            }
        }
    }
}

/** "gets back ₹450" for a friend, "get back ₹450" next to "You". */
internal fun standing(net: Long, mine: Boolean): String = when {
    net > 0 -> (if (mine) "get back " else "gets back ") + Money.format(net, true)
    net < 0 -> (if (mine) "owe " else "owes ") + Money.format(-net, true)
    else -> "all square"
}

/** One expense: what it was and who owes what, with Edit and Delete in plain sight. */
@Composable
fun ExpenseSheet(e: Expense, s: GroupState, me: String, onDismiss: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) = Sheet(onDismiss) {
    val c = Tabby.c
    fun n(id: String) = if (id == me) "You" else s.memberName(id)
    Text(e.title, style = MaterialTheme.typography.headlineSmall, color = c.ink)
    Text(Money.format(e.amount, true), style = MaterialTheme.typography.displayMedium, color = c.ink)
    Text("${n(e.paidBy)} paid · ${dayLabel(e.at)} · ${categories.toMap()[e.category] ?: "Other"}", style = MaterialTheme.typography.bodyMedium, color = c.ink2)
    Label("Split between")
    e.shares.entries.sortedBy { it.key != me }.forEach { (id, v) ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(s.memberName(id), id, size = 36.dp, radius = 12.dp)
            Spacer(Modifier.width(12.dp))
            Text(n(id), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1)
            Text(Money.format(v, true), style = MaterialTheme.typography.titleSmall, color = c.ink)
        }
    }
    if (e.author != e.paidBy) Text("Added by ${n(e.author)}", style = MaterialTheme.typography.bodySmall, color = c.ink2)
    Spacer(Modifier.height(4.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BigButton("Delete", Modifier.weight(1f), primary = false, onClick = onDelete)
        BigButton("Edit", Modifier.weight(1f), onClick = onEdit)
    }
}

/** One person in the group: where they stand and the expenses they're part of. */
@Composable
fun PersonSheet(m: Member, s: GroupState, me: String, onDismiss: () -> Unit, onExpense: (Expense) -> Unit, onRemove: () -> Unit) = Sheet(onDismiss) {
    val c = Tabby.c
    val net = s.outstanding()[m.id] ?: 0L
    val theirs = s.expenses.filter { it.paidBy == m.id || (it.shares[m.id] ?: 0L) != 0L }.sortedByDescending { it.at }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Avatar(m.name, m.id, size = 52.dp, radius = 18.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(if (m.id == me) "You" else m.name, style = MaterialTheme.typography.headlineSmall, color = c.ink, maxLines = 1)
            Text(standing(net, m.id == me),
                style = MaterialTheme.typography.titleSmall, color = when { net > 0 -> c.owed; net < 0 -> c.owe; else -> c.ink2 })
        }
    }
    Text("Paid ${Money.format(theirs.filter { it.paidBy == m.id }.sumOf { it.amount }, true)} · share ${Money.format(theirs.sumOf { it.shares[m.id] ?: 0L }, true)}",
        style = MaterialTheme.typography.bodyMedium, color = c.ink2)
    Label(if (theirs.isEmpty()) "No expenses yet" else "Expenses")
    theirs.forEach { e ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).pressable { onExpense(e) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.title, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1)
                Text("${dayLabel(e.at)} · ${if (e.paidBy == m.id) "paid ${Money.format(e.amount, true)}" else "${if (e.paidBy == me) "you" else s.memberName(e.paidBy)} paid"}",
                    style = MaterialTheme.typography.bodySmall, color = c.ink2, maxLines = 1)
            }
            Text("share ${Money.format(e.shares[m.id] ?: 0L, true)}", style = MaterialTheme.typography.bodyMedium, color = c.ink)
        }
    }
    if (m.id != me) Text("Remove from group", Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).pressable(onClick = onRemove).padding(vertical = 14.dp),
        color = c.owe, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
}
