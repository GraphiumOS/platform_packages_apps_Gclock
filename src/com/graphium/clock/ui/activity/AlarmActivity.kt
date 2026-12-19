package com.graphium.clock.ui.activity

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.graphium.clock.R
import com.graphium.clock.data.AlarmManager
import com.graphium.clock.data.SettingsManager
import com.graphium.clock.service.AlarmActionReceiver
import com.graphium.clock.ui.theme.GraphiumClockTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class AlarmActivity : ComponentActivity() {

    private val finishReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            finish()
        }
    }

    private var alarmId = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SettingsManager.init(this)
        enableEdgeToEdge()

        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON,
        )

        registerReceiver(
            finishReceiver,
            IntentFilter(AlarmActionReceiver.ACTION_FINISH_ALARM_ACTIVITY),
            Context.RECEIVER_NOT_EXPORTED,
        )

        alarmId = intent.getLongExtra(AlarmManager.EXTRA_ALARM_ID, -1)
        val alarm = AlarmManager.findAlarm(alarmId)
        val alarmLabel = alarm?.label?.takeIf { it.isNotEmpty() } ?: getString(R.string.alarm_default_label)

        val next = AlarmManager.getAlarms()
            .filter { it.isEnabled }
            .minByOrNull { AlarmManager.nextTrigger(it) }
        val nextAlarmText = if (next != null) {
            getString(
                R.string.next_alarm,
                AlarmManager.formatDayAndTime(this, AlarmManager.nextTrigger(next)),
            )
        } else {
            getString(R.string.no_upcoming_alarms)
        }

        val snoozeMinutes = SettingsManager.snoozeDuration.coerceAtLeast(1)

        // Back must not leave the alarm ringing with no screen to stop it.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })

        setContent {
            GraphiumClockTheme(
                dynamicColor = SettingsManager.dynamicColorEnabled,
                forceDark = true,
            ) {
                AlarmRingingScreen(
                    label = alarmLabel,
                    nextAlarmText = nextAlarmText,
                    snoozeMinutes = snoozeMinutes,
                    onSnooze = { sendAction(AlarmActionReceiver.ACTION_SNOOZE) },
                    onDismiss = { sendAction(AlarmActionReceiver.ACTION_DISMISS) },
                )
            }
        }
    }

    private fun sendAction(action: String) {
        sendBroadcast(
            Intent(this, AlarmActionReceiver::class.java).apply {
                this.action = action
                putExtra(AlarmManager.EXTRA_ALARM_ID, alarmId)
            },
        )
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { unregisterReceiver(finishReceiver) }
    }
}

@Composable
private fun AlarmRingingScreen(
    label: String,
    nextAlarmText: String,
    snoozeMinutes: Int,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val is24h = DateFormat.is24HourFormat(context)
    val timeText = remember(nowMillis / 1000L, is24h) {
        SimpleDateFormat(if (is24h) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(nowMillis))
    }
    val amPmText = remember(nowMillis / 1000L, is24h) {
        if (is24h) "" else SimpleDateFormat("a", Locale.getDefault()).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis / 60_000L) {
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(nowMillis))
    }

    val pulse = rememberInfiniteTransition(label = "alarmAura")
    val auraScale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "auraScale",
    )
    val auraAlpha by pulse.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "auraAlpha",
    )

    val primary = MaterialTheme.colorScheme.primary
    val bg = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        bg,
                        bg,
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top label badge
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            // Center breathing aura + giant clock
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(300.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val baseR = size.minDimension * 0.38f
                    drawCircle(
                        color = primary.copy(alpha = auraAlpha * 0.5f),
                        radius = baseR * auraScale * 1.25f,
                    )
                    drawCircle(
                        color = primary.copy(alpha = auraAlpha),
                        radius = baseR * auraScale,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 76.sp,
                                lineHeight = 80.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (amPmText.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = amPmText,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                    ) {
                        Text(
                            text = nextAlarmText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Bottom slide-to-act pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = context.getString(R.string.alarm_slide_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(14.dp))
                ExpressiveSlideToActPill(
                    snoozeLabel = "Snooze ${snoozeMinutes}m",
                    dismissLabel = "Dismiss",
                    onSnooze = onSnooze,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun ExpressiveSlideToActPill(
    snoozeLabel: String,
    dismissLabel: String,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    var fired by remember { mutableStateOf(false) }
    var wasPastTrigger by remember { mutableStateOf(false) }

    val trackHeight = 88.dp
    val thumbSize = 72.dp
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(trackHeight)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .semantics {
                contentDescription = "$snoozeLabel or $dismissLabel"
                customActions = listOf(
                    CustomAccessibilityAction(snoozeLabel) {
                        if (!fired) {
                            fired = true
                            onSnooze()
                        }
                        true
                    },
                    CustomAccessibilityAction(dismissLabel) {
                        if (!fired) {
                            fired = true
                            onDismiss()
                        }
                        true
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val maxOffsetPx = with(density) {
            ((maxWidth - thumbSize) / 2f - 8.dp).toPx().coerceAtLeast(1f)
        }
        val progress = (offsetX.value / maxOffsetPx).coerceIn(-1f, 1f)
        val labelAlpha = (1f - abs(progress) * 0.7f).coerceIn(0.2f, 1f)

        // End direction labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.alpha(labelAlpha),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = snoozeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.alpha(labelAlpha),
            ) {
                Text(
                    text = dismissLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Draggable center thumb
        val neutralThumb = MaterialTheme.colorScheme.onSurface
        val snoozeThumb = MaterialTheme.colorScheme.tertiary
        val dismissThumb = MaterialTheme.colorScheme.primary
        val thumbBg = when {
            progress < -0.02f -> lerp(neutralThumb, snoozeThumb, -progress)
            progress > 0.02f -> lerp(neutralThumb, dismissThumb, progress)
            else -> neutralThumb
        }
        val thumbIconTint = MaterialTheme.colorScheme.surface

        val draggableState = rememberDraggableState { delta ->
            if (fired) return@rememberDraggableState
            scope.launch {
                val next = (offsetX.value + delta).coerceIn(-maxOffsetPx, maxOffsetPx)
                offsetX.snapTo(next)
                val past = abs(next) >= maxOffsetPx * 0.70f
                if (past && !wasPastTrigger) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                wasPastTrigger = past
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(thumbBg)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = draggableState,
                    onDragStopped = {
                        if (fired) return@draggable
                        val current = offsetX.value
                        if (abs(current) >= maxOffsetPx * 0.70f) {
                            fired = true
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            val isLeft = current < 0f
                            scope.launch {
                                offsetX.animateTo(if (isLeft) -maxOffsetPx else maxOffsetPx, spring(stiffness = 600f))
                                if (isLeft) onSnooze() else onDismiss()
                            }
                        } else {
                            wasPastTrigger = false
                            scope.launch {
                                offsetX.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = 480f))
                            }
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                progress < -0.08f -> Icon(
                    imageVector = Icons.Rounded.Snooze,
                    contentDescription = "Snooze",
                    tint = thumbIconTint,
                    modifier = Modifier.size(28.dp),
                )
                progress > 0.08f -> Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Dismiss",
                    tint = thumbIconTint,
                    modifier = Modifier.size(28.dp),
                )
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = null,
                        tint = thumbIconTint,
                        modifier = Modifier.size(20.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = thumbIconTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
