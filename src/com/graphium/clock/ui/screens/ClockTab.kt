package com.graphium.clock.ui.screens

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.graphium.clock.data.ClockManager
import com.graphium.clock.data.SettingsManager
import com.graphium.clock.data.model.WorldClockModel
import com.graphium.clock.ui.components.ClockCircleIconButton
import com.graphium.clock.ui.components.ClockSectionHeader
import com.graphium.clock.ui.components.ClockTopHeader
import com.graphium.clock.ui.components.segmentedCardShape
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ClockTab(
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var worldClocks by remember { mutableStateOf(ClockManager.getWorldClocks()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var analogMode by remember { mutableStateOf(SettingsManager.analogClockStyle) }
    var showCitySheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = object : ClockManager.ClockListener {
            override fun onWorldClocksUpdated(clocks: List<WorldClockModel>) {
                worldClocks = clocks
            }
        }
        ClockManager.setListener(listener)
        onDispose { ClockManager.setListener(null) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            val toNextSecond = 1000L - (nowMillis % 1000L)
            delay(toNextSecond.coerceAtLeast(100L))
        }
    }

    val is24h = DateFormat.is24HourFormat(context)
    val localTz = TimeZone.getDefault()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ClockTopHeader(
                title = "Clock",
                subtitle = localTz.getDisplayName(localTz.inDaylightTime(Date(nowMillis)), TimeZone.SHORT),
                onSettingsClick = onOpenSettings,
                extraAction = {
                    ClockCircleIconButton(
                        icon = if (analogMode) Icons.Rounded.Schedule else Icons.Rounded.Public,
                        contentDescription = if (analogMode) "Switch to digital" else "Switch to analog",
                        onClick = {
                            analogMode = !analogMode
                            SettingsManager.analogClockStyle = analogMode
                        },
                        containerColor = if (analogMode) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (analogMode) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                },
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 176.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item(key = "local_hero_clock") {
                    LocalHeroClockCard(
                        nowMillis = nowMillis,
                        is24h = is24h,
                        analogMode = analogMode,
                        timeZone = localTz,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                if (worldClocks.isNotEmpty()) {
                    item(key = "world_clocks_header") {
                        ClockSectionHeader(title = "World Clocks (${worldClocks.size})")
                    }

                    itemsIndexed(
                        items = worldClocks,
                        key = { _, item -> item.timeZoneId },
                    ) { index, clock ->
                        WorldClockCard(
                            clock = clock,
                            nowMillis = nowMillis,
                            is24h = is24h,
                            shape = segmentedCardShape(index, worldClocks.size),
                            onDelete = { ClockManager.removeWorldClock(context, clock.timeZoneId) },
                        )
                    }
                } else {
                    item(key = "world_clocks_empty") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 22.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Add world cities",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Tap + to track time zones around the globe",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCitySheet = true },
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
                contentDescription = "Add world clock",
                modifier = Modifier.size(26.dp),
            )
        }
    }

    if (showCitySheet) {
        CityPickerBottomSheet(
            nowMillis = nowMillis,
            is24h = is24h,
            existingIds = worldClocks.map { it.timeZoneId }.toSet(),
            onDismiss = { showCitySheet = false },
            onSelect = { model ->
                ClockManager.addWorldClock(context, model.city, model.timeZoneId)
                showCitySheet = false
            },
        )
    }
}

@Composable
private fun LocalHeroClockCard(
    nowMillis: Long,
    is24h: Boolean,
    analogMode: Boolean,
    timeZone: TimeZone,
) {
    val cal = remember(nowMillis) {
        Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
    }
    val dateStr = remember(cal.get(Calendar.DAY_OF_YEAR), cal.get(Calendar.YEAR)) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMillis))
    }
    val seconds = cal.get(Calendar.SECOND)
    val hour24 = cal.get(Calendar.HOUR_OF_DAY)
    val minute = cal.get(Calendar.MINUTE)
    val mainTime = if (is24h) {
        String.format(Locale.getDefault(), "%02d:%02d", hour24, minute)
    } else {
        val h12 = if (hour24 % 12 == 0) 12 else hour24 % 12
        String.format(Locale.getDefault(), "%d:%02d", h12, minute)
    }
    val amPm = if (is24h) "" else if (hour24 < 12) "AM" else "PM"

    // Follows the theme picked in the app, which can differ from the system's
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glassShape = RoundedCornerShape(32.dp)
    val glassFill =
        if (isDark) listOf(Color(0x6B0A0D12), Color(0x4D141922))
        else listOf(Color(0x4DFFFFFF), Color(0x26DCE6F5))
    val glassStroke = if (isDark) Color(0x45FFFFFF) else Color(0x6BFFFFFF)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(glassShape)
            // From the bottom right to the top left, as in the widget
            .background(
                Brush.linearGradient(
                    colors = glassFill,
                    start = Offset.Infinite,
                    end = Offset.Zero,
                ),
            )
            .border(1.25.dp, glassStroke, glassShape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedContent(
                targetState = analogMode,
                label = "clockHeroStyle",
            ) { isAnalog ->
                if (isAnalog) {
                    PixelAnalogClockFace(
                        hour = cal.get(Calendar.HOUR),
                        minute = minute,
                        second = seconds,
                        modifier = Modifier.size(196.dp),
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        // Hours in the accent colour and both numbers bold, as in the widget
                        val accent = MaterialTheme.colorScheme.primary
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = accent)) {
                                    append(mainTime.substringBefore(':'))
                                    append(':')
                                }
                                append(mainTime.substringAfter(':'))
                            },
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 68.sp,
                                lineHeight = 72.sp,
                                fontWeight = FontWeight.Black,
                            ),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(
                            modifier = Modifier.padding(bottom = 10.dp),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            if (amPm.isNotEmpty()) {
                                Text(
                                    text = amPm,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = String.format(Locale.getDefault(), "%02ds", seconds),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                ) {
                    Text(
                        text = timeZone.id.substringAfterLast('/').replace('_', ' '),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PixelAnalogClockFace(
    hour: Int,
    minute: Int,
    second: Int,
    modifier: Modifier = Modifier,
) {
    val dialColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val tickColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val majorTickColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
    val hourHandColor = MaterialTheme.colorScheme.onSurface
    val minuteHandColor = MaterialTheme.colorScheme.primary
    val secondHandColor = MaterialTheme.colorScheme.tertiary

    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(color = dialColor, radius = radius, center = center)
        drawCircle(
            color = majorTickColor.copy(alpha = 0.25f),
            radius = radius - 3.dp.toPx(),
            center = center,
            style = Stroke(width = 2.dp.toPx()),
        )

        // 12 expressive ticks
        for (i in 0 until 12) {
            val angle = (i * 30.0 - 90.0) * PI / 180.0
            val isCardinal = i % 3 == 0
            val outerR = radius - 10.dp.toPx()
            val innerR = radius - (if (isCardinal) 20.dp.toPx() else 15.dp.toPx())
            drawLine(
                color = if (isCardinal) majorTickColor else tickColor,
                start = Offset(
                    center.x + (cos(angle) * innerR).toFloat(),
                    center.y + (sin(angle) * innerR).toFloat(),
                ),
                end = Offset(
                    center.x + (cos(angle) * outerR).toFloat(),
                    center.y + (sin(angle) * outerR).toFloat(),
                ),
                strokeWidth = if (isCardinal) 3.5.dp.toPx() else 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Hour hand
        val hourAngle = (((hour % 12) + minute / 60.0) * 30.0 - 90.0) * PI / 180.0
        drawLine(
            color = hourHandColor,
            start = center,
            end = Offset(
                center.x + (cos(hourAngle) * radius * 0.48f).toFloat(),
                center.y + (sin(hourAngle) * radius * 0.48f).toFloat(),
            ),
            strokeWidth = 6.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Minute hand
        val minAngle = ((minute + second / 60.0) * 6.0 - 90.0) * PI / 180.0
        drawLine(
            color = minuteHandColor,
            start = center,
            end = Offset(
                center.x + (cos(minAngle) * radius * 0.68f).toFloat(),
                center.y + (sin(minAngle) * radius * 0.68f).toFloat(),
            ),
            strokeWidth = 4.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Second hand
        val secAngle = (second * 6.0 - 90.0) * PI / 180.0
        drawLine(
            color = secondHandColor,
            start = center,
            end = Offset(
                center.x + (cos(secAngle) * radius * 0.74f).toFloat(),
                center.y + (sin(secAngle) * radius * 0.74f).toFloat(),
            ),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )

        drawCircle(color = minuteHandColor, radius = 6.dp.toPx(), center = center)
        drawCircle(color = dialColor, radius = 2.5.dp.toPx(), center = center)
    }
}

@Composable
private fun WorldClockCard(
    clock: WorldClockModel,
    nowMillis: Long,
    is24h: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    onDelete: () -> Unit,
) {
    val targetTz = remember(clock.timeZoneId) { TimeZone.getTimeZone(clock.timeZoneId) }
    val defaultTz = TimeZone.getDefault()
    val offsetMillis = targetTz.getOffset(nowMillis) - defaultTz.getOffset(nowMillis)

    val calLocal = Calendar.getInstance(defaultTz).apply { timeInMillis = nowMillis }
    val calTarget = Calendar.getInstance(targetTz).apply { timeInMillis = nowMillis }

    val dayWord = when {
        calTarget.get(Calendar.DAY_OF_YEAR) == calLocal.get(Calendar.DAY_OF_YEAR) &&
            calTarget.get(Calendar.YEAR) == calLocal.get(Calendar.YEAR) -> "Today"
        calTarget.get(Calendar.YEAR) > calLocal.get(Calendar.YEAR) ||
            calTarget.get(Calendar.DAY_OF_YEAR) > calLocal.get(Calendar.DAY_OF_YEAR) -> "Tomorrow"
        else -> "Yesterday"
    }

    val hours = TimeUnit.MILLISECONDS.toHours(offsetMillis.toLong())
    val minutes = abs(TimeUnit.MILLISECONDS.toMinutes(offsetMillis.toLong()) % 60)
    val offsetLabel = when {
        offsetMillis == 0 -> "Same as local time"
        offsetMillis > 0 && minutes == 0L -> "$dayWord, +${hours}h"
        offsetMillis > 0 -> "$dayWord, +${hours}:${String.format(Locale.getDefault(), "%02d", minutes)}h"
        minutes == 0L -> "$dayWord, ${hours}h"
        else -> "$dayWord, ${hours}:${String.format(Locale.getDefault(), "%02d", minutes)}h"
    }

    val timeFmt = remember(clock.timeZoneId, is24h) {
        SimpleDateFormat(if (is24h) "HH:mm" else "h:mm", Locale.getDefault()).apply {
            timeZone = targetTz
        }
    }
    val amPmFmt = remember(clock.timeZoneId) {
        SimpleDateFormat("a", Locale.getDefault()).apply { timeZone = targetTz }
    }
    val timeStr = timeFmt.format(Date(nowMillis))
    val amPm = if (is24h) "" else amPmFmt.format(Date(nowMillis))

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 10.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = clock.city,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = offsetLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = timeStr,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (amPm.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = amPm,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove ${clock.city}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun CityPickerBottomSheet(
    nowMillis: Long,
    is24h: Boolean,
    existingIds: Set<String>,
    onDismiss: () -> Unit,
    onSelect: (WorldClockModel) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val allCities = remember {
        TimeZone.getAvailableIDs()
            .filter { it.contains('/') }
            .map { id ->
                val city = id.substringAfterLast('/').replace('_', ' ')
                val region = id.substringBefore('/').replace('_', ' ')
                WorldClockModel(city = city, timeZoneId = id, country = region)
            }
            .distinctBy { it.city }
            .sortedBy { it.city }
    }

    val filtered = remember(query, allCities) {
        if (query.isBlank()) {
            allCities
        } else {
            allCities.filter {
                it.city.contains(query, ignoreCase = true) ||
                    (it.country?.contains(query, ignoreCase = true) == true) ||
                    it.timeZoneId.contains(query, ignoreCase = true)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = "Add city",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Docked 28dp pill search bar
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search city or region…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
            ) {
                itemsIndexed(
                    items = filtered,
                    key = { _, item -> item.timeZoneId },
                ) { index, city ->
                    val tz = TimeZone.getTimeZone(city.timeZoneId)
                    val fmt = SimpleDateFormat(if (is24h) "HH:mm" else "h:mm a", Locale.getDefault()).apply {
                        timeZone = tz
                    }
                    val alreadyAdded = city.timeZoneId in existingIds
                    Surface(
                        onClick = { if (!alreadyAdded) onSelect(city) },
                        shape = segmentedCardShape(index, filtered.size, outer = 20.dp, inner = 6.dp),
                        color = if (alreadyAdded) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = city.city,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        if (!city.country.isNullOrBlank()) append(city.country).append(" · ")
                                        val offH = tz.getOffset(nowMillis) / 3_600_000.0
                                        append(
                                            if (offH >= 0) {
                                                "UTC+${if (offH % 1.0 == 0.0) offH.toInt() else offH}"
                                            } else {
                                                "UTC${if (offH % 1.0 == 0.0) offH.toInt() else offH}"
                                            },
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = if (alreadyAdded) "Added" else fmt.format(Date(nowMillis)),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (alreadyAdded) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
