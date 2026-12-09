package com.tabby.app.push

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.tabby.app.BuildConfig
import com.tabby.app.TabbyApp

/** Compiled in only when google-services.json is present. Called by reflection from [com.tabby.app.data.Push]. */
object PushSetup {
    @JvmStatic fun start(ctx: Context) {
        if (FirebaseApp.getApps(ctx).isEmpty()) FirebaseApp.initializeApp(ctx, FirebaseOptions.Builder()
            .setProjectId(BuildConfig.FCM_PROJECT).setApplicationId(BuildConfig.FCM_APP)
            .setApiKey(BuildConfig.FCM_KEY).setGcmSenderId(BuildConfig.FCM_SENDER).build())
        FirebaseMessaging.getInstance().token.addOnSuccessListener { t -> (ctx.applicationContext as TabbyApp).repo.onPushToken(t) }
    }
}
