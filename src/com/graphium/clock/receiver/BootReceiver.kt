package com.graphium.clock.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.graphium.clock.data.AlarmManager
import com.graphium.clock.data.TimerManager

/**
 * Reschedules alarms (and running timers) whenever the system has dropped them or their
 * trigger times have moved:
 * - LOCKED_BOOT_COMPLETED, so that alarms ring after a reboot even before the first unlock
 *   (the alarms are in device-protected storage, see data/Prefs.kt),
 * - BOOT_COMPLETED, as a fallback,
 * - MY_PACKAGE_REPLACED, because an app update clears the app's alarms,
 * - TIME_SET and TIMEZONE_CHANGED, because alarms are set at wall clock times.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                AlarmManager.init(context)
                AlarmManager.rescheduleAll(context)
                TimerManager.restore(context)
            }
        }
    }
}
