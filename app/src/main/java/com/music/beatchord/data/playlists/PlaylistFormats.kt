package com.music.beatchord.data.playlists

import com.music.beatchord.data.model.Song
import com.music.beatchord.data.model.durationMillis
import org.json.JSONObject
import java.io.File
import java.net.URI

/**
 * Playlist files other players and streaming services read and write, all
 * handled offline. Import turns any of them into [M3uImport.Entry] rows that
 * [M3uImport.match] pairs with the songs on this device.
 *
 * - M3U / M3U8: VLC, Poweramp, Musicolet, foobar2000, AIMP, Windows, most players.
 * - PLS: Winamp, AIMP, Clementine.
 * - XSPF: VLC, Clementine, Strawberry, Audacious.
 * - CSV / TSV: Exportify (Spotify), TuneMyMusic, Soundiiz, Apple Music "Export
 *   Playlist" — the files those use to move a playlist between Spotify, Apple
 *   Music, YouTube Music, Tidal, Deezer and others.
 * - TXT: one "Artist - Title" per line.
 * - MPL: Musicolet's playlist file (the unencrypted JSON one).
 */
object PlaylistFormats {

    enum class Format(val extension: String, val mime: String) {
        M3U8("m3u8", "audio/x-mpegurl"),
        PLS("pls", "audio/x-scpls"),
        XSPF("xspf", "application/xspf+xml"),
        CSV("csv", "text/csv"),
        TXT("txt", "text/plain"),
        MPL("mpl", "application/octet-stream"),
    }

    // ── Import ──────────────────────────────────────────────────────────────

    /** Rows of [raw], read by [fileName]'s extension, or by sniffing when that says nothing. */
    fun parse(fileName: String?, raw: String): List<M3uImport.Entry> {
        val text = raw.removePrefix("\uFEFF")
        val head = text.trimStart()
        return when (fileName?.substringAfterLast('.', "")?.lowercase()) {
            "pls" -> parsePls(text)
            "xspf" -> parseXspf(text)
            "csv", "tsv" -> parseCsv(text)
            "mpl", "json" -> parseMpl(text)
            "m3u", "m3u8" -> M3uImport.parse(text)
            else -> when {
                head.startsWith("#EXTM3U") -> M3uImport.parse(text)
                head.startsWith("[playlist]", ignoreCase = true) -> parsePls(text)
                head.startsWith("<?xml") || head.startsWith("<playlist") -> parseXspf(text)
                head.startsWith("{") -> parseMpl(text)
                looksTabular(text) -> parseCsv(text)
                else -> parseText(text)
            }
        }
    }

    private fun parsePls(text: String): List<M3uImport.Entry> {
        val files = sortedMapOf<Int, String>()
        val titles = HashMap<Int, String>()
        val line = Regex("""^(File|Title)(\d+)=(.*)$""", RegexOption.IGNORE_CASE)
        text.lineSequence().forEach { l ->
            val m = line.find(l.trim()) ?: return@forEach
            val n = m.groupValues[2].toInt()
            if (m.groupValues[1].equals("File", true)) files[n] = m.groupValues[3].trim()
            else titles[n] = m.groupValues[3].trim()
        }
        return files.map { (n, path) -> M3uImport.Entry(titles[n]?.ifBlank { null }, fromUri(path)) }
    }

    private fun parseXspf(text: String): List<M3uImport.Entry> {
        fun tag(block: String, name: String) =
            Regex("<$name>(.*?)</$name>", RegexOption.DOT_MATCHES_ALL).find(block)?.groupValues?.get(1)?.let(::unescapeXml)?.trim()
        return Regex("<track>(.*?)</track>", RegexOption.DOT_MATCHES_ALL).findAll(text).map { it.groupValues[1] }.map { block ->
            M3uImport.Entry(
                title = tag(block, "title"),
                path = tag(block, "location")?.let(::fromUri).orEmpty(),
                artist = tag(block, "creator"),
            )
        }.toList()
    }

    private val TITLE_COLUMNS = listOf("track name", "title", "name", "song", "song name", "track title", "track")
    private val ARTIST_COLUMNS = listOf("artist name(s)", "artist name", "artist", "artists", "artist(s)", "creator")

    private fun parseCsv(text: String): List<M3uImport.Entry> {
        val delimiter = if (text.lineSequence().first().count { it == '\t' } > 0) '\t' else ','
        val rows = csvRows(text, delimiter).filter { r -> r.any { it.isNotBlank() } }
        if (rows.isEmpty()) return emptyList()
        val header = rows.first().map { it.trim().lowercase() }
        val titleCol = TITLE_COLUMNS.firstNotNullOfOrNull { c -> header.indexOf(c).takeIf { it >= 0 } }
        val artistCol = ARTIST_COLUMNS.firstNotNullOfOrNull { c -> header.indexOf(c).takeIf { it >= 0 } }
        // No header we know: title first, artist second, as most hand-made lists have it.
        val (t, a, body) = if (titleCol != null) Triple(titleCol, artistCol, rows.drop(1)) else Triple(0, 1, rows)
        return body.mapNotNull { r ->
            val title = r.getOrNull(t)?.trim()?.ifBlank { null } ?: return@mapNotNull null
            M3uImport.Entry(title = title, path = "", artist = a?.let { r.getOrNull(it) }?.trim()?.ifBlank { null })
        }
    }

    private fun parseText(text: String): List<M3uImport.Entry> =
        text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { line ->
                // A path-looking line is a path; anything else a name, matched loosely.
                if ('/' in line || '\\' in line) M3uImport.Entry(null, line) else M3uImport.Entry(line, "")
            }.toList()

    private fun parseMpl(text: String): List<M3uImport.Entry> {
        val obj = JSONObject(text)
        val paths = obj.optJSONArray("S_P")
        val titles = obj.optJSONArray("S_T")
        val artists = obj.optJSONArray("S_AR")
        val count = maxOf(paths?.length() ?: 0, titles?.length() ?: 0)
        return (0 until count).map { i ->
            M3uImport.Entry(
                title = titles?.optString(i)?.ifBlank { null },
                path = paths?.optString(i).orEmpty(),
                artist = artists?.optString(i)?.ifBlank { null },
            )
        }
    }

    private fun looksTabular(text: String): Boolean {
        val first = text.lineSequence().firstOrNull()?.lowercase() ?: return false
        return ('\t' in first || ',' in first) && (TITLE_COLUMNS + ARTIST_COLUMNS).any { it in first }
    }

    /** RFC 4180: quoted fields, doubled quotes, newlines inside quotes. */
    internal fun csvRows(text: String, delimiter: Char = ','): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
                c == '"' -> quoted = !quoted
                !quoted && c == delimiter -> { row += field.toString(); field.clear() }
                !quoted && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && text.getOrNull(i + 1) == '\n') i++
                    row += field.toString(); field.clear(); rows += row; row = mutableListOf()
                }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) { row += field.toString(); rows += row }
        return rows
    }

    private fun fromUri(value: String): String =
        if (value.startsWith("file:", ignoreCase = true)) {
            // URI decoding, not form decoding: a "+" in a file name stays a "+".
            runCatching { URI(value).path }.getOrNull() ?: value.removePrefix("file://").removePrefix("file:")
        } else {
            value
        }

    private fun unescapeXml(s: String) = s
        .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")

    // ── Export ──────────────────────────────────────────────────────────────

    fun write(format: Format, title: String, songs: List<Song>): ByteArray = when (format) {
        Format.M3U8 -> buildString {
            append("#EXTM3U\n#PLAYLIST:").append(title).append('\n')
            songs.forEach { s ->
                append("#EXTINF:").append(s.durationMillis() / 1000).append(',').append(s.artist).append(" - ").append(s.title).append('\n')
                append(s.filePath()).append('\n')
            }
        }.toByteArray()
        Format.PLS -> buildString {
            append("[playlist]\n")
            songs.forEachIndexed { i, s ->
                val n = i + 1
                append("File$n=").append(s.filePath()).append('\n')
                append("Title$n=").append(s.artist).append(" - ").append(s.title).append('\n')
                append("Length$n=").append(s.durationMillis() / 1000).append('\n')
            }
            append("NumberOfEntries=").append(songs.size).append("\nVersion=2\n")
        }.toByteArray()
        Format.XSPF -> buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<playlist version=\"1\" xmlns=\"http://xspf.org/ns/0/\">\n")
            append("  <title>").append(escapeXml(title)).append("</title>\n  <trackList>\n")
            songs.forEach { s ->
                append("    <track>\n")
                append("      <location>").append(escapeXml(s.fileUri())).append("</location>\n")
                append("      <title>").append(escapeXml(s.title)).append("</title>\n")
                append("      <creator>").append(escapeXml(s.artist)).append("</creator>\n")
                s.albumName?.let { append("      <album>").append(escapeXml(it)).append("</album>\n") }
                append("      <duration>").append(s.durationMillis()).append("</duration>\n")
                append("    </track>\n")
            }
            append("  </trackList>\n</playlist>\n")
        }.toByteArray()
        // Exportify's column names: what TuneMyMusic and Soundiiz expect from a Spotify list.
        Format.CSV -> buildString {
            append("Track Name,Artist Name(s),Album Name,Duration (ms)\r\n")
            songs.forEach { s ->
                append(listOf(s.title, s.artist, s.albumName.orEmpty(), s.durationMillis().toString()).joinToString(",") { csv(it) })
                append("\r\n")
            }
        }.toByteArray()
        Format.TXT -> songs.joinToString("\n", postfix = "\n") { "${it.artist} - ${it.title}" }.toByteArray()
        Format.MPL -> com.music.beatchord.data.musicolet.MusicoletManager.writeMpl(title, songs, encrypt = false)
    }

    /** A path another player can open; a content:// URI means nothing outside this app. */
    internal fun Song.filePath(): String = localPath ?: localUri ?: videoId

    private fun Song.fileUri(): String = localPath?.let { File(it).toURI().toASCIIString().replaceFirst("file:/", "file:///") } ?: filePath()

    private fun csv(v: String) = if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    private fun escapeXml(s: String) = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
}
