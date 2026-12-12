package com.music.beatchord.data.stats

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import java.util.Locale

/**
 * Each local track's genres, read from the genre tag embedded in the file
 * (Android's media scanner copies it into MediaStore). Offline: this replaced
 * the Last.fm artist lookup the Replay genre chart used to depend on.
 */
internal object TrackGenres {

    private val SEPARATORS = Regex("""\s*[;/,|\u0000]\s*""")

    /**
     * Track id → its genres. Keyed by both the content URI (what the library
     * and the listening log use) and the file path (what older log entries hold).
     */
    fun byTrack(context: Context): Map<String, List<String>> {
        val out = HashMap<String, List<String>>()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                readGenreColumn(context, out)
            } else {
                readGenreTable(context, out)
            }
        }
        return out
    }

    /** Android 11+: the audio table has the genre as a column. */
    private fun readGenreColumn(context: Context, out: MutableMap<String, List<String>>) {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.AudioColumns.GENRE,
        )
        context.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val genres = split(c.getString(2)) ?: continue
                put(out, c.getLong(0), c.getString(1), genres)
            }
        }
    }

    /** Older Android: genres are their own table, with members. */
    private fun readGenreTable(context: Context, out: MutableMap<String, List<String>>) {
        val resolver = context.contentResolver
        val paths = HashMap<Long, String?>()
        resolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DATA),
            null, null, null,
        )?.use { c -> while (c.moveToNext()) paths[c.getLong(0)] = c.getString(1) }
        val byId = HashMap<Long, MutableList<String>>()
        resolver.query(
            MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
            null, null, null,
        )?.use { genres ->
            while (genres.moveToNext()) {
                val names = split(genres.getString(1)) ?: continue
                val members = MediaStore.Audio.Genres.Members.getContentUri("external", genres.getLong(0))
                resolver.query(members, arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID), null, null, null)?.use { m ->
                    while (m.moveToNext()) byId.getOrPut(m.getLong(0)) { mutableListOf() } += names
                }
            }
        }
        byId.forEach { (id, genres) -> put(out, id, paths[id], genres.distinct()) }
    }

    private fun put(out: MutableMap<String, List<String>>, id: Long, path: String?, genres: List<String>) {
        out[ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()] = genres
        if (!path.isNullOrBlank()) out[path] = genres
    }

    /** "Rock; Pop/rock" → [Rock, Pop]: split and trimmed, as spelled in the file. */
    internal fun split(raw: String?): List<String>? {
        if (raw.isNullOrBlank()) return null
        val names = raw.split(SEPARATORS)
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.all(Char::isDigit) && !it.equals("unknown", ignoreCase = true) }
            .distinctBy { it.lowercase(Locale.ROOT) }
        return names.ifEmpty { null }
    }
}
