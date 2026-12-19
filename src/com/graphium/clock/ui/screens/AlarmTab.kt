package com.graphium.clock.ui.screens

import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.graphium.clock.R
import com.graphium.clock.data.AlarmManager
import com.graphium.clock.data.SettingsManager
import com.graphium.clock.data.model.AlarmModel
import com.graphium.clock.ui.components.AlarmSoundPickerSheet
import com.graphium.clock.ui.components.ClockCircleIconButton
import com.graphium.clock.ui.components.ClockSwitch
import com.graphium.clock.ui.components.ClockTopHeader
import com.graphium.clock.ui.components.segmentedCardShape
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private data class AlarmGroupSection(
    val key: String,
    val alarms: List<AlarmModel>,
)

@Composable
fun AlarmTab(
    onOpenSettings: () -> Unit,
    onSelectionModeChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var alarms by remember { mutableStateOf(AlarmManager.getAlarms()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var collapsedGroups by remember { mutableStateOf(setOf<String>()) }

    // Active sheets / dialogs
    var creatingTimePicker by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<AlarmModel?>(null) }
    var skipToDayAlarm by remember { mutableStateOf<AlarmModel?>(null) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var showPauseRangeForSelection by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val selecting = selectedIds.isNotEmpty()
    LaunchedEffect(selecting) {
        onSelectionModeChanged(selecting)
    }

    BackHandler(enabled = selecting) {
        selectedIds = emptySet()
    }

    DisposableEffect(Unit) {
        val listener = object : AlarmManager.AlarmListener {
            override fun onAlarmsUpdated(updated: List<AlarmModel>) {
                alarms = updated.map { it.copy(daysOfWeek = it.daysOfWeek.toMutableList()) }
                val validIds = updated.map { it.id }.toSet()
                selectedIds = selectedIds.intersect(validIds)
            }
        }
        AlarmManager.setListener(listener)
        onDispose { AlarmManager.setListener(null) }
    }

    // Refresh relative countdown every 20 seconds
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val nextEnabledAlarm = remember(alarms, nowMillis) {
        alarms.filter { it.isEnabled }.minByOrNull { AlarmManager.nextTrigger(it, nowMillis) }
    }

    val hasGroups = remember(alarms) {
        alarms.any { it.groupName().isNotEmpty() }
    }

    val groupSections = remember(alarms, hasGroups) {
        if (!hasGroups) emptyList() else buildAlarmGroups(alarms)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = selecting,
                label = "alarmHeaderMode",
            ) { isSelecting ->
                if (isSelecting) {
                    AlarmSelectionTopBar(
                        selectedCount = selectedIds.size,
                        allSelected = alarms.isNotEmpty() && selectedIds.size == alarms.size,
                        onClose = { selectedIds = emptySet() },
                        onToggleSelectAll = {
                            selectedIds = if (selectedIds.size == alarms.size) {
                                emptySet()
                            } else {
                                alarms.map { it.id }.toSet()
                            }
                        },
                    )
                } else {
                    ClockTopHeader(
                        title = "Alarm",
                        subtitle = if (alarms.isNotEmpty()) {
                            val active = alarms.count { it.isEnabled }
                            "$active of ${alarms.size} active"
                        } else null,
                        onSettingsClick = onOpenSettings,
                    )
                }
            }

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
                if (!selecting) {
                    item(key = "next_alarm_hero") {
                        NextAlarmHeroCard(
                            nextAlarm = nextEnabledAlarm,
                            nowMillis = nowMillis,
                            bedtimeEnabled = SettingsManager.bedtimeEnabled,
                            bedtimeHours = SettingsManager.bedtimeHours,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                if (alarms.isEmpty()) {
                    item(key = "empty_alarms") {
                        EmptyAlarmState(
                            onAddAlarm = { creatingTimePicker = true },
                        )
                    }
                } else if (hasGroups) {
                    itemsIndexed(
                        items = groupSections,
                        key = { _, section -> "group_section_${section.key}" },
                    ) { sectionIdx, section ->
                        if (sectionIdx > 0) Spacer(modifier = Modifier.height(10.dp))
                        AlarmGroupContainerCard(
                            groupKey = section.key,
                            displayName = section.key.ifEmpty { context.getString(R.string.alarm_group_other) },
                            members = section.alarms,
                            nowMillis = nowMillis,
                            collapsed = section.key in collapsedGroups,
                            selecting = selecting,
                            selectedIds = selectedIds,
                            onToggleCollapse = {
                                collapsedGroups = if (section.key in collapsedGroups) {
                                    collapsedGroups - section.key
                                } else {
                                    collapsedGroups + section.key
                                }
                            },
                            onToggleGroupEnabled = { enabled ->
                                AlarmManager.updateAlarms(
                                    context,
                                    section.alarms.map { it.id }.toSet(),
                                ) { it.isEnabled = enabled }
                            },
                            onToggleAlarm = { alarm, enabled ->
                                val updated = alarm.copy(
                                    isEnabled = enabled,
                                    daysOfWeek = alarm.daysOfWeek.toMutableList(),
                                )
                                AlarmManager.updateAlarm(context, updated)
                            },
                            onClickAlarm = { alarm ->
                                if (selecting) {
                                    selectedIds = if (alarm.id in selectedIds) selectedIds - alarm.id else selectedIds + alarm.id
                                } else {
                                    editingAlarm = alarm.copy(daysOfWeek = alarm.daysOfWeek.toMutableList())
                                }
                            },
                            onLongClickAlarm = { alarm ->
                                selectedIds = if (alarm.id in selectedIds) selectedIds - alarm.id else selectedIds + alarm.id
                            },
                            onSkipNext = { alarm -> AlarmManager.skipNext(context, alarm) },
                            onClearSkip = { alarm -> AlarmManager.clearSkip(context, alarm) },
                            onSkipToDay = { alarm -> skipToDayAlarm = alarm },
                        )
                    }
                } else {
                    itemsIndexed(
                        items = alarms,
                        key = { _, alarm -> "alarm_${alarm.id}" },
                    ) { idx, alarm ->
                        val isSelected = alarm.id in selectedIds
                        AlarmCard(
                            alarm = alarm,
                            nowMillis = nowMillis,
                            shape = segmentedCardShape(idx, alarms.size),
                            selecting = selecting,
                            selected = isSelected,
                            onToggle = { enabled ->
                                val updated = alarm.copy(
                                    isEnabled = enabled,
                                    daysOfWeek = alarm.daysOfWeek.toMutableList(),
                                )
                                AlarmManager.updateAlarm(context, updated)
                            },
                            onClick = {
                                if (selecting) {
                                    selectedIds = if (isSelected) selectedIds - alarm.id else selectedIds + alarm.id
                                } else {
                                    editingAlarm = alarm.copy(daysOfWeek = alarm.daysOfWeek.toMutableList())
                                }
                            },
                            onLongClick = {
                                selectedIds = if (isSelected) selectedIds - alarm.id else selectedIds + alarm.id
                            },
                            onSkipNext = { AlarmManager.skipNext(context, alarm) },
                            onClearSkip = { AlarmManager.clearSkip(context, alarm) },
                            onSkipToDay = { skipToDayAlarm = alarm },
                        )
                    }
                }
            }
        }

        // Floating contextual multi-select action bar
        AnimatedVisibility(
            visible = selecting,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            AlarmMultiSelectBar(
                onGroup = { showGroupDialog = true },
                onPause = { showPauseRangeForSelection = true },
                onTurnOn = {
                    val ids = selectedIds
                    selectedIds = emptySet()
                    AlarmManager.updateAlarms(context, ids) { it.isEnabled = true }
                },
                onTurnOff = {
                    val ids = selectedIds
                    selectedIds = emptySet()
                    AlarmManager.updateAlarms(context, ids) { it.isEnabled = false }
                },
                onClearPause = {
                    val ids = selectedIds
                    selectedIds = emptySet()
                    AlarmManager.updateAlarms(context, ids) {
                        it.pauseStartDate = null
                        it.pauseEndDate = null
                    }
                },
                onDelete = { showDeleteConfirm = true },
            )
        }

        // Expressive FAB (hidden during selection)
        AnimatedVisibility(
            visible = !selecting,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 104.dp),
        ) {
            FloatingActionButton(
                onClick = { creatingTimePicker = true },
                shape = RoundedCornerShape(22.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add alarm",
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }

    // Create new alarm time picker
    if (creatingTimePicker) {
        ExpressiveTimePickerDialog(
            initialHour = 7,
            initialMinute = 0,
            onDismiss = { creatingTimePicker = false },
            onConfirm = { hour, minute ->
                creatingTimePicker = false
                val newAlarm = AlarmModel(
                    hour = hour,
                    minute = minute,
                    soundUri = SettingsManager.alarmSoundUri,
                    soundName = SettingsManager.getRingtoneName(context),
                )
                AlarmManager.addAlarm(context, newAlarm)
                editingAlarm = newAlarm.copy(daysOfWeek = newAlarm.daysOfWeek.toMutableList())
            },
        )
    }

    // Edit alarm modal bottom sheet
    editingAlarm?.let { alarm ->
        EditAlarmBottomSheet(
            initialAlarm = alarm,
            onDismiss = { editingAlarm = null },
            onSave = { updated ->
                AlarmManager.updateAlarm(context, updated)
                editingAlarm = null
            },
            onDuplicate = { copySource ->
                val dup = copySource.copy(
                    id = System.currentTimeMillis(),
                    daysOfWeek = copySource.daysOfWeek.toMutableList(),
                )
                AlarmManager.addAlarm(context, dup)
                editingAlarm = null
            },
            onDelete = { target ->
                AlarmManager.removeAlarm(context, target)
                editingAlarm = null
            },
        )
    }

    // Long-press "Skip next" -> Off through chosen day picker
    skipToDayAlarm?.let { alarm ->
        val todayUtcStart = remember {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        }
        val dateState = rememberDatePickerState(
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= todayUtcStart
            },
        )
        DatePickerDialog(
            onDismissRequest = { skipToDayAlarm = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { millis ->
                            AlarmManager.skipThrough(context, alarm, millis)
                        }
                        skipToDayAlarm = null
                    },
                    enabled = dateState.selectedDateMillis != null,
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { skipToDayAlarm = null }) { Text("Cancel") }
            },
        ) {
            DatePicker(
                state = dateState,
                title = {
                    Text(
                        text = context.getString(R.string.alarm_skip_to_day_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                    )
                },
            )
        }
    }

    // Multi-select Group chooser dialog
    if (showGroupDialog) {
        val existingGroups = remember(alarms) {
            alarms.map { it.groupName() }.filter { it.isNotEmpty() }.distinct().sortedBy { it.lowercase() }
        }
        AlertDialog(
            onDismissRequest = {
                showGroupDialog = false
                selectedIds = emptySet()
            },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Assign to group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    existingGroups.forEach { groupName ->
                        Surface(
                            onClick = {
                                val ids = selectedIds
                                showGroupDialog = false
                                selectedIds = emptySet()
                                AlarmManager.updateAlarms(context, ids) { it.group = groupName }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(groupName, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                    Surface(
                        onClick = {
                            showGroupDialog = false
                            showNewGroupDialog = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                text = context.getString(R.string.alarm_group_new),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            val ids = selectedIds
                            showGroupDialog = false
                            selectedIds = emptySet()
                            AlarmManager.updateAlarms(context, ids) { it.group = null }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = context.getString(R.string.alarm_group_none),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = {
                    showGroupDialog = false
                    selectedIds = emptySet()
                }) { Text("Cancel") }
            },
        )
    }

    if (showNewGroupDialog) {
        var groupInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {
                showNewGroupDialog = false
                selectedIds = emptySet()
            },
            shape = RoundedCornerShape(28.dp),
            title = { Text(context.getString(R.string.alarm_group_name_title)) },
            text = {
                OutlinedTextField(
                    value = groupInput,
                    onValueChange = { groupInput = it },
                    placeholder = { Text(context.getString(R.string.alarm_group_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = groupInput.trim()
                        val ids = selectedIds
                        showNewGroupDialog = false
                        selectedIds = emptySet()
                        AlarmManager.updateAlarms(context, ids) { it.group = name.ifEmpty { null } }
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNewGroupDialog = false
                    selectedIds = emptySet()
                }) { Text("Cancel") }
            },
        )
    }

    if (showPauseRangeForSelection) {
        val rangeState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = {
                showPauseRangeForSelection = false
                selectedIds = emptySet()
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val start = rangeState.selectedStartDateMillis
                        val end = rangeState.selectedEndDateMillis
                        val ids = selectedIds
                        showPauseRangeForSelection = false
                        selectedIds = emptySet()
                        if (start != null && end != null) {
                            Toast.makeText(
                                context,
                                context.resources.getQuantityString(R.plurals.alarm_paused_toast, ids.size, ids.size),
                                Toast.LENGTH_SHORT,
                            ).show()
                            AlarmManager.updateAlarms(context, ids) {
                                it.pauseStartDate = start
                                it.pauseEndDate = end
                            }
                        }
                    },
                    enabled = rangeState.selectedStartDateMillis != null && rangeState.selectedEndDateMillis != null,
                ) { Text("Pause") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPauseRangeForSelection = false
                    selectedIds = emptySet()
                }) { Text("Cancel") }
            },
        ) {
            DateRangePicker(
                state = rangeState,
                modifier = Modifier.height(460.dp),
            )
        }
    }

    if (showDeleteConfirm) {
        val ids = selectedIds
        AlertDialog(
            onDismissRequest = {
                showDeleteConfirm = false
                selectedIds = emptySet()
            },
            shape = RoundedCornerShape(28.dp),
            title = { Text(context.getString(R.string.alarm_delete_selected_title)) },
            text = {
                Text(
                    context.resources.getQuantityString(
                        R.plurals.alarm_delete_selected_message,
                        ids.size,
                        ids.size,
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        selectedIds = emptySet()
                        AlarmManager.removeAlarms(context, ids)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    selectedIds = emptySet()
                }) { Text("Cancel") }
            },
        )
    }
}

private fun buildAlarmGroups(alarms: List<AlarmModel>): List<AlarmGroupSection> {
    val grouped = alarms.groupBy { it.groupName() }
    val out = mutableListOf<AlarmGroupSection>()
    for (name in grouped.keys.filter { it.isNotEmpty() }.sortedBy { it.lowercase() }) {
        out += AlarmGroupSection(name, grouped.getValue(name))
    }
    grouped[""]?.let { ungrouped ->
        out += AlarmGroupSection("", ungrouped)
    }
    return out
}

@Composable
private fun AlarmSelectionTopBar(
    selectedCount: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onToggleSelectAll: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClockCircleIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Cancel selection",
                onClick = onClose,
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = "$selectedCount selected",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
                onClick = onToggleSelectAll,
                shape = RoundedCornerShape(50),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SelectAll,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (allSelected) "None" else "All")
            }
        }
    }
}

@Composable
private fun AlarmMultiSelectBar(
    onGroup: () -> Unit,
    onPause: () -> Unit,
    onTurnOn: () -> Unit,
    onTurnOff: () -> Unit,
    onClearPause: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = 10.dp,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MultiSelectPillAction(Icons.Rounded.Folder, "Group", onGroup)
            MultiSelectPillAction(Icons.Rounded.Pause, "Pause", onPause)
            MultiSelectPillAction(Icons.Rounded.AlarmOn, "On", onTurnOn)
            MultiSelectPillAction(Icons.Rounded.AlarmOff, "Off", onTurnOff)
            MultiSelectPillAction(Icons.Rounded.Undo, "Unpause", onClearPause)
            MultiSelectPillAction(
                icon = Icons.Rounded.DeleteOutline,
                label = "Delete",
                onClick = onDelete,
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun MultiSelectPillAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun NextAlarmHeroCard(
    nextAlarm: AlarmModel?,
    nowMillis: Long,
    bedtimeEnabled: Boolean,
    bedtimeHours: Int,
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = if (nextAlarm != null) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (nextAlarm != null) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (nextAlarm != null) Icons.Rounded.AlarmOn else Icons.Rounded.AlarmOff,
                    contentDescription = null,
                    tint = if (nextAlarm != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (nextAlarm != null) {
                    val trigger = AlarmManager.nextTrigger(nextAlarm, nowMillis)
                    val countdown = formatCountdown(trigger - nowMillis)
                    Text(
                        text = "Next alarm in $countdown",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val whenText = AlarmManager.formatDayAndTime(context, trigger)
                    val sub = if (nextAlarm.label.isNotBlank()) "$whenText · ${nextAlarm.label}" else whenText
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = "No upcoming alarms",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Tap + to schedule a new alarm",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (bedtimeEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Bedtime reminder · ${bedtimeHours}h before",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlarmGroupContainerCard(
    groupKey: String,
    displayName: String,
    members: List<AlarmModel>,
    nowMillis: Long,
    collapsed: Boolean,
    selecting: Boolean,
    selectedIds: Set<Long>,
    onToggleCollapse: () -> Unit,
    onToggleGroupEnabled: (Boolean) -> Unit,
    onToggleAlarm: (AlarmModel, Boolean) -> Unit,
    onClickAlarm: (AlarmModel) -> Unit,
    onLongClickAlarm: (AlarmModel) -> Unit,
    onSkipNext: (AlarmModel) -> Unit,
    onClearSkip: (AlarmModel) -> Unit,
    onSkipToDay: (AlarmModel) -> Unit,
) {
    val context = LocalContext.current
    val rotation by animateFloatAsState(
        targetValue = if (collapsed) -90f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f),
        label = "groupChevron",
    )
    val enabledCount = members.count { it.isEnabled }
    val anyEnabled = enabledCount > 0
    val isNamedGroup = groupKey.isNotEmpty()

    val outerBg by animateColorAsState(
        targetValue = if (anyEnabled) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = 400f),
        label = "groupOuterBg",
    )
    val outerBorder = BorderStroke(
        width = 1.dp,
        color = if (anyEnabled) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        },
    )

    val statusBadgeText = when {
        enabledCount == 0 -> "${members.size} off"
        enabledCount == members.size -> "${members.size} on"
        else -> "$enabledCount of ${members.size} on"
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = outerBg,
        border = outerBorder,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Unified expressive group header band
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCollapse)
                    .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = if (collapsed) 14.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (anyEnabled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isNamedGroup) Icons.Rounded.Folder else Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = if (anyEnabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (anyEnabled) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ) {
                            Text(
                                text = statusBadgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (anyEnabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                    }

                    if (collapsed) {
                        Spacer(modifier = Modifier.height(3.dp))
                        val previewTimes = remember(members) {
                            members.take(4).joinToString(" · ") { AlarmManager.formatTime(context, it) } +
                                if (members.size > 4) " +${members.size - 4}" else ""
                        }
                        Text(
                            text = previewTimes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (collapsed) "Expand group" else "Collapse group",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(rotation),
                    )
                }

                if (!selecting) {
                    Spacer(modifier = Modifier.width(8.dp))
                    ClockSwitch(
                        checked = anyEnabled,
                        onCheckedChange = onToggleGroupEnabled,
                    )
                }
            }

            // Nested member alarms smoothly expand/collapse inside the unified group card
            AnimatedVisibility(
                visible = !collapsed,
                enter = expandVertically(animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)) + fadeIn(),
                exit = shrinkVertically(animationSpec = spring(stiffness = 460f)) + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    members.forEachIndexed { idx, alarm ->
                        val isSelected = alarm.id in selectedIds
                        AlarmCard(
                            alarm = alarm,
                            nowMillis = nowMillis,
                            shape = segmentedCardShape(idx, members.size, outer = 20.dp, inner = 8.dp),
                            selecting = selecting,
                            selected = isSelected,
                            nestedInGroup = true,
                            onToggle = { enabled -> onToggleAlarm(alarm, enabled) },
                            onClick = { onClickAlarm(alarm) },
                            onLongClick = { onLongClickAlarm(alarm) },
                            onSkipNext = { onSkipNext(alarm) },
                            onClearSkip = { onClearSkip(alarm) },
                            onSkipToDay = { onSkipToDay(alarm) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: AlarmModel,
    nowMillis: Long,
    shape: androidx.compose.ui.graphics.Shape,
    selecting: Boolean,
    selected: Boolean,
    nestedInGroup: Boolean = false,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSkipNext: () -> Unit,
    onClearSkip: () -> Unit,
    onSkipToDay: () -> Unit,
) {
    val context = LocalContext.current
    val is24h = DateFormat.is24HourFormat(context)
    val (timeMain, amPm) = remember(alarm.hour, alarm.minute, is24h) {
        if (is24h) {
            String.format(Locale.getDefault(), "%02d:%02d", alarm.hour, alarm.minute) to ""
        } else {
            val h = if (alarm.hour % 12 == 0) 12 else alarm.hour % 12
            val suffix = if (alarm.hour < 12) "AM" else "PM"
            String.format(Locale.getDefault(), "%d:%02d", h, alarm.minute) to suffix
        }
    }

    val containerColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.secondaryContainer
            alarm.isEnabled && nestedInGroup -> MaterialTheme.colorScheme.surfaceContainerHighest
            alarm.isEnabled -> MaterialTheme.colorScheme.surfaceContainerHigh
            nestedInGroup -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.82f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = 450f),
        label = "alarmCardBg",
    )

    val borderStroke = when {
        selected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        alarm.isEnabled && !nestedInGroup -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        else -> null
    }

    val skipped = alarm.skipUntil?.let { it > nowMillis } == true
    val isPaused = alarm.pauseStartDate != null && alarm.pauseEndDate != null

    Surface(
        shape = shape,
        color = containerColor,
        border = borderStroke,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (nestedInGroup) 16.dp else 20.dp,
                    vertical = if (nestedInGroup) 13.dp else 16.dp,
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (alarm.label.isNotBlank()) {
                        Text(
                            text = alarm.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (alarm.isEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = timeMain,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = if (nestedInGroup) 34.sp else 40.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (alarm.isEnabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                            },
                        )
                        if (amPm.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = amPm,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (alarm.isEnabled) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                },
                                modifier = Modifier.padding(bottom = 5.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = buildAlarmMetaSummary(alarm),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (selecting) {
                    Checkbox(
                        checked = selected,
                        onCheckedChange = { onClick() },
                    )
                } else {
                    ClockSwitch(
                        checked = alarm.isEnabled,
                        onCheckedChange = onToggle,
                    )
                }
            }

            // Skip next / Skipped chip + Pause range badge
            val showSkipChip = !selecting && alarm.isEnabled && alarm.daysOfWeek.isNotEmpty()
            if (showSkipChip || isPaused) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showSkipChip) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (skipped) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .combinedClickable(
                                    onClick = { if (skipped) onClearSkip() else onSkipNext() },
                                    onLongClick = onSkipToDay,
                                ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = if (skipped) Icons.Rounded.Undo else Icons.Rounded.SkipNext,
                                    contentDescription = null,
                                    tint = if (skipped) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (skipped) {
                                        context.getString(R.string.alarm_skipped_undo)
                                    } else {
                                        context.getString(R.string.alarm_skip_next)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (skipped) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }

                    if (isPaused) {
                        val fmt = remember { utcShortDateFormat() }
                        val startStr = fmt.format(Date(alarm.pauseStartDate!!))
                        val endStr = fmt.format(Date(alarm.pauseEndDate!!))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = "Paused $startStr–$endStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyAlarmState(onAddAlarm: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AlarmAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No alarms yet",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Create recurring or one-time alarms with custom sounds, groups, and vacation pause ranges.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onAddAlarm,
                shape = RoundedCornerShape(50),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add alarm")
            }
        }
    }
}

@Composable
private fun EditAlarmBottomSheet(
    initialAlarm: AlarmModel,
    onDismiss: () -> Unit,
    onSave: (AlarmModel) -> Unit,
    onDuplicate: (AlarmModel) -> Unit,
    onDelete: (AlarmModel) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var hour by remember(initialAlarm.id) { mutableIntStateOf(initialAlarm.hour) }
    var minute by remember(initialAlarm.id) { mutableIntStateOf(initialAlarm.minute) }
    var label by remember(initialAlarm.id) { mutableStateOf(initialAlarm.label) }
    var days by remember(initialAlarm.id) { mutableStateOf(initialAlarm.daysOfWeek.toSet()) }
    var soundUri by remember(initialAlarm.id) { mutableStateOf(initialAlarm.soundUri) }
    var soundName by remember(initialAlarm.id) {
        mutableStateOf(SettingsManager.getRingtoneName(context, initialAlarm.soundUri))
    }
    var isVibrate by remember(initialAlarm.id) { mutableStateOf(initialAlarm.isVibrate) }
    var isFlash by remember(initialAlarm.id) { mutableStateOf(initialAlarm.isFlash) }
    var silenceAfter by remember(initialAlarm.id) { mutableIntStateOf(initialAlarm.silenceAfter) }
    var repeatMissed by remember(initialAlarm.id) { mutableStateOf(initialAlarm.repeatMissed) }
    var scheduledDate by remember(initialAlarm.id) { mutableStateOf(initialAlarm.scheduledDate) }
    var pauseStart by remember(initialAlarm.id) { mutableStateOf(initialAlarm.pauseStartDate) }
    var pauseEnd by remember(initialAlarm.id) { mutableStateOf(initialAlarm.pauseEndDate) }

    var showTimePicker by remember { mutableStateOf(false) }
    var showLabelDialog by remember { mutableStateOf(false) }
    var showSoundPicker by remember { mutableStateOf(false) }
    var showSilenceDialog by remember { mutableStateOf(false) }
    var showRepeatDialog by remember { mutableStateOf(false) }
    var showSchedulePicker by remember { mutableStateOf(false) }
    var showPausePicker by remember { mutableStateOf(false) }

    val dateFmt = remember { utcShortDateFormat() }

    fun buildCurrentAlarm(): AlarmModel = initialAlarm.copy(
        hour = hour,
        minute = minute,
        label = label.trim(),
        daysOfWeek = days.sorted().toMutableList(),
        soundUri = soundUri,
        soundName = soundName,
        isVibrate = isVibrate,
        isFlash = isFlash,
        silenceAfter = silenceAfter,
        repeatMissed = repeatMissed,
        scheduledDate = scheduledDate,
        pauseStartDate = pauseStart,
        pauseEndDate = pauseEnd,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            // Tappable hero time display
            Surface(
                onClick = { showTimePicker = true },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = AlarmManager.formatTime(context, hour, minute),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap time to change",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 7-day circular toggle row respecting weekStart
            val weekStart = SettingsManager.weekStart
            val dayLetters = listOf("S", "M", "T", "W", "T", "F", "S")
            val dayTags = listOf(1, 2, 3, 4, 5, 6, 7)
            val ordered = remember(weekStart) { (0 until 7).map { (weekStart - 1 + it) % 7 } }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ordered.forEach { idx ->
                    val tag = dayTags[idx]
                    val active = tag in days
                    Surface(
                        onClick = {
                            days = if (active) days - tag else days + tag
                        },
                        shape = CircleShape,
                        color = if (active) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        modifier = Modifier.size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = dayLetters[idx],
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Segmented settings rows
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                EditSheetRow(
                    icon = Icons.Rounded.Label,
                    title = "Label",
                    value = label.ifBlank { "Add label" },
                    shape = segmentedCardShape(0, 8),
                    onClick = { showLabelDialog = true },
                )
                EditSheetRow(
                    icon = Icons.Rounded.MusicNote,
                    title = "Alarm sound",
                    value = soundName,
                    shape = segmentedCardShape(1, 8),
                    onClick = { showSoundPicker = true },
                )
                EditSheetToggleRow(
                    icon = Icons.Rounded.Vibration,
                    title = "Vibrate",
                    checked = isVibrate,
                    shape = segmentedCardShape(2, 8),
                    onCheckedChange = { isVibrate = it },
                )
                EditSheetToggleRow(
                    icon = Icons.Rounded.FlashOn,
                    title = "Flash on ring",
                    checked = isFlash,
                    shape = segmentedCardShape(3, 8),
                    onCheckedChange = { isFlash = it },
                )
                EditSheetRow(
                    icon = Icons.Rounded.NotificationsOff,
                    title = "Silence after",
                    value = if (silenceAfter > 0) "$silenceAfter min" else "Never",
                    shape = segmentedCardShape(4, 8),
                    onClick = { showSilenceDialog = true },
                )
                EditSheetRow(
                    icon = Icons.Rounded.Repeat,
                    title = "Repeat missed alarms",
                    value = repeatMissed,
                    shape = segmentedCardShape(5, 8),
                    onClick = { showRepeatDialog = true },
                )
                EditSheetRow(
                    icon = Icons.Rounded.Event,
                    title = "Schedule for date",
                    value = scheduledDate?.let { dateFmt.format(Date(it)) } ?: "None",
                    shape = segmentedCardShape(6, 8),
                    trailingClear = scheduledDate != null,
                    onClear = { scheduledDate = null },
                    onClick = { showSchedulePicker = true },
                )
                EditSheetRow(
                    icon = Icons.Rounded.DateRange,
                    title = "Pause date range",
                    value = if (pauseStart != null && pauseEnd != null) {
                        "${dateFmt.format(Date(pauseStart!!))} – ${dateFmt.format(Date(pauseEnd!!))}"
                    } else {
                        "None"
                    },
                    shape = segmentedCardShape(7, 8),
                    trailingClear = pauseStart != null && pauseEnd != null,
                    onClear = {
                        pauseStart = null
                        pauseEnd = null
                    },
                    onClick = { showPausePicker = true },
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Footer actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = { onDelete(initialAlarm) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = { onDuplicate(buildCurrentAlarm()) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Duplicate", maxLines = 1)
                }
                Button(
                    onClick = { onSave(buildCurrentAlarm()) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save", maxLines = 1)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // The same picker as Settings > Default alarm sound, for this alarm only.
    if (showSoundPicker) {
        AlarmSoundPickerSheet(
            currentUri = soundUri ?: SettingsManager.alarmSoundUri,
            heading = "Alarm sound",
            onDismiss = { showSoundPicker = false },
            onSelect = { uri, title ->
                soundUri = uri
                soundName = title
                showSoundPicker = false
            },
        )
    }

    if (showTimePicker) {
        ExpressiveTimePickerDialog(
            initialHour = hour,
            initialMinute = minute,
            onDismiss = { showTimePicker = false },
            onConfirm = { h, m ->
                hour = h
                minute = m
                showTimePicker = false
            },
        )
    }

    if (showLabelDialog) {
        var draft by remember { mutableStateOf(label) }
        AlertDialog(
            onDismissRequest = { showLabelDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Alarm label") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Wake-up, Workout…") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    label = draft
                    showLabelDialog = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showLabelDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showSilenceDialog) {
        val options = listOf(1 to "1 min", 5 to "5 min", 10 to "10 min", 20 to "20 min", 0 to "Never")
        AlertDialog(
            onDismissRequest = { showSilenceDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Silence after") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEach { (mins, text) ->
                        val selected = silenceAfter == mins
                        Surface(
                            onClick = {
                                silenceAfter = mins
                                showSilenceDialog = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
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
                TextButton(onClick = { showSilenceDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showRepeatDialog) {
        val options = listOf("Once", "3 times", "5 times", "Indefinitely")
        AlertDialog(
            onDismissRequest = { showRepeatDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Repeat missed alarms") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEach { opt ->
                        val selected = repeatMissed == opt
                        Surface(
                            onClick = {
                                repeatMissed = opt
                                showRepeatDialog = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = opt,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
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
                TextButton(onClick = { showRepeatDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showSchedulePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = scheduledDate)
        DatePickerDialog(
            onDismissRequest = { showSchedulePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        scheduledDate = dateState.selectedDateMillis
                        showSchedulePicker = false
                    },
                    enabled = dateState.selectedDateMillis != null,
                ) { Text("Set date") }
            },
            dismissButton = {
                TextButton(onClick = { showSchedulePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showPausePicker) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = pauseStart,
            initialSelectedEndDateMillis = pauseEnd,
        )
        DatePickerDialog(
            onDismissRequest = { showPausePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pauseStart = rangeState.selectedStartDateMillis
                        pauseEnd = rangeState.selectedEndDateMillis
                        showPausePicker = false
                    },
                    enabled = rangeState.selectedStartDateMillis != null && rangeState.selectedEndDateMillis != null,
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showPausePicker = false }) { Text("Cancel") }
            },
        ) {
            DateRangePicker(
                state = rangeState,
                modifier = Modifier.height(460.dp),
            )
        }
    }
}

@Composable
private fun EditSheetRow(
    icon: ImageVector,
    title: String,
    value: String,
    shape: androidx.compose.ui.graphics.Shape,
    trailingClear: Boolean = false,
    onClear: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailingClear && onClear != null) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun EditSheetToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            ClockSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun ExpressiveTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    val context = LocalContext.current
    val is24h = DateFormat.is24HourFormat(context)
    val state = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = is24h,
    )
    var useKeyboard by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Select time",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { useKeyboard = !useKeyboard }) {
                    Icon(
                        imageVector = if (useKeyboard) Icons.Rounded.Schedule else Icons.Rounded.Keyboard,
                        contentDescription = "Switch input mode",
                    )
                }
            }
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (useKeyboard) {
                    TimeInput(state = state)
                } else {
                    TimePicker(state = state)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(state.hour, state.minute) },
                shape = RoundedCornerShape(50),
            ) { Text("Set") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun utcShortDateFormat(): SimpleDateFormat {
    val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMd")
    return SimpleDateFormat(pattern, Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
}

private fun buildAlarmMetaSummary(alarm: AlarmModel): String {
    val base = if (alarm.daysOfWeek.isEmpty() && alarm.scheduledDate != null) {
        "On ${utcShortDateFormat().format(Date(alarm.scheduledDate!!))}"
    } else {
        alarm.getActiveDaysString()
    }
    return base
}

private fun formatCountdown(deltaMs: Long): String {
    val totalMinutes = ((deltaMs.coerceAtLeast(0L) + 59_999L) / 60_000L)
    val days = totalMinutes / (60 * 24)
    val hours = (totalMinutes / 60) % 24
    val minutes = totalMinutes % 60
    val parts = mutableListOf<String>()
    if (days > 0) parts += "${days}d"
    if (hours > 0) parts += "${hours}h"
    if (minutes > 0 || parts.isEmpty()) parts += "${minutes}m"
    return parts.joinToString(" ")
}
