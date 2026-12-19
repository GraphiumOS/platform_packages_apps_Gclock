package com.graphium.clock.data

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.graphium.clock.data.model.LapModel
import com.graphium.clock.data.model.StopwatchModel
import com.graphium.clock.service.StopwatchService

object StopwatchManager {
    private var stopwatch = StopwatchModel()
    private val handler = Handler(Looper.getMainLooper())
    private var listener: StopwatchListener? = null
    
    private var startTime = 0L
    private var timeAtPause = 0L

    interface StopwatchListener {
        fun onStopwatchUpdated(stopwatch: StopwatchModel)
        fun onLapAdded()
    }

    fun setListener(listener: StopwatchListener?) {
        this.listener = listener
        listener?.onStopwatchUpdated(stopwatch)
    }

    fun getStopwatch() = stopwatch

    fun toggleStopwatch(context: Context) {
        if (stopwatch.isRunning) {
            pauseStopwatch(context)
        } else {
            startStopwatch(context)
        }
    }

    private fun startStopwatch(context: Context) {
        if (stopwatch.isRunning) return
        
        stopwatch.isRunning = true
        startTime = System.currentTimeMillis() - stopwatch.elapsedTimeMillis
        
        handler.post(updateRunnable(context))
        updateNotification(context)
        listener?.onStopwatchUpdated(stopwatch)
    }

    private fun pauseStopwatch(context: Context) {
        if (!stopwatch.isRunning) return
        
        stopwatch.isRunning = false
        handler.removeCallbacksAndMessages(null)
        updateNotification(context)
        listener?.onStopwatchUpdated(stopwatch)
    }

    fun resetStopwatch(context: Context) {
        stopwatch.isRunning = false
        stopwatch.elapsedTimeMillis = 0L
        stopwatch.laps.clear()
        handler.removeCallbacksAndMessages(null)
        stopNotification(context)
        listener?.onStopwatchUpdated(stopwatch)
    }

    fun lap(context: Context) {
        if (!stopwatch.isRunning) return
        
        val lastTotalTime = if (stopwatch.laps.isEmpty()) 0L else stopwatch.laps.first().totalTimeMillis
        val lapTime = stopwatch.elapsedTimeMillis - lastTotalTime
        val newLap = LapModel(
            lapNumber = stopwatch.laps.size + 1,
            lapTimeMillis = lapTime,
            totalTimeMillis = stopwatch.elapsedTimeMillis
        )
        stopwatch.laps.add(0, newLap) // Add at beginning to show latest first
        listener?.onLapAdded()
        listener?.onStopwatchUpdated(stopwatch)
    }

    private fun updateRunnable(context: Context) = object : Runnable {
        private var lastNotifyTime = 0L
        override fun run() {
            if (stopwatch.isRunning) {
                stopwatch.elapsedTimeMillis = System.currentTimeMillis() - startTime
                listener?.onStopwatchUpdated(stopwatch)
                
                val currentTime = System.currentTimeMillis()
                if (currentTime - lastNotifyTime >= 1000) {
                    updateNotification(context)
                    lastNotifyTime = currentTime
                }
                handler.postDelayed(this, 10)
            }
        }
    }

    private fun updateNotification(context: Context) {
        val intent = Intent(context, StopwatchService::class.java).apply {
            action = StopwatchService.ACTION_UPDATE
            putExtra(StopwatchService.EXTRA_ELAPSED_TIME, stopwatch.elapsedTimeMillis)
            putExtra(StopwatchService.EXTRA_IS_RUNNING, stopwatch.isRunning)
        }
        runCatching {
            if (stopwatch.isRunning && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private fun stopNotification(context: Context) {
        val intent = Intent(context, StopwatchService::class.java).apply {
            action = StopwatchService.ACTION_STOP
        }
        runCatching { context.startService(intent) }
        runCatching {
            context.getSystemService(android.app.NotificationManager::class.java)
                ?.cancel(StopwatchService.NOTIFICATION_ID)
        }
    }
}
