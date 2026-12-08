package com.tabby.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Money
import com.tabby.app.sync.Expense
import com.tabby.app.sync.GroupState
import com.tabby.app.sync.Payment
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.Card
import com.tabby.app.ui.EmptyState
import com.tabby.app.ui.ExpenseForm
import com.tabby.app.ui.IconTile
import com.tabby.app.ui.Routes
import com.tabby.app.ui.SectionLabel
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby
import kotlinx.coroutines.launch

@Composable
fun GroupScreen(vm: AppViewModel, nav: NavController, id: String) {
    val c = Tabby.c
    val groups by vm.groups.collectAsStateWithLifecycle()
    val me = vm.profile.collectAsStateWithLifecycle().value.id
    val g = groups?.firstOrNull { it.id == id }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val h = rememberHaptics()
    var leaving by remember { mutableStateOf(false) }

    if (groups != null && g == null) { LaunchedEffect(Unit) { nav.popBackStack() }; return }
    if (g == null) return
    val s = g.state
    val mine = ExpenseForm.suggestionsFor(s, me)
    val waiting = s.payments.filter { !it.confirmed && it.to == me }
    val feed: List<Any> = (s.expenses + s.payments).sortedByDescending { if (it is Expense) it.at else (it as Payment).at }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(g.name, if (s.members.size == 1) "Just you so far" else "${s.members.size} people", onBack = { nav.popBackStack() }) {
                IconTile(Icons.Rounded.PersonAdd, "Invite", { nav.navigate(Routes.invite(id)) }, bg = c.brandSoft)
                Spacer(Modifier.width(8.dp))
                IconTile(Icons.Rounded.Logout, "Leave group", { leaving = true })
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(20.dp, 4.dp, 20.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(s.members, key = { it.id }) { m ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(60.dp)) {
                                Avatar(m.name, m.id, size = 48.dp, radius = 18.dp)
                                Text(if (m.id == me) "You" else m.name.substringBefore(' '), style = MaterialTheme.typography.labelSmall, color = c.ink2, maxLines = 1)
                            }
                        }
                    }
                }
                if (mine.isNotEmpty() || waiting.isNotEmpty()) item { SectionLabel("Settle up", Modifier.padding(top = 6.dp)) }
                items(mine, key = { "s" + it.from + it.to }) { p ->
                    val iPay = p.from == me
                    val other = if (iPay) p.to else p.from
                    Card(Modifier.fillMaxWidth().pressable { nav.navigate(Routes.settle(id, other)) }, bg = if (iPay) c.oweSoft else c.owedSoft) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.SwapHoriz, null, tint = if (iPay) c.owe else c.owed)
                            Spacer(Modifier.width(12.dp))
                            Text(if (iPay) "You pay ${s.memberName(other)}" else "${s.memberName(other)} pays you",
                                Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = c.ink)
                            Text(Money.format(p.amount, true), style = MaterialTheme.typography.titleMedium, color = if (iPay) c.owe else c.owed)
                        }
                    }
                }
                items(waiting, key = { "w" + it.id }) { p ->
                    Card(Modifier.fillMaxWidth(), bg = c.card) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${s.memberName(p.from)} says they paid ${Money.format(p.amount, true)}", style = MaterialTheme.typography.titleSmall, color = c.ink)
                                Text(p.utr?.let { "UTR $it" } ?: "Check your UPI app, then confirm", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                            }
                            Box(Modifier.clip(RoundedCornerShape(50)).background(c.owed).pressable {
                                h.confirm(); vm.launch { vm.repo.confirmPayment(id, p.id) }
                            }.padding(horizontal = 14.dp, vertical = 9.dp)) { Text("Got it", color = c.bg, style = MaterialTheme.typography.labelMedium) }
                        }
                    }
                }
                item { SectionLabel("Expenses", Modifier.padding(top = 6.dp)) }
                if (feed.isEmpty()) item { EmptyState("Nothing here yet", "Add the first expense. Swipe one left later to delete it.") }
                items(feed, key = { if (it is Expense) it.id else (it as Payment).id }) { item ->
                    when (item) {
                        is Expense -> SwipeExpense(item, s, me, onOpen = { nav.navigate(Routes.add(id, item.id)) }) {
                            vm.launch { vm.repo.deleteExpense(id, item.id) }
                            scope.launch {
                                val r = snack.showSnackbar("Deleted ${item.title}", "Undo", duration = SnackbarDuration.Short)
                                if (r == SnackbarResult.ActionPerformed) vm.launch {
                                    vm.repo.saveExpense(id, null, item.title, item.amount, item.paidBy, item.shares, item.category)
                                }
                            }
                        }
                        is Payment -> PaymentRow(item, s, me)
                    }
                }
            }
            Box(Modifier.navigationBarsPadding().padding(20.dp, 8.dp, 20.dp, 16.dp)) { BigButton("Add expense") { nav.navigate(Routes.add(id)) } }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 80.dp)) {
            Snackbar(it, shape = RoundedCornerShape(18.dp), containerColor = c.ink, contentColor = c.bg, actionColor = c.brand)
        }
    }

    if (leaving) AlertDialog({ leaving = false }, containerColor = c.bg,
        title = { Text("Leave ${g.name}?", color = c.ink) },
        text = { Text("This removes the group from this phone. Others keep it. You can rejoin with the invite link.", color = c.ink2) },
        confirmButton = { TextButton({ leaving = false; h.heavy(); vm.launch { vm.repo.leaveGroup(id) }; nav.popBackStack() }) { Text("Leave", color = c.owe) } },
        dismissButton = { TextButton({ leaving = false }) { Text("Stay", color = c.ink2) } })
}

@Composable
private fun SwipeExpense(e: Expense, s: GroupState, me: String, onOpen: () -> Unit, onDelete: () -> Unit) {
    val c = Tabby.c
    val h = rememberHaptics()
    val state = rememberSwipeToDismissBoxState()
    LaunchedEffect(state.targetValue) { if (state.targetValue == SwipeToDismissBoxValue.EndToStart) h.tick() }
    SwipeToDismissBox(state, enableDismissFromStartToEnd = false, onDismiss = { h.heavy(); onDelete() }, backgroundContent = {
        val bg by animateColorAsState(if (state.targetValue == SwipeToDismissBoxValue.EndToStart) c.owe else c.oweSoft, label = "swipe")
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(bg).padding(horizontal = 22.dp), contentAlignment = Alignment.CenterEnd) {
            Icon(Icons.Rounded.Delete, "Delete", tint = c.bg)
        }
    }) { ExpenseRow(e, s, me, onOpen) }
}

@Composable
fun ExpenseRow(e: Expense, s: GroupState, me: String, onClick: () -> Unit) {
    val c = Tabby.c
    val share = e.shares[me] ?: 0L
    val lent = if (e.paidBy == me) e.amount - share else -share
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.bg).pressable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(c.card), contentAlignment = Alignment.Center) {
            Icon(categoryIcon(e.category), null, tint = c.ink, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1)
            Text("${if (e.paidBy == me) "You" else s.memberName(e.paidBy)} paid ${Money.format(e.amount, true)} · ${dayLabel(e.at)}",
                style = MaterialTheme.typography.bodySmall, color = c.ink2, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            when {
                lent > 0 -> { Text("you lent", style = MaterialTheme.typography.labelSmall, color = c.ink2); Text(Money.format(lent, true), style = MaterialTheme.typography.titleSmall, color = c.owed) }
                lent < 0 -> { Text("you borrowed", style = MaterialTheme.typography.labelSmall, color = c.ink2); Text(Money.format(-lent, true), style = MaterialTheme.typography.titleSmall, color = c.owe) }
                else -> Text(if (e.shares.containsKey(me)) "your own" else "not involved", style = MaterialTheme.typography.labelSmall, color = c.ink2)
            }
        }
    }
}

@Composable
private fun PaymentRow(p: Payment, s: GroupState, me: String) {
    val c = Tabby.c
    fun n(id: String) = if (id == me) "You" else s.memberName(id)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(if (p.confirmed) c.owedSoft else c.card), contentAlignment = Alignment.Center) {
            Icon(if (p.confirmed) Icons.Rounded.CheckCircle else Icons.Rounded.SwapHoriz, null, tint = if (p.confirmed) c.owed else c.ink2, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("${n(p.from)} paid ${n(p.to)}", style = MaterialTheme.typography.titleSmall, color = c.ink)
            Text(if (p.confirmed) "Confirmed · ${dayLabel(p.at)}" else "Waiting for ${n(p.to)} to confirm", style = MaterialTheme.typography.bodySmall, color = c.ink2)
        }
        Text(Money.format(p.amount, true), style = MaterialTheme.typography.titleSmall, color = c.ink)
    }
    Spacer(Modifier.height(0.dp))
}
