package com.tabby.app.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Money
import com.tabby.app.data.FriendView
import com.tabby.app.data.GroupView
import com.tabby.app.data.SyncStatus
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.CatMark
import com.tabby.app.ui.EmptyState
import com.tabby.app.ui.Pill
import com.tabby.app.ui.Routes
import com.tabby.app.ui.initials
import com.tabby.app.ui.pressable
import com.tabby.app.ui.theme.Tabby
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: AppViewModel, nav: NavController) {
    val c = Tabby.c
    val groups by vm.groups.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val h = com.tabby.app.ui.rememberHaptics()
    val sync by vm.sync.collectAsStateWithLifecycle()
    val gs = groups.orEmpty()
    val friends = vm.repo.friends(gs)
    val owed = friends.filter { it.net > 0 }.sumOf { it.net }
    val owe = -friends.filter { it.net < 0 }.sumOf { it.net }
    var creating by remember { mutableStateOf(false) }
    if (creating) CreateGroupDialog(onDismiss = { creating = false }) { name ->
        creating = false
        vm.launch { val id = vm.repo.createGroup(name); nav.navigate(Routes.group(id)) }
    }
    val newest = gs.maxByOrNull { g -> g.state.expenses.maxOfOrNull { it.at } ?: g.createdAt }

    PullToRefreshBox(sync == SyncStatus.Syncing, onRefresh = { vm.refresh() }, Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 120.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CatMark(Modifier.size(34.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Hi, ${profile.name.substringBefore(' ').ifBlank { "there" }}", Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineSmall, color = c.ink, maxLines = 1)
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(c.card).pressable { nav.navigate(Routes.YOU) { launchSingleTop = true } },
                        contentAlignment = Alignment.Center) {
                        Text(initials(profile.name.ifBlank { "You" }), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                            fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
            item { UpdateBanner(vm, gs.isNotEmpty()) }
            item { BalanceCard(owed - owe, owed, owe); Spacer(Modifier.height(20.dp)) }
            gs.firstNotNullOfOrNull { g -> g.state.payments.firstOrNull { !it.confirmed && it.to == profile.id }?.let { g to it } }?.let { (g, p) ->
                item {
                    val who = g.state.memberName(p.from).substringBefore(' ')
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.owedSoft).pressable { nav.navigate(Routes.group(g.id)) }
                        .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("$who says they paid you ${Money.format(p.amount, true)}. Check your bank app, then confirm.", Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium, color = c.ink)
                        Spacer(Modifier.width(8.dp))
                        Text("Got it", Modifier.clip(CircleShape).background(c.owed).pressable { h.confirm(); vm.launch { vm.repo.confirmPayment(g.id, p.id) } }
                            .padding(horizontal = 14.dp, vertical = 8.dp), color = c.bg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
            friends.maxByOrNull { kotlin.math.abs(it.net) }?.takeIf { it.net != 0L }?.let { f ->
                item { Nudge(f, onSettle = { openFriend(nav, gs, profile.id, f) }) { remindFriendAnywhere(vm, ctx, gs, profile.id, f) }; Spacer(Modifier.height(20.dp)) }
            }
            when {
                groups == null -> {}
                gs.isEmpty() -> item {
                    EmptyState("No tabs yet", "Start a group for a trip, a flat or a dinner, then share the link with friends.")
                    BigButton("Start a group") { creating = true }
                    Spacer(Modifier.height(10.dp))
                    BigButton("I have an invite link", primary = false) { nav.navigate(Routes.join()) }
                }
                else -> {
                    item {
                        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Friends", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = c.ink)
                            if (newest != null) Text("Invite", Modifier.clip(RoundedCornerShape(8.dp)).pressable { nav.navigate(Routes.invite(newest.id)) }.padding(4.dp),
                                color = c.brandText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                        }
                    }
                    if (friends.isEmpty() && newest != null) item {
                        Text("Nobody else in ${newest.name} yet. Share the invite link and their balances show up here.",
                            Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                    }
                    items(friends, key = { it.id }) { f -> FriendRow(f) { openFriend(nav, gs, profile.id, f) } }
                }
            }
        }
    }
}

/** A newer Tabby is ready. Most phones update on their own; this is for the ones that want a tap. */
@Composable
private fun UpdateBanner(vm: AppViewModel, hasGroups: Boolean) {
    val c = Tabby.c
    val ctx = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val st = com.tabby.app.data.Updater.state.collectAsStateWithLifecycle().value ?: return AutoUpdateOffer(vm, hasGroups)
    val scope = (ctx as com.tabby.app.TabbyApp).scope
    Row(Modifier.padding(bottom = 20.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.brandSoft).padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Tabby ${st.release.version} is ready", style = MaterialTheme.typography.titleSmall, color = c.ink)
            Text(when (st.step) {
                com.tabby.app.data.Updater.Step.Ready -> st.release.notes.joinToString(" · ").ifBlank { "Your groups stay as they are." }
                com.tabby.app.data.Updater.Step.Downloading -> "Downloading, ${st.percent}%"
                com.tabby.app.data.Updater.Step.Installing -> "Installing. Tabby closes for a moment, then open it again."
                com.tabby.app.data.Updater.Step.Failed -> "That didn't work. Check your connection and try again."
            }, style = MaterialTheme.typography.bodySmall, color = c.ink2)
        }
        if (st.step == com.tabby.app.data.Updater.Step.Ready || st.step == com.tabby.app.data.Updater.Step.Failed) {
            Spacer(Modifier.width(8.dp))
            Text(if (st.step == com.tabby.app.data.Updater.Step.Ready) "Update" else "Try again", Modifier.clip(CircleShape).background(c.ink)
                .pressable { scope.launch { com.tabby.app.data.Updater.install(ctx, st.release) } }.padding(horizontal = 14.dp, vertical = 8.dp),
                color = c.bg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
        }
    }
}

/** Offers automatic updates until they're on or the person closes this. */
@Composable
private fun AutoUpdateOffer(vm: AppViewModel, hasGroups: Boolean) {
    val c = Tabby.c
    val ctx = androidx.compose.ui.platform.LocalContext.current
    fun due() = com.tabby.app.core.Updates.offer(android.os.Build.VERSION.SDK_INT, com.tabby.app.data.Updater.automatic(ctx), hasGroups, vm.repo.prefs.autoUpdateOff)
    var show by remember(hasGroups) { mutableStateOf(due()) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { show = due() }
    if (!show) return
    Row(Modifier.padding(bottom = 20.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.card).padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Let Tabby update itself", style = MaterialTheme.typography.titleSmall, color = c.ink)
            Text("Turn on one switch, once. New versions then install quietly over Wi-Fi.", style = MaterialTheme.typography.bodySmall, color = c.ink2)
        }
        Spacer(Modifier.width(8.dp))
        Text("Turn on", Modifier.clip(CircleShape).background(c.ink).pressable { com.tabby.app.data.Updater.openSwitch(ctx) }.padding(horizontal = 14.dp, vertical = 8.dp),
            color = c.bg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
        Box(Modifier.size(40.dp).clip(CircleShape).pressable { vm.repo.prefs.autoUpdateOff = true; show = false }, contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(com.tabby.app.ui.Ico.Close, "Not now", tint = c.ink2, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun Nudge(f: FriendView, onSettle: () -> Unit, onRemind: () -> Unit) {
    val c = Tabby.c
    val iOwe = f.net < 0
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(if (iOwe) c.oweSoft else c.owedSoft).padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(if (iOwe) "You owe ${f.name.substringBefore(' ')} ${Money.format(-f.net, true)}. Settle up when you can."
            else "${f.name.substringBefore(' ')} owes you ${Money.format(f.net, true)}.", Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium, color = c.ink)
        Spacer(Modifier.width(8.dp))
        Text(if (iOwe) "Settle up" else "Remind", Modifier.clip(CircleShape).background(c.ink).pressable(onClick = if (iOwe) onSettle else onRemind)
            .padding(horizontal = 14.dp, vertical = 8.dp), color = c.bg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
    }
}

private fun remindFriendAnywhere(vm: AppViewModel, ctx: android.content.Context, gs: List<GroupView>, me: String, f: FriendView) {
    val pick = gs.filter { g -> g.state.members.any { it.id == f.id } }
        .maxByOrNull { g -> com.tabby.app.data.friendsOf(me, listOf(g)).firstOrNull { it.id == f.id }?.net ?: 0L } ?: return
    val amt = com.tabby.app.data.friendsOf(me, listOf(pick)).firstOrNull { it.id == f.id }?.net ?: return
    if (amt > 0) remindFriend(vm, ctx, pick.id, f.id, f.name.substringBefore(' '), amt)
}

private fun openFriend(nav: NavController, gs: List<GroupView>, me: String, f: FriendView) {
    // Settle in the group where we have the biggest open balance; else just open a shared group.
    val pick = gs.filter { g -> g.state.members.any { it.id == f.id } }
        .maxByOrNull { g -> kotlin.math.abs(com.tabby.app.data.friendsOf(me, listOf(g)).firstOrNull { it.id == f.id }?.net ?: 0L) } ?: return
    nav.navigate(if (f.net != 0L) Routes.settle(pick.id, f.id) else Routes.group(pick.id))
}

@Composable
private fun BalanceCard(net: Long, owed: Long, owe: Long) {
    val c = Tabby.c
    val shown by animateIntAsState((net / 100).toInt(), tween(700), label = "net")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.card).padding(24.dp)) {
        Text(when { net > 0 -> "Overall, you are owed"; net < 0 -> "Overall, you owe"; else -> "You're all square" },
            fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.ink2, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
        Spacer(Modifier.height(6.dp))
        Text(Money.format(kotlin.math.abs(shown.toLong()) * 100, true), style = MaterialTheme.typography.displayMedium,
            color = when { net > 0 -> c.owed; net < 0 -> c.owe; else -> c.ink })
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("you get ${Money.format(owed, true)}", c.owedSoft, c.owed)
            Pill("you owe ${Money.format(owe, true)}", c.oweSoft, c.owe)
        }
    }
}

@Composable
fun FriendRow(f: FriendView, onClick: () -> Unit) {
    val c = Tabby.c
    val where = f.groups.distinct().let { if (it.size == 1) it[0] else "${it.size} groups" }
    Row(Modifier.fillMaxWidth().pressable(onClick = onClick).padding(horizontal = 4.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(f.name, f.id)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.ink, fontFamily = MaterialTheme.typography.bodyLarge.fontFamily, maxLines = 1)
            Text(when { f.net > 0 -> "owes you · $where"; f.net < 0 -> "you owe · $where"; else -> "all square" },
                style = MaterialTheme.typography.bodySmall, color = c.ink2, maxLines = 1)
        }
        when {
            f.net > 0 -> Text("+" + Money.format(f.net, true), color = c.owed, style = MaterialTheme.typography.titleMedium)
            f.net < 0 -> Text(Money.format(f.net, true), color = c.owe, style = MaterialTheme.typography.titleMedium)
            else -> Text("settled", color = c.ink2, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
        }
    }
}
