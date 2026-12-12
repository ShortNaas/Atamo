package com.music.beatchord.data

import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.TagOptionSingleton
import org.jaudiotagger.tag.images.ArtworkFactory
import java.io.File
import java.util.logging.Level
import java.util.logging.Logger

/**
 * Reads and writes a file's tags through jaudiotagger, which knows MP3 (ID3),
 * FLAC, M4A, OGG/Opus, WAV and AIFF. Works on a real [File] — the caller copies
 * a content-uri file into the cache and writes it back (see [LocalFileManager]).
 *
 * Offline: nothing here fetches anything; artwork only ever comes from the
 * bytes the user picked or from the file itself.
 */
object TagEditor {

    /** Every field the editor shows. Blank means "no value" and clears the tag. */
    data class Fields(
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val albumArtist: String = "",
        val composer: String = "",
        val genre: String = "",
        val year: String = "",
        val track: String = "",
        val disc: String = "",
        val comment: String = "",
        val lyrics: String = "",
    )

    /** What the info sheet shows about the audio stream itself. */
    data class StreamInfo(
        val format: String?,
        val bitrateKbps: Long?,
        val sampleRateHz: Int?,
        val bitsPerSample: Int?,
        val channels: String?,
        val lossless: Boolean?,
        val hasArtwork: Boolean,
    )

    private val KEYS: List<Pair<FieldKey, (Fields) -> String>> = listOf(
        FieldKey.TITLE to Fields::title,
        FieldKey.ARTIST to Fields::artist,
        FieldKey.ALBUM to Fields::album,
        FieldKey.ALBUM_ARTIST to Fields::albumArtist,
        FieldKey.COMPOSER to Fields::composer,
        FieldKey.GENRE to Fields::genre,
        FieldKey.YEAR to Fields::year,
        FieldKey.TRACK to Fields::track,
        FieldKey.DISC_NO to Fields::disc,
        FieldKey.COMMENT to Fields::comment,
        FieldKey.LYRICS to Fields::lyrics,
    )

    init {
        // Skips the java.awt/javax.imageio paths Android does not have.
        TagOptionSingleton.getInstance().isAndroid = true
        // It logs every frame it reads at INFO, which floods logcat.
        Logger.getLogger("org.jaudiotagger").level = Level.OFF
    }

    /** Extensions it can write. Anything else is read-only in the editor. */
    private val WRITABLE = setOf("mp3", "flac", "m4a", "mp4", "aac", "alac", "ogg", "oga", "opus", "wav", "aif", "aiff", "dsf", "wma")

    fun canWrite(extension: String?): Boolean = extension?.lowercase() in WRITABLE

    fun read(file: File): Fields? = runCatching {
        val tag = AudioFileIO.read(file).tag ?: return Fields()
        fun get(key: FieldKey) = runCatching { tag.getFirst(key) }.getOrNull().orEmpty()
        Fields(
            title = get(FieldKey.TITLE),
            artist = get(FieldKey.ARTIST),
            album = get(FieldKey.ALBUM),
            albumArtist = get(FieldKey.ALBUM_ARTIST),
            composer = get(FieldKey.COMPOSER),
            genre = get(FieldKey.GENRE),
            year = get(FieldKey.YEAR),
            track = get(FieldKey.TRACK),
            disc = get(FieldKey.DISC_NO),
            comment = get(FieldKey.COMMENT),
            lyrics = get(FieldKey.LYRICS),
        )
    }.getOrNull()

    /** The embedded cover's bytes, or null when there is none. */
    fun artwork(file: File): ByteArray? = runCatching {
        AudioFileIO.read(file).tag?.firstArtwork?.binaryData
    }.getOrNull()

    fun streamInfo(file: File): StreamInfo? = runCatching {
        val audio = AudioFileIO.read(file)
        val header = audio.audioHeader
        StreamInfo(
            format = header?.encodingType ?: header?.format,
            bitrateKbps = header?.bitRateAsNumber,
            sampleRateHz = header?.sampleRateAsNumber,
            bitsPerSample = header?.bitsPerSample?.takeIf { it > 0 },
            channels = header?.channels,
            lossless = header?.isLossless,
            hasArtwork = audio.tag?.firstArtwork != null,
        )
    }.getOrNull()

    /**
     * Writes [fields] into [file] in place. Fields not in [Fields] (ReplayGain,
     * other tools' frames, a second picture) are left as they were.
     *
     * [artwork]: new cover bytes; [removeArtwork] drops every embedded cover.
     * Throws on failure so the caller can keep the original file untouched.
     */
    fun write(file: File, fields: Fields, artwork: ByteArray? = null, artworkMime: String? = null, removeArtwork: Boolean = false) {
        val audio = AudioFileIO.read(file)
        val tag = audio.tagOrCreateAndSetDefault
        for ((key, value) in KEYS) {
            val text = value(fields).trim()
            // A field the format has no slot for (lyrics in a WAV's INFO chunk) is skipped, not fatal.
            runCatching { if (text.isEmpty()) tag.deleteField(key) else tag.setField(key, text) }
        }
        if (removeArtwork || artwork != null) runCatching { tag.deleteArtworkField() }
        if (artwork != null) {
            val art = ArtworkFactory.getNew().apply {
                binaryData = artwork
                mimeType = artworkMime ?: "image/jpeg"
                pictureType = 3 // front cover
            }
            tag.setField(art)
        }
        audio.commit()
    }
}
