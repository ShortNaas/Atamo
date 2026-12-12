package com.music.beatchord.data

import android.content.ContentUris
import android.content.ContentValues
import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.music.beatchord.data.DebugLog as Log
import com.music.beatchord.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Asks the user to let this app change audio files it did not create — the
 * system "Allow BeatChord to modify this file?" dialog. True when allowed.
 * Supplied by the activity, which is the only thing that can show it.
 */
typealias FileConsent = suspend (IntentSender) -> Boolean

object LocalFileManager {

    private const val TAG = "BeatChord"

    /**
     * Runs [block]; if Android refuses because the file belongs to another app
     * (every file the user copied onto the phone), asks via [consent] and runs
     * it once more. From Android 10 on that dialog is the only way in; below it
     * the plain storage permission covers everything.
     */
    private suspend fun <T> withWriteAccess(
        context: Context,
        uri: Uri,
        consent: FileConsent,
        block: () -> T,
    ): T {
        try {
            return block()
        } catch (e: SecurityException) {
            val sender = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    MediaStore.createWriteRequest(context.contentResolver, listOf(uri)).intentSender
                Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && e is RecoverableSecurityException ->
                    e.userAction.actionIntent.intentSender
                else -> throw e
            }
            if (!consent(sender)) throw SecurityException("not allowed to modify $uri")
            return block()
        }
    }

    private fun Song.contentUri(): Uri? =
        localUri?.takeIf { it.startsWith("content://") }?.let(Uri::parse)
            ?: videoId.takeIf { it.startsWith("content://") }?.let(Uri::parse)

    suspend fun deleteSong(context: Context, song: Song, consent: FileConsent): Boolean = withContext(Dispatchers.IO) {
        val uri = song.contentUri()
        val deleted = runCatching {
            when {
                uri == null -> song.localPath?.let { File(it).delete() } == true
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> try {
                    context.contentResolver.delete(uri, null, null) > 0
                } catch (_: SecurityException) {
                    // The system deletes the file itself once the user agrees.
                    consent(MediaStore.createDeleteRequest(context.contentResolver, listOf(uri)).intentSender)
                }
                else -> withWriteAccess(context, uri, consent) {
                    val rows = context.contentResolver.delete(uri, null, null)
                    rows > 0 || song.localPath?.let { File(it).delete() } == true
                }
            }
        }.onFailure { Log.w(TAG, "delete failed for ${song.localUri}: ${it.message}") }.getOrDefault(false)
        song.localPath?.let { MediaScannerConnection.scanFile(context, arrayOf(it), null, null) }
        deleted
    }

    /**
     * Moves the file into [targetDirectory]. From Android 10 that is a change to
     * the MediaStore row's RELATIVE_PATH, which moves the file on disk and keeps
     * its id — so playlists and play counts still point at it.
     */
    suspend fun moveSong(context: Context, song: Song, targetDirectory: File, consent: FileConsent): Boolean = withContext(Dispatchers.IO) {
        val uri = song.contentUri()
        if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val root = Environment.getExternalStorageDirectory().absolutePath
            val relative = targetDirectory.absolutePath.removePrefix(root).trim('/') + "/"
            val values = ContentValues().apply { put(MediaStore.MediaColumns.RELATIVE_PATH, relative) }
            return@withContext runCatching {
                withWriteAccess(context, uri, consent) { context.contentResolver.update(uri, values, null, null) > 0 }
            }.onFailure { Log.w(TAG, "move failed for $uri: ${it.message}") }.getOrDefault(false)
        }
        val sourceFile = song.localPath?.let { File(it) }?.takeIf { it.exists() } ?: return@withContext false
        targetDirectory.mkdirs()
        val destinationFile = File(targetDirectory, sourceFile.name)
        var moved = sourceFile.renameTo(destinationFile)
        if (!moved) {
            moved = runCatching {
                sourceFile.inputStream().use { input -> destinationFile.outputStream().use { input.copyTo(it) } }
                destinationFile.length() == sourceFile.length() && sourceFile.delete()
            }.getOrDefault(false)
        }
        if (moved) {
            MediaScannerConnection.scanFile(context, arrayOf(sourceFile.absolutePath, destinationFile.absolutePath), null, null)
        }
        moved
    }

    /** The file's extension, from its path or the provider's display name. */
    fun extensionOf(context: Context, song: Song): String? {
        val uri = song.contentUri() ?: song.localPath?.let { Uri.fromFile(File(it)) } ?: return null
        return fileExtension(context, song, uri)
    }

    /**
     * Copies the song's file into the cache so a tag library can open it as a
     * [File]; null when it cannot be read. The caller deletes it.
     */
    suspend fun cacheCopy(context: Context, song: Song, name: String = "tag_read"): File? = withContext(Dispatchers.IO) {
        val ext = extensionOf(context, song) ?: return@withContext null
        val out = File(context.cacheDir, "$name.$ext")
        runCatching {
            val direct = song.localPath?.let(::File)?.takeIf { it.canRead() }
            if (direct != null) {
                direct.inputStream().use { input -> out.outputStream().use { input.copyTo(it) } }
            } else {
                val uri = song.contentUri() ?: return@withContext null
                context.contentResolver.openInputStream(uri)?.use { input -> out.outputStream().use { input.copyTo(it) } }
                    ?: return@withContext null
            }
            out
        }.getOrNull()
    }

    /**
     * Runs [read] on the song's file: straight from its path when that works,
     * else on a cache copy — some readers refuse a file they could not also
     * write, which every other app's file is from Android 11 on.
     */
    suspend fun <T> readFile(context: Context, song: Song, read: (File) -> T?): T? = withContext(Dispatchers.IO) {
        val direct = song.localPath?.let(::File)?.takeIf { it.canRead() && it.extension.isNotEmpty() }
        if (direct != null) runCatching { read(direct) }.getOrNull()?.let { return@withContext it }
        val copy = cacheCopy(context, song) ?: return@withContext null
        try { runCatching { read(copy) }.getOrNull() } finally { copy.delete() }
    }

    /** Why a tag edit did not happen, for the message the user sees. */
    enum class TagEditResult { OK, UNSUPPORTED, DENIED, FAILED }

    /**
     * Writes [fields] (and optionally new or removed artwork) into the song's
     * own file, then updates its MediaStore row and rescans it.
     *
     * The file is edited as a copy in the cache and only then written back. If
     * writing back fails half-way, the untouched backup is written in its
     * place, so a failed edit never leaves a damaged file.
     */
    suspend fun editSongTags(
        context: Context,
        song: Song,
        fields: TagEditor.Fields,
        consent: FileConsent,
        artwork: ByteArray? = null,
        artworkMime: String? = null,
        removeArtwork: Boolean = false,
    ): TagEditResult = withContext(Dispatchers.IO) {
        val extension = extensionOf(context, song)
        if (!TagEditor.canWrite(extension)) return@withContext TagEditResult.UNSUPPORTED
        val backup = cacheCopy(context, song, "tag_backup") ?: return@withContext TagEditResult.FAILED
        val edited = File(context.cacheDir, "tag_edit.$extension")
        try {
            backup.copyTo(edited, overwrite = true)
            runCatching { TagEditor.write(edited, fields, artwork, artworkMime, removeArtwork) }
                .onFailure {
                    Log.w(TAG, "tag write failed for ${song.localUri}: ${it.message}")
                    return@withContext TagEditResult.FAILED
                }

            val uri = song.contentUri()
            val directFile = song.localPath?.let(::File)?.takeIf { uri == null || Build.VERSION.SDK_INT <= Build.VERSION_CODES.P }
            val writeBack: (File) -> Unit = { source ->
                if (directFile != null) {
                    source.copyTo(directFile, overwrite = true)
                } else {
                    val out = context.contentResolver.openOutputStream(uri!!, "wt") ?: error("could not open $uri")
                    out.use { stream -> source.inputStream().use { it.copyTo(stream) } }
                }
            }
            try {
                if (uri != null) withWriteAccess(context, uri, consent) { writeBack(edited) } else writeBack(edited)
            } catch (e: SecurityException) {
                Log.w(TAG, "tag edit not allowed for $uri: ${e.message}")
                return@withContext TagEditResult.DENIED
            } catch (e: Exception) {
                Log.w(TAG, "tag write-back failed for $uri, restoring: ${e.message}")
                runCatching { writeBack(backup) }
                return@withContext TagEditResult.FAILED
            }

            // The row is what the library reads until the scanner catches up.
            if (uri != null) {
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.TITLE, fields.title.trim())
                        put(MediaStore.Audio.Media.ARTIST, fields.artist.trim())
                        put(MediaStore.Audio.Media.ALBUM, fields.album.trim())
                    }
                    context.contentResolver.update(uri, values, null, null)
                }
            }
            song.localPath?.let { MediaScannerConnection.scanFile(context, arrayOf(it), null, null) }
            TagEditResult.OK
        } finally {
            backup.delete()
            edited.delete()
        }
    }

    /** The container extension of the file behind [uri], from whichever source still names it. */
    private fun fileExtension(context: Context, song: Song, uri: Uri): String? {
        song.localPath?.extensionOf()?.let { return it }
        uri.path?.extensionOf()?.let { return it }
        // A MediaStore uri carries an id rather than a file name; its
        // DISPLAY_NAME column is what still says what the file is called.
        displayName(context, uri)?.extensionOf()?.let { return it }
        return when (context.contentResolver.getType(uri)?.lowercase()?.substringBefore(';')?.trim()) {
            "audio/flac", "audio/x-flac" -> "flac"
            "audio/mp4", "audio/m4a", "audio/x-m4a" -> "m4a"
            else -> null
        }
    }

    private fun String.extensionOf(): String? =
        substringAfterLast('/')
            .substringAfterLast('.', "")
            .lowercase()
            .takeIf { it.isNotEmpty() && it.length <= 5 && it.all(Char::isLetterOrDigit) }

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        if (uri.scheme != "content") {
            null
        } else {
            context.contentResolver
                .query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }
    }.getOrNull()

    /**
     * Where Move starts browsing: the top-level folders Android lets an audio
     * file live in (from Android 10 a file outside them cannot be moved by path).
     */
    fun moveRoots(): List<File> = buildList {
        add(Environment.DIRECTORY_MUSIC)
        add(Environment.DIRECTORY_PODCASTS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(Environment.DIRECTORY_AUDIOBOOKS)
        add(Environment.DIRECTORY_DOWNLOADS)
    }.map { Environment.getExternalStoragePublicDirectory(it) }

    /** Visible subfolders of [dir], by name. */
    fun subfolders(dir: File): List<File> =
        dir.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }?.sortedBy { it.name.lowercase() }.orEmpty()
}
