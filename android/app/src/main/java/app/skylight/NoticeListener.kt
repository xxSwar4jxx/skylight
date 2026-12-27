package app.skylight

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NoticeListener : NotificationListenerService() {
    override fun onListenerConnected() {
        IslandService.listener = this
        IslandService.instance?.onListener(true)
    }

    override fun onListenerDisconnected() {
        if (IslandService.listener === this) IslandService.listener = null
        IslandService.instance?.onListener(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val body = extras.getCharSequence("android.text")?.toString().orEmpty()
        if (title.isEmpty() && body.isEmpty()) return
        val app = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        } catch (_: Exception) {
            sbn.packageName
        }
        IslandService.instance?.onNotice(app, title.ifEmpty { app }, body, sbn.packageName)
    }
}
