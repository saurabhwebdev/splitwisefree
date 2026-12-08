package com.tabby.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.tabby.app.ui.TabbyRoot

import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** An invite link opened from outside (QR scan in the camera app, a chat message…). */
    private var pendingLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingLink = intent?.linkOrNull()
        if (BuildConfig.DEBUG && intent?.getBooleanExtra("seed", false) == true) {
            val repo = (application as TabbyApp).repo
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { repo.seedDemo() }
        }
        setContent { TabbyRoot(pendingLink) { pendingLink = null } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingLink = intent.linkOrNull()
    }

    private fun Intent.linkOrNull() = data?.toString()?.takeIf { com.tabby.app.sync.Invite.parse(it) != null }
}
