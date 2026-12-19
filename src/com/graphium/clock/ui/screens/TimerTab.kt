package com.graphium.clock.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.graphium.clock.data.TimerManager
import com.graphium.clock.data.model.TimerModel
import com.graphium.clock.ui.components.ClockCircleIconButton
import com.graphium.clock.ui.components.ClockTopHeader
import java.util.Locale
import kotlin.math.abs

@Composable
fun TimerTab(
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var tickVersion by remember { mutableIntStateOf(0) }
    var timersSnapshot by remember { mutableStateOf(TimerManager.timers.toList()) }
    var addingNew by remember { mutableStateOf(TimerManager.timers.isEmpty()) }
    var inputDigits by remember { mutableStateOf("") }
    var renamingTimer by remember { mutableStateOf<TimerModel?>(null) }

    DisposableEffect(Unit) {
        val listener = object : TimerManager.TimerListener {
            override fun onTimerUpdated(timer: TimerModel) {
                timersSnapshot = TimerManager.timers.map { it.copy() }
                tickVersion++
            }

            override fun onTimerRemoved(timer: TimerModel) {
                timersSnapshot = TimerManager.timers.map { it.copy() }
                if (timersSnapshot.isEmpty()) addingNew = true
                tickVersion++
            }

            override fun onTimerAdded(timer: TimerModel) {
                timersSnapshot = TimerManager.timers.map { it.copy() }
                addingNew = false
                tickVersion++
            }
        }
        TimerManager.setListener(listener)
        timersSnapshot = TimerManager.timers.map { it.copy() }
        if (timersSnapshot.isEmpty()) addingNew = true
        onDispose { TimerManager.setListener(null) }
    }

    val showingSetup = addingNew || timersSnapshot.isEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ClockTopHeader(
                title = "Timer",
                subtitle = if (timersSnapshot.isNotEmpty()) {
                    val running = timersSnapshot.count { it.isRunning }
                    if (running > 0) "$running running" else "${timersSnapshot.size} timer${if (timersSnapshot.size == 1) "" else "s"}"
                } else null,
                onSettingsClick = onOpenSettings,
            )

            AnimatedContent(
                targetState = showingSetup,
                label = "timerMode",
                modifier = Modifier.weight(1f),
            ) { isSetup ->
                if (isSetup) {
                    TimerSetupContent(
                        inputDigits = inputDigits,
                        canCancel = timersSnapshot.isNotEmpty(),
                        onAddDigit = { digit ->
                            if (!(inputDigits.length >= 6 && digit != "00") &&
                                !(inputDigits.length >= 5 && digit == "00")
                            ) {
                                val next = inputDigits + digit
                                if (next.length <= 6) {
                                    val cleaned = next.toLongOrNull()?.toString() ?: ""
                                    inputDigits = if (cleaned == "0") "" else cleaned
                                }
                            }
                        },
                        onBackspace = {
                            if (inputDigits.isNotEmpty()) {
                                inputDigits = inputDigits.dropLast(1)
                            }
                        },
                        onPreset = { presetDigits ->
                            inputDigits = presetDigits
                        },
                        onCancel = {
                            inputDigits = ""
                            addingNew = false
                        },
                        onStart = {
                            val totalMs = parseDigitsToMillis(inputDigits)
                            if (totalMs > 0L) {
                                val timer = TimerModel(
                                    totalTimeMillis = totalMs,
                                    remainingTimeMillis = totalMs,
                                    label = "Timer",
                                )
                                TimerManager.addTimer(context, timer)
                                inputDigits = ""
                                addingNew = false
                            }
                        },
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 176.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = timersSnapshot,
                            key = { it.id },
                        ) { timer ->
                            // Depend on tickVersion for live ring/text updates
                            @Suppress("UNUSED_EXPRESSION")
                            tickVersion
                            ActiveTimerCard(
                                timer = timer,
                                onToggle = {
                                    if (timer.isFinished || timer.remainingTimeMillis < 0) {
                                        TimerManager.removeTimer(context, TimerManager.timers.firstOrNull { it.id == timer.id } ?: timer)
                                    } else {
                                        TimerManager.toggleTimer(context, timer.id)
                                    }
                                },
                                onAddMinute = { TimerManager.addMinute(context, timer.id) },
                                onReset = { TimerManager.resetTimer(context, timer.id) },
                                onDelete = {
                                    TimerManager.removeTimer(context, TimerManager.timers.firstOrNull { it.id == timer.id } ?: timer)
                                },
                                onRename = { renamingTimer = timer },
                            )
                        }
                    }
                }
            }
        }

        if (!showingSetup) {
            FloatingActionButton(
                onClick = {
                    inputDigits = ""
                    addingNew = true
                },
                shape = RoundedCornerShape(22.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 20.dp, bottom = 104.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add timer",
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }

    renamingTimer?.let { timer ->
        var draft by remember(timer.id) { mutableStateOf(timer.label) }
        AlertDialog(
            onDismissRequest = { renamingTimer = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Timer label") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Pasta, Workout, Tea…") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    TimerManager.updateTimerLabel(context, timer.id, draft.trim())
                    renamingTimer = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingTimer = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun TimerSetupContent(
    inputDigits: String,
    canCancel: Boolean,
    onAddDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onPreset: (String) -> Unit,
    onCancel: () -> Unit,
    onStart: () -> Unit,
) {
    val longVal = inputDigits.toLongOrNull() ?: 0L
    val padded = String.format(Locale.US, "%06d", longVal)
    val h = padded.substring(0, 2)
    val m = padded.substring(2, 4)
    val s = padded.substring(4, 6)
    val hasInput = longVal > 0L

    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)

    val presets = remember {
        listOf(
            "1m" to "100",
            "5m" to "500",
            "10m" to "1000",
            "15m" to "1500",
            "30m" to "3000",
            "1h" to "10000",
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, bottom = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Expressive duration readout card
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp, horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.Bottom,
            ) {
                TimeUnitDisplay(value = h, unit = "h", color = if (h != "00") activeColor else inactiveColor)
                Spacer(modifier = Modifier.width(12.dp))
                TimeUnitDisplay(
                    value = m,
                    unit = "m",
                    color = if (m != "00" || h != "00") activeColor else inactiveColor,
                )
                Spacer(modifier = Modifier.width(12.dp))
                TimeUnitDisplay(
                    value = s,
                    unit = "s",
                    color = if (hasInput) activeColor else inactiveColor,
                )
            }
        }

        // Quick preset pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            presets.forEach { (label, digits) ->
                val selected = inputDigits == digits
                Surface(
                    onClick = { onPreset(digits) },
                    shape = RoundedCornerShape(50),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
        }

        // Pixel expressive keypad grid (4 rows x 3 cols)
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("00", "0", "DEL"),
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { key ->
                        val isBackspace = key == "DEL"
                        Surface(
                            onClick = { if (isBackspace) onBackspace() else onAddDigit(key) },
                            shape = RoundedCornerShape(24.dp),
                            color = if (isBackspace) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(62.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isBackspace) {
                                    Icon(
                                        imageVector = Icons.Rounded.Backspace,
                                        contentDescription = "Backspace",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(22.dp),
                                    )
                                } else {
                                    Text(
                                        text = key,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Start / Cancel action row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (canCancel) {
                FilledTonalButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.height(54.dp),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(12.dp))
            }
            Button(
                onClick = onStart,
                enabled = hasInput,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Start timer", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun TimeUnitDisplay(
    value: String,
    unit: String,
    color: androidx.compose.ui.graphics.Color,
) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = value,
            style = MaterialTheme.typography.displayMedium.copy(
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = color,
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.titleMedium,
            color = color.copy(alpha = 0.78f),
            modifier = Modifier.padding(start = 2.dp, bottom = 7.dp),
        )
    }
}

@Composable
private fun ActiveTimerCard(
    timer: TimerModel,
    onToggle: () -> Unit,
    onAddMinute: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
    onRename: () -> Unit,
) {
    val isAlert = timer.isFinished || timer.remainingTimeMillis <= 0L
    val pulse = rememberInfiniteTransition(label = "timerPulse")
    val alertAlpha by pulse.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "alertAlpha",
    )

    val cardColor by animateColorAsState(
        targetValue = if (isAlert) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = alertAlpha + 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(stiffness = 400f),
        label = "timerCardColor",
    )

    val progress = if (timer.totalTimeMillis > 0L && timer.remainingTimeMillis > 0L) {
        (timer.remainingTimeMillis.toFloat() / timer.totalTimeMillis.toFloat()).coerceIn(0f, 1f)
    } else if (isAlert) {
        1f
    } else {
        0f
    }

    val ringTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val ringActiveColor = if (isAlert) {
        MaterialTheme.colorScheme.error
    } else if (timer.isRunning) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = cardColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header row: editable label + close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onRename,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = timer.label.ifBlank { "Timer" },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit label",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                ClockCircleIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Delete timer",
                    onClick = onDelete,
                    size = 36.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Expressive circular countdown ring
            Box(
                modifier = Modifier.size(198.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 12.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    val topLeft = Offset(inset, inset)
                    drawArc(
                        color = ringTrackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = ringActiveColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatTimerRemaining(timer.remainingTimeMillis),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (isAlert) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when {
                            isAlert -> "Time's up!"
                            timer.isRunning -> "of ${formatTimerRemaining(timer.totalTimeMillis)}"
                            else -> "Paused"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Controls row: +1:00, Play/Pause/Stop, Reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = onAddMinute,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("+1:00", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = onToggle,
                    shape = RoundedCornerShape(50),
                    colors = if (isAlert) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        )
                    } else if (timer.isRunning) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(
                        imageVector = when {
                            isAlert -> Icons.Rounded.Stop
                            timer.isRunning -> Icons.Rounded.Pause
                            else -> Icons.Rounded.PlayArrow
                        },
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isAlert -> "Stop"
                            timer.isRunning -> "Pause"
                            else -> "Resume"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                if (!isAlert) {
                    ClockCircleIconButton(
                        icon = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset timer",
                        onClick = onReset,
                        size = 48.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                }
            }
        }
    }
}

private fun parseDigitsToMillis(digits: String): Long {
    val longVal = digits.toLongOrNull() ?: 0L
    val padded = String.format(Locale.US, "%06d", longVal)
    val h = padded.substring(0, 2).toLong()
    val m = padded.substring(2, 4).toLong()
    val s = padded.substring(4, 6).toLong()
    return (h * 3600L + m * 60L + s) * 1000L
}

private fun formatTimerRemaining(millis: Long): String {
    val absMillis = abs(millis)
    val seconds = (absMillis / 1000L) % 60L
    val minutes = (absMillis / 60_000L) % 60L
    val hours = absMillis / 3_600_000L
    val core = if (hours > 0L) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
    return if (millis < 0L) "-$core" else core
}
