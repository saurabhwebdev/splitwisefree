package com.tabby.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.sync.Invite
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.CatMark
import com.tabby.app.ui.Routes
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby

@Composable
fun JoinScreen(vm: AppViewModel, nav: NavController, link: String) {
    val c = Tabby.c
    val h = rememberHaptics()
    val ctx = LocalContext.current
    val profile by vm.profile.collectAsStateWithLifecycle()
    val groups by vm.groups.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf(link) }
    var name by rememberSaveable { mutableStateOf(profile.name) }
    val invite = Invite.parse(text.trim())
    val already = invite != null && groups.orEmpty().any { it.id == invite.groupId }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar("Join a group", onBack = { if (!nav.popBackStack()) nav.navigate(Routes.HOME) })
        Column(Modifier.weight(1f).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            CatMark(Modifier.size(72.dp))
            Text(if (invite != null) "You're invited to ${invite.name}" else "Paste an invite link",
                style = MaterialTheme.typography.headlineSmall, color = c.ink, textAlign = TextAlign.Center)
            if (invite == null) {
                Text("Ask a friend to share their group link, or scan their QR with your camera.",
                    style = MaterialTheme.typography.bodyMedium, color = c.ink2, textAlign = TextAlign.Center)
                Field(text, { text = it }, placeholder = "tabby://join/…", error = if (text.isNotBlank()) "That doesn't look like a Tabby invite" else null)
                BigButton("Paste from clipboard", primary = false) {
                    val clip = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                    text = clip?.getItemAt(0)?.coerceToText(ctx)?.toString()?.let { Regex("""tabby://join/\S+""").find(it)?.value ?: it }.orEmpty()
                    if (Invite.parse(text) == null) h.reject() else h.tick()
                }
            } else if (profile.name.isBlank()) {
                Field(name, { name = it.take(40) }, label = "Your name, so the group knows who you are", placeholder = "Your name", modifier = Modifier.fillMaxWidth())
            }
        }
        if (invite != null) Column(Modifier.navigationBarsPadding().padding(20.dp, 8.dp, 20.dp, 16.dp)) {
            BigButton(if (already) "Open ${invite.name}" else "Join ${invite.name}", enabled = already || name.isNotBlank()) {
                h.confirm()
                vm.launch {
                    if (!already) {
                        if (profile.name.isBlank() || !profile.onboarded) vm.repo.prefs.update { it.copy(name = name, onboarded = true) }
                        vm.repo.join(invite)
                    }
                    nav.navigate(Routes.HOME) { popUpTo(0) { inclusive = true } }
                    nav.navigate(Routes.group(invite.groupId))
                    vm.refresh()
                }
            }
        }
    }
}
