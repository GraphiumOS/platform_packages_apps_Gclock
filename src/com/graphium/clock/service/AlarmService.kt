package com.graphium.clock.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.graphium.clock.R
import com.graphium.clock.data.AlarmManager
import com.graphium.clock.data.SettingsManager
import com.graphium.clock.data.model.AlarmModel
import com.graphium.clock.ui.activity.AlarmActivity

class AlarmService : Service() {
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private var repeatCount = 0

    private var torchCameraId: String? = null
    private var torchOn = false
    private val flashRunnable = object : Runnable {
        override fun run() {
            setTorch(!torchOn)
            handler.postDelayed(this, 500)
        }
    }

    private var volume = 0f
    private var targetVolume = 1f
    private val rampRunnable = object : Runnable {
        override fun run() {
            volume = (volume + targetVolume / 30).coerceAtMost(targetVolume)
            mediaPlayer?.setVolume(volume, volume)
            if (volume < targetVolume) handler.postDelayed(this, 1000)
        }
    }

    /** "Silence after": stops ringing, and rings again later for "Repeat missed alarms". */
    private val silenceRunnable = Runnable {
        val alarm = AlarmManager.findAlarm(ringingAlarmId)
        if (alarm != null && repeatCount < maxRepeats(alarm)) {
            AlarmManager.snooze(this, alarm.id, repeatCount + 1)
        }
        stopSelf()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val alarmId = intent?.getLongExtra(AlarmManager.EXTRA_ALARM_ID, -1L) ?: -1L
        val alarm = AlarmManager.findAlarm(alarmId)
        if (intent == null || alarm == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val label = alarm.label.ifEmpty { getString(R.string.alarm_default_label) }
        showNotification(alarmId, "$label  ${AlarmManager.formatTime(this, alarm)}")

        ringingAlarmId = alarmId
        repeatCount = intent.getIntExtra(AlarmManager.EXTRA_REPEAT_COUNT, 0)
        startRinging(alarm)

        handler.removeCallbacks(silenceRunnable)
        if (alarm.silenceAfter > 0) {
            handler.postDelayed(silenceRunnable, alarm.silenceAfter * 60_000L)
        }

        // Never restart: a restarted service has no alarm and would ring forever.
        return START_NOT_STICKY
    }

    private fun maxRepeats(alarm: AlarmModel) = when (alarm.repeatMissed) {
        "3 times" -> 3
        "5 times" -> 5
        "Indefinitely" -> Int.MAX_VALUE
        else -> 0 // "Once"
    }

    private fun showNotification(alarmId: Long, text: String) {
        val channelId = "alarm_ringing_channel"
        val notificationManager = getSystemService(NotificationManager::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, getString(R.string.channel_alarm_ringing),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(null, null)
                enableVibration(false)
                setBypassDnd(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }

        val requestCode = AlarmManager.requestCode(alarmId)
        val fullScreenIntent = Intent(this, AlarmActivity::class.java).apply {
            putExtra(AlarmManager.EXTRA_ALARM_ID, alarmId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this, requestCode, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(this, AlarmActionReceiver::class.java).apply {
            action = AlarmActionReceiver.ACTION_DISMISS
            putExtra(AlarmManager.EXTRA_ALARM_ID, alarmId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            this, requestCode, dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(this, AlarmActionReceiver::class.java).apply {
            action = AlarmActionReceiver.ACTION_SNOOZE
            putExtra(AlarmManager.EXTRA_ALARM_ID, alarmId)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            this, requestCode, snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(getString(R.string.alarm_default_label))
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .setDeleteIntent(dismissPendingIntent)
            .setOngoing(true)
            .addAction(R.drawable.ic_alarm, getString(R.string.action_dismiss), dismissPendingIntent)
            .addAction(R.drawable.ic_alarm, getString(R.string.action_snooze), snoozePendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startRinging(alarm: AlarmModel) {
        stopRinging()

        if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GraphiumClock:alarm")
        }
        // Released in stopRinging; the timeout only guards against a leak.
        wakeLock?.acquire(60 * 60 * 1000L)

        targetVolume = SettingsManager.alarmVolume / 100f
        volume = if (alarm.gradualVolume) 0f else targetVolume

        val candidates = if (alarm.soundUri == SILENT) emptyList() else listOfNotNull(
            alarm.soundUri?.let { Uri.parse(it) },
            SettingsManager.alarmSoundUri?.let { Uri.parse(it) },
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        ).distinct()
        for (uri in candidates) {
            try {
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(this@AlarmService, uri)
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    isLooping = true
                    prepare()
                    setVolume(volume, volume)
                    start()
                }
                break
            } catch (e: Exception) {
                // E.g. a sound on storage that isn't available before the first unlock.
                Log.w(TAG, "Can't play $uri", e)
                mediaPlayer?.release()
                mediaPlayer = null
            }
        }
        if (alarm.gradualVolume) handler.post(rampRunnable)

        if (alarm.isVibrate) {
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 500, 500), 0),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
            )
        }

        if (alarm.isFlash) startFlash()
    }

    private fun startFlash() {
        try {
            val cm = getSystemService(CameraManager::class.java)
            torchCameraId = cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (torchCameraId != null) handler.post(flashRunnable)
        } catch (e: Exception) {
            Log.w(TAG, "Can't use the flash", e)
        }
    }

    private fun setTorch(on: Boolean) {
        val id = torchCameraId ?: return
        try {
            getSystemService(CameraManager::class.java).setTorchMode(id, on)
            torchOn = on
        } catch (e: Exception) {
            handler.removeCallbacks(flashRunnable)
        }
    }

    private fun stopRinging() {
        handler.removeCallbacks(rampRunnable)
        handler.removeCallbacks(flashRunnable)
        if (torchOn) setTorch(false)
        mediaPlayer?.let {
            try {
                it.stop()
            } catch (e: IllegalStateException) {
                // Not started.
            }
            it.release()
        }
        mediaPlayer = null
        vibrator?.cancel()
        vibrator = null
        wakeLock?.let { if (it.isHeld) it.release() }
    }

    override fun onDestroy() {
        ringingAlarmId = -1L
        handler.removeCallbacks(silenceRunnable)
        stopRinging()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        runCatching { getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
        // Close the alarm screen when the alarm is silenced or dismissed from the notification.
        sendBroadcast(Intent(AlarmActionReceiver.ACTION_FINISH_ALARM_ACTIVITY).setPackage(packageName))
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "AlarmService"
        private const val NOTIFICATION_ID = 1001
        /** Sound of an alarm set silent through AlarmClock.VALUE_RINGTONE_SILENT. */
        const val SILENT = "silent"

        /** The alarm ringing now, or -1. */
        @Volatile
        var ringingAlarmId = -1L
            private set
    }
}
