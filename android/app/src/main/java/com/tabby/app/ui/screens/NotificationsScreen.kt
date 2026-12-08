package com.tabby.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Toggle
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.theme.Tabby

private val EMAIL = Regex("""^[^\s@<>"]+@[^\s@<>"]+\.[^\s@<>"]+$""")

/** Changes save as you flip them; the group hears about them once, when you leave this screen. */
@Composable
fun NotificationsScreen(vm: AppViewModel, nav: NavController) {
    val c = Tabby.c
    val p by vm.profile.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf(p.email.ifBlank { p.googleEmail }) }
    val bad = email.isNotBlank() && !EMAIL.matches(email.trim())
    val start = remember { p }
    DisposableEffect(Unit) { onDispose { if (vm.profile.value != start) vm.launch { vm.repo.profileChanged() } } }
    fun set(f: (com.tabby.app.data.Profile) -> com.tabby.app.data.Profile) = vm.repo.prefs.update(f)

    Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
        TopBar("Notifications", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Label("Where to reach you")
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.card).padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column {
                    Line("Email", if (p.notifyEmail) email.ifBlank { "Add your address below" } else "Off") {
                        Toggle(p.notifyEmail, "Email") { v -> set { it.copy(notifyEmail = v) } }
                    }
                    AnimatedVisibility(p.notifyEmail) {
                        Box(Modifier.padding(bottom = 12.dp)) {
                            Field(email, { email = it.take(120); if (EMAIL.matches(it.trim())) set { pr -> pr.copy(email = it.trim()) } },
                                placeholder = "you@example.com", keyboard = KeyboardType.Email, error = if (bad) "Check the email address" else null)
                        }
                    }
                    Divider()
                    Line("Push", "On this phone") { Soon() }; Divider()
                    Line("SMS", "Text messages") { Soon() }; Divider()
                    Line("WhatsApp", "Chat messages") { Soon() }
                }
            }
            Label("Tell me when")
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.card).padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column {
                    Line("Someone adds or changes an expense", null) { Toggle(p.notifyExpense, "Expenses") { v -> set { it.copy(notifyExpense = v) } } }; Divider()
                    Line("Someone settles up with me", null) { Toggle(p.notifySettle, "Settle ups") { v -> set { it.copy(notifySettle = v) } } }; Divider()
                    Line("I am added to a group", null) { Toggle(p.notifyAdded, "Added to a group") { v -> set { it.copy(notifyAdded = v) } } }
                }
            }
        }
        Text("Emails come from \"Tabby\". We only send what you switch on here, and never share your address.",
            Modifier.padding(20.dp, 8.dp, 20.dp, 20.dp), fontSize = 13.sp, lineHeight = 19.sp, color = c.ink2, fontFamily = MaterialTheme.typography.bodySmall.fontFamily)
    }
}

@Composable private fun Label(t: String) = Text(t, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Tabby.c.ink2)
@Composable private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Tabby.c.line))

@Composable
private fun Soon() {
    val c = Tabby.c
    Text("Soon", Modifier.clip(CircleShape).background(c.bg).padding(horizontal = 10.dp, vertical = 5.dp), fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold, color = c.ink2, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
}

@Composable
private fun Line(title: String, sub: String?, trailing: @Composable () -> Unit) {
    val c = Tabby.c
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = if (sub == null) 15.sp else 16.sp, fontWeight = FontWeight.Medium, color = c.ink, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = c.ink2, maxLines = 1)
        }
        trailing()
    }
}
