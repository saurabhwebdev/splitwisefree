package com.tabby.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.CatMark
import com.tabby.app.ui.Ico
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby

private val EMAIL = Regex("""^[^\s@<>"]+@[^\s@<>"]+\.[^\s@<>"]+$""")

@Composable
fun InviteScreen(vm: AppViewModel, nav: NavController, id: String) {
    val c = Tabby.c
    val h = rememberHaptics()
    val ctx = LocalContext.current
    val groups by vm.groups.collectAsStateWithLifecycle()
    val name = groups?.firstOrNull { it.id == id }?.name ?: ""
    var link by remember { mutableStateOf<String?>(null) }
    var mail by remember { mutableStateOf("") }
    LaunchedEffect(id) { link = vm.repo.inviteLink(id) }
    var adding by remember { mutableStateOf(false) }
    val message = "Join \"$name\" on Tabby to split expenses: $link"

    Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
        TopBar("Invite to $name", onBack = { nav.popBackStack() }, close = true)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(c.brandSoft).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(220.dp).clip(RoundedCornerShape(24.dp)).background(androidx.compose.ui.graphics.Color.White).padding(14.dp), contentAlignment = Alignment.Center) {
                    link?.let { Image(remember(it) { qr(it) }, "Invite QR code", Modifier.fillMaxSize()) }
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(androidx.compose.ui.graphics.Color.White), contentAlignment = Alignment.Center) {
                        CatMark(Modifier.size(36.dp))
                    }
                }
                Text("Friends scan this with their camera", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.ink,
                    textAlign = TextAlign.Center, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                Text(link?.substringAfter("://")?.substringBefore("?") ?: "…", Modifier.clip(CircleShape).background(c.bg).padding(horizontal = 14.dp, vertical = 8.dp),
                    fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.ink2, maxLines = 1, overflow = TextOverflow.MiddleEllipsis,
                    fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton("Share link", Modifier.weight(1f), enabled = link != null) { h.confirm(); ctx.shareText(message, "Invite to $name") }
                Box(Modifier.width(110.dp).height(54.dp).clip(CircleShape).border(1.dp, c.field, CircleShape)
                    .pressable(enabled = link != null) { ctx.copy("Tabby invite", link.orEmpty()); h.tick(); ctx.toast("Link copied") }, contentAlignment = Alignment.Center) {
                    Text("Copy", style = MaterialTheme.typography.labelLarge, color = c.ink)
                }
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).pressable { adding = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(com.tabby.app.ui.Ico.PersonAdd, null, tint = c.ink, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Add someone by name", style = MaterialTheme.typography.titleSmall, color = c.ink)
                    Text("For people who won't use Tabby", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Or send the invite by email", style = MaterialTheme.typography.labelMedium, color = c.ink2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Field(mail, { mail = it.take(120) }, placeholder = "friend@example.com", keyboard = KeyboardType.Email, modifier = Modifier.weight(1f))
                    val ok = EMAIL.matches(mail.trim()) && link != null
                    Box(Modifier.height(50.dp).clip(RoundedCornerShape(16.dp)).background(if (ok) c.ink else c.field).pressable(enabled = ok) {
                        h.tick()
                        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_EMAIL, arrayOf(mail.trim()))
                            .putExtra(Intent.EXTRA_SUBJECT, "Join $name on Tabby").putExtra(Intent.EXTRA_TEXT, message)
                        runCatching { ctx.startActivity(i) }.onFailure { ctx.toast("No email app found") }
                    }.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                        Text("Send", color = if (ok) c.bg else c.ink2, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                    }
                }
            }
        }
        Row(Modifier.padding(20.dp, 8.dp, 20.dp, 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(horizontal = 16.dp, vertical = 14.dp)) {
            Icon(Ico.Lock, null, tint = c.ink2, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text("This link holds the group's private key. Anyone who has it can join, so share it only with the group.",
                fontSize = 13.sp, lineHeight = 19.sp, color = c.ink2, fontFamily = MaterialTheme.typography.bodySmall.fontFamily)
        }
    }
    if (adding) EditDialog("Add someone", "", "Their name", { it.isNotBlank() }, null, { adding = false }) { v ->
        h.confirm(); vm.launch { vm.repo.addPerson(id, v) }; ctx.toast("$v is in $name")
    }
}
