package com.music.beatchord.data.playlists

import android.content.Context
import android.net.Uri
import com.music.beatchord.data.model.Song

/**
 * A `.m3u` / `.m3u8` playlist, matched against the songs already on the device.
 *
 * M3U is the one playlist format every other player writes, so it is the only
 * portable way to bring a playlist in without a remote service. Entries are
 * matched to local files — no network lookup, and an entry that is not in the
 * library is simply left out.
 */
object M3uImport {

    /**
     * One playlist row: a path where the format has one, a title, and an artist
     * where the format keeps it apart (CSV, XSPF). See [PlaylistFormats].
     */
    data class Entry(val title: String?, val path: String, val artist: String? = null)

    private val EXTINF = Regex("""^#EXTINF:[^,]*,?(.*)$""")

    /** [raw] as written, in file order. Header and unknown `#` directives are skipped. */
    fun parse(raw: String): List<Entry> {
        val entries = mutableListOf<Entry>()
        var pendingTitle: String? = null
        raw.removePrefix("\uFEFF").lineSequence().forEach { line ->
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> Unit
                trimmed.startsWith("#EXTINF:") ->
                    pendingTitle = EXTINF.find(trimmed)?.groupValues?.get(1)?.trim()?.ifBlank { null }
                trimmed.startsWith("#") -> Unit
                else -> {
                    entries += Entry(pendingTitle, trimmed)
                    pendingTitle = null
                }
            }
        }
        return entries
    }

    /**
     * The entries that name a song this device actually has, in playlist order.
     *
     * Tried strongest first: the whole path, then the file's own name, then the
     * `#EXTINF` title. A M3U written on another machine carries paths that mean
     * nothing here, which is why the name and title fallbacks exist at all.
     */
    fun match(entries: List<Entry>, songs: List<Song>): List<Song> {
        if (entries.isEmpty() || songs.isEmpty()) return emptyList()

        val byPath = HashMap<String, Song>(songs.size)
        val byFileName = HashMap<String, Song>(songs.size)
        val byTitle = HashMap<String, MutableList<Song>>(songs.size)
        songs.forEach { song ->
            song.localPath?.let { path ->
                byPath[normalize(path)] = song
                byPath.putIfAbsent(normalize(fileName(path)), song)
                byFileName.putIfAbsent(normalize(fileName(path)), song)
            }
            byTitle.getOrPut(loose(song.title)) { mutableListOf() } += song
        }

        // Same title, preferring the one whose artist agrees.
        fun byName(title: String, artist: String?): Song? {
            val candidates = byTitle[loose(title)] ?: return null
            if (artist.isNullOrBlank()) return candidates.first()
            val credited = artist.split(',', '&', ';').map(::loose).filter { it.isNotEmpty() }
            return candidates.firstOrNull { c -> credited.any { loose(c.artist).contains(it) } }
                ?: candidates.first()
        }

        val seen = HashSet<Long>(entries.size)
        return entries.mapNotNull { entry ->
            val path = entry.path.takeIf { it.isNotBlank() }
            val title = entry.title
            val song = path?.let { byPath[normalize(it)] ?: byFileName[normalize(fileName(it))] }
                ?: title?.let { byName(it, entry.artist) }
                // "Artist - Title", as M3U #EXTINF lines and text lists write it.
                ?: title?.takeIf { entry.artist == null && " - " in it }?.let {
                    val (left, right) = it.split(" - ", limit = 2)
                    byName(right, left) ?: byName(left, right)
                }
            song?.takeIf { seen.add(it.localId()) }
        }
    }

    private val VERSION_SUFFIX = Regex("""\s[-\u2013]\s.*(remaster|version|edit|mix|live|mono|stereo).*$""")
    private val BRACKETED = Regex("""[(\[][^)\]]*[)\]]""")

    /** Case, punctuation, "(feat. …)", "[Remastered]" and " - Remastered 2011" ignored. */
    private fun loose(value: String): String =
        value.lowercase().replace(VERSION_SUFFIX, "").replace(BRACKETED, "").filter { it.isLetterOrDigit() }
            .ifEmpty { value.trim().lowercase() }

    /** The playlist's own name, minus the extension and minus any directory. */
    fun titleOf(displayName: String?): String =
        displayName?.substringBeforeLast('.')?.trim()?.ifBlank { null } ?: "Imported playlist"

    /** [uri] decoded to text (UTF-8, or UTF-16 by its BOM). Throws if the file cannot be read. */
    fun read(context: Context, uri: Uri): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not open the playlist file")
        // Apple Music / iTunes "Export Playlist" writes UTF-16.
        val utf16 = bytes.size >= 2 && ((bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) ||
            (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()))
        return if (utf16) String(bytes, Charsets.UTF_16).removePrefix("\uFEFF") else bytes.decodeToString()
    }

    // Windows paths and Unix ones both land here, so the separator is settled
    // before anything is cut off the end.
    // ponytail: percent-escapes are left as written; a playlist naming
    // "My%20Song.flac" falls through to the title match. Decode when it bites.
    private fun fileName(pathOrUri: String): String =
        pathOrUri.replace('\\', '/').substringBefore('?').substringAfterLast('/')

    private fun normalize(value: String): String =
        value.trim().replace('\\', '/').lowercase()

    /** Identity is the local file, which is the only thing a playlist row can name here. */
    private fun Song.localId(): Long = (localPath ?: localUri ?: videoId).hashCode().toLong()
}
