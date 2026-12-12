package com.music.beatchord

import com.music.beatchord.data.model.Song
import com.music.beatchord.data.playlists.M3uImport
import com.music.beatchord.data.playlists.PlaylistFormats
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistFormatsTest {

    private fun song(id: String, title: String, artist: String, path: String) =
        Song(videoId = id, title = title, artist = artist, thumbnailUrl = null, localPath = path)

    private val library = listOf(
        song("a", "Yesterday", "The Beatles", "/m/Yesterday.flac"),
        song("b", "Yesterday", "Leona Lewis", "/m/Yesterday (Leona).mp3"),
        song("c", "Hey, Jude", "The Beatles", "/m/Hey Jude.mp3"),
    )

    @Test
    fun `exportify csv matches by title and artist`() {
        val csv = "\"Track URI\",\"Track Name\",\"Artist Name(s)\"\n" +
            "\"spotify:track:1\",\"Yesterday - Remastered 2009\",\"The Beatles\"\n" +
            "\"spotify:track:2\",\"Hey, Jude\",\"The Beatles\"\n" +
            "\"spotify:track:3\",\"Yesterday\",\"Leona Lewis, Someone\"\n"
        val entries = PlaylistFormats.parse("list.csv", csv)
        assertEquals(listOf("a", "c", "b"), M3uImport.match(entries, library).map { it.videoId })
    }

    @Test
    fun `pls xspf and text lists`() {
        val pls = "[playlist]\nFile1=/other/pc/Hey Jude.mp3\nTitle1=x\nNumberOfEntries=1\n"
        assertEquals(listOf("c"), M3uImport.match(PlaylistFormats.parse("a.pls", pls), library).map { it.videoId })

        val xspf = "<playlist><trackList><track><location>file:///m/Yesterday%20(Leona).mp3</location>" +
            "<title>Yesterday</title></track></trackList></playlist>"
        assertEquals(listOf("b"), M3uImport.match(PlaylistFormats.parse("a.xspf", xspf), library).map { it.videoId })

        val txt = "Leona Lewis - Yesterday\nThe Beatles - Hey Jude\n"
        assertEquals(listOf("b", "c"), M3uImport.match(PlaylistFormats.parse("a.txt", txt), library).map { it.videoId })
    }

    @Test
    fun `csv export round-trips through import`() {
        val bytes = PlaylistFormats.write(PlaylistFormats.Format.CSV, "x", library)
        val entries = PlaylistFormats.parse("x.csv", bytes.decodeToString())
        assertEquals(listOf("a", "b", "c"), M3uImport.match(entries, library).map { it.videoId })
    }
}
