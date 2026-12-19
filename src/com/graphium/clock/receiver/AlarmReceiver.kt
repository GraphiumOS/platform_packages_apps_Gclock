package com.graphium.clock.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.graphium.clock.data.AlarmManager
import com.graphium.clock.service.AlarmService

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(AlarmManager.EXTRA_ALARM_ID, -1)
        val snoozed = intent.getBooleanExtra(AlarmManager.EXTRA_SNOOZE, false)

        // The alarm may have been deleted while a snooze was pending.
        if (AlarmManager.findAlarm(alarmId) == null) return

        // Turn off a one-time alarm / schedule the next occurrence of a repeating alarm now,
        // not when the alarm is dismissed, which may never happen.
        if (!snoozed) AlarmManager.onAlarmFired(context, alarmId)

        val serviceIntent = Intent(context, AlarmService::class.java).apply {
            putExtra(AlarmManager.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmManager.EXTRA_REPEAT_COUNT,
                intent.getIntExtra(AlarmManager.EXTRA_REPEAT_COUNT, 0))
        }
        context.startForegroundService(serviceIntent)
    }
}
