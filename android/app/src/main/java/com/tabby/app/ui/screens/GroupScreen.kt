package com.tabby.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Money
import com.tabby.app.sync.Expense
import com.tabby.app.sync.GroupState
import com.tabby.app.sync.Payment
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.EmptyState
import com.tabby.app.ui.ExpenseForm
import com.tabby.app.ui.Ico
import com.tabby.app.ui.IconTile
import com.tabby.app.ui.Routes
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupScreen(vm: AppViewModel, nav: NavController, id: String) {
    val c = Tabby.c
    val groups by vm.groups.collectAsStateWithLifecycle()
    val me = vm.profile.collectAsStateWithLifecycle().value.id
    val g = groups?.firstOrNull { it.id == id }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val h = rememberHaptics()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var leaving by remember { mutableStateOf(false) }
    var balances by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var totals by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf<String?>(null) }
    var person by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<com.tabby.app.sync.Member?>(null) }
    var payToDelete by remember { mutableStateOf<Payment?>(null) }

    if (groups != null && g == null) { LaunchedEffect(Unit) { nav.popBackStack() }; return }
    if (g == null) return
    val s = g.state
    GroupCurrency(s.currency)
    val mine = ExpenseForm.suggestionsFor(s, me)
    val waiting = s.payments.filter { !it.confirmed && it.to == me }
    val feed: List<Any> = (s.expenses + s.payments).sortedByDescending { if (it is Expense) it.at else (it as Payment).at }
    val byDay = feed.groupBy { dayLabel(if (it is Expense) it.at else (it as Payment).at) }

    val spent = com.tabby.app.core.Totals.of(s, me)
    val behind = s.behind(me, com.tabby.app.BuildConfig.VERSION_CODE)
    fun remove(e: Expense) {
        vm.launch { vm.repo.deleteExpense(id, e.id) }
        scope.launch {
            val r = snack.showSnackbar("Deleted ${e.title}", "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) vm.launch { vm.repo.restoreExpense(id, e) }
        }
    }

    fun settle() {
        val only = mine.singleOrNull()
        if (only != null) nav.navigate(Routes.settle(id, if (only.from == me) only.to else only.from)) else balances = true
    }

    val sync by vm.sync.collectAsStateWithLifecycle()
    LaunchedEffect(id) { vm.repo.syncGroup(id) }
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(sync == com.tabby.app.data.SyncStatus.Syncing, onRefresh = { vm.refresh() }, Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)).background(c.brandSoft)
                    .statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Ico.Back, "Back", { nav.popBackStack() }, bg = c.bg)
                        Spacer(Modifier.weight(1f))
                        IconTile(Ico.More, "Group settings", { settings = true }, bg = c.bg)
                        Spacer(Modifier.width(8.dp))
                        IconTile(Ico.PersonAdd, "Invite people", { nav.navigate(Routes.invite(id)) }, bg = c.bg)
                    }
                    Column {
                        Text(g.name, Modifier.pressable { renaming = true }, style = MaterialTheme.typography.headlineLarge, color = c.ink)
                        Spacer(Modifier.height(4.dp))
                        Text(buildAnnotatedString {
                            when {
                                s.members.size == 1 -> append("Just you so far. Invite people to start splitting.")
                                g.myNet > 0 -> { append("Overall, you get back "); withStyle(SpanStyle(color = c.owed, fontWeight = FontWeight.SemiBold)) { append(Money.format(g.myNet, true)) } }
                                g.myNet < 0 -> { append("Overall, you owe "); withStyle(SpanStyle(color = c.owe, fontWeight = FontWeight.SemiBold)) { append(Money.format(-g.myNet, true)) } }
                                else -> append("${s.members.size} people · you're all square")
                            }
                        }, style = MaterialTheme.typography.bodyLarge, color = c.ink2)
                    }
                    if (spent.total > 0) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.bg).pressable { totals = true }
                        .padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(totalLabel(g.name), style = MaterialTheme.typography.bodySmall, color = c.ink2)
                            Text(Money.format(spent.total, true), style = MaterialTheme.typography.titleLarge, color = c.ink)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Your share", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                            Text(Money.format(spent.mine, true), style = MaterialTheme.typography.titleMedium, color = c.ink)
                        }
                        Icon(Ico.Chevron, null, tint = c.ink2, modifier = Modifier.padding(start = 8.dp).size(18.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeaderButton("Settle up", c.ink, c.bg, Modifier.weight(1f)) { settle() }
                        HeaderButton("Who pays whom", c.bg, c.ink, Modifier.weight(1f)) { balances = true }
                    }
                }
            }
            items(waiting, key = { "w" + it.id }) { p ->
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${s.memberName(p.from)} says they paid you ${Money.format(p.amount, true)}", style = MaterialTheme.typography.titleSmall, color = c.ink)
                        Text(p.utr?.let { "UPI ref $it" } ?: "Check your bank app, then confirm", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.clip(CircleShape).background(c.owed).pressable { h.confirm(); vm.launch { vm.repo.confirmPayment(id, p.id) } }
                        .padding(horizontal = 14.dp, vertical = 9.dp)) { Text("Got it", color = c.bg, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) }
                }
            }
            if (behind.isNotEmpty()) item {
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (behind.size == 1) "${behind[0].name.substringBefore(' ')} is on an older Tabby" else "${behind.size} friends are on an older Tabby",
                            style = MaterialTheme.typography.titleSmall, color = c.ink)
                        Text("Send the link once. After that, Tabby updates itself.", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.clip(CircleShape).background(c.ink).pressable {
                        ctx.shareText("There's a new Tabby. Install it over the old one and your groups stay as they are: https://tabby.ruvizo.com/download", "Send the update")
                    }.padding(horizontal = 14.dp, vertical = 9.dp)) { Text("Send link", color = c.bg, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) }
                }
            }
            if (feed.isEmpty()) item { EmptyState("Nothing here yet", "Add the first expense. Swipe one left later to delete it.", Modifier.padding(top = 24.dp)) }
            byDay.forEach { (day, list) ->
                item(key = "d$day") {
                    Text(day, Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp), style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold, color = c.ink2)
                }
                items(list, key = { if (it is Expense) it.id else (it as Payment).id }) { item ->
                    Box(Modifier.padding(horizontal = 20.dp)) {
                        when (item) {
                            is Expense -> SwipeExpense(item, s, me, onOpen = { if (item.bill != null) nav.navigate(Routes.bill(id, item.id)) else details = item.id }) { remove(item) }
                            is Payment -> PaymentBanner(item, s, me) { if (me == item.from || me == item.to) payToDelete = item }
                        }
                    }
                }
            }
        }
        // The floating "Add expense" pill from the design.
        Row(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp, 0.dp, 20.dp, 28.dp)
            .shadow(16.dp, CircleShape, ambientColor = c.brand, spotColor = c.brand).clip(CircleShape).background(c.brand)
            .pressable { nav.navigate(Routes.add(id)) }.height(56.dp).padding(start = 18.dp, end = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Ico.Plus, null, tint = c.onBrand, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add expense", color = c.onBrand, style = MaterialTheme.typography.labelLarge)
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp)) {
            Snackbar(it, shape = RoundedCornerShape(18.dp), containerColor = c.ink, contentColor = c.bg, actionColor = c.brand)
        }
    }

    if (balances) ModalBottomSheet({ balances = false }, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.bg) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 48.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val plan = com.tabby.app.core.Ledger.simplify(s.outstanding()).sortedBy { it.from != me && it.to != me }
            val direct = com.tabby.app.core.Totals.directPayments(s)
            Text("Who pays whom", style = MaterialTheme.typography.headlineSmall, color = c.ink)
            Text(when {
                plan.isEmpty() -> "Everyone is square. Nothing to pay."
                direct > plan.size -> "Simplified: ${plan.size} ${if (plan.size == 1) "payment" else "payments"} instead of $direct settles the whole group."
                plan.size == 1 -> "One payment settles the whole group."
                else -> "${plan.size} payments settle the whole group."
            }, style = MaterialTheme.typography.bodyMedium, color = c.ink2)
            plan.forEach { p ->
                val iPay = p.from == me; val iGet = p.to == me
                val other = if (iPay) p.to else p.from
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (iPay) c.oweSoft else if (iGet) c.owedSoft else c.card)
                    .pressable(enabled = iPay || iGet) { balances = false; nav.navigate(Routes.settle(id, other)) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    fun n(x: String) = s.memberName(x).substringBefore(' ')
                    Text(if (iPay) "You pay ${n(p.to)}" else if (iGet) "${n(p.from)} pays you" else "${n(p.from)} pays ${n(p.to)}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = c.ink)
                    Text(Money.format(p.amount, true), style = MaterialTheme.typography.titleMedium, color = if (iPay) c.owe else if (iGet) c.owed else c.ink)
                    if (iGet) Text("Remind", Modifier.padding(start = 8.dp).clip(CircleShape).background(c.bg).pressable {
                        remindFriend(vm, ctx, id, other, n(other), p.amount)
                    }.padding(horizontal = 10.dp, vertical = 6.dp), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.ink,
                        fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                    if (iPay || iGet) Icon(Ico.Chevron, null, tint = c.ink2, modifier = Modifier.padding(start = 6.dp).size(18.dp))
                }
            }
            Text("Balances", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = c.ink2)
            val net = s.outstanding()
            s.members.forEach { m ->
                val v = net[m.id] ?: 0L
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).pressable { balances = false; person = m.id }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(m.name, m.id, size = 40.dp, radius = 14.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (m.id == me) "You" else m.name, style = MaterialTheme.typography.titleSmall, color = c.ink)
                        if (m.guest) Text("Not on Tabby", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                    }
                    Text(when { v > 0 -> "gets back ${Money.format(v, true)}"; v < 0 -> "owes ${Money.format(-v, true)}"; else -> "all square" },
                        style = MaterialTheme.typography.titleSmall, color = when { v > 0 -> c.owed; v < 0 -> c.owe; else -> c.ink2 })
                    Icon(Ico.Chevron, null, tint = c.ink2, modifier = Modifier.padding(start = 6.dp).size(18.dp))
                }
            }
        }
    }

    if (settings) GroupSettings(vm, g, onRename = { renaming = true }, onLeave = { leaving = true }) { settings = false }
    if (renaming) EditDialog("Group name", g.name, "Group name", { it.isNotBlank() }, null, { renaming = false }) { v ->
        h.confirm(); vm.launch { vm.repo.renameGroup(id, v) }
    }
    if (totals) TotalsSheet(totalLabel(g.name), spent, me) { totals = false }
    s.expenses.firstOrNull { it.id == details }?.let { e ->
        ExpenseSheet(e, s, me, onDismiss = { details = null }, onEdit = { details = null; nav.navigate(Routes.add(id, e.id)) }) { details = null; h.heavy(); remove(e) }
    }
    s.members.firstOrNull { it.id == person }?.let { m ->
        PersonSheet(m, s, me, onDismiss = { person = null }, onExpense = { e -> person = null; if (e.bill != null) nav.navigate(Routes.bill(id, e.id)) else details = e.id }) { person = null; removing = m }
    }
    removing?.let { m ->
        val settled = (s.net()[m.id] ?: 0L) == 0L && (s.outstanding()[m.id] ?: 0L) == 0L
        AlertDialog({ removing = null }, containerColor = c.bg, shape = RoundedCornerShape(28.dp),
            title = { Text(if (settled) "Remove ${m.name}?" else "${m.name} isn't settled up", color = c.ink) },
            text = { Text(if (settled) "They'll be taken out of ${g.name} on everyone's phone. Past expenses stay." else
                "Settle their balance first, then you can remove them.", color = c.ink2) },
            confirmButton = { if (settled) TextButton({ removing = null; h.heavy(); vm.launch { vm.repo.removePerson(id, m.id) } }) { Text("Remove", color = c.owe) }
                else TextButton({ removing = null }) { Text("OK", color = c.ink) } },
            dismissButton = { if (settled) TextButton({ removing = null }) { Text("Cancel", color = c.ink2) } })
    }
    payToDelete?.let { p ->
        AlertDialog({ payToDelete = null }, containerColor = c.bg, shape = RoundedCornerShape(28.dp),
            title = { Text("Delete this payment?", color = c.ink) },
            text = { fun who(x: String) = if (x == me) "you" else s.memberName(x)
                Text("${Money.format(p.amount, true)} from ${who(p.from)} to ${who(p.to)} will be removed and balances go back to before it. Use this if it was recorded by mistake.", color = c.ink2) },
            confirmButton = { TextButton({ payToDelete = null; h.heavy(); vm.launch { vm.repo.deletePayment(id, p.id) } }) { Text("Delete", color = c.owe) } },
            dismissButton = { TextButton({ payToDelete = null }) { Text("Keep", color = c.ink2) } })
    }

    if (leaving) AlertDialog({ leaving = false }, containerColor = c.bg, shape = RoundedCornerShape(28.dp),
        title = { Text("Leave ${g.name}?", color = c.ink) },
        text = { Text("This removes the group from this phone. Others keep it. You can rejoin with the invite link.", color = c.ink2) },
        confirmButton = { TextButton({ leaving = false; h.heavy(); vm.launch { vm.repo.leaveGroup(id) }; nav.popBackStack() }) { Text("Leave", color = c.owe) } },
        dismissButton = { TextButton({ leaving = false }) { Text("Stay", color = c.ink2) } })
}

@Composable
private fun HeaderButton(text: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.height(46.dp).clip(CircleShape).background(bg).pressable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeExpense(e: Expense, s: GroupState, me: String, onOpen: () -> Unit, onDelete: () -> Unit) {
    val c = Tabby.c
    val h = rememberHaptics()
    val state = rememberSwipeToDismissBoxState()
    LaunchedEffect(state.targetValue) { if (state.targetValue == SwipeToDismissBoxValue.EndToStart) h.tick() }
    SwipeToDismissBox(state, enableDismissFromStartToEnd = false, onDismiss = { h.heavy(); onDelete() }, backgroundContent = {
        val bg by animateColorAsState(if (state.targetValue == SwipeToDismissBoxValue.EndToStart) c.owe else c.oweSoft, label = "swipe")
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(bg).padding(horizontal = 22.dp), contentAlignment = Alignment.CenterEnd) {
            Icon(Ico.Trash, "Delete", tint = c.bg)
        }
    }) { ExpenseRow(e, s, me, onOpen) }
}

@Composable
fun ExpenseRow(e: Expense, s: GroupState, me: String, onClick: () -> Unit) {
    val c = Tabby.c
    val share = e.shares[me] ?: 0L
    val lent = if (e.paidBy == me) e.amount - share else -share
    Row(Modifier.fillMaxWidth().background(c.bg).pressable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(c.card), contentAlignment = Alignment.Center) {
            Icon(categoryIcon(e.category), null, tint = c.ink, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.ink, maxLines = 1, fontFamily = MaterialTheme.typography.bodyLarge.fontFamily)
            val open = e.bill?.unclaimed()?.size ?: 0
            Text("${if (e.paidBy == me) "You" else s.memberName(e.paidBy)} paid ${Money.format(e.amount, true)}" +
                if (open > 0) " · $open ${if (open == 1) "dish" else "dishes"} to claim" else "",
                style = MaterialTheme.typography.bodySmall, color = if (open > 0) c.brandText else c.ink2, maxLines = 1)
        }
        val (amt, cap, col) = when {
            lent > 0 -> Triple(Money.format(lent, true), "you lent", c.owed)
            lent < 0 -> Triple(Money.format(-lent, true), "you owe", c.owe)
            e.shares.containsKey(me) -> Triple("", "your own", c.ink2)
            (e.bill?.unclaimed()?.size ?: 0) > 0 -> Triple("", "claim yours", c.brandText)
            else -> Triple("", "not involved", c.ink2)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (amt.isNotEmpty()) Text(amt, color = col, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
            Text(cap, color = col, fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = MaterialTheme.typography.labelLarge.fontFamily, textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun PaymentBanner(p: Payment, s: GroupState, me: String, onClick: () -> Unit) {
    val c = Tabby.c
    fun n(id: String) = if (id == me) "You" else s.memberName(id)
    val amt = Money.format(p.amount, true)
    val text = when {
        !p.confirmed -> "${n(p.from)} paid ${if (p.to == me) "you" else n(p.to)} $amt. Waiting for ${if (p.to == me) "you" else n(p.to)} to confirm."
        p.to == me -> "${n(p.from)} paid you $amt. Nice."
        p.from == me -> "You paid ${n(p.to)} $amt. All done."
        else -> "${n(p.from)} paid ${n(p.to)} $amt."
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(if (p.confirmed) c.owedSoft else c.card)
        .pressable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Ico.Check, null, tint = if (p.confirmed) c.owed else c.ink2, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = if (p.confirmed) c.owed else c.ink2, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
    }
}
