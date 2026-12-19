package com.graphium.clock.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.graphium.clock.data.BedtimeReminder

/** The bedtime reminder is due: shows it, and sets the one for the alarm after it. */
class BedtimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        BedtimeReminder.show(context)
        BedtimeReminder.schedule(context)
    }
}
