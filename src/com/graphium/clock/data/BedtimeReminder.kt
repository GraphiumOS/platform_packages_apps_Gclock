package com.graphium.clock.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.graphium.clock.R
import com.graphium.clock.receiver.BedtimeReceiver
import com.graphium.clock.ui.activity.MainActivity

/**
 * A reminder to go to bed a few hours (Settings > Bedtime) before the next alarm. It is set
 * again whenever the alarms change, and after it was shown.
 */
object BedtimeReminder {
    private const val CHANNEL_ID = "bedtime"
    private const val NOTIFICATION_ID = 0x6e0d
    private const val KEY_ENABLED = "bedtime_enabled"
    private const val KEY_HOURS = "bedtime_hours"
    private const val HOUR_MS = 60 * 60 * 1000L

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, 0, Intent(context, BedtimeReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun hoursBefore(context: Context): Int =
        Prefs.get(context, "clock_settings").getString(KEY_HOURS, "8")?.toIntOrNull() ?: 8

    /** The moment of the next enabled alarm, or null if there is none. */
    private fun nextAlarm(): Long? =
        AlarmManager.getAlarms().filter { it.isEnabled }
            .minOfOrNull { AlarmManager.nextTrigger(it) }

    /**
     * Sets (or removes) the reminder for the next alarm. The alarms must be loaded already
     * ([AlarmManager.init]): it does not reload them, as it runs while they change.
     */
    fun schedule(context: Context) {
        val am = context.getSystemService(android.app.AlarmManager::class.java)
        am.cancel(pendingIntent(context))
        if (!Prefs.get(context, "clock_settings").getBoolean(KEY_ENABLED, false)) return
        val alarmAt = nextAlarm() ?: return
        val at = alarmAt - hoursBefore(context) * HOUR_MS
        // If the time has passed there is no reminder for this alarm.
        if (at <= System.currentTimeMillis()) return
        am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, pendingIntent(context))
    }

    /** Shows the reminder; called when it is due. */
    fun show(context: Context) {
        AlarmManager.init(context)
        val alarmAt = nextAlarm() ?: return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID, context.getString(R.string.channel_bedtime),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(context.getString(R.string.bedtime_notification_title))
            .setContentText(
                context.getString(
                    R.string.bedtime_notification_text,
                    AlarmManager.formatDayAndTime(context, alarmAt)
                )
            )
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        nm.notify(NOTIFICATION_ID, notification)
    }
}
