package com.graphium.clock.service

import android.app.*
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.graphium.clock.R
import com.graphium.clock.ui.activity.MainActivity

class StopwatchService : Service() {

    companion object {
        const val CHANNEL_ID = "stopwatch_channel"
        const val NOTIFICATION_ID = 2000
        
        const val ACTION_UPDATE = "ACTION_UPDATE"
        const val ACTION_STOP = "ACTION_STOP"
        const val ACTION_TOGGLE = "ACTION_TOGGLE"
        const val ACTION_RESET = "ACTION_RESET"
        const val ACTION_LAP = "ACTION_LAP"
        
        const val EXTRA_ELAPSED_TIME = "EXTRA_ELAPSED_TIME"
        const val EXTRA_IS_RUNNING = "EXTRA_IS_RUNNING"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val elapsedTime = intent?.getLongExtra(EXTRA_ELAPSED_TIME, 0L) ?: 0L
        val isRunning = intent?.getBooleanExtra(EXTRA_IS_RUNNING, false) ?: false

        if (action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val timeString = formatTime(elapsedTime)
        val notification = createNotification(timeString, isRunning)

        if (isRunning) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                } else {
                    @Suppress("DEPRECATION")
                    startForeground(NOTIFICATION_ID, notification)
                }
            } catch (_: Exception) {
                runCatching { getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification) }
            }
        } else {
            // Paused stopwatch: detach from foreground so the user can swipe-dismiss it cleanly.
            stopForeground(STOP_FOREGROUND_DETACH)
            runCatching { getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification) }
        }

        return START_NOT_STICKY
    }

    private fun formatTime(millis: Long): String {
        val hundredths = (millis / 10) % 100
        val seconds = (millis / 1000) % 60
        val minutes = (millis / (1000 * 60)) % 60
        val hours = (millis / (1000 * 60 * 60))
        return if (hours > 0) {
            String.format("%d:%02d:%02d.%02d", hours, minutes, seconds, hundredths)
        } else {
            String.format("%02d:%02d.%02d", minutes, seconds, hundredths)
        }
    }

    private fun createNotification(timeString: String, isRunning: Boolean): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val toggleIntent = Intent(this, StopwatchActionReceiver::class.java).apply { action = ACTION_TOGGLE }
        val togglePendingIntent = PendingIntent.getBroadcast(this, 1, toggleIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val resetIntent = Intent(this, StopwatchActionReceiver::class.java).apply { action = ACTION_RESET }
        val resetPendingIntent = PendingIntent.getBroadcast(this, 2, resetIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val lapIntent = Intent(this, StopwatchActionReceiver::class.java).apply { action = ACTION_LAP }
        val lapPendingIntent = PendingIntent.getBroadcast(this, 3, lapIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Stopwatch")
            .setContentText(timeString)
            .setSmallIcon(R.drawable.ic_stopwatch)
            .setOngoing(isRunning)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)

        if (!isRunning) {
            val dismissIntent = Intent(this, StopwatchService::class.java).apply { action = ACTION_STOP }
            val dismissPendingIntent = PendingIntent.getService(
                this, 4, dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setDeleteIntent(dismissPendingIntent)
        }

        builder.addAction(
            if (isRunning) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            if (isRunning) "Stop" else "Start",
            togglePendingIntent
        )

        if (isRunning) {
            builder.addAction(android.R.drawable.ic_input_add, "Lap", lapPendingIntent)
        } else {
            builder.addAction(android.R.drawable.ic_menu_revert, "Reset", resetPendingIntent)
        }

        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Stopwatch Service Channel",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }
}
