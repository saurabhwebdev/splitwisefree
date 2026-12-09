package com.tabby.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.tabby.app.BuildConfig

/**
 * Push notifications, off unless the app was built with Firebase's google-services.json.
 * The Firebase code lives in src/push and is only compiled in then; this side never touches Firebase directly.
 */
object Push {
    const val CHANNEL = "tabby"
    val enabled get() = BuildConfig.PUSH

    /** Starts Firebase and asks for this phone's push token. The token arrives at [Repo.onPushToken]. */
    fun start(ctx: Context) {
        if (!enabled) return
        if (Build.VERSION.SDK_INT >= 26) ctx.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Expenses and payments", NotificationManager.IMPORTANCE_DEFAULT))
        runCatching { Class.forName("com.tabby.app.push.PushSetup").getMethod("start", Context::class.java).invoke(null, ctx) }
    }
}
