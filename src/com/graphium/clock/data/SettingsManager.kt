package com.graphium.clock.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.media.RingtoneManager
import android.net.Uri

@SuppressLint("StaticFieldLeak")
object SettingsManager {


    private const val PREF_NAME = "clock_settings"
    
    // Keys
    private const val KEY_ALARM_VOLUME = "alarm_volume"
    private const val KEY_SNOOZE_DURATION = "snooze_duration"
    private const val KEY_WEEK_START = "week_start"
    private const val KEY_TIMER_SOUND = "timer_sound"
    private const val KEY_TIMER_VIBRATION = "timer_vibration"
    private const val KEY_ALARM_SOUND_URI = "alarm_sound_uri"
    private const val KEY_BEDTIME_ENABLED = "bedtime_enabled"
    private const val KEY_BEDTIME_HOURS = "bedtime_hours"
    private const val KEY_THEME_MODE = "clock_theme_mode"
    private const val KEY_DYNAMIC_COLOR = "clock_dynamic_color"
    private const val KEY_ANALOG_CLOCK = "clock_analog_style"

    enum class ClockThemeMode(val label: String) {
        SYSTEM("System"),
        LIGHT("Light"),
        DARK("Dark"),
        AMOLED("AMOLED Black"),
    }


    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        if (!::prefs.isInitialized) {
            prefs = Prefs.get(context, PREF_NAME)
        }
    }

    var alarmVolume: Int
        get() = prefs.getInt(KEY_ALARM_VOLUME, 70)
        set(value) = prefs.edit().putInt(KEY_ALARM_VOLUME, value).apply()

    var snoozeDuration: Int
        get() = prefs.getString(KEY_SNOOZE_DURATION, "10")?.toIntOrNull() ?: 10
        set(value) = prefs.edit().putString(KEY_SNOOZE_DURATION, value.toString()).apply()

    var weekStart: Int
        get() = prefs.getString(KEY_WEEK_START, "2")?.toIntOrNull() ?: 2 // Default to Monday
        set(value) = prefs.edit().putString(KEY_WEEK_START, value.toString()).apply()

    var timerSoundEnabled: Boolean
        get() = prefs.getBoolean(KEY_TIMER_SOUND, true)
        set(value) = prefs.edit().putBoolean(KEY_TIMER_SOUND, value).apply()

    var timerVibrationEnabled: Boolean
        get() = prefs.getBoolean(KEY_TIMER_VIBRATION, true)
        set(value) = prefs.edit().putBoolean(KEY_TIMER_VIBRATION, value).apply()

    var alarmSoundUri: String?
        get() = prefs.getString(KEY_ALARM_SOUND_URI, null)
        set(value) = prefs.edit().putString(KEY_ALARM_SOUND_URI, value).apply()

    var bedtimeEnabled: Boolean
        get() = prefs.getBoolean(KEY_BEDTIME_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_BEDTIME_ENABLED, value).apply()

    var bedtimeHours: Int
        get() = prefs.getString(KEY_BEDTIME_HOURS, "8")?.toIntOrNull() ?: 8
        set(value) = prefs.edit().putString(KEY_BEDTIME_HOURS, value.toString()).apply()

    var themeMode: ClockThemeMode
        get() {
            val saved = prefs.getString(KEY_THEME_MODE, ClockThemeMode.SYSTEM.name)
            return ClockThemeMode.entries.firstOrNull { it.name == saved } ?: ClockThemeMode.SYSTEM
        }
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value.name).apply()

    var dynamicColorEnabled: Boolean
        get() = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
        set(value) = prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, value).apply()

    var analogClockStyle: Boolean
        get() = prefs.getBoolean(KEY_ANALOG_CLOCK, false)
        set(value) = prefs.edit().putBoolean(KEY_ANALOG_CLOCK, value).apply()

    fun getRingtoneName(context: Context, uriString: String? = null): String {
        return try {
            val targetUriString = uriString ?: alarmSoundUri
            val uri = if (targetUriString.isNullOrEmpty()) {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            } else {
                Uri.parse(targetUriString)
            }

            // A sound picked from the files has its file name as its name.
            val fileName = if (uri.scheme == "content" && uri.authority?.startsWith("media") != true &&
                uri.authority != "settings"
            ) {
                context.contentResolver.query(
                    uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null,
                )?.use { if (it.moveToFirst()) it.getString(0)?.substringBeforeLast('.') else null }
            } else null
            fileName ?: RingtoneManager.getRingtone(context, uri)?.getTitle(context) ?: "Default"
        } catch (e: Exception) {
            "Default"
        }
    }
}