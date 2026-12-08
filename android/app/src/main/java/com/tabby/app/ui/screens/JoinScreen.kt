package com.tabby.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.sync.Invite
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.Ico
import com.tabby.app.ui.Routes
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.pressable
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
    val invite = Invite.find(text)
    val already = invite != null && groups.orEmpty().any { it.id == invite.groupId }

    Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
        TopBar("Join a group", onBack = { if (!nav.popBackStack()) nav.navigate(Routes.HOME) })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (invite == null) Scanner()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (invite == null) "Or paste an invite link" else "Invite link", style = MaterialTheme.typography.labelMedium, color = c.ink2)
                Field(text, { text = it }, placeholder = "Paste the invite message or link",
                    error = if (text.isNotBlank() && invite == null) "That doesn't look like a Tabby invite" else null)
                if (invite == null) Text("Paste from clipboard", Modifier.clip(CircleShape).background(c.card).pressable {
                    val clip = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                    text = clip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                    if (Invite.find(text) == null) h.reject() else h.confirm()
                }.padding(horizontal = 14.dp, vertical = 9.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.ink,
                    fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
            }
            if (invite != null) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.brandSoft).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(c.brand), contentAlignment = Alignment.Center) {
                        Icon(Ico.Trip, null, tint = c.onBrand, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(invite.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.ink, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                        Text(if (already) "You're already in this group" else "You're invited · end-to-end encrypted", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                    }
                }
                if (!already && profile.name.isBlank()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("What should the group call you?", style = MaterialTheme.typography.labelMedium, color = c.ink2)
                    Field(name, { name = it.take(40) }, placeholder = "Your name", filled = true, big = true)
                }
            }
        }
        if (invite != null) Box(Modifier.padding(20.dp, 8.dp, 20.dp, 16.dp)) {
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

/** The design's scanner frame. Scanning happens in the phone's own camera app, which opens Tabby on the invite. */
@Composable
private fun Scanner() {
    val brand = Tabby.c.brand
    Box(Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(32.dp)).background(Color(0xFF2A2826)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(160.dp).offset(y = (-14).dp)) {
            val s = size.width; val w = 4.dp.toPx(); val arm = 34.dp.toPx(); val r = 14.dp.toPx()
            val st = Stroke(w, cap = StrokeCap.Round)
            listOf(Offset(0f, 0f), Offset(s - arm, 0f), Offset(0f, s - arm), Offset(s - arm, s - arm)).forEach { o ->
                clipRect(o.x, o.y, o.x + arm, o.y + arm) {
                    drawRoundRect(brand, Offset(w / 2, w / 2), Size(s - w, s - w), CornerRadius(r), style = st)
                }
            }
            drawLine(brand, Offset(18.dp.toPx(), s / 2), Offset(s - 18.dp.toPx(), s / 2), 3.dp.toPx(), StrokeCap.Round)
        }
        Text("Scan a Tabby QR with your phone's camera app", Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp, start = 20.dp, end = 20.dp),
            color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center, fontFamily = MaterialTheme.typography.bodyMedium.fontFamily)
    }
}
