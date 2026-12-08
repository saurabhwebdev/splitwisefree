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
