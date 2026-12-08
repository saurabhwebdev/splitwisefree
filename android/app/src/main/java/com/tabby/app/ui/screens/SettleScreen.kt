package com.tabby.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Ledger
import com.tabby.app.core.Money
import com.tabby.app.core.Upi
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.Card
import com.tabby.app.ui.Pill
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby

/** Free UPI settle-up: open any UPI app with the amount filled in, or show a QR. People confirm; no gateway. */
@Composable
fun SettleScreen(vm: AppViewModel, nav: NavController, group: String, friend: String) {
    val c = Tabby.c
    val h = rememberHaptics()
    val ctx = LocalContext.current
    val groups by vm.groups.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val g = groups?.firstOrNull { it.id == group } ?: return
    val s = g.state
    val me = profile.id
    val other = s.members.firstOrNull { it.id == friend } ?: return
    val pair = Ledger.between(me, s.expenses.map { Ledger.Expense(it.paidBy, it.shares) },
        s.payments.filter { it.confirmed }.map { Ledger.Payment(it.from, it.to, it.amount) })[friend] ?: 0L
    val iPay = pair < 0
    var amountText by rememberSaveable(pair) { mutableStateOf(Money.format(kotlin.math.abs(pair)).removePrefix("₹").replace(",", "")) }
    var utr by rememberSaveable { mutableStateOf("") }
    var hint by remember { mutableStateOf<String?>(null) }
    val amount = Money.parse(amountText) ?: 0L
    val payee = if (iPay) other.upi else profile.upi.ifBlank { null }
    val payeeName = if (iPay) other.name else profile.name
    val link = payee?.takeIf { Upi.isValidVpa(it) && amount > 0 }?.let { Upi.payLink(it, payeeName, amount, "Tabby · ${g.name}") }

    val upiApp = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        hint = when (val res = Upi.parseResult(r.data?.getStringExtra("response"))) {
            is Upi.Result.Success -> { if (res.txnId.isNotBlank()) utr = res.txnId; h.confirm(); "Your UPI app says it went through. Tap Mark as paid." }
            Upi.Result.Failed -> { h.reject(); "Your UPI app says it failed. Nothing was recorded." }
            Upi.Result.Unknown -> "Back from UPI. If the money left your account, tap Mark as paid."
        }
    }

    fun done(msg: String) { h.confirm(); ctx.toast(msg); nav.popBackStack() }

    Column(Modifier.fillMaxSize()) {
        TopBar("Settle up", g.name, onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(if (iPay) profile.name else other.name, if (iPay) me else other.id, size = 56.dp, radius = 20.dp)
                Icon(Icons.Rounded.ArrowForward, null, tint = c.ink2, modifier = Modifier.padding(horizontal = 14.dp))
                Avatar(if (iPay) other.name else profile.name, if (iPay) other.id else me, size = 56.dp, radius = 20.dp)
            }
            Text(when { pair == 0L -> "You and ${other.name} are square"; iPay -> "You pay ${other.name}"; else -> "${other.name} pays you" },
                style = MaterialTheme.typography.headlineSmall, color = c.ink, textAlign = TextAlign.Center)
            Field(amountText, { v -> if (v.isEmpty() || Money.parse(v) != null) amountText = v }, keyboard = KeyboardType.Decimal, modifier = Modifier.width(200.dp))

            if (hint != null) Card(Modifier.fillMaxWidth(), bg = c.brandSoft) { Text(hint!!, Modifier.padding(14.dp), color = c.ink, style = MaterialTheme.typography.bodyMedium) }

            if (link != null) {
                Card(Modifier.fillMaxWidth(), bg = c.card) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(remember(link) { qr(link) }, "UPI QR code", Modifier.size(200.dp).clip(RoundedCornerShape(16.dp)))
                        Spacer(Modifier.height(10.dp))
                        Pill(payee!!, c.bg, c.ink)
                        Spacer(Modifier.height(6.dp))
                        Text(if (iPay) "Scan with any UPI app, or tap the button below" else "Ask ${other.name} to scan this with any UPI app",
                            style = MaterialTheme.typography.bodySmall, color = c.ink2, textAlign = TextAlign.Center)
                    }
                }
            } else if (pair != 0L) {
                Text(if (iPay) "${other.name} hasn't added a UPI ID yet. Pay them any way you like, then mark it paid."
                    else "Add your UPI ID under You so ${other.name} can pay you in one tap.",
                    style = MaterialTheme.typography.bodyMedium, color = c.ink2, textAlign = TextAlign.Center)
            }
            if (iPay) Field(utr, { utr = it.take(30) }, label = "UPI reference (optional)", placeholder = "12-digit UTR from your UPI app")
            Spacer(Modifier.height(8.dp))
        }
        Column(Modifier.navigationBarsPadding().padding(20.dp, 8.dp, 20.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (iPay && link != null) BigButton("Pay ${Money.format(amount, true)} with UPI") {
                try { upiApp.launch(Intent(Intent.ACTION_VIEW, Uri.parse(link))) } catch (_: ActivityNotFoundException) { h.reject(); ctx.toast("No UPI app found on this phone") }
            }
            if (iPay) BigButton("Mark as paid", primary = link == null, enabled = amount > 0) {
                vm.launch { vm.repo.recordPayment(group, me, friend, amount, utr.ifBlank { null }) }
                done("Sent. ${other.name} will confirm they got it.")
            }
            if (!iPay && pair != 0L) BigButton("${other.name} paid me ${Money.format(amount, true)}", enabled = amount > 0) {
                vm.launch {
                    // I'm the payee, so I can confirm straight away.
                    vm.repo.confirmPayment(group, vm.repo.recordPayment(group, friend, me, amount, null))
                }
                done("Recorded. You're square.")
            }
        }
    }
}
