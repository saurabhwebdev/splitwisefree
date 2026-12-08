package com.tabby.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tabby.app.core.Money
import com.tabby.app.core.Upi
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.CatMark
import com.tabby.app.ui.theme.Tabby

@Composable
fun OnboardingScreen(vm: AppViewModel, onDone: () -> Unit, onJoin: () -> Unit) {
    val c = Tabby.c
    val p by vm.profile.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf(p.name) }
    var upi by rememberSaveable { mutableStateOf(p.upi) }
    val badUpi = upi.isNotBlank() && !Upi.isValidVpa(upi.trim())
    BackHandler(step == 1) { step = 0 }

    Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 24.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Art(step)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(2) { i ->
                    val w by animateDpAsState(if (i == step) 22.dp else 6.dp, label = "dot")
                    Box(Modifier.width(w).height(6.dp).clip(RoundedCornerShape(3.dp)).background(if (i == step) c.ink else c.mute))
                }
            }
            AnimatedContent(step, transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(120))
            }, label = "onboard") { s ->
                Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (s == 0) "Split anything with anyone." else "Get paid back in one tap.", style = MaterialTheme.typography.displaySmall, color = c.ink)
                        Text(if (s == 0) "No sign-up. Your data stays on your phone and syncs privately with the people in your groups."
                            else "Add your UPI ID and friends can settle up with any UPI app. Free, straight to your bank. You can skip this.",
                            style = MaterialTheme.typography.bodyLarge, color = c.ink2)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (s == 0) "What should friends call you?" else "Your UPI ID (optional)", style = MaterialTheme.typography.labelMedium, color = c.ink2)
                        if (s == 0) Field(name, { name = it.take(40) }, placeholder = "Your name", filled = true, big = true)
                        else Field(upi, { upi = it.take(80) }, placeholder = "name@okbank", filled = true, big = true,
                            error = if (badUpi) "That doesn't look like a UPI ID (like name@okicici)" else null)
                    }
                }
            }
        }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step == 0) {
                BigButton("Get started", enabled = name.isNotBlank()) { step = 1 }
                BigButton("I have an invite", primary = false, onClick = onJoin)
            } else {
                BigButton(if (upi.isBlank()) "Skip for now" else "Done", enabled = !badUpi) {
                    vm.repo.prefs.update { it.copy(name = name, upi = upi, onboarded = true) }
                    onDone()
                }
                BigButton("Back", primary = false) { step = 0 }
            }
        }
    }
}

@Composable
private fun Art(step: Int) {
    val c = Tabby.c
    val t = rememberInfiniteTransition(label = "bob")
    val y by t.animateFloat(0f, -10f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "y")
    val y2 by t.animateFloat(0f, 6f, infiniteRepeatable(tween(1900), RepeatMode.Reverse), label = "y2")
    Box(Modifier.fillMaxWidth().height(290.dp).clip(RoundedCornerShape(32.dp)).background(c.brandSoft)) {
        Bubble(if (step == 0) "Dinner · ${Money.format(180000, true)}" else "Pay ${Money.format(60000, true)} with UPI", c.bg, c.ink, Modifier.offset(24.dp, 36.dp).graphicsLayer { translationY = y2 })
        Bubble(if (step == 0) "Rohan gets ${Money.format(60000, true)}" else "Paid. Nice.", c.bg, c.owed, Modifier.align(Alignment.TopEnd).offset((-22).dp, 96.dp).graphicsLayer { translationY = -y2 })
        Bubble("All square", c.ink, c.bg, Modifier.align(Alignment.BottomStart).offset(34.dp, (-44).dp).graphicsLayer { translationY = y2 / 2 })
        CatMark(Modifier.align(Alignment.Center).offset(y = 20.dp).size(110.dp).graphicsLayer { translationY = y }, face = c.brand, stripes = Color(0xFFFFF8F3), tile = null)
    }
}

@Composable
private fun Bubble(text: String, bg: Color, fg: Color, modifier: Modifier) {
    Text(text, modifier.clip(RoundedCornerShape(16.dp)).background(bg).padding(horizontal = 14.dp, vertical = 10.dp), color = fg, fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
}
