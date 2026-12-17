package com.bilhaqtech.win11launcher

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.lang.ref.WeakReference

/** A device notification as shown in the Windows-style notification center. */
data class WinNotification(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val appIcon: ImageBitmap?,
    val clearable: Boolean,
    val contentIntent: PendingIntent?,
    /** The notification's free-text reply action (messaging apps), if it has one. */
    val reply: Notification.Action? = null,
)

/** Shared state between the notification listener service and the desktop UI. */
object NotificationHub {
    private val _notifications = MutableStateFlow<List<WinNotification>>(emptyList())
    val notifications: StateFlow<List<WinNotification>> = _notifications

    /** New notifications, used for the bottom-right toast banner. */
    val posted = MutableSharedFlow<WinNotification>(extraBufferCapacity = 8)

    private var service: WeakReference<WinNotificationListener>? = null

    internal fun attach(listener: WinNotificationListener) {
        service = WeakReference(listener)
    }

    internal fun detach(listener: WinNotificationListener) {
        if (service?.get() === listener) service = null
        _notifications.value = emptyList()
    }

    internal fun replaceAll(list: List<WinNotification>) {
        _notifications.value = list.sortedByDescending { it.postTime }
    }

    internal fun upsert(n: WinNotification, isNew: Boolean) {
        _notifications.value = (listOf(n) + _notifications.value.filterNot { it.key == n.key }).sortedByDescending { it.postTime }
        if (isNew) posted.tryEmit(n)
    }

    internal fun remove(key: String) {
        _notifications.value = _notifications.value.filterNot { it.key == key }
    }

    fun isAccessGranted(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** Opens the system screen where the user allows notification access for this launcher. */
    fun requestAccess(context: Context) {
        val component = ComponentName(context, WinNotificationListener::class.java)
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
    }

    /** Opens the notification like tapping it in the status bar. */
    fun open(context: Context, n: WinNotification) {
        val sent = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val mode = if (Build.VERSION.SDK_INT >= 36) {
                    android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
                } else {
                    @Suppress("DEPRECATION") android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                }
                val options = android.app.ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(mode)
                n.contentIntent?.send(context, 0, null, null, null, null, options.toBundle())
            } else {
                n.contentIntent?.send()
            }
            n.contentIntent != null
        }.getOrDefault(false)
        if (!sent) {
            // No content intent: just open the app
            context.packageManager.getLaunchIntentForPackage(n.packageName)?.let {
                runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
        if (n.clearable) dismiss(n)
    }

    /** Sends [text] through the notification's reply action, like the inline reply in the status bar. */
    fun reply(context: Context, n: WinNotification, text: String): Boolean {
        val action = n.reply ?: return false
        val inputs = action.remoteInputs ?: return false
        val results = android.os.Bundle().apply { inputs.forEach { putCharSequence(it.resultKey, text) } }
        val intent = Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        android.app.RemoteInput.addResultsToIntent(inputs, intent, results)
        return runCatching { action.actionIntent.send(context, 0, intent) }.isSuccess
    }

    fun dismiss(n: WinNotification) {
        val s = service?.get()
        if (s != null) runCatching { s.cancelNotification(n.key) } else remove(n.key)
    }

    fun clearAll() {
        val s = service?.get()
        if (s != null) runCatching { s.cancelAllNotifications() }
    }
}

/** Receives the device's notifications once the user grants notification access. */
class WinNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        NotificationHub.attach(this)
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        NotificationHub.replaceAll(active.mapNotNull { it.toWin() })
    }

    override fun onListenerDisconnected() {
        NotificationHub.detach(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val n = sbn.toWin() ?: return
        // Updates of an existing notification (progress, edits) do not pop a new banner.
        val alreadyShown = NotificationHub.notifications.value.any { it.key == n.key }
        NotificationHub.upsert(n, isNew = !alreadyShown && n.clearable)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        NotificationHub.remove(sbn.key)
    }

    private fun StatusBarNotification.toWin(): WinNotification? {
        val n = notification ?: return null
        // Group summaries duplicate their children; our own notifications are not interesting here.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        if (packageName == this@WinNotificationListener.packageName) return null
        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return null

        val pm = packageManager
        val appInfo = runCatching { pm.getApplicationInfo(packageName, 0) }.getOrNull()
        return WinNotification(
            key = key,
            packageName = packageName,
            appLabel = appInfo?.let { pm.getApplicationLabel(it).toString() } ?: packageName,
            title = title,
            text = text,
            postTime = postTime,
            appIcon = runCatching { appInfo?.loadIcon(pm)?.toBitmap(64, 64)?.asImageBitmap() }.getOrNull(),
            clearable = isClearable,
            contentIntent = n.contentIntent,
            reply = n.actions?.firstOrNull { a -> a.remoteInputs?.any { it.allowFreeFormInput } == true },
        )
    }
}
