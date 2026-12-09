package com.tabby.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Money
import com.tabby.app.core.Upi
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.Ico
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby

private enum class How { Upi, Qr, Cash }

/** Free UPI settle-up: open any UPI app with the amount filled in, or show a QR. People confirm; no gateway. */
@Composable
fun SettleScreen(vm: AppViewModel, nav: NavController, group: String, friend: String) {
    val c = Tabby.c
    val h = rememberHaptics()
    val ctx = LocalContext.current
    val groups by vm.groups.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val g = groups?.firstOrNull { it.id == group } ?: return
    GroupCurrency(g.state.currency)
    val s = g.state
    val me = profile.id
    val other = s.members.firstOrNull { it.id == friend } ?: return
    // The same simplified plan the group page and Home show, so the amounts always match.
    val pair = com.tabby.app.data.friendsOf(me, listOf(g)).firstOrNull { it.id == friend }?.net ?: 0L
    val iPay = pair < 0
    val first = other.name.substringBefore(' ')
    var amountText by rememberSaveable(pair) { mutableStateOf(Money.plain(kotlin.math.abs(pair))) }
    var utr by rememberSaveable { mutableStateOf("") }
    var hint by remember { mutableStateOf<String?>(null) }
    val amount = Money.parse(amountText) ?: 0L
    val payee = if (iPay) other.upi else profile.upi.ifBlank { null }
    val payeeName = if (iPay) other.name else profile.name
    val link = payee?.takeIf { Money.currency.upi && Upi.isValidVpa(it) && amount > 0 }?.let { Upi.payLink(it, payeeName, amount, "Tabby · ${g.name}") }
    var how by rememberSaveable { mutableStateOf(if (link != null && iPay) How.Upi else if (link != null) How.Qr else How.Cash) }
    val shared = s.expenses.count { e -> (e.paidBy == me && friend in e.shares) || (e.paidBy == friend && me in e.shares) }

    val upiApp = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        hint = when (val res = Upi.parseResult(r.data?.getStringExtra("response"))) {
            is Upi.Result.Success -> { if (res.txnId.isNotBlank()) utr = res.txnId; h.confirm(); "Your UPI app says it went through. Tap Mark as paid so $first can confirm." }
            Upi.Result.Failed -> { h.reject(); "Your UPI app says it failed. Nothing was recorded." }
            Upi.Result.Unknown -> "Back from UPI. If the money left your account, tap Mark as paid."
        }
    }
    fun done(msg: String) { h.confirm(); ctx.toast(msg); nav.popBackStack() }
    fun markPaid() { vm.launch { vm.repo.recordPayment(group, me, friend, amount, utr.ifBlank { null }) }; done("Sent. $first will confirm they got it.") }
    fun gotPaid() {
        // I'm the payee, so I can confirm straight away.
        vm.launch { vm.repo.confirmPayment(group, vm.repo.recordPayment(group, friend, me, amount, null)) }
        done("Recorded. You're square.")
    }

    Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
        TopBar("Settle up", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.card).padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(if (iPay) profile.name else other.name, if (iPay) me else other.id, size = 64.dp, radius = 22.dp)
                    DashedArrow(Modifier.padding(horizontal = 16.dp))
                    Avatar(if (iPay) other.name else profile.name, if (iPay) other.id else me, size = 64.dp, radius = 22.dp)
                }
                Text(when { pair == 0L -> "You and $first are square"; iPay -> "You pay $first"; else -> "$first pays you" },
                    style = MaterialTheme.typography.bodyLarge, color = c.ink2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Money.currency.symbol.trim(), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = c.ink, fontFamily = MaterialTheme.typography.displayLarge.fontFamily)
                    BasicTextField(amountText, { v -> if (v.isEmpty() || Money.parse(v) != null) amountText = v.take(9) },
                        Modifier.width(IntrinsicSize.Min).widthIn(min = 40.dp),
                        textStyle = MaterialTheme.typography.displayLarge.copy(color = c.ink, textAlign = TextAlign.Start),
                        singleLine = true, cursorBrush = SolidColor(c.brand), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                Text("Covers ${g.name}" + if (shared > 1) " · 1 payment instead of $shared" else "",
                    Modifier.clip(CircleShape).background(c.bg).padding(horizontal = 12.dp, vertical = 7.dp), fontSize = 13.sp,
                    fontWeight = FontWeight.Medium, color = c.ink2, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
            }
            AnimatedVisibility(hint != null) {
                Text(hint.orEmpty(), Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.brandSoft).padding(14.dp),
                    color = c.ink, style = MaterialTheme.typography.bodyMedium)
            }
            if (pair != 0L) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (iPay) "How did you pay?" else "How is $first paying?", style = MaterialTheme.typography.labelMedium, color = c.ink2)
                if (iPay && Money.currency.upi) Option(Ico.Phone, "UPI app", if (other.upi != null) "BHIM, GPay, PhonePe… to ${other.upi}" else "$first hasn't added a UPI ID yet",
                    how == How.Upi, enabled = link != null, brand = true) { how = How.Upi }
                if (Money.currency.upi) Option(Ico.Qr, if (iPay) "Show $first's UPI QR" else "Show my UPI QR",
                    if (link != null) "Scan from any UPI app" else if (iPay) "Needs $first's UPI ID" else "Add your UPI ID under You first",
                    how == How.Qr, enabled = link != null) { how = How.Qr }
                AnimatedVisibility(how == How.Qr && link != null) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Image(remember(link) { qr(link!!) }, "UPI QR code", Modifier.size(200.dp).clip(RoundedCornerShape(20.dp)).background(c.bg))
                    }
                }
                Option(Ico.Cash, "Cash or other", null, how == How.Cash) { how = How.Cash }
            }
        }
        Column(Modifier.padding(20.dp, 8.dp, 20.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (Money.currency.upi) Text("Free, straight bank to bank. Tabby never touches your money.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall, color = c.ink2)
            when {
                pair == 0L -> BigButton("Done") { nav.popBackStack() }
                iPay && how == How.Upi && link != null -> {
                    BigButton("Pay ${Money.format(amount, true)} with UPI") {
                        try { upiApp.launch(Intent(Intent.ACTION_VIEW, Uri.parse(link))) } catch (_: ActivityNotFoundException) { h.reject(); ctx.toast("No UPI app found on this phone") }
                    }
                    Text("Already paid? Mark as paid", Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).pressable(enabled = amount > 0) { markPaid() }.padding(6.dp),
                        textAlign = TextAlign.Center, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.ink, textDecoration = TextDecoration.Underline,
                        fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                }
                iPay -> BigButton("Mark ${Money.format(amount, true)} as paid", enabled = amount > 0) { markPaid() }
                else -> BigButton("$first paid me ${Money.format(amount, true)}", enabled = amount > 0) { gotPaid() }
            }
        }
    }
}

@Composable
private fun Option(icon: ImageVector, title: String, sub: String?, selected: Boolean, enabled: Boolean = true, brand: Boolean = false, onClick: () -> Unit) {
    val c = Tabby.c
    val h = rememberHaptics()
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .border(if (selected) 2.dp else 1.dp, if (selected) c.ink else c.field, RoundedCornerShape(20.dp))
        .pressable(enabled = enabled) { h.tick(); onClick() }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(if (brand && enabled) c.brandSoft else c.card), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (enabled) (if (brand) c.brandText else c.ink) else c.ink2, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = if (enabled) c.ink else c.ink2,
                fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = c.ink2, maxLines = 1)
        }
        if (selected) Icon(Ico.Check, "Selected", tint = c.ink, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun DashedArrow(modifier: Modifier) {
    val c = Tabby.c
    androidx.compose.foundation.Canvas(modifier.size(38.dp, 24.dp)) {
        val k = size.width / 38f; val y = size.height / 2
        val w = 1.9f * k * 1.2f
        drawLine(c.ink2, androidx.compose.ui.geometry.Offset(3 * k, y), androidx.compose.ui.geometry.Offset(35 * k, y), w,
            androidx.compose.ui.graphics.StrokeCap.Round, androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4 * k, 4 * k)))
        drawLine(c.ink2, androidx.compose.ui.geometry.Offset(28 * k, y - 7 * k), androidx.compose.ui.geometry.Offset(35 * k, y), w, androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(c.ink2, androidx.compose.ui.geometry.Offset(28 * k, y + 7 * k), androidx.compose.ui.geometry.Offset(35 * k, y), w, androidx.compose.ui.graphics.StrokeCap.Round)
    }
}
