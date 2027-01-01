package com.istiqamah.family.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.istiqamah.family.data.ReminderPlatform
import com.istiqamah.family.domain.Reminder
import com.istiqamah.family.i18n.t
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/**
 * Prayer reminders as local notifications through AlarmManager. The app doesn't ask for
 * SCHEDULE_EXACT_ALARM: where exact alarms are allowed anyway (before Android 12, or if the
 * user granted it) it uses them; otherwise each alarm asks for a 5-minute window. Recent Android
 * versions widen any window to at least 10 minutes, so a reminder can then arrive up to 10
 * minutes after the time.
 */
class AndroidReminderPlatform(private val context: Context) : ReminderPlatform {
    override val horizon: Duration = 2.days

    /** Set by the activity, which owns the system permission prompt (Android 13 and up). */
    var permissionRequester: ((onResult: (Boolean) -> Unit) -> Unit)? = null

    private val alarms get() = context.getSystemService(AlarmManager::class.java)

    override suspend fun replaceAll(reminders: List<Reminder>) {
        ensureChannel(context)
        val planned = reminders.take(MAX_SLOTS)
        planned.forEachIndexed { slot, r ->
            val intent = alarmIntent(context).apply {
                putExtra(EXTRA_TITLE, r.title)
                putExtra(EXTRA_BODY, r.body)
                putExtra(EXTRA_PRAYER, r.prayer?.ordinal ?: NO_PRAYER)
            }
            val pending = PendingIntent.getBroadcast(context, slot, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val at = r.at.toEpochMilliseconds()
            if (canExact()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                alarms.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW.inWholeMilliseconds, pending)
            }
        }
        // Cancel whatever an earlier plan left in the slots that are no longer used.
        for (slot in planned.size until MAX_SLOTS) {
            PendingIntent.getBroadcast(context, slot, alarmIntent(context), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let {
                alarms.cancel(it)
                it.cancel()
            }
        }
    }

    private fun canExact(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    override suspend fun isPermitted(): Boolean =
        context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    override fun requestPermission(onResult: (Boolean) -> Unit) {
        val requester = permissionRequester
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && requester != null) {
            requester(onResult)
        } else {
            openSettings()
            onResult(false)
        }
    }

    override fun openSettings() {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    companion object {
        const val CHANNEL_ID = "prayer_reminders"
        const val TIPS_CHANNEL_ID = "parent_tips"
        /** [EXTRA_PRAYER] of a tip for the parent. */
        const val NO_PRAYER = -1
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
        const val EXTRA_PRAYER = "prayer"
        /** 48 hours is at most 10 or 11 prayer reminders, and two weeks at most 14 tips. */
        const val MAX_SLOTS = 32
        val WINDOW = 5.minutes

        fun alarmIntent(context: Context) = Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION)

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            // Creating it again only renames it, so its name follows the app's language.
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, t("Prayer reminders"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = t("A gentle reminder at each prayer time to check in with your children")
                },
            )
            // Its own channel, so a parent can silence tips in the phone's settings and keep prayer reminders.
            manager.createNotificationChannel(
                NotificationChannel(TIPS_CHANNEL_ID, t("Tips for you"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = t("A short, kind idea for motivating your children. Tips never mention a child by name.")
                },
            )
        }
    }
}
