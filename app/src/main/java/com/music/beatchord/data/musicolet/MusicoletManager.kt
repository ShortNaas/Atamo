package com.music.beatchord.data.musicolet

import com.music.beatchord.data.model.Song
import org.json.JSONArray
import org.json.JSONObject
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Writes playlists in Musicolet's .mpl format (and plain M3U8) for the
 * playlist export. Importing from Musicolet was removed.
 */
object MusicoletManager {
    private const val BLOWFISH_KEY = "JSTMUSIC_2"

    /**
     * Encrypts data using Blowfish/ECB/PKCS5Padding with key JSTMUSIC_2.
     */
    fun encryptBlowfish(data: ByteArray): ByteArray {
        val keySpec = SecretKeySpec(BLOWFISH_KEY.toByteArray(Charsets.UTF_8), "Blowfish")
        val cipher = Cipher.getInstance("Blowfish/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec)
        return cipher.doFinal(data)
    }

    /**
     * Writes a playlist in Musicolet .mpl JSON format.
     */
    fun writeMpl(title: String, songs: List<Song>, encrypt: Boolean = false): ByteArray {
        val obj = JSONObject()
        obj.put("NAME", title)

        val pathsArray = JSONArray()
        val titlesArray = JSONArray()
        val albumsArray = JSONArray()
        val artistsArray = JSONArray()
        val durationsArray = JSONArray()

        for (song in songs) {
            // A file path: Musicolet cannot open another app's content:// URI.
            val path = song.localPath ?: song.localUri ?: song.videoId
            pathsArray.put(path)
            titlesArray.put(song.title)
            albumsArray.put(song.albumName ?: "")
            artistsArray.put(song.artist)
            durationsArray.put(parseDurationToMs(song.durationText))
        }

        obj.put("S_P", pathsArray)
        obj.put("S_T", titlesArray)
        obj.put("S_AL", albumsArray)
        obj.put("S_AR", artistsArray)
        obj.put("S_D", durationsArray)

        val raw = obj.toString().toByteArray(Charsets.UTF_8)
        return if (encrypt) encryptBlowfish(raw) else raw
    }

    private fun parseDurationToMs(text: String?): Long {
        if (text.isNullOrBlank()) return 0L
        val parts = text.split(":")
        return when (parts.size) {
            2 -> {
                val m = parts[0].toLongOrNull() ?: 0L
                val s = parts[1].toLongOrNull() ?: 0L
                (m * 60 + s) * 1000L
            }
            3 -> {
                val h = parts[0].toLongOrNull() ?: 0L
                val m = parts[1].toLongOrNull() ?: 0L
                val s = parts[2].toLongOrNull() ?: 0L
                (h * 3600 + m * 60 + s) * 1000L
            }
            else -> 0L
        }
    }
}
