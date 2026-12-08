package com.tabby.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.Card
import com.tabby.app.ui.Pill
import com.tabby.app.ui.SectionLabel
import com.tabby.app.ui.Toggle
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby

private val EMAIL = Regex("""^[^\s@<>"]+@[^\s@<>"]+\.[^\s@<>"]+$""")

@Composable
fun NotificationsScreen(vm: AppViewModel, nav: NavController) {
    val c = Tabby.c
    val h = rememberHaptics()
    val ctx = LocalContext.current
    val p by vm.profile.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf(p.email.ifBlank { p.googleEmail }) }
    var on by rememberSaveable { mutableStateOf(p.notifyEmail) }
    var expense by rememberSaveable { mutableStateOf(p.notifyExpense) }
    var settle by rememberSaveable { mutableStateOf(p.notifySettle) }
    var added by rememberSaveable { mutableStateOf(p.notifyAdded) }
    val bad = on && email.isNotBlank() && !EMAIL.matches(email.trim())

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar("Notifications", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SectionLabel("Channels")
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Email", style = MaterialTheme.typography.titleMedium, color = c.ink)
                            Text("From \"Tabby\". Free.", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                        }
                        Toggle(on, "Email notifications") { on = it }
                    }
                    if (on) Field(email, { email = it.take(120) }, placeholder = "you@example.com", keyboard = KeyboardType.Email,
                        error = if (bad) "Check the email address" else null)
                }
            }
            listOf("Push", "WhatsApp", "SMS").forEach { ch ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(ch, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = c.ink2)
                        Pill("Coming soon", c.bg, c.ink2)
                    }
                }
            }
            SectionLabel("Tell me when", Modifier.padding(top = 6.dp))
            Row2("Someone adds an expense with me", expense) { expense = it }
            Row2("Someone pays me or settles up", settle) { settle = it }
            Row2("I'm added to a group", added) { added = it }
            Text("To send an email, the relay sees that message's words (never your group's data). It sends it and keeps nothing.",
                style = MaterialTheme.typography.bodySmall, color = c.ink2)
        }
        Column(Modifier.navigationBarsPadding().padding(20.dp, 8.dp, 20.dp, 16.dp)) {
            BigButton("Save", enabled = !bad) {
                h.confirm()
                vm.repo.prefs.update { it.copy(email = email.trim(), notifyEmail = on, notifyExpense = expense, notifySettle = settle, notifyAdded = added) }
                vm.launch { vm.repo.profileChanged() }
                ctx.toast("Saved"); nav.popBackStack()
            }
        }
    }
}

@Composable
private fun Row2(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = Tabby.c.ink)
        Spacer(Modifier.width(12.dp))
        Toggle(on, label, onChange)
    }
}
