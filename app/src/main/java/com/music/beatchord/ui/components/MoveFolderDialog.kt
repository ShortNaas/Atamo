package com.music.beatchord.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.beatchord.R
import com.music.beatchord.data.LocalFileManager
import com.music.beatchord.data.model.Song
import java.io.File

/**
 * Pick where a song goes: start at Music / Podcasts / Audiobooks / Download,
 * walk into any subfolder (or name a new one), then "Move here".
 */
@Composable
fun MoveFolderDialog(song: Song, onMove: (File) -> Unit, onDismiss: () -> Unit) {
    val roots = remember { LocalFileManager.moveRoots() }
    var dir by remember { mutableStateOf<File?>(null) }
    var naming by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    val current = dir
    val folders = remember(current) { if (current == null) roots else LocalFileManager.subfolders(current) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.move_music_title)) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                Text(
                    text = current?.absolutePath?.substringAfter("/0/")
                        ?: stringResource(R.string.move_music_message, song.title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                if (current != null) {
                    FolderRow(Icons.Rounded.ArrowUpward, "..") {
                        dir = current.parentFile?.takeIf { p -> roots.none { it == current } }
                    }
                    if (naming) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it.replace("/", "") },
                            singleLine = true,
                            label = { Text(stringResource(R.string.folder_name)) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        )
                        TextButton(
                            enabled = newName.isNotBlank(),
                            onClick = {
                                // Not created here: the move makes it.
                                dir = File(current, newName.trim())
                                naming = false
                                newName = ""
                            },
                        ) { Text(stringResource(R.string.done)) }
                    } else {
                        FolderRow(Icons.Rounded.CreateNewFolder, stringResource(R.string.new_folder)) { naming = true }
                    }
                }
                folders.forEach { folder -> FolderRow(Icons.Rounded.Folder, folder.name) { dir = folder } }
            }
        },
        confirmButton = {
            TextButton(enabled = current != null, onClick = { current?.let(onMove) }) {
                Text(stringResource(R.string.move_here))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun FolderRow(icon: ImageVector, name: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
