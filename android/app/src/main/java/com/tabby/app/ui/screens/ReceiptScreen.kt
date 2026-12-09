package com.tabby.app.ui.screens

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.BillSplit
import com.tabby.app.core.Money
import com.tabby.app.core.Receipt
import com.tabby.app.data.Ocr
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.Ico
import com.tabby.app.ui.Routes
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby
import kotlinx.coroutines.launch
import java.io.File

private data class BillLine(val name: String, val amount: String, val who: Set<String> = emptySet())

private fun signed(paise: Long) = if (paise < 0) "-" + Money.plain(-paise) else Money.plain(paise)
private fun parseSigned(s: String): Long? = s.trim().let { t -> if (t.startsWith("-")) Money.parse(t.drop(1))?.let { -it } else Money.parse(t) }

/** Snap a bill, let the phone read it, then tap who had what. Saves one expense with everyone's exact share. */
@Composable
fun ReceiptScreen(vm: AppViewModel, nav: NavController, group: String) {
    val c = Tabby.c
    val h = rememberHaptics()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val groups by vm.groups.collectAsStateWithLifecycle()
    val me = vm.profile.collectAsStateWithLifecycle().value.id
    val g = groups.orEmpty().firstOrNull { it.id == group } ?: return
    GroupCurrency(g.state.currency)
    val members = g.state.members

    var phase by rememberSaveable { mutableStateOf("pick") }
    var problem by remember { mutableStateOf<String?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var paidBy by rememberSaveable { mutableStateOf(me) }
    var totalText by rememberSaveable { mutableStateOf("") }
    val items = remember { mutableStateListOf<BillLine>() }
    val extras = remember { mutableStateListOf<BillLine>() }

    fun fill(rows: List<String>) {
        val r = Receipt.parse(rows)
        items.clear(); items.addAll(r.items.map { BillLine(it.name, signed(it.amount)) })
        extras.clear(); extras.addAll(r.extras.map { BillLine(it.name, signed(it.amount)) })
        totalText = if (r.total > 0) signed(r.total) else ""
        title = rows.firstOrNull { row -> row.count { it.isLetter() } >= 3 && row.none { it.isDigit() } }?.trim()?.take(40).orEmpty()
            .let { t -> if (t == t.uppercase()) t.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } } else t }
        if (items.isEmpty()) problem = "Couldn't find any prices in that photo. Try again in better light, or add the items yourself."
        phase = "review"
    }
    fun read(uri: Uri) {
        phase = "reading"; problem = null
        scope.launch {
            runCatching { Ocr.rows(ctx, uri) }
                .onSuccess { h.confirm(); fill(it) }
                .onFailure { android.util.Log.w("TabbyOcr", "read failed", it); h.reject(); phase = "pick"; problem = "Couldn't read that photo. If this is the first time, your phone may still be fetching the text reader, so try again in a minute." }
        }
    }

    val photo = remember { File(ctx.cacheDir, "receipts").apply { mkdirs() }.let { File(it, "bill.jpg") } }
    val photoUri = remember { FileProvider.getUriForFile(ctx, ctx.packageName + ".files", photo) }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) read(photoUri) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) take.launch(photoUri) else problem = "Allow the camera to snap the bill, or pick a photo instead."
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) read(uri) }

    Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
        TopBar("Split a bill", g.name, onBack = { nav.popBackStack() })
        when (phase) {
            "pick" -> Column(Modifier.weight(1f).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(32.dp)).background(c.brandSoft), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)).background(c.brand), contentAlignment = Alignment.Center) {
                            Icon(Ico.Food, null, tint = c.onBrand, modifier = Modifier.size(34.dp))
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("Snap the bill", style = MaterialTheme.typography.titleLarge, color = c.ink)
                    }
                }
                Text("Tabby reads the bill on your phone. Tap who had what, or leave it and friends claim their own dishes on their phones. Tax and service charge follow what each person ordered.",
                    style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.owe) }
                Spacer(Modifier.weight(1f))
                BigButton("Take a photo") { if (cameraAllowed(ctx)) take.launch(photoUri) else camera.launch(Manifest.permission.CAMERA) }
                BigButton("Choose from gallery", primary = false) { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                Text("Type the items yourself", Modifier.align(Alignment.CenterHorizontally).clip(CircleShape).pressable { phase = "review"; problem = null }
                    .padding(horizontal = 14.dp, vertical = 8.dp), color = c.ink2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
            }
            "reading" -> Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = c.brand)
                Spacer(Modifier.height(16.dp))
                Text("Reading the bill…", style = MaterialTheme.typography.bodyLarge, color = c.ink2)
            }
            else -> Review(
                members = members, me = me, items = items, extras = extras, title = title, onTitle = { title = it.take(40) },
                paidBy = paidBy, onPaidBy = { paidBy = it; h.tick() }, totalText = totalText, onTotal = { totalText = it }, problem = problem,
                modifier = Modifier.weight(1f),
            ) { total, lines ->
                h.confirm()
                val billItems = lines.map { com.tabby.app.sync.BillItem(it.name.ifBlank { "Item" }, parseSigned(it.amount)!!) }
                val claims = lines.withIndex().filter { it.value.who.isNotEmpty() }.associate { it.index to it.value.who.toList() }
                vm.launch { vm.repo.addBill(group, title.ifBlank { "Bill" }, paidBy, billItems, total, claims) }
                if (!nav.popBackStack(Routes.ADD, inclusive = true)) nav.popBackStack()
            }
        }
    }
}

@Composable
private fun Review(
    members: List<com.tabby.app.sync.Member>, me: String, items: MutableList<BillLine>, extras: MutableList<BillLine>,
    title: String, onTitle: (String) -> Unit, paidBy: String, onPaidBy: (String) -> Unit,
    totalText: String, onTotal: (String) -> Unit, problem: String?, modifier: Modifier, onSave: (Long, List<BillLine>) -> Unit,
) {
    val c = Tabby.c
    val h = rememberHaptics()
    fun name(id: String) = if (id == me) "You" else members.firstOrNull { it.id == id }?.name?.substringBefore(' ') ?: "Someone"
    val live = items.filter { (parseSigned(it.amount) ?: 0L) != 0L }
    val lineSum = live.sumOf { parseSigned(it.amount) ?: 0L } + extras.sumOf { parseSigned(it.amount) ?: 0L }
    val total = parseSigned(totalText) ?: lineSum
    val gap = total - lineSum
    val shares = if (live.isEmpty() || total <= 0 || live.any { (parseSigned(it.amount) ?: 0L) < 0 }) null
        else BillSplit.shares(live.map { parseSigned(it.amount)!! }, live.map { it.who.ifEmpty { setOf(paidBy) } }, total)

    Column(modifier) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                problem?.let { Text(it, Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.bodyMedium, color = c.owe) }
                Field(title, onTitle, label = "What was it?", placeholder = "Dinner at…")
            }
            item {
                Text("Paid by", style = MaterialTheme.typography.labelMedium, color = c.ink2)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    members.forEach { m -> Pick(name(m.id), m.id == paidBy) { onPaidBy(m.id) } }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Who had what", style = MaterialTheme.typography.titleMedium, color = c.ink)
                        Text("Skip any, friends can claim theirs later", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                    }
                    Text("Everyone shares all", Modifier.clip(CircleShape).background(c.card).pressable {
                        h.tick(); val all = members.map { it.id }.toSet(); for (i in items.indices) items[i] = items[i].copy(who = all)
                    }.padding(horizontal = 12.dp, vertical = 7.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.ink,
                        fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                }
            }
            itemsIndexed(items) { i, line ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Field(line.name, { items[i] = line.copy(name = it.take(40)) }, placeholder = "Item", modifier = Modifier.weight(1f))
                        Field(line.amount, { items[i] = line.copy(amount = it.take(9)) }, placeholder = "0", keyboard = KeyboardType.Decimal, modifier = Modifier.width(96.dp))
                        Icon(Ico.Close, "Remove item", tint = c.ink2, modifier = Modifier.size(28.dp).clip(CircleShape).pressable { items.removeAt(i) }.padding(5.dp))
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        members.forEach { m ->
                            val on = m.id in line.who
                            Pick(name(m.id), on, small = true) { h.tick(); items[i] = line.copy(who = if (on) line.who - m.id else line.who + m.id) }
                        }
                    }
                }
            }
            item { AddLine("Add an item") { items += BillLine("", "") } }
            item { Text("Tax, service and tip", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleMedium, color = c.ink) }
            itemsIndexed(extras) { i, line ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(line.name, { extras[i] = line.copy(name = it.take(40)) }, placeholder = "GST, tip…", modifier = Modifier.weight(1f))
                    Field(line.amount, { extras[i] = line.copy(amount = it.take(9)) }, placeholder = "0", keyboard = KeyboardType.Text, modifier = Modifier.width(96.dp))
                    Icon(Ico.Close, "Remove", tint = c.ink2, modifier = Modifier.size(28.dp).clip(CircleShape).pressable { extras.removeAt(i) }.padding(5.dp))
                }
            }
            item { AddLine("Add tax, tip or discount") { extras += BillLine("", "") } }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bill total", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Field(totalText, onTotal, placeholder = signed(lineSum), keyboard = KeyboardType.Decimal, modifier = Modifier.width(130.dp))
                }
                Spacer(Modifier.height(6.dp))
                Text(if (gap == 0L) "Adds up to the total." else
                    "The lines come to ${Money.format(lineSum)} but the total is ${Money.format(total)}. Fix a line, or the ${Money.format(kotlin.math.abs(gap))} difference is shared like tax.",
                    style = MaterialTheme.typography.bodySmall, color = if (gap == 0L) c.owed else c.owe)
            }
            if (shares != null) item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.brandSoft).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Each person's share", style = MaterialTheme.typography.labelMedium, color = c.ink2)
                    shares.entries.sortedByDescending { it.value }.forEach { (id, v) ->
                        Row { Text(name(id), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = c.ink)
                            Text(Money.format(v), style = MaterialTheme.typography.titleSmall, color = c.ink) }
                    }
                }
            }
        }
        val unassigned = live.count { it.who.isEmpty() }
        Box(Modifier.padding(20.dp, 8.dp, 20.dp, 16.dp)) {
            BigButton(when {
                live.isEmpty() -> "Add the items first"
                unassigned > 0 -> "Save · friends claim $unassigned ${if (unassigned == 1) "dish" else "dishes"}"
                else -> "Save · split ${Money.format(total)}"
            }, enabled = shares != null) { if (shares != null) onSave(total, live) }
        }
    }
}

@Composable
private fun Pick(text: String, on: Boolean, small: Boolean = false, onClick: () -> Unit) {
    val c = Tabby.c
    Text(text, Modifier.clip(CircleShape).then(if (on) Modifier.background(c.ink) else Modifier.border(1.dp, c.field, CircleShape))
        .pressable(onClick = onClick).padding(horizontal = if (small) 11.dp else 14.dp, vertical = if (small) 6.dp else 9.dp),
        color = if (on) c.bg else c.ink, fontSize = if (small) 13.sp else 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
        fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
}

@Composable
private fun AddLine(text: String, onClick: () -> Unit) {
    val c = Tabby.c
    Row(Modifier.clip(CircleShape).pressable(onClick = onClick).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Ico.Plus, null, tint = c.brandText, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = c.brandText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
    }
}
