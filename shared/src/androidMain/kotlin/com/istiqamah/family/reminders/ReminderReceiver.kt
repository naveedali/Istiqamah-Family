package com.istiqamah.family.reminders

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.istiqamah.family.data.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Shows one prayer reminder or parent tip, then plans the ones after it. */
class ReminderReceiver : BroadcastReceiver(), KoinComponent {
    private val scheduler: ReminderScheduler by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val title = intent.getStringExtra(AndroidReminderPlatform.EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(AndroidReminderPlatform.EXTRA_BODY).orEmpty()
        val prayer = intent.getIntExtra(AndroidReminderPlatform.EXTRA_PRAYER, 0)
        val channel = if (prayer == AndroidReminderPlatform.NO_PRAYER) AndroidReminderPlatform.TIPS_CHANNEL_ID else AndroidReminderPlatform.CHANNEL_ID
        show(context, title, body, NOTIFICATION_BASE + prayer, channel)
        rescheduleAsync(scheduler)
    }

    companion object {
        const val ACTION = "com.istiqamah.family.PRAYER_REMINDER"
        private const val NOTIFICATION_BASE = 1000

        fun show(context: Context, title: String, body: String, id: Int, channel: String) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (!manager.areNotificationsEnabled()) return
            AndroidReminderPlatform.ensureChannel(context)
            // Opens the app as a launcher tap would, so a kid-mode lock still applies.
            val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            val tap = open?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
            val icon = context.resources.getIdentifier("ic_notification", "drawable", context.packageName)
                .takeIf { it != 0 } ?: context.applicationInfo.icon
            val notification = Notification.Builder(context, channel)
                .setSmallIcon(icon)
                .setContentTitle(title)
                .setContentText(body)
                // A tip is longer than one line.
                .setStyle(Notification.BigTextStyle().bigText(body))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_REMINDER)
                .build()
            manager.notify(id, notification)
        }
    }
}

/** Reschedules after a reboot, an app update, or the phone's time or time zone changing. */
class RescheduleReceiver : BroadcastReceiver(), KoinComponent {
    private val scheduler: ReminderScheduler by inject()

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED -> rescheduleAsync(scheduler)
        }
    }
}

private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private fun BroadcastReceiver.rescheduleAsync(scheduler: ReminderScheduler) {
    val pending = goAsync()
    scope.launch {
        try {
            scheduler.reschedule()
        } finally {
            pending.finish()
        }
    }
}
