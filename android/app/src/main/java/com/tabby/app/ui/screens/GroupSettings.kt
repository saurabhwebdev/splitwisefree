package com.tabby.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tabby.app.core.Currency
import com.tabby.app.core.Money
import com.tabby.app.data.GroupView
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Ico
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby

/** Everything about a group that isn't an expense: its name, currency, repeating expenses, export, leaving. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupSettings(vm: AppViewModel, g: GroupView, onRename: () -> Unit, onLeave: () -> Unit, onDismiss: () -> Unit) {
    val c = Tabby.c
    val h = rememberHaptics()
    val ctx = LocalContext.current
    val s = g.state
    var picking by remember { mutableStateOf(false) }
    var stopping by remember { mutableStateOf<com.tabby.app.sync.Rule?>(null) }
    ModalBottomSheet(onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.bg) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(g.name, style = MaterialTheme.typography.headlineSmall, color = c.ink)
            Spacer(Modifier.height(6.dp))
            Row(Ico.Person, "Rename group", g.name) { onDismiss(); onRename() }
            Row(Ico.Cash, "Currency", Money.currency.let { "${it.symbol.trim()} ${it.label}" }) { picking = true }
            Text("Repeats every month", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelMedium, color = c.ink2)
            if (s.recurring.isEmpty()) Text("Nothing yet. Turn on \"Repeat monthly\" when you add rent, Wi-Fi or a subscription.",
                style = MaterialTheme.typography.bodySmall, color = c.ink2)
            s.recurring.forEach { r -> Row(Ico.Repeat, r.title, "${Money.format(r.amount, true)} on day ${r.day} · tap to stop") { stopping = r } }
            Text("Export", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelMedium, color = c.ink2)
            Row(Ico.Share, "Spreadsheet (CSV)", "Every expense and who owes what") { h.tick(); ExportFiles.csv(ctx, s) }
            Row(Ico.Share, "PDF summary", "Balances and expenses, ready to print") { h.tick(); ExportFiles.pdf(ctx, s) }
            Spacer(Modifier.height(8.dp))
            Row(Ico.Leave, "Leave group", "Removes it from this phone only", danger = true) { onDismiss(); onLeave() }
        }
    }
    if (picking) CurrencyDialog(Money.currency, "For everyone in ${g.name}. Only the symbol changes; amounts are not converted. UPI works with rupees only.",
        { picking = false }) { cur: Currency -> h.tick(); picking = false; vm.launch { vm.repo.setGroupCurrency(g.id, cur.name) } }
    stopping?.let { r ->
        androidx.compose.material3.AlertDialog({ stopping = null }, containerColor = c.bg, shape = RoundedCornerShape(28.dp),
            title = { Text("Stop repeating ${r.title}?", color = c.ink) },
            text = { Text("Months already added stay. No new copies are added from now on.", color = c.ink2) },
            confirmButton = { androidx.compose.material3.TextButton({ stopping = null; h.heavy(); vm.launch { vm.repo.stopRecurring(g.id, r.id) } }) { Text("Stop", color = c.owe) } },
            dismissButton = { androidx.compose.material3.TextButton({ stopping = null }) { Text("Keep", color = c.ink2) } })
    }
}

@Composable
private fun Row(icon: ImageVector, title: String, sub: String?, danger: Boolean = false, onClick: () -> Unit) {
    val c = Tabby.c
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).pressable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = if (danger) c.owe else c.ink)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (danger) c.owe else c.ink)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = c.ink2, maxLines = 1)
        }
    }
}
