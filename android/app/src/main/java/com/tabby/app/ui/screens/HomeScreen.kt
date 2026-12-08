package com.tabby.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Ledger
import com.tabby.app.core.Money
import com.tabby.app.data.FriendView
import com.tabby.app.data.GroupView
import com.tabby.app.data.SyncStatus
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.Card
import com.tabby.app.ui.CatMark
import com.tabby.app.ui.EmptyState
import com.tabby.app.ui.IconTile
import com.tabby.app.ui.NetAmount
import com.tabby.app.ui.Pill
import com.tabby.app.ui.Routes
import com.tabby.app.ui.SectionLabel
import com.tabby.app.ui.pressable
import com.tabby.app.ui.theme.Tabby

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: AppViewModel, nav: NavController) {
    val c = Tabby.c
    val groups by vm.groups.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val sync by vm.sync.collectAsStateWithLifecycle()
    val gs = groups.orEmpty()
    val friends = vm.repo.friends(gs)
    val owed = friends.filter { it.net > 0 }.sumOf { it.net }
    val owe = -friends.filter { it.net < 0 }.sumOf { it.net }

    PullToRefreshBox(sync == SyncStatus.Syncing, onRefresh = { vm.refresh() }, Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CatMark(Modifier.size(36.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Hi, ${profile.name.substringBefore(' ').ifBlank { "there" }}", style = MaterialTheme.typography.titleLarge, color = c.ink)
                        SyncLine(sync)
                    }
                    IconTile(Icons.Rounded.NotificationsNone, "Notifications", { nav.navigate(Routes.NOTIFY) })
                }
            }
            item { BalanceCard(owed - owe, owed, owe) }
            if (groups != null && gs.isEmpty()) {
                item {
                    EmptyState("No tabs yet", "Start a group for a trip, a flat or a dinner, then share the link with friends.")
                    BigButton("Start a group") { nav.navigate(Routes.GROUPS) }
                    Spacer(Modifier.height(10.dp))
                    BigButton("I have an invite link", primary = false) { nav.navigate(Routes.join()) }
                }
            } else if (groups != null && friends.isEmpty()) {
                item {
                    EmptyState("Bring your friends in", "Share ${gs.first().name}'s invite link. Balances show up here once they join.")
                    BigButton("Invite to ${gs.first().name}") { nav.navigate(Routes.invite(gs.first().id)) }
                }
            } else if (friends.isNotEmpty()) {
                item { SectionLabel("Friends", Modifier.padding(top = 8.dp)) }
                items(friends, key = { it.id }) { f -> FriendRow(f) { openFriend(nav, gs, vm.profile.value.id, f) } }
            }
        }
    }
}

private fun openFriend(nav: NavController, gs: List<GroupView>, me: String, f: FriendView) {
    // Settle in the group where we have the biggest open balance; else just open a shared group.
    val pick = gs.filter { g -> g.state.members.any { it.id == f.id } }.maxByOrNull { g ->
        kotlin.math.abs(Ledger.between(me, g.state.expenses.map { Ledger.Expense(it.paidBy, it.shares) },
            g.state.payments.filter { it.confirmed }.map { Ledger.Payment(it.from, it.to, it.amount) })[f.id] ?: 0L)
    } ?: return
    nav.navigate(if (f.net != 0L) Routes.settle(pick.id, f.id) else Routes.group(pick.id))
}

@Composable
fun SyncLine(s: SyncStatus) {
    val c = Tabby.c
    val (dot, text) = when (s) {
        SyncStatus.Syncing -> c.brand to "Syncing…"
        SyncStatus.Synced -> c.owed to "All synced, end-to-end encrypted"
        SyncStatus.Offline -> c.ink2 to "Offline. Changes are saved on this phone"
        SyncStatus.Idle -> c.ink2 to "On this phone"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = c.ink2)
    }
}

@Composable
private fun BalanceCard(net: Long, owed: Long, owe: Long) {
    val c = Tabby.c
    val shown by animateIntAsState((net / 100).toInt(), tween(700), label = "net")
    // Ink card in light mode; a raised warm card in dark mode so it never flips to a bright block.
    val onCard = if (c.dark) c.ink else c.bg
    Card(Modifier.fillMaxWidth().animateContentSize(), bg = if (c.dark) c.card else c.ink, radius = 28.dp) {
        Column(Modifier.padding(22.dp)) {
            Text(if (net >= 0) "Overall, you are owed" else "Overall, you owe", style = MaterialTheme.typography.labelMedium, color = onCard.copy(alpha = 0.7f))
            Spacer(Modifier.height(6.dp))
            Text(Money.format(kotlin.math.abs(shown.toLong()) * 100, true), style = MaterialTheme.typography.displayMedium,
                color = if (net >= 0) (if (c.dark) c.owed else c.owedSoft) else c.brand)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Owed ${Money.format(owed, true)}", c.owed.copy(alpha = 0.22f), if (c.dark) c.owed else c.owedSoft)
                Pill("You owe ${Money.format(owe, true)}", c.brand.copy(alpha = 0.22f), c.brand)
            }
        }
    }
}

@Composable
fun FriendRow(f: FriendView, onClick: () -> Unit) {
    val c = Tabby.c
    Row(Modifier.fillMaxWidth().pressable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(f.name, f.id)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, style = MaterialTheme.typography.titleMedium, color = c.ink)
            Text(f.groups.distinct().joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = c.ink2, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            NetAmount(f.net)
            if (f.net != 0L) Text(if (f.net > 0) "owes you" else "you owe", style = MaterialTheme.typography.labelSmall, color = c.ink2)
        }
    }
}
