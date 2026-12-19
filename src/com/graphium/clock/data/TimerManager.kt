package com.graphium.clock.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.CountDownTimer
import android.os.SystemClock
import com.graphium.clock.data.model.TimerModel
import com.graphium.clock.service.TimerActionReceiver
import com.graphium.clock.service.TimerService
import com.graphium.clock.util.TimerPersistence

/**
 * Timers. The on-screen countdown is a CountDownTimer, which stops while the device sleeps, so
 * every running timer also has an exact alarm for its end time that wakes the device and rings
 * it (TimerActionReceiver.ACTION_EXPIRED). Timers are saved, so that they survive the process
 * being killed and a reboot.
 */
object TimerManager {
    private val _timers = mutableListOf<TimerModel>()
    val timers: List<TimerModel> get() = _timers

    private val runningTimers = mutableMapOf<Long, CountDownTimer>()
    private var listener: TimerListener? = null
    private var restored = false

    interface TimerListener {
        fun onTimerUpdated(timer: TimerModel)
        fun onTimerRemoved(timer: TimerModel)
        fun onTimerAdded(timer: TimerModel)
    }

    fun setListener(listener: TimerListener?) {
        this.listener = listener
    }

    /** Loads saved timers once per process, and restarts the running ones. */
    fun restore(context: Context) {
        if (restored) return
        restored = true
        _timers.clear()
        _timers.addAll(TimerPersistence.loadTimers(context))
        val now = System.currentTimeMillis()
        for (timer in _timers) {
            if (timer.isRunning) {
                timer.remainingTimeMillis = timer.endTimeMillis - now
                if (timer.remainingTimeMillis <= 0) {
                    onExpired(context, timer.id)
                } else {
                    startTimerInternal(context, timer)
                    updateNotification(context, timer)
                }
            } else if (timer.isFinished) {
                updateNotification(context, timer)
            }
        }
    }

    private fun save(context: Context) {
        TimerPersistence.saveTimers(context, _timers)
    }

    fun addTimer(context: Context, timer: TimerModel) {
        _timers.add(timer)
        if (timer.isRunning) {
            startTimerInternal(context, timer)
        }
        save(context)
        listener?.onTimerAdded(timer)
    }

    fun removeTimer(context: Context, timer: TimerModel) {
        stopTimerInternal(context, timer.id)
        _timers.remove(timer)
        save(context)
        stopNotification(context, timer)
        listener?.onTimerRemoved(timer)
    }

    fun toggleTimer(context: Context, timerId: Long) {
        val timer = _timers.find { it.id == timerId } ?: return
        if (timer.isFinished) {
            timer.isFinished = false
            timer.isRunning = false
            timer.remainingTimeMillis = timer.totalTimeMillis
            stopTimerInternal(context, timer.id)
        } else {
            timer.isRunning = !timer.isRunning
            if (timer.isRunning) {
                startTimerInternal(context, timer)
            } else {
                stopTimerInternal(context, timer.id)
            }
        }
        TimerService.clearDismissed(timer.id)
        save(context)
        updateNotification(context, timer)
        listener?.onTimerUpdated(timer)
    }

    fun addMinute(context: Context, timerId: Long) {
        val timer = _timers.find { it.id == timerId } ?: return
        TimerService.clearDismissed(timer.id)
        timer.totalTimeMillis += 60000
        if (timer.isFinished) {
            // "+1 min" on a ringing timer: run it for one more minute.
            timer.isFinished = false
            timer.isRunning = true
            timer.remainingTimeMillis = 60000
        } else {
            timer.remainingTimeMillis += 60000
        }
        if (timer.isRunning) {
            startTimerInternal(context, timer)
        }
        save(context)
        updateNotification(context, timer)
        listener?.onTimerUpdated(timer)
    }

    fun resetTimer(context: Context, timerId: Long) {
        val timer = _timers.find { it.id == timerId } ?: return
        timer.remainingTimeMillis = timer.totalTimeMillis
        timer.isRunning = false
        timer.isFinished = false
        stopTimerInternal(context, timer.id)
        TimerService.clearDismissed(timer.id)
        save(context)
        stopNotification(context, timer)
        listener?.onTimerUpdated(timer)
    }

    fun updateTimerLabel(context: Context, timerId: Long, newLabel: String) {
        val timer = _timers.find { it.id == timerId } ?: return
        timer.label = newLabel.ifBlank { "Timer" }
        save(context)
        listener?.onTimerUpdated(timer)
    }

    /** A timer reached zero: from its countdown, or from its alarm while the device slept. */
    fun onExpired(context: Context, timerId: Long) {
        val timer = _timers.find { it.id == timerId } ?: return
        if (timer.isFinished) return
        stopTimerInternal(context, timerId)
        timer.isFinished = true
        timer.isRunning = false
        timer.remainingTimeMillis = 0
        save(context)

        val intent = Intent(context, TimerService::class.java).apply {
            action = TimerService.ACTION_FINISHED
            putExtra(TimerService.EXTRA_TIME_REMAINING, "00:00")
            putExtra(TimerService.EXTRA_IS_PAUSED, true)
            putExtra(TimerService.EXTRA_TIMER_ID, timer.id)
        }
        val needsForeground = timer.isRunning || timer.isFinished
        runCatching {
            if (needsForeground) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
        listener?.onTimerUpdated(timer)
    }

    private fun startTimerInternal(context: Context, timer: TimerModel) {
        runningTimers[timer.id]?.cancel()

        val startTime = System.currentTimeMillis()
        val startRemaining = timer.remainingTimeMillis
        timer.endTimeMillis = startTime + startRemaining
        scheduleExpiry(context, timer)

        val appContext = context.applicationContext
        val countDownTimer = object : CountDownTimer(Long.MAX_VALUE, 100) {
            private var lastNotificationTime = 0L

            override fun onTick(millisUntilFinished: Long) {
                timer.remainingTimeMillis = timer.endTimeMillis - System.currentTimeMillis()
                if (timer.remainingTimeMillis <= 0) {
                    onExpired(appContext, timer.id)
                    return
                }

                listener?.onTimerUpdated(timer)

                val currentTime = System.currentTimeMillis()
                if (currentTime - lastNotificationTime >= 1000) {
                    updateNotification(appContext, timer)
                    lastNotificationTime = currentTime
                }
            }

            override fun onFinish() {}
        }
        runningTimers[timer.id] = countDownTimer
        countDownTimer.start()
    }

    private fun stopTimerInternal(context: Context, timerId: Long) {
        runningTimers[timerId]?.cancel()
        runningTimers.remove(timerId)
        context.getSystemService(AlarmManager::class.java).cancel(expiryPendingIntent(context, timerId))
    }

    private fun scheduleExpiry(context: Context, timer: TimerModel) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        // Elapsed time, so that changing the clock doesn't move the end of a timer.
        val at = SystemClock.elapsedRealtime() + timer.remainingTimeMillis
        val pi = expiryPendingIntent(context, timer.id)
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
        }
    }

    private fun expiryPendingIntent(context: Context, timerId: Long): PendingIntent {
        val intent = Intent(context, TimerActionReceiver::class.java).apply {
            action = TimerActionReceiver.ACTION_EXPIRED + "." + timerId
            putExtra(TimerService.EXTRA_TIMER_ID, timerId)
        }
        return PendingIntent.getBroadcast(context, requestCode(timerId), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun requestCode(id: Long) = (id xor (id ushr 32)).toInt()

    private fun updateNotification(context: Context, timer: TimerModel) {
        val absMillis = Math.abs(timer.remainingTimeMillis)
        val seconds = (absMillis / 1000) % 60
        val minutes = (absMillis / (1000 * 60)) % 60
        val hours = (absMillis / (1000 * 60 * 60))
        var timeString = if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
        if (timer.remainingTimeMillis < 0) {
            timeString = "-$timeString"
        }

        val intent = Intent(context, TimerService::class.java).apply {
            action = TimerService.ACTION_START
            putExtra(TimerService.EXTRA_TIME_REMAINING, timeString)
            putExtra(TimerService.EXTRA_IS_PAUSED, !timer.isRunning)
            putExtra(TimerService.EXTRA_TIMER_ID, timer.id)
            putExtra(TimerService.EXTRA_IS_FINISHED, timer.isFinished)
        }
        val needsForeground = timer.isRunning || timer.isFinished
        runCatching {
            if (needsForeground) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private fun stopNotification(context: Context, timer: TimerModel) {
        val intent = Intent(context, TimerService::class.java).apply {
            action = TimerService.ACTION_STOP
            putExtra(TimerService.EXTRA_TIMER_ID, timer.id)
        }
        runCatching { context.startService(intent) }
        val notificationId = (timer.id % Int.MAX_VALUE).toInt() + TimerService.NOTIFICATION_ID_BASE
        runCatching {
            context.getSystemService(android.app.NotificationManager::class.java)?.cancel(notificationId)
        }
    }
}
