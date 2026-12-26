package work.naas.atamo.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import work.naas.atamo.R
import work.naas.atamo.data.LocalFileManager
import work.naas.atamo.data.TagEditor
import work.naas.atamo.data.model.Song

/** A picked replacement cover, or a request to drop the embedded one. */
class ArtworkChange(val bytes: ByteArray?, val mime: String?, val remove: Boolean)

/**
 * The "Edit music tags" dialog: every common tag plus artwork, prefilled from
 * the file itself (falling back to what the library row says while it loads or
 * when the file cannot be read).
 */
@Composable
fun TagEditorDialog(
    song: Song,
    onDismiss: () -> Unit,
    onSave: (TagEditor.Fields, ArtworkChange?) -> Unit,
) {
    val context = LocalContext.current
    var fields by remember(song) {
        mutableStateOf(TagEditor.Fields(title = song.title, artist = song.artist, album = song.albumName.orEmpty()))
    }
    var loading by remember(song) { mutableStateOf(true) }
    var currentArt by remember(song) { mutableStateOf<ByteArray?>(null) }
    var artChange by remember(song) { mutableStateOf<ArtworkChange?>(null) }

    LaunchedEffect(song) {
        val read = LocalFileManager.readFile(context, song) { file -> TagEditor.read(file)?.let { it to TagEditor.artwork(file) } }
        read?.first?.let { tags ->
            // Keep the row's value where the file has none, so the field is never blanker than the list.
            fields = tags.copy(
                title = tags.title.ifBlank { fields.title },
                artist = tags.artist.ifBlank { fields.artist },
                album = tags.album.ifBlank { fields.album },
            )
        }
        currentArt = read?.second
        loading = false
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes != null) artChange = ArtworkChange(bytes, context.contentResolver.getType(uri), remove = false)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.song_action_edit_tags)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (loading) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
                ArtworkRow(
                    // The library's cover as a last resort, so Remove is offered whenever a cover shows.
                    shown = when {
                        artChange?.remove == true -> null
                        artChange?.bytes != null -> artChange?.bytes
                        else -> currentArt ?: song.thumbnailUrl
                    },
                    onChange = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onRemove = { artChange = ArtworkChange(null, null, remove = true) },
                )
                TagField(R.string.tag_field_title, fields.title) { fields = fields.copy(title = it) }
                TagField(R.string.tag_field_artist, fields.artist) { fields = fields.copy(artist = it) }
                TagField(R.string.tag_field_album, fields.album) { fields = fields.copy(album = it) }
                TagField(R.string.tag_field_album_artist, fields.albumArtist) { fields = fields.copy(albumArtist = it) }
                TagField(R.string.tag_field_composer, fields.composer) { fields = fields.copy(composer = it) }
                TagField(R.string.tag_field_genre, fields.genre) { fields = fields.copy(genre = it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TagField(R.string.tag_field_year, fields.year, Modifier.weight(1f), numeric = true) { fields = fields.copy(year = it) }
                    TagField(R.string.tag_field_track, fields.track, Modifier.weight(1f), numeric = true) { fields = fields.copy(track = it) }
                    TagField(R.string.tag_field_disc, fields.disc, Modifier.weight(1f), numeric = true) { fields = fields.copy(disc = it) }
                }
                TagField(R.string.tag_field_comment, fields.comment) { fields = fields.copy(comment = it) }
                OutlinedTextField(
                    value = fields.lyrics,
                    onValueChange = { fields = fields.copy(lyrics = it) },
                    label = { Text(stringResource(R.string.tag_field_lyrics)) },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(enabled = !loading, onClick = { onSave(fields, artChange) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun TagField(
    label: Int,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    numeric: Boolean = false,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label), maxLines = 1) },
        singleLine = true,
        keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        modifier = modifier,
    )
}

@Composable
private fun ArtworkRow(shown: Any?, onChange: () -> Unit, onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val shape = RoundedCornerShape(8.dp)
        AsyncImage(
            model = shown,
            contentDescription = stringResource(R.string.tag_artwork),
            contentScale = ContentScale.Crop,
            error = painterResource(R.drawable.ic_logo),
            fallback = painterResource(R.drawable.ic_logo),
            modifier = Modifier.size(64.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.tag_artwork), style = MaterialTheme.typography.titleSmall)
            Row {
                TextButton(onClick = onChange) { Text(stringResource(R.string.tag_artwork_change)) }
                if (shown != null) TextButton(onClick = onRemove) { Text(stringResource(R.string.remove)) }
            }
        }
    }
    Spacer(Modifier.padding(top = 2.dp))
}
