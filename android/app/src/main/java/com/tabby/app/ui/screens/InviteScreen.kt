package com.tabby.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.Card
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby

@Composable
fun InviteScreen(vm: AppViewModel, nav: NavController, id: String) {
    val c = Tabby.c
    val h = rememberHaptics()
    val ctx = LocalContext.current
    val groups by vm.groups.collectAsStateWithLifecycle()
    val name = groups?.firstOrNull { it.id == id }?.name ?: ""
    var link by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(id) { link = vm.repo.inviteLink(id) }
    val message = "Join \"$name\" on Tabby to split expenses: $link"

    Column(Modifier.fillMaxSize()) {
        TopBar("Invite friends", name, onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Card(Modifier.fillMaxWidth(), bg = c.brandSoft, radius = 28.dp) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    link?.let { Image(remember(it) { qr(it) }, "Invite QR code", Modifier.size(232.dp).clip(RoundedCornerShape(20.dp))) }
                    Spacer(Modifier.height(14.dp))
                    Text("Scan with the phone camera", style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Text("It opens Tabby and joins $name", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, null, tint = c.owed, modifier = Modifier.size(16.dp).padding(end = 4.dp))
                Text("The link holds the group's secret key. Anyone who has it can join, so share it only with the group.",
                    style = MaterialTheme.typography.bodySmall, color = c.ink2, textAlign = TextAlign.Center)
            }
        }
        Column(Modifier.navigationBarsPadding().padding(20.dp, 8.dp, 20.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton("Share invite link", enabled = link != null) { h.confirm(); ctx.shareText(message, "Invite to $name") }
            BigButton("Copy link", primary = false, enabled = link != null) { ctx.copy("Tabby invite", link.orEmpty()); h.tick(); ctx.toast("Link copied") }
        }
    }
}
