package com.example.service

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import java.util.concurrent.CopyOnWriteArrayList

data class CapturedNotification(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val timestampMs: Long
)

class MayaNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val item = sbn ?: return
        if (item.packageName == packageName) return
        val extras = item.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && body.isBlank()) return

        val appLabel = runCatching {
            val appInfo = packageManager.getApplicationInfo(item.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(item.packageName.substringAfterLast('.'))

        val entry = CapturedNotification(
            packageName = item.packageName,
            appLabel = appLabel,
            title = title,
            text = body,
            timestampMs = item.postTime
        )
        recentEntries.add(0, entry)
        while (recentEntries.size > MAX_STORED) {
            recentEntries.removeAt(recentEntries.lastIndex)
        }
    }

    companion object {
        private const val MAX_STORED = 25
        private val recentEntries = CopyOnWriteArrayList<CapturedNotification>()

        fun isEnabled(context: Context): Boolean {
            return runCatching {
                NotificationManagerCompat.getEnabledListenerPackages(context)
                    .contains(context.packageName)
            }.getOrDefault(false)
        }

        fun getRecent(filterApp: String = "", limit: Int = 8): List<CapturedNotification> {
            val cleanFilter = filterApp.trim().lowercase()
            return recentEntries
                .filter { entry ->
                    cleanFilter.isBlank() ||
                        entry.appLabel.lowercase().contains(cleanFilter) ||
                        entry.packageName.lowercase().contains(cleanFilter) ||
                        entry.title.lowercase().contains(cleanFilter)
                }
                .take(limit)
        }
    }
}
