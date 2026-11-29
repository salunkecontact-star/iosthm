package com.example.iostheme

import android.app.Notification
import android.graphics.Color
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Shows every message / notification as a tappable Dynamic Island pill with the app's icon. */
class NotifListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val n = sbn.notification
        if (sbn.isOngoing || sbn.packageName == packageName) return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.category == Notification.CATEGORY_PROGRESS) return

        val e = n.extras
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        var text = (e.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: e.getCharSequence(Notification.EXTRA_TEXT))?.toString()
        if (text.isNullOrEmpty()) {
            val msgs = e.getParcelableArray(Notification.EXTRA_MESSAGES)
            text = (msgs?.lastOrNull() as? Bundle)?.getCharSequence("text")?.toString()
        }
        val icon = runCatching { packageManager.getApplicationIcon(sbn.packageName) }.getOrNull()
        val pi = n.contentIntent
        Island.show(
            this, title, text ?: "", Color.WHITE, icon = icon,
            onTap = if (pi != null) ({ runCatching { pi.send() }; Unit }) else null
        )
        Sound.play(this)
    }
}
