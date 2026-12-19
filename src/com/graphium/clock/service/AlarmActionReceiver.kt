package com.graphium.clock.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.graphium.clock.data.AlarmManager

class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(AlarmManager.EXTRA_ALARM_ID, -1)

        when (intent.action) {
            // The ringing alarm. Rescheduling already happened when it went off.
            ACTION_DISMISS -> stopAlarm(context)
            ACTION_SNOOZE -> {
                stopAlarm(context)
                AlarmManager.snooze(context, alarmId)
            }
            // The next, not yet ringing, alarm from the status notification.
            ACTION_DISMISS_UPCOMING -> {
                AlarmManager.findAlarm(alarmId)?.let { AlarmManager.skipNext(context, it) }
            }
        }
    }

    private fun stopAlarm(context: Context) {
        context.stopService(Intent(context, AlarmService::class.java))
        context.sendBroadcast(Intent(ACTION_FINISH_ALARM_ACTIVITY).setPackage(context.packageName))
    }

    companion object {
        const val ACTION_DISMISS = "DISMISS"
        const val ACTION_SNOOZE = "SNOOZE"
        const val ACTION_DISMISS_UPCOMING = "DISMISS_UPCOMING"
        const val ACTION_FINISH_ALARM_ACTIVITY = "com.graphium.clock.FINISH_ALARM_ACTIVITY"
    }
}
