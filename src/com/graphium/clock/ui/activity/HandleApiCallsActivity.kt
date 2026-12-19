package com.graphium.clock.ui.activity

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.AlarmClock
import android.widget.Toast
import com.graphium.clock.R
import com.graphium.clock.data.AlarmManager
import com.graphium.clock.data.SettingsManager
import com.graphium.clock.data.TimerManager
import com.graphium.clock.data.model.AlarmModel
import com.graphium.clock.data.model.TimerModel
import com.graphium.clock.service.AlarmActionReceiver
import com.graphium.clock.service.AlarmService

/**
 * Handles the android.provider.AlarmClock intents other apps (and the assistant) use to set
 * and show alarms and timers. Without a handler, those intents fail once DeskClock is gone.
 * Callers need com.android.alarm.permission.SET_ALARM, as with DeskClock.
 */
class HandleApiCallsActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            when (intent?.action) {
                AlarmClock.ACTION_SET_ALARM -> setAlarm(intent)
                AlarmClock.ACTION_SHOW_ALARMS -> showTab(MainActivity.TAB_ALARM)
                AlarmClock.ACTION_SET_TIMER -> setTimer(intent)
                AlarmClock.ACTION_SHOW_TIMERS -> showTab(MainActivity.TAB_TIMER)
                AlarmClock.ACTION_DISMISS_ALARM -> ringingAlarmAction(AlarmActionReceiver.ACTION_DISMISS)
                AlarmClock.ACTION_SNOOZE_ALARM -> ringingAlarmAction(AlarmActionReceiver.ACTION_SNOOZE)
            }
        } finally {
            // Theme.NoDisplay activities must finish before onResume.
            finish()
        }
    }

    private fun showTab(tab: Int) {
        startActivity(Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_TAB, tab)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }

    private fun setAlarm(intent: Intent) {
        if (!intent.hasExtra(AlarmClock.EXTRA_HOUR)) {
            // No time given: let the user create the alarm.
            showTab(MainActivity.TAB_ALARM)
            return
        }
        val hour = intent.getIntExtra(AlarmClock.EXTRA_HOUR, -1)
        val minute = intent.getIntExtra(AlarmClock.EXTRA_MINUTES, 0)
        if (hour !in 0..23 || minute !in 0..59) {
            Toast.makeText(this, R.string.invalid_alarm_time, Toast.LENGTH_SHORT).show()
            return
        }
        val label = intent.getStringExtra(AlarmClock.EXTRA_MESSAGE).orEmpty()
        val days = intent.getIntegerArrayListExtra(AlarmClock.EXTRA_DAYS)
            ?.filter { it in 1..7 }?.distinct()?.toMutableList() ?: mutableListOf()

        val existing = AlarmManager.getAlarms().firstOrNull {
            it.hour == hour && it.minute == minute && it.label == label &&
                it.daysOfWeek.sorted() == days.sorted()
        }
        if (existing != null) {
            existing.isEnabled = true
            AlarmManager.updateAlarm(this, existing)
        } else {
            val ringtone = intent.getStringExtra(AlarmClock.EXTRA_RINGTONE)
            val alarm = AlarmModel(
                hour = hour,
                minute = minute,
                label = label,
                daysOfWeek = days,
                soundUri = when (ringtone) {
                    null -> SettingsManager.alarmSoundUri
                    // A silent alarm still vibrates.
                    AlarmClock.VALUE_RINGTONE_SILENT -> AlarmService.SILENT
                    else -> ringtone
                },
                soundName = SettingsManager.getRingtoneName(this),
                isVibrate = intent.getBooleanExtra(AlarmClock.EXTRA_VIBRATE, true),
            )
            AlarmManager.addAlarm(this, alarm)
        }
        if (!intent.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)) {
            showTab(MainActivity.TAB_ALARM)
        }
    }

    private fun setTimer(intent: Intent) {
        val seconds = intent.getIntExtra(AlarmClock.EXTRA_LENGTH, 0)
        if (seconds !in 1..(24 * 60 * 60)) {
            showTab(MainActivity.TAB_TIMER)
            return
        }
        val millis = seconds * 1000L
        val timer = TimerModel(totalTimeMillis = millis, remainingTimeMillis = millis)
        intent.getStringExtra(AlarmClock.EXTRA_MESSAGE)?.let { timer.label = it }
        TimerManager.addTimer(this, timer)
        if (!intent.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)) {
            showTab(MainActivity.TAB_TIMER)
        }
    }

    private fun ringingAlarmAction(action: String) {
        val alarmId = AlarmService.ringingAlarmId
        if (alarmId == -1L) {
            Toast.makeText(this, R.string.no_ringing_alarm, Toast.LENGTH_SHORT).show()
            return
        }
        sendBroadcast(Intent(this, AlarmActionReceiver::class.java)
            .setAction(action)
            .putExtra(AlarmManager.EXTRA_ALARM_ID, alarmId))
    }
}
