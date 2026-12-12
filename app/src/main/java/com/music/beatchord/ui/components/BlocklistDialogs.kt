package com.music.beatchord.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.beatchord.R
import com.music.beatchord.data.LocalMediaRepository
import com.music.beatchord.data.settings.AppSettings

/** Choices for the "hide short audio" blocklist, in seconds; 0 hides nothing. */
val MIN_AUDIO_CHOICES = listOf(0, 10, 30, 60, 120)

@Composable
fun minAudioLabel(seconds: Int): String =
    if (seconds == 0) stringResource(R.string.blocklist_off) else stringResource(R.string.blocklist_shorter_than, seconds)

@Composable
fun MinAudioDialog(onDismiss: () -> Unit) {
    val current by AppSettings.minAudioSeconds.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.blocklist_short_audio)) },
        text = {
            Column {
                MIN_AUDIO_CHOICES.forEach { seconds ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { AppSettings.setMinAudioSeconds(seconds); onDismiss() }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = seconds == current, onClick = { AppSettings.setMinAudioSeconds(seconds); onDismiss() })
                        Text(minAudioLabel(seconds), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * Folders whose audio stays out of the library: the hidden ones (tap ✕ to show
 * again), then every folder that holds music, to hide.
 */
@Composable
fun HiddenFoldersDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val hidden by AppSettings.hiddenFolders.collectAsStateWithLifecycle()
    var musicFolders by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(hidden) {
        musicFolders = LocalMediaRepository.getLocalMusic(context)
            .mapNotNull { it.localPath?.substringBeforeLast('/', "")?.ifEmpty { null } }
            .distinct()
            .sorted()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.blocklist_hidden_folders)) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                if (hidden.isEmpty()) {
                    Text(
                        stringResource(R.string.blocklist_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                hidden.sorted().forEach { path ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FolderOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                        Text(shortPath(path), modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { AppSettings.setFolderHidden(path, false) }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.blocklist_show_again))
                        }
                    }
                }
                if (musicFolders.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(
                        stringResource(R.string.blocklist_hide_folder),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                musicFolders.forEach { path ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { AppSettings.setFolderHidden(path, true) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(shortPath(path), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}

/** "/storage/emulated/0/Music/Rock" → "Music/Rock". */
private fun shortPath(path: String) = path.substringAfter("/emulated/0/", path)
