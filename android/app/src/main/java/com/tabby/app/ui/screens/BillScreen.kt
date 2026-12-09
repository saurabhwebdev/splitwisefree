package com.tabby.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Money
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Ico
import com.tabby.app.ui.IconTile
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby

/** A scanned bill. Tap "I had this" on your dishes; the payer can also tap for anyone. */
@Composable
fun BillScreen(vm: AppViewModel, nav: NavController, group: String, expense: String) {
    val c = Tabby.c
    val h = rememberHaptics()
    val groups by vm.groups.collectAsStateWithLifecycle()
    val me = vm.profile.collectAsStateWithLifecycle().value.id
    val g = groups.orEmpty().firstOrNull { it.id == group }
    val e = g?.state?.expenses?.firstOrNull { it.id == expense }
    if (groups != null && (e == null || e.bill == null)) { LaunchedEffect(Unit) { nav.popBackStack() }; return }
    if (g == null || e == null) return
    val bill = e.bill ?: return
    val s = g.state
    GroupCurrency(s.currency)
    val payer = e.paidBy == me
    var deleting by remember { mutableStateOf(false) }
    fun name(id: String) = if (id == me) "You" else s.memberName(id).substringBefore(' ')
    val open = bill.unclaimed().size

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        TopBar(e.title, "${name(e.paidBy)} paid ${Money.format(e.amount)}", onBack = { nav.popBackStack() }) {
            IconTile(Ico.Trash, "Delete bill", { deleting = true })
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.brandSoft).padding(18.dp)) {
                    Text("Your share", style = MaterialTheme.typography.labelMedium, color = c.ink2)
                    Text(Money.format(e.shares[me] ?: 0L), style = MaterialTheme.typography.headlineLarge, color = c.ink)
                    Text(if (open == 0) "Every dish is claimed." else
                        "$open ${if (open == 1) "dish isn't" else "dishes aren't"} claimed yet, so ${name(e.paidBy).lowercase().let { if (it == "you") "you're" else "$it is" }} covering ${if (open == 1) "it" else "them"} for now. Tax and service follow what each person had.",
                        style = MaterialTheme.typography.bodySmall, color = c.ink2)
                }
            }
            itemsIndexed(bill.items) { i, item ->
                val who = bill.claims[i]
                val mine = me in who
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall, color = c.ink)
                            Text(if (who.isEmpty()) "Nobody yet" else who.joinToString(", ") { name(it) }, style = MaterialTheme.typography.bodySmall,
                                color = if (who.isEmpty()) c.brandText else c.ink2)
                        }
                        Text(Money.format(item.amount), style = MaterialTheme.typography.titleSmall, color = c.ink)
                        Spacer(Modifier.width(10.dp))
                        Text(if (mine) "I had this ✓" else "I had this", Modifier.clip(CircleShape)
                            .then(if (mine) Modifier.background(c.ink) else Modifier.border(1.dp, c.field, CircleShape))
                            .pressable { h.tick(); vm.launch { vm.repo.claim(group, e.id, i, me, !mine) } }.padding(horizontal = 12.dp, vertical = 7.dp),
                            color = if (mine) c.bg else c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                    }
                    if (payer) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.members.filter { it.id != me }.forEach { m ->
                            val on = m.id in who
                            Text(name(m.id), Modifier.clip(CircleShape).then(if (on) Modifier.background(c.ink2) else Modifier.border(1.dp, c.field, CircleShape))
                                .pressable { h.tick(); vm.launch { vm.repo.claim(group, e.id, i, m.id, !on) } }.padding(horizontal = 10.dp, vertical = 5.dp),
                                color = if (on) c.bg else c.ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                        }
                    }
                }
            }
            item {
                Text("Everyone's share", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium, color = c.ink2)
                e.shares.entries.sortedByDescending { it.value }.forEach { (id, v) ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Text(name(id), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.ink)
                        Text(Money.format(v), style = MaterialTheme.typography.bodyMedium, color = c.ink)
                    }
                }
            }
        }
    }
    if (deleting) AlertDialog({ deleting = false }, containerColor = c.bg, shape = RoundedCornerShape(28.dp),
        title = { Text("Delete ${e.title}?", color = c.ink) },
        text = { Text("It's removed for everyone in ${g.name}, and balances update.", color = c.ink2) },
        confirmButton = { TextButton({ deleting = false; h.heavy(); vm.launch { vm.repo.deleteExpense(group, e.id) }; nav.popBackStack() }) { Text("Delete", color = c.owe) } },
        dismissButton = { TextButton({ deleting = false }) { Text("Keep", color = c.ink2) } })
}
