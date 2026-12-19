package com.graphium.clock.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.format.DateFormat
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.graphium.clock.R
import com.graphium.clock.data.model.AlarmModel
import com.graphium.clock.receiver.AlarmReceiver
import com.graphium.clock.ui.activity.MainActivity
import java.util.Calendar

object AlarmManager {
    private const val PREF_NAME = "alarm_prefs"
    private const val KEY_ALARMS = "alarms"

    const val EXTRA_ALARM_ID = "ALARM_ID"
    /** Set on the intent of a snoozed alarm, which rings once and doesn't reschedule. */
    const val EXTRA_SNOOZE = "SNOOZE"
    /** How many times a missed (silenced, never dismissed) alarm has rung again. */
    const val EXTRA_REPEAT_COUNT = "REPEAT_COUNT"

    private const val STATUS_NOTIFICATION_ID = 1002
    private const val STATUS_CHANNEL_ID = "alarm_status_channel"
    private const val DAY = 24 * 60 * 60 * 1000L

    private var alarms = mutableListOf<AlarmModel>()
    private var listener: AlarmListener? = null
    private val gson = Gson()

    interface AlarmListener {
        fun onAlarmsUpdated(alarms: List<AlarmModel>)
    }

    @Synchronized
    fun init(context: Context) {
        val json = Prefs.get(context, PREF_NAME).getString(KEY_ALARMS, null)
        if (json != null) {
            val type = object : TypeToken<MutableList<AlarmModel>>() {}.type
            alarms = try {
                gson.fromJson<MutableList<AlarmModel>>(json, type) ?: mutableListOf()
            } catch (e: Exception) {
                mutableListOf()
            }
        }
    }

    private fun saveAlarms(context: Context) {
        Prefs.get(context, PREF_NAME).edit().putString(KEY_ALARMS, gson.toJson(alarms)).apply()
    }

    fun setListener(listener: AlarmListener?) {
        this.listener = listener
        listener?.onAlarmsUpdated(getAlarms())
    }

    fun getAlarms(): List<AlarmModel> =
        alarms.sortedWith(compareBy({ !it.isEnabled }, { nextTrigger(it) }))

    fun findAlarm(id: Long): AlarmModel? = alarms.find { it.id == id }

    fun addAlarm(context: Context, alarm: AlarmModel) {
        alarms.add(alarm)
        saveAlarms(context)
        if (alarm.isEnabled) {
            scheduleAlarm(context, alarm, true)
        }
        updateStatusNotification(context)
        listener?.onAlarmsUpdated(getAlarms())
    }

    fun updateAlarm(context: Context, alarm: AlarmModel, showToast: Boolean = true) {
        val index = alarms.indexOfFirst { it.id == alarm.id }
        if (index != -1) {
            alarms[index] = alarm
            saveAlarms(context)
            if (alarm.isEnabled) {
                scheduleAlarm(context, alarm, showToast)
            } else {
                cancelAlarm(context, alarm)
            }
            updateStatusNotification(context)
            listener?.onAlarmsUpdated(getAlarms())
        }
    }

    fun removeAlarm(context: Context, alarm: AlarmModel) {
        alarms.removeAll { it.id == alarm.id }
        saveAlarms(context)
        cancelAlarm(context, alarm)
        cancelSnooze(context, alarm.id)
        updateStatusNotification(context)
        listener?.onAlarmsUpdated(getAlarms())
    }

    /** Deletes several alarms at once (one save, one refresh). */
    fun removeAlarms(context: Context, ids: Set<Long>) {
        val removed = alarms.filter { it.id in ids }
        if (removed.isEmpty()) return
        alarms.removeAll { it.id in ids }
        saveAlarms(context)
        removed.forEach {
            cancelAlarm(context, it)
            cancelSnooze(context, it.id)
        }
        updateStatusNotification(context)
        listener?.onAlarmsUpdated(getAlarms())
    }

    /**
     * Changes several alarms at once with [change] (turn on or off, set the group, pause...), and
     * schedules or cancels each one as needed. One save and one refresh for all of them.
     */
    fun updateAlarms(context: Context, ids: Set<Long>, change: (AlarmModel) -> Unit) {
        val changed = alarms.filter { it.id in ids }
        if (changed.isEmpty()) return
        changed.forEach { alarm ->
            change(alarm)
            if (alarm.isEnabled) scheduleAlarm(context, alarm, false) else cancelAlarm(context, alarm)
        }
        saveAlarms(context)
        updateStatusNotification(context)
        listener?.onAlarmsUpdated(getAlarms())
    }

    /**
     * Reschedules every enabled alarm: after boot, after an app update (which clears the app's
     * alarms) and when the wall clock time or the time zone changes.
     */
    fun rescheduleAll(context: Context) {
        for (alarm in alarms) {
            if (alarm.isEnabled) scheduleAlarm(context, alarm, showToast = false)
        }
        updateStatusNotification(context)
        listener?.onAlarmsUpdated(getAlarms())
    }

    /**
     * Called when an alarm goes off: a one-time alarm is turned off, a repeating alarm is
     * scheduled for its next occurrence. Done here and not on dismiss, so that an alarm
     * which is never dismissed (silenced after a while) still rings next time.
     */
    fun onAlarmFired(context: Context, alarmId: Long) {
        val alarm = findAlarm(alarmId) ?: return
        if (alarm.daysOfWeek.isEmpty()) {
            alarm.isEnabled = false
            alarm.scheduledDate = null
        }
        // A skip only applies to the occurrence that was skipped.
        alarm.skipUntil = null
        updateAlarm(context, alarm, showToast = false)
    }

    /** Skips the next occurrence of a repeating alarm; a one-time alarm is turned off. */
    fun skipNext(context: Context, alarm: AlarmModel) {
        if (alarm.daysOfWeek.isEmpty()) {
            alarm.isEnabled = false
        } else {
            alarm.skipUntil = nextTrigger(alarm) + 60_000
        }
        updateAlarm(context, alarm, showToast = false)
    }

    /**
     * Turns a repeating alarm off until after the chosen day, the "alarm for another day": it
     * rings again from the day after. [utcMidnight] is the date picker's result for that day.
     */
    fun skipThrough(context: Context, alarm: AlarmModel, utcMidnight: Long) {
        if (alarm.daysOfWeek.isEmpty()) return
        // Local midnight of the day after the chosen day.
        val end = Calendar.getInstance().apply {
            timeInMillis = startOfLocalDay(utcMidnight)
            add(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis
        alarm.skipUntil = end
        updateAlarm(context, alarm, showToast = false)
    }

    /** Takes back [skipNext]: the repeating alarm rings on its next day again. */
    fun clearSkip(context: Context, alarm: AlarmModel) {
        alarm.skipUntil = null
        updateAlarm(context, alarm, showToast = false)
    }

    /**
     * Rings the alarm again after the snooze duration from the settings. [repeatCount] counts
     * the times a missed alarm rang again by itself ("Repeat missed alarms").
     */
    fun snooze(context: Context, alarmId: Long, repeatCount: Int = 0) {
        val minutes = SettingsManager.snoozeDuration.coerceAtLeast(1)
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        setAlarmClock(context, triggerAt, snoozePendingIntent(context, alarmId, repeatCount))
    }

    private fun cancelSnooze(context: Context, alarmId: Long) {
        context.getSystemService(AlarmManager::class.java)
            .cancel(snoozePendingIntent(context, alarmId))
    }

    private fun snoozePendingIntent(context: Context, alarmId: Long, repeatCount: Int = 0): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.graphium.clock.SNOOZE.$alarmId"
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_SNOOZE, true)
            putExtra(EXTRA_REPEAT_COUNT, repeatCount)
        }
        return PendingIntent.getBroadcast(context, requestCode(alarmId), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun alarmPendingIntent(context: Context, alarmId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            // A distinct action per alarm, so that two alarms never share a PendingIntent
            // even if their request codes collide.
            action = "com.graphium.clock.ALARM.$alarmId"
            putExtra(EXTRA_ALARM_ID, alarmId)
        }
        return PendingIntent.getBroadcast(context, requestCode(alarmId), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun requestCode(alarmId: Long) = (alarmId xor (alarmId ushr 32)).toInt()

    /** Formats a time of day with the user's 12/24-hour setting. */
    fun formatTime(context: Context, hour: Int, minute: Int): String {
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return DateFormat.getTimeFormat(context).format(c.time)
    }

    fun formatTime(context: Context, alarm: AlarmModel) = formatTime(context, alarm.hour, alarm.minute)

    /** Formats a moment as weekday and time, with the user's 12/24-hour setting. */
    fun formatDayAndTime(context: Context, millis: Long): String {
        val pattern = DateFormat.getBestDateTimePattern(java.util.Locale.getDefault(),
            if (DateFormat.is24HourFormat(context)) "EEEHHmm" else "EEEhmma")
        return DateFormat.format(pattern, millis).toString()
    }

    private fun updateStatusNotification(context: Context) {
        // The alarms changed: the bedtime reminder follows the next alarm.
        BedtimeReminder.schedule(context)
        val nm = context.getSystemService(android.app.NotificationManager::class.java)
        val next = alarms.filter { it.isEnabled }.minByOrNull { nextTrigger(it) }
        if (next == null) {
            nm.cancel(STATUS_NOTIFICATION_ID)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(android.app.NotificationChannel(
                STATUS_CHANNEL_ID, context.getString(R.string.channel_alarm_status),
                android.app.NotificationManager.IMPORTANCE_LOW))
        }

        val info = formatDayAndTime(context, nextTrigger(next))

        val skipIntent = Intent(context, com.graphium.clock.service.AlarmActionReceiver::class.java).apply {
            action = com.graphium.clock.service.AlarmActionReceiver.ACTION_DISMISS_UPCOMING
            putExtra(EXTRA_ALARM_ID, next.id)
        }
        val skipPendingIntent = PendingIntent.getBroadcast(context, 0, skipIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val openPendingIntent = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

        val notification = androidx.core.app.NotificationCompat.Builder(context, STATUS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(context.getString(R.string.notification_upcoming_alarm))
            .setContentText(if (next.label.isNotEmpty()) "$info · ${next.label}" else info)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
            .setOngoing(false)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPendingIntent)
            .addAction(0, context.getString(
                if (next.daysOfWeek.isEmpty()) R.string.action_dismiss_alarm
                else R.string.action_skip_alarm), skipPendingIntent)
            .build()

        nm.notify(STATUS_NOTIFICATION_ID, notification)
    }

    /** The next time an alarm rings, honoring its date, its days, its pause range and a skip. */
    fun nextTrigger(alarm: AlarmModel, from: Long = System.currentTimeMillis()): Long {
        var t = nextOccurrence(alarm, from)
        val pauseStart = alarm.pauseStartDate
        val pauseEnd = alarm.pauseEndDate
        // Only repeating alarms are paused and skipped; a one-time alarm rings at its time.
        if (alarm.daysOfWeek.isNotEmpty()) {
            var guard = 0
            while (guard++ < 400) {
                val inPause = pauseStart != null && pauseEnd != null &&
                    t >= startOfLocalDay(pauseStart) && t < startOfLocalDay(pauseEnd) + DAY
                val skipped = alarm.skipUntil?.let { t < it } == true
                if (!inPause && !skipped) break
                t = nextOccurrence(alarm, t + 60_000)
            }
        }
        return t
    }

    /**
     * Date pickers return UTC midnight of the chosen day. Returns local midnight of that same
     * calendar day, so the date isn't off by one in time zones west of UTC.
     */
    fun startOfLocalDay(utcMidnight: Long): Long {
        val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMidnight
        }
        return Calendar.getInstance().apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    private fun nextOccurrence(alarm: AlarmModel, from: Long): Long {
        val now = Calendar.getInstance().apply { timeInMillis = from }
        val target = Calendar.getInstance().apply {
            timeInMillis = from
            set(Calendar.HOUR_OF_DAY, alarm.hour)
            set(Calendar.MINUTE, alarm.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val scheduled = alarm.scheduledDate
        if (scheduled != null && alarm.daysOfWeek.isEmpty()) {
            target.timeInMillis = startOfLocalDay(scheduled)
            target.set(Calendar.HOUR_OF_DAY, alarm.hour)
            target.set(Calendar.MINUTE, alarm.minute)
            // A date in the past means the next time of day instead.
            if (!target.after(now)) return nextOccurrence(alarm.copy(scheduledDate = null), from)
        } else if (alarm.daysOfWeek.isNotEmpty()) {
            for (i in 0..7) {
                if (alarm.daysOfWeek.contains(target.get(Calendar.DAY_OF_WEEK)) && target.after(now)) {
                    break
                }
                target.add(Calendar.DAY_OF_YEAR, 1)
            }
        } else if (!target.after(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target.timeInMillis
    }

    private fun setAlarmClock(context: Context, triggerAt: Long, operation: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val show = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        // An alarm clock: exact even in Doze, and shown as the next alarm in System UI.
        try {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, show), operation)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
        }
    }

    private fun scheduleAlarm(context: Context, alarm: AlarmModel, showToast: Boolean) {
        val triggerAt = nextTrigger(alarm)
        setAlarmClock(context, triggerAt, alarmPendingIntent(context, alarm.id))

        if (showToast) {
            val totalMinutes = (triggerAt - System.currentTimeMillis() + 59_999) / 60_000
            val days = (totalMinutes / (60 * 24)).toInt()
            val hours = ((totalMinutes / 60) % 24).toInt()
            val minutes = (totalMinutes % 60).toInt()
            val res = context.resources
            val parts = mutableListOf<String>()
            if (days > 0) parts += res.getQuantityString(R.plurals.duration_days, days, days)
            if (hours > 0) parts += res.getQuantityString(R.plurals.duration_hours, hours, hours)
            if (minutes > 0 || parts.isEmpty()) {
                parts += res.getQuantityString(R.plurals.duration_minutes, minutes, minutes)
            }
            android.widget.Toast.makeText(context,
                context.getString(R.string.toast_alarm_set, parts.joinToString(", ")),
                android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private fun cancelAlarm(context: Context, alarm: AlarmModel) {
        context.getSystemService(AlarmManager::class.java)
            .cancel(alarmPendingIntent(context, alarm.id))
    }
}
