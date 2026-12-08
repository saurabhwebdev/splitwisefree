package com.tabby.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

    AnimatedContent(step, Modifier.fillMaxSize().imePadding(), transitionSpec = {
        (slideInHorizontally(tween(320)) { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally(tween(260)) { -it / 4 } + fadeOut())
    }, label = "onboard") { s ->
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            if (s == 0) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    val t = rememberInfiniteTransition(label = "bob")
                    val y by t.animateFloat(0f, -10f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "y")
                    CatMark(Modifier.size(96.dp).graphicsLayer { translationY = y })
                    Spacer(Modifier.height(28.dp))
                    Text("Split bills.\nKeep friends.", style = MaterialTheme.typography.displaySmall, color = c.ink)
                    Spacer(Modifier.height(12.dp))
                    Text("Tabby keeps the tab for trips, flats and dinners. Free, no ads, no account needed.",
                        style = MaterialTheme.typography.bodyLarge, color = c.ink2)
                    Spacer(Modifier.height(28.dp))
                    Feature(Icons.Rounded.WifiOff, "Works offline. Your data lives on your phone")
                    Feature(Icons.Rounded.Lock, "Synced with end-to-end encryption")
                    Feature(Icons.Rounded.CurrencyRupee, "Settle up with any UPI app, no fees")
                }
                Column(Modifier.navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton("Get started") { step = 1 }
                    BigButton("I have an invite link", primary = false, onClick = onJoin)
                }
            } else {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Spacer(Modifier.height(24.dp))
                    Text("What should friends call you?", style = MaterialTheme.typography.headlineLarge, color = c.ink)
                    Field(name, { name = it.take(40) }, placeholder = "Your name")
                    Field(upi, { upi = it.take(80) }, label = "UPI ID (optional, so friends can pay you)", placeholder = "name@okbank",
                        error = if (badUpi) "That doesn't look like a UPI ID" else null)
                    Text("You can change these any time under You.", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                }
                Column(Modifier.navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton("Continue", enabled = name.isNotBlank() && !badUpi) {
                        vm.repo.prefs.update { it.copy(name = name, upi = upi, onboarded = true) }
                        onDone()
                    }
                    BigButton("Back", primary = false) { step = 0 }
                }
            }
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, text: String) {
    val c = Tabby.c
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(c.brandSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.brandText, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.ink)
    }
}
