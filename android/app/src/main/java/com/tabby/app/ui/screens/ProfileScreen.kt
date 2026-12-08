package com.tabby.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.BuildConfig
import com.tabby.app.core.Upi
import com.tabby.app.data.GoogleAuth
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.Card
import com.tabby.app.ui.ChoiceChip
import com.tabby.app.ui.Routes
import com.tabby.app.ui.SectionLabel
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
    var name by rememberSaveable(p.name) { mutableStateOf(p.name) }
    var upi by rememberSaveable(p.upi) { mutableStateOf(p.upi) }
    val badUpi = upi.isNotBlank() && !Upi.isValidVpa(upi.trim())
    val dirty = name.trim() != p.name || upi.trim() != p.upi

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(p.name.ifBlank { "You" }, p.id, size = 64.dp, radius = 24.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(p.name.ifBlank { "You" }, style = MaterialTheme.typography.headlineMedium, color = c.ink)
                    Text(p.googleEmail.ifBlank { "Private to this phone" }, style = MaterialTheme.typography.bodySmall, color = c.ink2)
                }
            }
        }
        item { Field(name, { name = it.take(40) }, label = "Your name") }
        item {
            Field(upi, { upi = it.take(80) }, label = "Your UPI ID, so friends can pay you in one tap", placeholder = "name@okbank",
                error = if (badUpi) "That doesn't look like a UPI ID (like name@okicici)" else null)
        }
        if (dirty) item {
            BigButton("Save", enabled = name.isNotBlank() && !badUpi) {
                h.confirm(); vm.repo.prefs.update { it.copy(name = name, upi = upi) }; vm.launch { vm.repo.profileChanged() }; ctx.toast("Saved")
            }
        }
        item { SectionLabel("Account", Modifier.padding(top = 6.dp)) }
        item {
            Card(Modifier.fillMaxWidth().pressable(enabled = GoogleAuth.available) {
                scope.launch {
                    if (p.googleEmail.isNotBlank()) { GoogleAuth.signOut(ctx); vm.repo.prefs.update { it.copy(googleEmail = "") }; h.tick(); return@launch }
                    runCatching { GoogleAuth.signIn(ctx) }.onSuccess { a ->
                        h.confirm()
                        vm.repo.prefs.update { it.copy(googleEmail = a.email, name = it.name.ifBlank { a.name.orEmpty() }, email = it.email.ifBlank { a.email }) }
                        vm.repo.profileChanged()
                    }.onFailure { h.reject(); ctx.toast("Google sign-in didn't finish") }
                }
            }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AccountCircle, null, tint = c.ink, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (p.googleEmail.isBlank()) "Sign in with Google" else "Sign out of Google", style = MaterialTheme.typography.titleMedium, color = c.ink)
                        Text(when {
                            !GoogleAuth.available -> "Not set up in this build"
                            p.googleEmail.isBlank() -> "Optional. Fills in your name and email"
                            else -> p.googleEmail
                        }, style = MaterialTheme.typography.bodySmall, color = c.ink2)
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth().pressable { nav.navigate(Routes.NOTIFY) }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Notifications, null, tint = c.ink, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Notifications", style = MaterialTheme.typography.titleMedium, color = c.ink)
                        Text(if (p.notifyEmail && p.email.isNotBlank()) "Email to ${p.email}" else "Off", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.ink2)
                }
            }
        }
        item { SectionLabel("Look and feel", Modifier.padding(top = 6.dp)) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("system" to "Auto", "light" to "Light", "dark" to "Dark").forEach { (k, l) ->
                    ChoiceChip(l, p.theme == k) { vm.repo.prefs.update { it.copy(theme = k) } }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Vibration", style = MaterialTheme.typography.bodyLarge, color = c.ink)
                    Text("Little taps when you save, swipe or settle", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                }
                Toggle(p.haptics, "Vibration") { v -> vm.repo.prefs.update { it.copy(haptics = v) } }
            }
        }
        item {
            Text("Tabby ${BuildConfig.VERSION_NAME} · Your data lives on your phone. Sync is end-to-end encrypted.",
                Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = c.ink2)
        }
    }
}
