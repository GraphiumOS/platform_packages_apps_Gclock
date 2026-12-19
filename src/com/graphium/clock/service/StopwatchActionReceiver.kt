package com.graphium.clock.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.graphium.clock.data.StopwatchManager

class StopwatchActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            StopwatchService.ACTION_TOGGLE -> {
                StopwatchManager.toggleStopwatch(context)
            }
            StopwatchService.ACTION_RESET -> {
                StopwatchManager.resetStopwatch(context)
            }
            StopwatchService.ACTION_LAP -> {
                StopwatchManager.lap(context)
            }
        }
    }
}
