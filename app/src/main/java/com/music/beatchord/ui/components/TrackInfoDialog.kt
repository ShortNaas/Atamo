package com.music.beatchord.ui.components

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.beatchord.R
import com.music.beatchord.data.LocalFileManager
import com.music.beatchord.data.TagEditor
import com.music.beatchord.data.model.Song
import com.music.beatchord.data.stats.ListeningStats
import java.io.File
import java.text.DateFormat
import java.util.Date

private class TrackInfo(val tags: TagEditor.Fields?, val stream: TagEditor.StreamInfo?, val plays: Int?)

/**
 * Everything known about one track: where the file is, what is in its tags,
 * and what the audio stream is. Text is selectable so a path can be copied.
 */
@Composable
fun TrackInfoDialog(song: Song, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val info by produceState<TrackInfo?>(null, song) {
        val read = LocalFileManager.readFile(context, song) { file -> TagEditor.read(file)?.let { it to TagEditor.streamInfo(file) } }
        val plays = runCatching { ListeningStats.getTrackPlaysMap()[song.videoId] }.getOrNull()
        value = TrackInfo(read?.first, read?.second, plays ?: 0)
    }
    val file = song.localPath?.let(::File)
    val dates = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    val tags = info?.tags
    val stream = info?.stream
    val yes = stringResource(R.string.yes)
    val no = stringResource(R.string.no)

    val rows: List<Pair<Int, String?>> = listOf(
        R.string.tag_field_title to (tags?.title?.ifBlank { null } ?: song.title),
        R.string.tag_field_artist to (tags?.artist?.ifBlank { null } ?: song.artist),
        R.string.tag_field_album to (tags?.album?.ifBlank { null } ?: song.albumName),
        R.string.tag_field_album_artist to tags?.albumArtist,
        R.string.tag_field_composer to tags?.composer,
        R.string.tag_field_genre to tags?.genre,
        R.string.tag_field_year to tags?.year,
        R.string.tag_field_track to tags?.track,
        R.string.tag_field_disc to tags?.disc,
        R.string.tag_field_comment to tags?.comment,
        R.string.info_duration to song.durationText,
        R.string.info_format to (stream?.format ?: file?.extension?.uppercase()),
        R.string.info_bitrate to stream?.bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" },
        R.string.info_sample_rate to stream?.sampleRateHz?.takeIf { it > 0 }?.let { "%.1f kHz".format(it / 1000.0) },
        R.string.info_bit_depth to stream?.bitsPerSample?.let { "$it-bit" },
        R.string.info_channels to stream?.channels,
        R.string.info_lossless to stream?.lossless?.let { if (it) yes else no },
        R.string.info_embedded_artwork to stream?.let { if (it.hasArtwork) yes else no },
        R.string.info_play_count to info?.plays?.toString(),
        R.string.info_file_name to file?.name,
        R.string.info_location to file?.parent,
        R.string.info_size to file?.takeIf { it.exists() }?.let { Formatter.formatFileSize(context, it.length()) },
        R.string.info_date_added to song.localDateAddedSeconds?.let { dates.format(Date(it * 1000)) },
        R.string.info_date_modified to file?.takeIf { it.exists() }?.let { dates.format(Date(it.lastModified())) },
        R.string.info_uri to (song.localUri ?: song.videoId),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.song_action_info)) },
        text = {
            SelectionContainer {
                Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                    rows.forEach { (label, value) ->
                        if (value.isNullOrBlank()) return@forEach
                        Text(
                            stringResource(label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Text(value, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
