package com.tabby.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.BuildConfig
import com.tabby.app.core.Money
import com.tabby.app.core.Upi
import com.tabby.app.data.GoogleAuth
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.Ico
import com.tabby.app.ui.Routes
import com.tabby.app.ui.Toggle
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(vm: AppViewModel, nav: NavController) {
    val c = Tabby.c
    val h = rememberHaptics()
    val ctx = LocalContext.current
    val saveBackup = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.launch {
            val text = vm.repo.backup()
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess }
            ctx.toast(if (ok) "Backup saved. Keep it private: it can open your groups." else "Couldn't save the backup")
        }
    }
    val openBackup = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.launch {
            val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }.getOrNull() }
            ctx.toast(when (val r = if (text == null) com.tabby.app.data.Repo.Restored.NotABackup else vm.repo.restore(text)) {
                is com.tabby.app.data.Repo.Restored.Ok -> "Restored ${r.groups} ${if (r.groups == 1) "group" else "groups"}"
                com.tabby.app.data.Repo.Restored.NotABackup -> "That file isn't a Tabby backup"
                com.tabby.app.data.Repo.Restored.SomeoneElse -> "That backup belongs to someone else. Delete this phone's data first to use it."
            })
        }
    }
    val scope = rememberCoroutineScope()
    val p by vm.profile.collectAsStateWithLifecycle()
    val groups by vm.groups.collectAsStateWithLifecycle()
    var editName by remember { mutableStateOf(false) }
    var editUpi by remember { mutableStateOf(false) }
    var pickCurrency by remember { mutableStateOf(false) }
    var wiping by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.clip(RoundedCornerShape(22.dp)).pressable { editName = true }, verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.name.ifBlank { "You" }, p.id, size = 64.dp, radius = 22.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(p.name.ifBlank { "Add your name" }, style = MaterialTheme.typography.headlineMedium, color = c.ink)
                Text(if (p.googleEmail.isBlank()) "No account needed · this phone" else p.googleEmail, fontSize = 14.sp, color = c.ink2,
                    fontFamily = MaterialTheme.typography.bodyMedium.fontFamily)
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.brandSoft).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Your UPI ID, so friends can pay you", fontSize = 13.sp, color = c.ink2, fontFamily = MaterialTheme.typography.bodyMedium.fontFamily)
                Text(p.upi.ifBlank { "Not added yet" }, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (p.upi.isBlank()) c.ink2 else c.ink,
                    fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
            }
            Box(Modifier.height(40.dp).clip(CircleShape).background(c.bg).pressable { editUpi = true }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text(if (p.upi.isBlank()) "Add" else "Edit", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.ink, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
            }
        }
        Group {
            Item("Notifications", if (p.notifyEmail && p.email.isNotBlank()) "Email" else "Off") { nav.navigate(Routes.NOTIFY) }
            Item("Appearance", when (p.theme) { "light" -> "Light"; "dark" -> "Dark"; else -> "System" }) {
                h.tick(); vm.repo.prefs.update { it.copy(theme = when (it.theme) { "system" -> "light"; "light" -> "dark"; else -> "system" }) }
            }
            Item("Vibration", null, chevron = false, trailing = { Toggle(p.haptics, "Vibration") { v -> vm.repo.prefs.update { it.copy(haptics = v) } } })
            Item("App lock", null, chevron = false, trailing = {
                Toggle(p.appLock, "App lock") { v ->
                    val act = ctx as? androidx.fragment.app.FragmentActivity
                    when {
                        !v -> vm.repo.prefs.update { it.copy(appLock = false) }
                        act == null || !com.tabby.app.ui.DeviceLock.ready(ctx) -> { h.reject(); ctx.toast("Set up a screen lock on your phone first") }
                        else -> com.tabby.app.ui.DeviceLock.ask(act, "Turn on app lock", onOk = { h.confirm(); vm.repo.prefs.update { it.copy(appLock = true) } })
                    }
                }
            })
            Item("Currency", Money.currency.let { "${it.symbol.trim()} ${it.name}" }) { pickCurrency = true }
            Item(if (p.googleEmail.isBlank()) "Sign in with Google" else "Sign out of Google",
                if (!GoogleAuth.available) "Not set up" else if (p.googleEmail.isBlank()) "Optional" else null, last = true, enabled = GoogleAuth.available) {
                scope.launch {
                    if (p.googleEmail.isNotBlank()) { GoogleAuth.signOut(ctx); vm.repo.prefs.update { it.copy(googleEmail = "") }; h.tick(); return@launch }
                    runCatching { GoogleAuth.signIn(ctx) }.onSuccess { a ->
                        h.confirm()
                        vm.repo.prefs.update { it.copy(googleEmail = a.email, name = it.name.ifBlank { a.name.orEmpty() }, email = it.email.ifBlank { a.email }) }
                        vm.repo.profileChanged()
                    }.onFailure { h.reject(); ctx.toast("Google sign-in didn't finish") }
                }
            }
        }
        Group {
            Item("Back up to a file", "Drive, Downloads, anywhere") { saveBackup.launch("Tabby backup ${java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())}.json") }
            Item("Restore from a backup", null) { openBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) }
            Item("Export to CSV", null) {
                val rows = groups.orEmpty().flatMap { g ->
                    g.state.expenses.map { e ->
                        listOf(g.name, dayLabel(e.at), e.title, Money.plain(e.amount), g.state.memberName(e.paidBy),
                            Money.plain(e.shares[p.id] ?: 0L))
                            .joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" }
                    }
                }
                if (rows.isEmpty()) ctx.toast("Nothing to export yet")
                else ctx.shareText((listOf("Group,Date,What,Amount (${p.currency}),Paid by,My share") + rows).joinToString("\n"), "Export Tabby")
            }
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                var auto by remember { mutableStateOf(com.tabby.app.data.Updater.automatic(ctx)) }
                androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { auto = com.tabby.app.data.Updater.automatic(ctx) }
                Item("Update by itself", if (auto) "On" else "Off") { com.tabby.app.data.Updater.openSwitch(ctx) }
            }
            Item("Check for updates", BuildConfig.VERSION_NAME) {
                scope.launch {
                    runCatching { com.tabby.app.data.Updater.check(ctx.applicationContext, force = true) }
                        .onSuccess { r -> if (r == null) ctx.toast("You're on the latest Tabby") else nav.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true } } }
                        .onFailure { ctx.toast("Couldn't check. Try again when you're online.") }
                }
            }
            Item("About Tabby", "Free, no ads", last = true) { ctx.toast("Tabby ${BuildConfig.VERSION_NAME}. Your data lives on your phone. Sync is end-to-end encrypted.") }
        }
        Text("Delete all data on this phone", Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).pressable { wiping = true }.padding(vertical = 14.dp),
            color = c.owe, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
    }

    if (wiping) AlertDialog({ wiping = false }, containerColor = c.bg, shape = RoundedCornerShape(28.dp),
        title = { Text("Delete everything?", style = MaterialTheme.typography.headlineSmall, color = c.ink) },
        text = { Text("This removes all your groups, expenses and settings from this phone. It can't be undone. Others in your groups keep their copies, and you can rejoin with an invite link.", color = c.ink2) },
        confirmButton = { TextButton({
            wiping = false; h.heavy()
            vm.launch { vm.repo.wipeThisPhone(); nav.navigate(Routes.ONBOARD) { popUpTo(0) { inclusive = true } } }
        }) { Text("Delete", color = c.owe) } },
        dismissButton = { TextButton({ wiping = false }) { Text("Cancel", color = c.ink2) } })

    if (pickCurrency) AlertDialog({ pickCurrency = false }, containerColor = c.bg, shape = RoundedCornerShape(28.dp),
        title = { Text("Currency", style = MaterialTheme.typography.headlineSmall, color = c.ink) },
        text = {
            Column {
                Text("Changes the symbol only. Amounts are not converted, and UPI works with rupees only.", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                Spacer(Modifier.height(8.dp))
                com.tabby.app.core.Currency.entries.forEach { cur ->
                    val on = cur == Money.currency
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (on) c.card else c.bg)
                        .pressable { h.tick(); vm.repo.prefs.update { it.copy(currency = cur.name) }; pickCurrency = false }
                        .padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(cur.symbol.trim(), Modifier.width(44.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.ink, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                        Text(cur.label, Modifier.weight(1f), fontSize = 15.sp, color = c.ink, fontFamily = MaterialTheme.typography.bodyMedium.fontFamily)
                        if (on) Icon(Ico.Check, "Selected", tint = c.ink, modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton({ pickCurrency = false }) { Text("Close", color = c.ink2) } })
    if (editName) EditDialog("Your name", p.name, "Your name", { it.isNotBlank() }, null, { editName = false }) { v ->
        vm.repo.prefs.update { it.copy(name = v) }; vm.launch { vm.repo.profileChanged() }; h.confirm()
    }
    if (editUpi) EditDialog("Your UPI ID", p.upi, "name@okbank", { it.isBlank() || Upi.isValidVpa(it.trim()) }, "That doesn't look like a UPI ID (like name@okicici)", { editUpi = false }) { v ->
        vm.repo.prefs.update { it.copy(upi = v.trim()) }; vm.launch { vm.repo.profileChanged() }; h.confirm()
    }
}

@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Tabby.c.card).padding(horizontal = 16.dp, vertical = 2.dp), content = content)
}

@Composable
private fun Item(title: String, value: String?, last: Boolean = false, chevron: Boolean = true, enabled: Boolean = true,
                 trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    val c = Tabby.c
    Column {
        Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.pressable(enabled = enabled, onClick = onClick) else Modifier)
            .heightIn(min = 52.dp).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = if (enabled) c.ink else c.ink2,
                fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
            if (value != null) Text(value, fontSize = 14.sp, color = c.ink2, fontFamily = MaterialTheme.typography.bodyMedium.fontFamily)
            trailing?.invoke()
            if (chevron && onClick != null) { Spacer(Modifier.width(10.dp)); Icon(Ico.Chevron, null, tint = c.ink2, modifier = Modifier.size(18.dp)) }
        }
        if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
    }
}

@Composable
fun EditDialog(title: String, initial: String, placeholder: String, valid: (String) -> Boolean, errorText: String?, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val c = Tabby.c
    var v by remember { mutableStateOf(initial) }
    val ok = valid(v)
    AlertDialog(onDismiss, containerColor = c.bg, shape = RoundedCornerShape(28.dp),
        title = { Text(title, style = MaterialTheme.typography.headlineSmall, color = c.ink) },
        text = { Field(v, { v = it.take(80) }, placeholder = placeholder, error = if (!ok && v.isNotBlank()) errorText else null) },
        confirmButton = { TextButton({ onSave(v.trim()); onDismiss() }, enabled = ok) { Text("Save", color = if (ok) c.brandText else c.ink2) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = c.ink2) } })
}
