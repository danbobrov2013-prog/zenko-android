package com.nexus.os

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Date

data class VeloraNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val contentIntent: PendingIntent?
)

object VeloraNotificationRepository {
    var notifications by mutableStateOf<List<VeloraNotification>>(emptyList())
        private set

    var listenerConnected by mutableStateOf(false)
        private set

    fun publish(items: List<VeloraNotification>) {
        notifications = items.sortedByDescending { it.postTime }
    }

    fun setConnected(connected: Boolean) {
        listenerConnected = connected
    }

    fun remove(key: String) {
        notifications = notifications.filterNot { it.key == key }
    }

    fun clear() {
        notifications = emptyList()
    }
}

class VeloraNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeListener = this
        VeloraNotificationRepository.setConnected(true)
        refreshActiveNotifications()
    }

    override fun onListenerDisconnected() {
        activeListener = null
        VeloraNotificationRepository.setConnected(false)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        refreshActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        VeloraNotificationRepository.remove(sbn.key)
        refreshActiveNotifications()
    }

    private fun refreshActiveNotifications() {
        val active = try {
            activeNotifications ?: emptyArray()
        } catch (_: Exception) {
            emptyArray()
        }

        val mapped = active.mapNotNull { statusBarNotification ->
            val notification = statusBarNotification.notification
            val extras = notification.extras
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)
                ?.toString()
                ?.trim()
                .orEmpty()
            val largeText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?.toString()
                ?.trim()
                .orEmpty()
            val standardText = extras.getCharSequence(Notification.EXTRA_TEXT)
                ?.toString()
                ?.trim()
                .orEmpty()
            val body = largeText.ifBlank { standardText }

            if (title.isBlank() && body.isBlank()) {
                return@mapNotNull null
            }

            val appName = try {
                val info = packageManager.getApplicationInfo(statusBarNotification.packageName, 0)
                packageManager.getApplicationLabel(info).toString()
            } catch (_: Exception) {
                statusBarNotification.packageName
            }

            VeloraNotification(
                key = statusBarNotification.key,
                packageName = statusBarNotification.packageName,
                appName = appName,
                title = title.ifBlank { appName },
                text = body,
                postTime = statusBarNotification.postTime.takeIf { it > 0L } ?: Date().time,
                contentIntent = notification.contentIntent
            )
        }

        VeloraNotificationRepository.publish(mapped)
    }

    companion object {
        @Volatile
        private var activeListener: VeloraNotificationListener? = null

        fun dismiss(key: String) {
            val listener = activeListener ?: return
            try {
                listener.cancelNotification(key)
            } catch (_: Exception) {
                VeloraNotificationRepository.remove(key)
            }
        }

        fun clearAll() {
            val listener = activeListener ?: return
            try {
                listener.cancelAllNotifications()
            } catch (_: Exception) {
                VeloraNotificationRepository.clear()
            }
        }
    }
}
