package com.graphium.clock.ui.activity

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.graphium.clock.data.BedtimeReminder
import com.graphium.clock.data.SettingsManager
import com.graphium.clock.ui.components.AlarmSoundPickerSheet
import com.graphium.clock.ui.components.ClockCircleIconButton
import com.graphium.clock.ui.components.ClockGradientBackground
import com.graphium.clock.ui.components.ClockSectionHeader
import com.graphium.clock.ui.components.ClockSwitch
import com.graphium.clock.ui.components.segmentedCardShape
import com.graphium.clock.ui.theme.GraphiumClockTheme
import kotlin.math.roundToInt

class SettingsActivity : ComponentActivity() {

    private val ringtoneTitleState = mutableStateOf("Default")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SettingsManager.init(this)
        enableEdgeToEdge()

        ringtoneTitleState.value = SettingsManager.getRingtoneName(this)
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxAlarmVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1)
        val initialVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
        if (SettingsManager.alarmVolume != initialVolume) {
            SettingsManager.alarmVolume = initialVolume
        }

        setContent {
            var themeMode by remember { mutableStateOf(SettingsManager.themeMode) }
            var dynamicColor by remember { mutableStateOf(SettingsManager.dynamicColorEnabled) }
            var alarmVolume by remember { mutableIntStateOf(initialVolume) }
            var snoozeDuration by remember { mutableIntStateOf(SettingsManager.snoozeDuration) }
            var weekStart by remember { mutableIntStateOf(SettingsManager.weekStart) }
            var bedtimeEnabled by remember { mutableStateOf(SettingsManager.bedtimeEnabled) }
            var bedtimeHours by remember { mutableIntStateOf(SettingsManager.bedtimeHours) }
            var timerSound by remember { mutableStateOf(SettingsManager.timerSoundEnabled) }
            var timerVibration by remember { mutableStateOf(SettingsManager.timerVibrationEnabled) }
            val ringtoneTitle by ringtoneTitleState

            var showAlarmSoundPicker by remember { mutableStateOf(false) }
            var showThemeDialog by remember { mutableStateOf(false) }
            var showSnoozeDialog by remember { mutableStateOf(false) }
            var showWeekStartDialog by remember { mutableStateOf(false) }
            var showBedtimeHoursDialog by remember { mutableStateOf(false) }

            GraphiumClockTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor,
            ) {
                ClockGradientBackground {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Top bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ClockCircleIconButton(
                                icon = Icons.Rounded.ArrowBack,
                                contentDescription = "Back",
                                onClick = { finish() },
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .navigationBarsPadding(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 32.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            // Appearance
                            item { ClockSectionHeader("Appearance") }
                            item {
                                val count = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 2 else 1
                                SettingsValueRow(
                                    icon = Icons.Rounded.Contrast,
                                    title = "Theme",
                                    subtitle = themeMode.label,
                                    shape = segmentedCardShape(0, count),
                                    onClick = { showThemeDialog = true },
                                )
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                item {
                                    SettingsSwitchRow(
                                        icon = Icons.Rounded.Palette,
                                        title = "Dynamic wallpaper color",
                                        subtitle = "Tint clock surfaces using system Monet colors",
                                        checked = dynamicColor,
                                        shape = segmentedCardShape(1, 2),
                                        onCheckedChange = {
                                            dynamicColor = it
                                            SettingsManager.dynamicColorEnabled = it
                                        },
                                    )
                                }
                            }

                            item { Spacer(modifier = Modifier.height(14.dp)) }

                            // Alarm Settings
                            item { ClockSectionHeader("Alarm") }
                            item {
                                Surface(
                                    shape = segmentedCardShape(0, 3),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.VolumeUp,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Spacer(modifier = Modifier.width(14.dp))
                                            Text(
                                                text = "Alarm volume",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = "${((alarmVolume * 100f) / maxAlarmVolume).roundToInt()}%",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Slider(
                                            value = alarmVolume.toFloat(),
                                            onValueChange = { raw ->
                                                val vol = raw.roundToInt().coerceIn(0, maxAlarmVolume)
                                                if (vol != alarmVolume) {
                                                    alarmVolume = vol
                                                    SettingsManager.alarmVolume = vol
                                                    audioManager.setStreamVolume(
                                                        AudioManager.STREAM_ALARM,
                                                        vol,
                                                        AudioManager.FLAG_PLAY_SOUND,
                                                    )
                                                }
                                            },
                                            valueRange = 0f..maxAlarmVolume.toFloat(),
                                            steps = (maxAlarmVolume - 1).coerceAtLeast(0),
                                        )
                                    }
                                }
                            }
                            item {
                                SettingsValueRow(
                                    icon = Icons.Rounded.MusicNote,
                                    title = "Default alarm sound",
                                    subtitle = ringtoneTitle,
                                    shape = segmentedCardShape(1, 3),
                                    onClick = { showAlarmSoundPicker = true },
                                )
                            }
                            item {
                                SettingsValueRow(
                                    icon = Icons.Rounded.Snooze,
                                    title = "Snooze duration",
                                    subtitle = "$snoozeDuration minutes",
                                    shape = segmentedCardShape(2, 3),
                                    onClick = { showSnoozeDialog = true },
                                )
                            }

                            item { Spacer(modifier = Modifier.height(14.dp)) }

                            // General
                            item { ClockSectionHeader("General") }
                            item {
                                SettingsValueRow(
                                    icon = Icons.Rounded.Event,
                                    title = "Start week on",
                                    subtitle = weekStartLabel(weekStart),
                                    shape = segmentedCardShape(0, 1),
                                    onClick = { showWeekStartDialog = true },
                                )
                            }

                            item { Spacer(modifier = Modifier.height(14.dp)) }

                            // Bedtime
                            item { ClockSectionHeader("Bedtime") }
                            item {
                                SettingsSwitchRow(
                                    icon = Icons.Rounded.Bedtime,
                                    title = "Bedtime reminder",
                                    subtitle = "Notify before your next scheduled alarm",
                                    checked = bedtimeEnabled,
                                    shape = segmentedCardShape(0, 2),
                                    onCheckedChange = {
                                        bedtimeEnabled = it
                                        SettingsManager.bedtimeEnabled = it
                                        BedtimeReminder.schedule(this@SettingsActivity)
                                    },
                                )
                            }
                            item {
                                SettingsValueRow(
                                    icon = Icons.Rounded.Schedule,
                                    title = "Remind me",
                                    subtitle = "$bedtimeHours hours before the alarm",
                                    enabled = bedtimeEnabled,
                                    shape = segmentedCardShape(1, 2),
                                    onClick = { showBedtimeHoursDialog = true },
                                )
                            }

                            item { Spacer(modifier = Modifier.height(14.dp)) }

                            // Timer
                            item { ClockSectionHeader("Timer") }
                            item {
                                SettingsSwitchRow(
                                    icon = Icons.Rounded.Notifications,
                                    title = "Timer sound",
                                    subtitle = "Play alert sound when timer finishes",
                                    checked = timerSound,
                                    shape = segmentedCardShape(0, 2),
                                    onCheckedChange = {
                                        timerSound = it
                                        SettingsManager.timerSoundEnabled = it
                                    },
                                )
                            }
                            item {
                                SettingsSwitchRow(
                                    icon = Icons.Rounded.Vibration,
                                    title = "Timer vibration",
                                    subtitle = "Vibrate when timer finishes",
                                    checked = timerVibration,
                                    shape = segmentedCardShape(1, 2),
                                    onCheckedChange = {
                                        timerVibration = it
                                        SettingsManager.timerVibrationEnabled = it
                                    },
                                )
                            }
                        }
                    }
                }

                if (showAlarmSoundPicker) {
                    AlarmSoundPickerSheet(
                        currentUri = SettingsManager.alarmSoundUri,
                        onDismiss = { showAlarmSoundPicker = false },
                        onSelect = { uri, title ->
                            SettingsManager.alarmSoundUri = uri
                            ringtoneTitleState.value = title
                            showAlarmSoundPicker = false
                        },
                    )
                }

                if (showThemeDialog) {
                    SettingsChoiceDialog(
                        title = "Theme",
                        options = SettingsManager.ClockThemeMode.entries.map { it to it.label },
                        selected = themeMode,
                        onDismiss = { showThemeDialog = false },
                        onSelect = {
                            themeMode = it
                            SettingsManager.themeMode = it
                            showThemeDialog = false
                        },
                    )
                }

                if (showSnoozeDialog) {
                    SettingsChoiceDialog(
                        title = "Snooze duration",
                        options = listOf(5, 10, 15, 20, 30).map { it to "$it minutes" },
                        selected = snoozeDuration,
                        onDismiss = { showSnoozeDialog = false },
                        onSelect = {
                            snoozeDuration = it
                            SettingsManager.snoozeDuration = it
                            showSnoozeDialog = false
                        },
                    )
                }

                if (showWeekStartDialog) {
                    SettingsChoiceDialog(
                        title = "Start week on",
                        options = listOf(1 to "Sunday", 2 to "Monday", 7 to "Saturday"),
                        selected = weekStart,
                        onDismiss = { showWeekStartDialog = false },
                        onSelect = {
                            weekStart = it
                            SettingsManager.weekStart = it
                            showWeekStartDialog = false
                        },
                    )
                }

                if (showBedtimeHoursDialog) {
                    SettingsChoiceDialog(
                        title = "Remind me",
                        options = listOf(6, 7, 8, 9).map { it to "$it hours before the alarm" },
                        selected = bedtimeHours,
                        onDismiss = { showBedtimeHoursDialog = false },
                        onSelect = {
                            bedtimeHours = it
                            SettingsManager.bedtimeHours = it
                            BedtimeReminder.schedule(this@SettingsActivity)
                            showBedtimeHoursDialog = false
                        },
                    )
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        BedtimeReminder.schedule(this)
    }
}

private fun weekStartLabel(value: Int): String = when (value) {
    1 -> "Sunday"
    7 -> "Saturday"
    else -> "Monday"
}

@Composable
private fun SettingsValueRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    shape: Shape,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    shape: Shape,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            ClockSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun <T> SettingsChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { (value, label) ->
                    val isSelected = value == selected
                    Surface(
                        onClick = { onSelect(value) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
