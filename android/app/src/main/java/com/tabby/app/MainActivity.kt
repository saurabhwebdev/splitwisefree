package com.tabby.app

import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import com.tabby.app.ui.AppLock
import com.tabby.app.ui.DeviceLock
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.tabby.app.ui.TabbyRoot

import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val lock = AppLock()
    private var locked by mutableStateOf(false)
    private var asking = false
    private val lockOn get() = (application as TabbyApp).repo.prefs.profile.value.appLock

    /** An invite link opened from outside (QR scan in the camera app, a chat message…). */
    private var pendingLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingLink = intent?.linkOrNull()
        if (savedInstanceState == null) intent?.let(::updateIfAsked)
        if (BuildConfig.DEBUG && intent?.getBooleanExtra("seed", false) == true) {
            val repo = (application as TabbyApp).repo
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { repo.seedDemo() }
        }
        setContent { TabbyRoot(pendingLink, { pendingLink = null }, locked) { unlock() } }
    }

    override fun onStart() {
        super.onStart()
        com.tabby.app.data.Updater.visible = true
        (application as TabbyApp).scope.launch { runCatching { com.tabby.app.data.Updater.check(applicationContext) } }
        locked = lock.onStart(lockOn, System.currentTimeMillis())
        if (locked) window.decorView.post { unlock() }
    }

    override fun onStop() {
        super.onStop()
        com.tabby.app.data.Updater.visible = false
        if (!asking) lock.onStop(System.currentTimeMillis())
    }

    /** Shows the phone's own unlock prompt. Leaving it open on the lock screen is fine: the button asks again. */
    private fun unlock() {
        if (asking || !locked) return
        asking = true
        DeviceLock.ask(this, "Unlock Tabby",
            onOk = { asking = false; lock.unlocked(); locked = false },
            onFail = { asking = false })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingLink = intent.linkOrNull()
        updateIfAsked(intent)
    }

    /** From the "Tabby is ready" notification. */
    private fun updateIfAsked(i: Intent) {
        if (i.getBooleanExtra(com.tabby.app.data.Updater.EXTRA_UPDATE, false)) (application as TabbyApp).scope.launch {
            runCatching { com.tabby.app.data.Updater.check(applicationContext)?.let { com.tabby.app.data.Updater.install(applicationContext, it) } }
        }
    }

    private fun Intent.linkOrNull() = data?.toString()?.takeIf { com.tabby.app.sync.Invite.parse(it) != null }
}
