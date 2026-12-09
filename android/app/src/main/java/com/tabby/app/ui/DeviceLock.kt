package com.tabby.app.ui

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.tabby.app.ui.theme.Tabby

/** The phone's own lock: whatever the person set up (PIN, pattern, password, fingerprint, face). */
object DeviceLock {
    private const val WAYS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    fun ready(ctx: Context) = BiometricManager.from(ctx).canAuthenticate(WAYS) == BiometricManager.BIOMETRIC_SUCCESS

    fun ask(act: FragmentActivity, title: String, onOk: () -> Unit, onFail: () -> Unit = {}) {
        val prompt = BiometricPrompt(act, ContextCompat.getMainExecutor(act), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onOk()
            override fun onAuthenticationError(code: Int, msg: CharSequence) = onFail()
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle("Use your screen lock").setAllowedAuthenticators(WAYS).build())
    }
}

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val c = Tabby.c
    val act = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    BackHandler { act?.moveTaskToBack(true) }
    Column(Modifier.fillMaxSize().background(c.bg).clickable(interactionSource = null, indication = null) {}.systemBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        CatMark(Modifier.size(88.dp))
        Spacer(Modifier.height(24.dp))
        Text("Tabby is locked", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = c.ink, fontFamily = MaterialTheme.typography.headlineSmall.fontFamily)
        Spacer(Modifier.height(8.dp))
        Text("Unlock with your fingerprint, face, PIN or pattern.", fontSize = 15.sp, color = c.ink2, textAlign = TextAlign.Center,
            fontFamily = MaterialTheme.typography.bodyMedium.fontFamily)
        Spacer(Modifier.weight(1f))
        BigButton("Unlock", Modifier.fillMaxWidth(), onClick = onUnlock)
    }
}

/** Asks once per app open whether to turn on app lock, until it is on or the person says don't ask again. */
@Composable
fun LockSuggestion(vm: AppViewModel, p: com.tabby.app.data.Profile) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val act = ctx as? FragmentActivity ?: return
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(!SuggestionSeen.done) }
    if (!open || !LockNudge.show(p.onboarded, p.appLock, p.lockNudgeOff, DeviceLock.ready(ctx))) return
    val c = Tabby.c
    val h = rememberHaptics()
    fun close() { open = false; SuggestionSeen.done = true }
    androidx.compose.material3.AlertDialog({ close() }, containerColor = c.bg, shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        icon = { androidx.compose.material3.Icon(Ico.Lock, null, tint = c.brand, modifier = Modifier.size(28.dp)) },
        title = { Text("Lock Tabby?", style = MaterialTheme.typography.headlineSmall, color = c.ink) },
        text = {
            Column {
                Text("Keep your balances private. Tabby will ask for your fingerprint, face, PIN or pattern when you open it, just like your phone.",
                    style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                Spacer(Modifier.height(20.dp))
                BigButton("Turn on", Modifier.fillMaxWidth()) {
                    close()
                    DeviceLock.ask(act, "Turn on app lock", onOk = { h.confirm(); vm.repo.prefs.update { it.copy(appLock = true) } })
                }
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    androidx.compose.material3.TextButton({ close(); vm.repo.prefs.update { it.copy(lockNudgeOff = true) } }) { Text("Don't ask again", color = c.ink2) }
                    androidx.compose.material3.TextButton({ close() }) { Text("Not now", color = c.ink) }
                }
            }
        },
        confirmButton = {})
}

/** Remembers for this run of the app that the suggestion was already shown. */
private object SuggestionSeen { var done = false }

/** Asks for the camera (for scanning invites) each time the app opens, until it is allowed. */
@Composable
fun AskCamera() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // With push on, ask for notifications right after the camera (Android shows one prompt at a time).
    val notify = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}
    fun askNotify() {
        if (com.tabby.app.data.Push.enabled && android.os.Build.VERSION.SDK_INT >= 33 && !CameraAsked.notify &&
            androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) { CameraAsked.notify = true; notify.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
    }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { askNotify() }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!CameraAsked.done && !com.tabby.app.ui.screens.cameraAllowed(ctx)) { CameraAsked.done = true; ask.launch(android.Manifest.permission.CAMERA) } else askNotify()
    }
}

private object CameraAsked { var done = false; var notify = false }
