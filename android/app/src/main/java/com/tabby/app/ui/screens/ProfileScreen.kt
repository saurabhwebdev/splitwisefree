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
    val scope = rememberCoroutineScope()
    val p by vm.profile.collectAsStateWithLifecycle()
    val groups by vm.groups.collectAsStateWithLifecycle()
    var editName by remember { mutableStateOf(false) }
    var editUpi by remember { mutableStateOf(false) }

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
            Item("Currency", "₹ INR", chevron = false)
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
            Item("Export to CSV", null) {
                val rows = groups.orEmpty().flatMap { g ->
                    g.state.expenses.map { e ->
                        listOf(g.name, dayLabel(e.at), e.title, (e.amount / 100.0).toString(), g.state.memberName(e.paidBy),
                            Money.format(e.shares[p.id] ?: 0L).removePrefix("₹").replace(",", ""))
                            .joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" }
                    }
                }
                if (rows.isEmpty()) ctx.toast("Nothing to export yet")
                else ctx.shareText((listOf("Group,Date,What,Amount,Paid by,My share") + rows).joinToString("\n"), "Export Tabby")
            }
            Item("About Tabby", "Free, no ads", last = true) { ctx.toast("Tabby ${BuildConfig.VERSION_NAME}. Your data lives on your phone. Sync is end-to-end encrypted.") }
        }
    }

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
