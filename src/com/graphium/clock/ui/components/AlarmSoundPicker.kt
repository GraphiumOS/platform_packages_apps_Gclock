package com.graphium.clock.ui.components

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.graphium.clock.data.SettingsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A sound the user can pick for the alarm. */
private data class AlarmSoundOption(val uri: String, val title: String, val isDefault: Boolean = false)

/**
 * The picker of the alarm sound, in the look of the app: the device's alarm tones in a list, a
 * preview when one is tapped, the default tone first, and a button for a sound from the files.
 * [currentUri] is the sound in use (null or empty for the default one). [onSelect] gets the
 * chosen sound's URI and name once the user presses Save.
 */
@Composable
fun AlarmSoundPickerSheet(
    currentUri: String?,
    onDismiss: () -> Unit,
    onSelect: (uri: String, title: String) -> Unit,
    heading: String = "Default alarm sound",
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultUri = remember { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM).toString() }

    var selected by remember { mutableStateOf(if (currentUri.isNullOrEmpty()) defaultUri else currentUri) }
    var tones by remember { mutableStateOf<List<AlarmSoundOption>>(emptyList()) }
    // A sound from the files, kept in the list while the sheet is open.
    var picked by remember { mutableStateOf<AlarmSoundOption?>(null) }
    var preview by remember { mutableStateOf<Ringtone?>(null) }

    LaunchedEffect(Unit) {
        tones = withContext(Dispatchers.IO) { loadAlarmTones(context) }
    }
    DisposableEffect(Unit) { onDispose { preview?.stop() } }

    fun play(uri: String) {
        preview?.stop()
        preview = try {
            RingtoneManager.getRingtone(context, Uri.parse(uri))?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                play()
            }
        } catch (e: Exception) {
            null
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // The sound still plays now; a provider that cannot keep access is the user's call.
            }
            val option = AlarmSoundOption(uri.toString(), displayName(context, uri) ?: "Selected sound")
            picked = option
            selected = option.uri
            play(option.uri)
        }
    }

    // The sound in use that is not one of the device's tones (an earlier pick from the files).
    val inUseOutside = remember(currentUri, tones) {
        if (currentUri.isNullOrEmpty() || currentUri == defaultUri) null
        else if (tones.any { it.uri == currentUri }) null
        else AlarmSoundOption(currentUri, SettingsManager.getRingtoneName(context, currentUri))
    }
    val options = buildList {
        add(AlarmSoundOption(defaultUri, SettingsManager.getRingtoneName(context, defaultUri), isDefault = true))
        (picked ?: inUseOutside)?.let { add(it) }
        addAll(tones.filter { it.uri != defaultUri && it.uri != (picked ?: inUseOutside)?.uri })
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
                text = heading,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Tap a sound to hear it",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                itemsIndexed(options, key = { _, o -> o.uri }) { index, option ->
                    val isSelected = option.uri == selected
                    Surface(
                        onClick = {
                            selected = option.uri
                            play(option.uri)
                        },
                        shape = segmentedCardShape(index, options.size, outer = 20.dp, inner = 6.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val content = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = if (isSelected) content else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (option.isDefault) "Default" else option.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = content,
                                )
                                if (option.isDefault) {
                                    Text(
                                        text = option.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = content.copy(alpha = 0.7f),
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = content,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            FilledTonalButton(
                onClick = { filePicker.launch(arrayOf("audio/*")) },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Choose from files")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) { Text("Cancel") }
                Button(
                    onClick = {
                        val option = options.firstOrNull { it.uri == selected }
                        onSelect(selected, option?.title ?: SettingsManager.getRingtoneName(context, selected))
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f),
                ) { Text("Save") }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

/** The device's alarm tones: their names and URIs. Call off the main thread. */
private fun loadAlarmTones(context: Context): List<AlarmSoundOption> {
    val result = ArrayList<AlarmSoundOption>()
    try {
        val manager = RingtoneManager(context).apply { setType(RingtoneManager.TYPE_ALARM) }
        manager.cursor?.use { cursor ->
            while (cursor.moveToNext()) {
                val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: continue
                val uri = manager.getRingtoneUri(cursor.position)?.toString() ?: continue
                result.add(AlarmSoundOption(uri, title))
            }
        }
    } catch (_: Exception) {
        // Without the tones, the list still has the default one and the files.
    }
    return result
}

private fun displayName(context: Context, uri: Uri): String? = try {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0)?.substringBeforeLast('.') else null
    }
} catch (_: Exception) {
    null
}
