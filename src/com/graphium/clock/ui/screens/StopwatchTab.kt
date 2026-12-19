package com.graphium.clock.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.graphium.clock.data.StopwatchManager
import com.graphium.clock.data.model.LapModel
import com.graphium.clock.data.model.StopwatchModel
import com.graphium.clock.ui.components.ClockCircleIconButton
import com.graphium.clock.ui.components.ClockSectionHeader
import com.graphium.clock.ui.components.ClockTopHeader
import com.graphium.clock.ui.components.segmentedCardShape
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StopwatchTab(
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val initial = StopwatchManager.getStopwatch()
    var elapsedMs by remember { mutableLongStateOf(initial.elapsedTimeMillis) }
    var isRunning by remember { mutableStateOf(initial.isRunning) }
    var laps by remember { mutableStateOf(initial.laps.toList()) }

    DisposableEffect(Unit) {
        val listener = object : StopwatchManager.StopwatchListener {
            override fun onStopwatchUpdated(stopwatch: StopwatchModel) {
                elapsedMs = stopwatch.elapsedTimeMillis
                isRunning = stopwatch.isRunning
                laps = stopwatch.laps.toList()
            }

            override fun onLapAdded() {
                laps = StopwatchManager.getStopwatch().laps.toList()
            }
        }
        StopwatchManager.setListener(listener)
        onDispose { StopwatchManager.setListener(null) }
    }

    val hasTime = elapsedMs > 0L
    val fastestLapId = remember(laps) {
        if (laps.size >= 2) laps.minByOrNull { it.lapTimeMillis }?.lapNumber else null
    }
    val slowestLapId = remember(laps) {
        if (laps.size >= 2) laps.maxByOrNull { it.lapTimeMillis }?.lapNumber else null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ClockTopHeader(
            title = "Stopwatch",
            subtitle = when {
                isRunning -> "Running"
                hasTime -> "Paused"
                else -> "Ready"
            },
            onSettingsClick = onOpenSettings,
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = 140.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "stopwatch_hero") {
                StopwatchDialCard(
                    elapsedMs = elapsedMs,
                    isRunning = isRunning,
                    currentLapElapsedMs = if (laps.isNotEmpty()) {
                        (elapsedMs - laps.first().totalTimeMillis).coerceAtLeast(0L)
                    } else null,
                    hasTime = hasTime,
                    onToggle = { StopwatchManager.toggleStopwatch(context) },
                    onLap = { StopwatchManager.lap(context) },
                    onReset = { StopwatchManager.resetStopwatch(context) },
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            if (laps.isNotEmpty()) {
                item(key = "laps_header") {
                    ClockSectionHeader(title = "Laps (${laps.size})")
                }

                itemsIndexed(
                    items = laps,
                    key = { _, lap -> lap.lapNumber },
                ) { index, lap ->
                    LapRowCard(
                        lap = lap,
                        shape = segmentedCardShape(index, laps.size),
                        isFastest = lap.lapNumber == fastestLapId,
                        isSlowest = lap.lapNumber == slowestLapId,
                    )
                }
            }
        }
    }
}

@Composable
private fun StopwatchDialCard(
    elapsedMs: Long,
    isRunning: Boolean,
    currentLapElapsedMs: Long?,
    hasTime: Boolean,
    onToggle: () -> Unit,
    onLap: () -> Unit,
    onReset: () -> Unit,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val activeColor = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val dotColor = MaterialTheme.colorScheme.tertiary

    val sweepFraction = ((elapsedMs % 60_000L) / 60_000f).coerceIn(0f, 1f)

    val (mainText, centisText) = remember(elapsedMs) {
        val hundredths = (elapsedMs / 10L) % 100L
        val seconds = (elapsedMs / 1000L) % 60L
        val minutes = (elapsedMs / 60_000L) % 60L
        val hours = elapsedMs / 3_600_000L
        val main = if (hours > 0L) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
        main to String.format(Locale.getDefault(), ".%02d", hundredths)
    }

    val primaryCorner by animateDpAsState(
        targetValue = if (isRunning) 20.dp else 32.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
        label = "swBtnCorner",
    )
    val primaryBg by animateColorAsState(
        targetValue = if (isRunning) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primary,
        animationSpec = spring(stiffness = 400f),
        label = "swBtnBg",
    )
    val primaryFg by animateColorAsState(
        targetValue = if (isRunning) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimary,
        animationSpec = spring(stiffness = 400f),
        label = "swBtnFg",
    )

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(238.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 11.dp.toPx()
                    val inset = strokePx / 2f + 6.dp.toPx()
                    val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                    val topLeft = Offset(inset, inset)

                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                    if (hasTime) {
                        drawArc(
                            color = activeColor,
                            startAngle = -90f,
                            sweepAngle = 360f * sweepFraction,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                        val angle = (sweepFraction * 360.0 - 90.0) * PI / 180.0
                        val r = arcSize.width / 2f
                        val cx = size.width / 2f + (cos(angle) * r).toFloat()
                        val cy = size.height / 2f + (sin(angle) * r).toFloat()
                        drawCircle(
                            color = dotColor,
                            radius = 6.dp.toPx(),
                            center = Offset(cx, cy),
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = mainText,
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = centisText,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                    if (currentLapElapsedMs != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = "Lap ${formatLapTime(currentLapElapsedMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Reset button
                if (hasTime) {
                    ClockCircleIconButton(
                        icon = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset stopwatch",
                        onClick = onReset,
                        size = 54.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                }

                // Morphing Start / Pause button
                Button(
                    onClick = onToggle,
                    shape = RoundedCornerShape(primaryCorner),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryBg,
                        contentColor = primaryFg,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRunning) "Pause" else if (hasTime) "Resume" else "Start",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                // Lap button while running
                if (isRunning) {
                    FilledTonalButton(
                        onClick = onLap,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.height(54.dp),
                    ) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lap", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun LapRowCard(
    lap: LapModel,
    shape: androidx.compose.ui.graphics.Shape,
    isFastest: Boolean,
    isSlowest: Boolean,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = when {
                    isFastest -> MaterialTheme.colorScheme.tertiaryContainer
                    isSlowest -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                },
            ) {
                Text(
                    text = String.format(Locale.getDefault(), "#%02d", lap.lapNumber),
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isFastest -> MaterialTheme.colorScheme.onTertiaryContainer
                        isSlowest -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "+${formatLapTime(lap.lapTimeMillis)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (isFastest || isSlowest) {
                    Text(
                        text = if (isFastest) "Fastest lap" else "Slowest lap",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFastest) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                    )
                }
            }
            Text(
                text = formatLapTime(lap.totalTimeMillis),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatLapTime(millis: Long): String {
    val hundredths = (millis / 10L) % 100L
    val seconds = (millis / 1000L) % 60L
    val minutes = (millis / 60_000L) % 60L
    val hours = millis / 3_600_000L
    return if (hours > 0L) {
        String.format(Locale.getDefault(), "%d:%02d:%02d.%02d", hours, minutes, seconds, hundredths)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d.%02d", minutes, seconds, hundredths)
    }
}
