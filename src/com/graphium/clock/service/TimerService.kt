package com.graphium.clock.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.graphium.clock.R
import com.graphium.clock.data.SettingsManager
import com.graphium.clock.ui.activity.MainActivity

class TimerService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    companion object {
        const val CHANNEL_ID = "timer_ongoing_channel_v2"
        const val CHANNEL_FINISHED_ID = "timer_finished_channel_v2"
        const val NOTIFICATION_ID_BASE = 3000
        
        const val ACTION_START = "ACTION_START"
        const val ACTION_PAUSE = "ACTION_PAUSE"
        const val ACTION_RESUME = "ACTION_RESUME"
        const val ACTION_ADD_1_MIN = "ACTION_ADD_1_MIN"
        const val ACTION_STOP = "ACTION_STOP"
        const val ACTION_DISMISS = "ACTION_DISMISS"
        const val ACTION_FINISHED = "ACTION_FINISHED"
        
        const val EXTRA_TIME_REMAINING = "EXTRA_TIME_REMAINING"
        const val EXTRA_IS_PAUSED = "EXTRA_IS_PAUSED"
        const val EXTRA_TIMER_ID = "EXTRA_TIMER_ID"
        const val EXTRA_IS_FINISHED = "EXTRA_IS_FINISHED"

        private val activeTimerIds = mutableSetOf<Long>()
        private val runningTimerIds = mutableSetOf<Long>()
        private val finishedTimerIds = mutableSetOf<Long>()
        private val alertedTimerIds = mutableSetOf<Long>()
        private val dismissedNotificationTimerIds = mutableSetOf<Long>()
        private var foregroundTimerId: Long = -1L

        fun clearDismissed(timerId: Long) {
            dismissedNotificationTimerIds.remove(timerId)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val timeRemaining = intent?.getStringExtra(EXTRA_TIME_REMAINING) ?: "00:00"
        val isPaused = intent?.getBooleanExtra(EXTRA_IS_PAUSED, false) ?: false
        val timerId = intent?.getLongExtra(EXTRA_TIMER_ID, -1L) ?: -1L
        val isFinishedExtra = intent?.getBooleanExtra(EXTRA_IS_FINISHED, false) ?: false

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (action == ACTION_STOP || action == ACTION_DISMISS) {
            activeTimerIds.remove(timerId)
            runningTimerIds.remove(timerId)
            finishedTimerIds.remove(timerId)
            alertedTimerIds.remove(timerId)
            if (action == ACTION_DISMISS) {
                dismissedNotificationTimerIds.add(timerId)
            } else {
                dismissedNotificationTimerIds.remove(timerId)
            }
            if (timerId != -1L) {
                notificationManager.cancel((timerId % Int.MAX_VALUE).toInt() + NOTIFICATION_ID_BASE)
            }

            if (finishedTimerIds.isEmpty()) {
                stopRinging()
            }

            if (activeTimerIds.isEmpty()) {
                foregroundTimerId = -1L
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            } else if (timerId == foregroundTimerId) {
                foregroundTimerId = runningTimerIds.firstOrNull()
                    ?: finishedTimerIds.firstOrNull()
                    ?: -1L
                if (foregroundTimerId == -1L) {
                    stopForeground(STOP_FOREGROUND_DETACH)
                } else {
                    val nextTimerId = foregroundTimerId
                    val updateIntent = Intent(this, TimerService::class.java).apply {
                        this.action = ACTION_START
                        putExtra(EXTRA_TIMER_ID, nextTimerId)
                    }
                    runCatching { startService(updateIntent) }
                }
                return START_NOT_STICKY
            } else {
                return START_NOT_STICKY
            }
        }

        if (timerId != -1L) {
            // If the user swiped away a running timer notification, don't spam-repost it on
            // every 1-second tick; re-show only when it finishes (ACTION_FINISHED).
            if (action != ACTION_FINISHED && dismissedNotificationTimerIds.contains(timerId)) {
                return START_NOT_STICKY
            }
            if (action == ACTION_FINISHED) {
                dismissedNotificationTimerIds.remove(timerId)
            }
            activeTimerIds.add(timerId)
            if (action == ACTION_FINISHED || isFinishedExtra) {
                finishedTimerIds.add(timerId)
                runningTimerIds.remove(timerId)
            } else {
                finishedTimerIds.remove(timerId)
                alertedTimerIds.remove(timerId)
                if (isPaused) {
                    runningTimerIds.remove(timerId)
                } else {
                    runningTimerIds.add(timerId)
                }
            }

            if (finishedTimerIds.isEmpty()) {
                stopRinging()
            }
        }

        var showAlert = false
        if (action == ACTION_FINISHED) {
            if (!alertedTimerIds.contains(timerId)) {
                alertedTimerIds.add(timerId)
                showAlert = true
            }
            startRinging()
        }

        val notificationId = (timerId % Int.MAX_VALUE).toInt() + NOTIFICATION_ID_BASE
        val isFinished = finishedTimerIds.contains(timerId)
        val notification = createNotification(timeRemaining, isPaused, timerId, isFinished, showAlert)
        val needsForeground = !isPaused || isFinished

        if (needsForeground) {
            if (foregroundTimerId == -1L || !activeTimerIds.contains(foregroundTimerId)) {
                foregroundTimerId = timerId
            }
            if (foregroundTimerId == timerId) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        startForeground(notificationId, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                    } else {
                        @Suppress("DEPRECATION")
                        startForeground(notificationId, notification)
                    }
                } catch (e: Exception) {
                    runCatching { notificationManager.notify(notificationId, notification) }
                }
            } else {
                runCatching { notificationManager.notify(notificationId, notification) }
            }
        } else {
            // Paused timer: detach from foreground if no other timer is running or ringing so
            // the user can cleanly swipe-dismiss it in Notification Center.
            if (foregroundTimerId == timerId) {
                val nextFg = runningTimerIds.firstOrNull() ?: finishedTimerIds.firstOrNull() ?: -1L
                foregroundTimerId = nextFg
                if (nextFg == -1L) {
                    stopForeground(STOP_FOREGROUND_DETACH)
                }
            }
            runCatching { notificationManager.notify(notificationId, notification) }
        }

        return START_NOT_STICKY
    }

    private fun startRinging() {
        if (mediaPlayer != null) return // Already ringing

        if (SettingsManager.timerSoundEnabled) {
            try {
                val alarmUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
                    ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
                
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(this@TimerService, alarmUri)
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    isLooping = true
                    prepare()
                    start()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        if (SettingsManager.timerVibrationEnabled) {
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }

            val pattern = longArrayOf(0, 500, 500)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        }
    }

    private fun stopRinging() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        vibrator?.cancel()
        vibrator = null
    }

    private fun createNotification(timeRemaining: String, isPaused: Boolean, timerId: Long, isFinished: Boolean, showAlert: Boolean): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val requestCodeBase = (timerId % Int.MAX_VALUE).toInt()

        val add1MinIntent = Intent(this, TimerActionReceiver::class.java).apply {
            action = ACTION_ADD_1_MIN
            putExtra(EXTRA_TIMER_ID, timerId)
        }
        val add1MinPendingIntent = PendingIntent.getBroadcast(this, requestCodeBase + 1, add1MinIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val dismissIntent = Intent(this, TimerActionReceiver::class.java).apply {
            action = ACTION_DISMISS
            putExtra(EXTRA_TIMER_ID, timerId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            this, requestCodeBase + 5, dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (isFinished) CHANNEL_FINISHED_ID else CHANNEL_ID
        val builder = NotificationCompat.Builder(this, channelId)
            .setContentTitle(if (isFinished) "Timer Finished" else "Timer")
            .setContentText(timeRemaining)
            .setSmallIcon(R.drawable.ic_timer)
            .setOngoing(!isPaused || isFinished)
            .setOnlyAlertOnce(true)
            .setPriority(if (isFinished) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
            .setCategory(if (isFinished) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(pendingIntent)
            .setDeleteIntent(dismissPendingIntent)

        if (isFinished) {
            builder.setFullScreenIntent(pendingIntent, true)
            
            val stopIntent = Intent(this, TimerActionReceiver::class.java).apply {
                action = ACTION_STOP
                putExtra(EXTRA_TIMER_ID, timerId)
            }
            val stopPendingIntent = PendingIntent.getBroadcast(this, requestCodeBase + 4, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPendingIntent)
        } else {
            val pauseResumeAction = if (isPaused) {
                val resumeIntent = Intent(this, TimerActionReceiver::class.java).apply { 
                    action = ACTION_RESUME
                    putExtra(EXTRA_TIMER_ID, timerId)
                }
                val resumePendingIntent = PendingIntent.getBroadcast(this, requestCodeBase + 2, resumeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                NotificationCompat.Action(android.R.drawable.ic_media_play, "Resume", resumePendingIntent)
            } else {
                val pauseIntent = Intent(this, TimerActionReceiver::class.java).apply { 
                    action = ACTION_PAUSE 
                    putExtra(EXTRA_TIMER_ID, timerId)
                }
                val pausePendingIntent = PendingIntent.getBroadcast(this, requestCodeBase + 3, pauseIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                NotificationCompat.Action(android.R.drawable.ic_media_pause, "Pause", pausePendingIntent)
            }
            builder.addAction(pauseResumeAction)
                .addAction(android.R.drawable.ic_input_add, "+1 min", add1MinPendingIntent)
        }

        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Timer Ongoing",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
            }
            manager?.createNotificationChannel(serviceChannel)

            val finishedChannel = NotificationChannel(
                CHANNEL_FINISHED_ID,
                "Timer Finished",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
                setShowBadge(true)
            }
            manager?.createNotificationChannel(finishedChannel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopRinging()
    }
}
