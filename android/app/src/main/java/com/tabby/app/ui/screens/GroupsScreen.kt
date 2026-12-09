package com.tabby.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Money
import com.tabby.app.data.GroupView
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.EmptyState
import com.tabby.app.ui.Ico
import com.tabby.app.ui.Routes
import com.tabby.app.ui.initials
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby

@Composable
fun GroupsScreen(vm: AppViewModel, nav: NavController) {
    val c = Tabby.c
    val groups by vm.groups.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    val gs = groups.orEmpty().sortedByDescending { g -> (g.state.expenses.maxOfOrNull { it.at } ?: g.createdAt) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Groups", Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge, color = c.ink)
                InkPill("New group") { creating = true }
            }
        }
        if (groups != null && gs.isEmpty()) item {
            EmptyState("Make your first group", "Trips, flatmates, office lunches. Everyone in it sees the same tab, synced and encrypted.")
        }
        itemsIndexed(gs, key = { _, g -> g.id }) { i, g ->
            if (i == 0) FeatureCard(g) { nav.navigate(Routes.group(g.id)) } else GroupCard(g, i) { nav.navigate(Routes.group(g.id)) }
        }
        item { DashedPill("Got an invite? Scan its QR or paste the link") { nav.navigate(Routes.join()) } }
    }

    if (creating) CreateGroupDialog(onDismiss = { creating = false }) { name ->
        creating = false
        vm.launch { val id = vm.repo.createGroup(name); nav.navigate(Routes.group(id)) }
    }
}

@Composable
fun InkPill(text: String, onClick: () -> Unit) {
    val c = Tabby.c
    Box(Modifier.height(40.dp).clip(CircleShape).background(c.ink).pressable(onClick = onClick).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        Text(text, color = c.bg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
    }
}

@Composable
fun DashedPill(text: String, onClick: () -> Unit) {
    val c = Tabby.c
    Text(text, Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).drawBehind {
        drawRoundRect(c.mute, cornerRadius = CornerRadius(20.dp.toPx()),
            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
    }.pressable(onClick = onClick).padding(14.dp), color = c.ink2, fontSize = 14.sp, fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
}

/** A group's icon and tile colour, picked from its name so it stays the same everywhere. */
fun groupLook(g: GroupView, light: Boolean): Pair<ImageVector, Pair<Color, Color>> {
    val n = g.name.lowercase()
    val icon = when {
        listOf("trip", "goa", "travel", "holiday", "tour", "vacation").any { it in n } -> Ico.Trip
        listOf("flat", "home", "house", "rent", "room", "pg").any { it in n } -> Ico.House
        listOf("lunch", "dinner", "food", "office", "party").any { it in n } -> Ico.Food
        listOf("cricket", "football", "sport", "game", "gym").any { it in n } -> Ico.Ball
        else -> Ico.Basket
    }
    val tints = if (light) listOf(Color(0xFFE8EEF9) to Color(0xFF2F4F8F), Color(0xFFEAF4EA) to Color(0xFF2E6B34), Color(0xFFF2EDF8) to Color(0xFF5B3F86), Color(0xFFFFF4D6) to Color(0xFF7A5A00))
        else listOf(Color(0xFF1E2738) to Color(0xFF9DB6E8), Color(0xFF1F3021) to Color(0xFF8FCB95), Color(0xFF2A2236) to Color(0xFFC4ADE6), Color(0xFF332A12) to Color(0xFFE9C46A))
    return icon to tints[(g.id.hashCode() and 0x7fffffff) % tints.size]
}

@Composable
private fun Balance(g: GroupView) {
    val c = Tabby.c
    when {
        g.myNet > 0 -> Text("you get ${Money.format(g.myNet, true, g.state.currency)}", color = c.owed, style = MaterialTheme.typography.titleSmall)
        g.myNet < 0 -> Text("you owe ${Money.format(-g.myNet, true, g.state.currency)}", color = c.owe, style = MaterialTheme.typography.titleSmall)
        else -> Text("all square", color = c.ink2, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
    }
}

private fun sub(g: GroupView): String {
    val n = g.state.members.size; val e = g.state.expenses.size
    return "$n ${if (n == 1) "person" else "people"} · $e ${if (e == 1) "expense" else "expenses"}"
}

@Composable
private fun FeatureCard(g: GroupView, onClick: () -> Unit) {
    val c = Tabby.c
    val (icon, _) = groupLook(g, !c.dark)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.brandSoft).pressable(onClick = onClick).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(c.brand), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = c.onBrand, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(g.name, style = MaterialTheme.typography.titleLarge, color = c.ink, maxLines = 1)
                Text(sub(g), style = MaterialTheme.typography.bodySmall, color = c.ink2)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f)) {
                g.state.members.take(5).forEachIndexed { i, m ->
                    Box(Modifier.offset(x = (-8 * i).dp).size(30.dp).clip(CircleShape).background(c.brandSoft).padding(2.dp).clip(CircleShape).background(c.bg),
                        contentAlignment = Alignment.Center) {
                        Text(initials(m.name), color = c.ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                    }
                }
            }
            Balance(g)
        }
    }
}

@Composable
private fun GroupCard(g: GroupView, i: Int, onClick: () -> Unit) {
    val c = Tabby.c
    val (icon, tint) = groupLook(g, !c.dark)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.card).pressable(onClick = onClick).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(tint.first), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint.second, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(g.name, style = MaterialTheme.typography.titleMedium, fontSize = 17.sp, color = c.ink, maxLines = 1)
            Text(sub(g), style = MaterialTheme.typography.bodySmall, color = c.ink2)
        }
        Balance(g)
    }
}

@Composable
fun CreateGroupDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    val c = Tabby.c
    val h = rememberHaptics()
    var name by remember { mutableStateOf("") }
    AlertDialog(onDismiss, containerColor = c.bg, shape = RoundedCornerShape(28.dp),
        title = { Text("New group", style = MaterialTheme.typography.headlineSmall, color = c.ink) },
        text = { Field(name, { name = it.take(40) }, placeholder = "Goa trip, Flat 4B…") },
        confirmButton = { TextButton({ h.confirm(); onCreate(name) }, enabled = name.isNotBlank()) { Text("Create", color = if (name.isNotBlank()) c.brandText else c.ink2) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = c.ink2) } })
}
