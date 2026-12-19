package com.graphium.clock.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.graphium.clock.data.TimerManager

class TimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val timerId = intent.getLongExtra(TimerService.EXTRA_TIMER_ID, -1L)
        
        
        if (action?.startsWith(ACTION_EXPIRED) == true) {
            TimerManager.onExpired(context, timerId)
            return
        }

        when (action) {
            TimerService.ACTION_PAUSE, TimerService.ACTION_RESUME -> {
                TimerManager.toggleTimer(context, timerId)
            }
            TimerService.ACTION_ADD_1_MIN -> {
                TimerManager.addMinute(context, timerId)
            }
            TimerService.ACTION_STOP -> {
                val timer = TimerManager.timers.find { it.id == timerId }
                if (timer != null) {
                    TimerManager.removeTimer(context, timer)
                } else {
                    // Fallback to stop the service if timer is already gone
                    val stopIntent = Intent(context, TimerService::class.java).apply {
                        this.action = TimerService.ACTION_STOP
                        putExtra(TimerService.EXTRA_TIMER_ID, timerId)
                    }
                    runCatching { context.startService(stopIntent) }
                }
            }
            TimerService.ACTION_DISMISS -> {
                val timer = TimerManager.timers.find { it.id == timerId }
                if (timer != null && timer.isFinished) {
                    // Swiping away a ringing timer stops ringing and resets it cleanly.
                    TimerManager.resetTimer(context, timerId)
                } else {
                    val dismissIntent = Intent(context, TimerService::class.java).apply {
                        this.action = TimerService.ACTION_DISMISS
                        putExtra(TimerService.EXTRA_TIMER_ID, timerId)
                    }
                    runCatching { context.startService(dismissIntent) }
                }
            }
        }
    }

    companion object {
        /** A running timer's alarm went off; the action ends with the timer id. */
        const val ACTION_EXPIRED = "com.graphium.clock.TIMER_EXPIRED"
    }
}
