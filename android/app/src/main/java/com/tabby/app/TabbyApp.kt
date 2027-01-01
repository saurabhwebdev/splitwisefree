package com.tabby.app

import android.app.Application
import com.tabby.app.data.HttpRelay
import com.tabby.app.data.Prefs
import com.tabby.app.data.Repo
import com.tabby.app.data.TabbyDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TabbyApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repo: Repo by lazy { Repo(TabbyDb.open(this).dao(), Prefs(this), HttpRelay(BuildConfig.RELAY_URL), scope) }

    override fun onCreate() { super.onCreate(); com.tabby.app.data.Push.start(this); com.tabby.app.data.Updater.start(this)
        scope.launch { runCatching { repo.announceVersion() } }
    }
}
