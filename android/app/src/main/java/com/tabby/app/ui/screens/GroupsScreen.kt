package com.tabby.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Money
import com.tabby.app.data.GroupView
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.Card
import com.tabby.app.ui.EmptyState
import com.tabby.app.ui.IconTile
import com.tabby.app.ui.NetAmount
import com.tabby.app.ui.Routes
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby

@Composable
fun GroupsScreen(vm: AppViewModel, nav: NavController) {
    val c = Tabby.c
    val groups by vm.groups.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    val gs = groups.orEmpty().sortedByDescending { g -> (g.state.expenses.maxOfOrNull { it.at } ?: g.createdAt) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Groups", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, color = c.ink)
                IconTile(Icons.Rounded.Link, "Join with a link", { nav.navigate(Routes.join()) })
                Spacer(Modifier.width(8.dp))
                IconTile(Icons.Rounded.Add, "New group", { creating = true }, bg = c.brandSoft)
            }
        }
        if (groups != null && gs.isEmpty()) item {
            EmptyState("Make your first group", "Trips, flatmates, office lunches. Everyone in it sees the same tab, synced and encrypted.")
        }
        items(gs, key = { it.id }) { g -> GroupCard(g) { nav.navigate(Routes.group(g.id)) } }
    }

    if (creating) CreateGroupDialog(onDismiss = { creating = false }) { name ->
        creating = false
        vm.launch { val id = vm.repo.createGroup(name); nav.navigate(Routes.group(id)) }
    }
}

@Composable
private fun GroupCard(g: GroupView, onClick: () -> Unit) {
    val c = Tabby.c
    val total = g.state.expenses.sumOf { it.amount }
    Card(Modifier.fillMaxWidth().pressable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(g.name, g.id, radius = 18.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(g.name, style = MaterialTheme.typography.titleMedium, color = c.ink)
                Text("${g.state.members.size} ${if (g.state.members.size == 1) "person" else "people"} · ${Money.format(total, true)} spent", style = MaterialTheme.typography.bodySmall, color = c.ink2)
            }
            NetAmount(g.myNet)
        }
    }
}

@Composable
fun CreateGroupDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    val c = Tabby.c
    val h = rememberHaptics()
    var name by remember { mutableStateOf("") }
    AlertDialog(onDismiss, containerColor = c.bg,
        title = { Text("New group", style = MaterialTheme.typography.headlineSmall, color = c.ink) },
        text = { Field(name, { name = it.take(40) }, placeholder = "Goa trip, Flat 4B…") },
        confirmButton = { TextButton({ h.confirm(); onCreate(name) }, enabled = name.isNotBlank()) { Text("Create", color = if (name.isNotBlank()) c.brandText else c.ink2) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = c.ink2) } })
}
