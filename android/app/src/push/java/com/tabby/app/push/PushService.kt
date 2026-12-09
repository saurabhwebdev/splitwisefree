package com.tabby.app.push

import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.tabby.app.MainActivity
import com.tabby.app.R
import com.tabby.app.TabbyApp
import com.tabby.app.data.Push

/** Receives pushes. In the background Android shows them itself; here we show them while the app is open too. */
class PushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) = (application as TabbyApp).repo.onPushToken(token)

    override fun onMessageReceived(m: RemoteMessage) {
        val n = m.notification ?: return
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        runCatching {
            NotificationManagerCompat.from(this).notify((n.tag ?: n.title).hashCode(), NotificationCompat.Builder(this, Push.CHANNEL)
                .setSmallIcon(R.mipmap.ic_launcher).setContentTitle(n.title).setContentText(n.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(n.body)).setAutoCancel(true).setContentIntent(open).build())
        }
    }
}
