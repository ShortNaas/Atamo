package com.music.beatchord.data.model

import kotlin.test.Test
import kotlin.test.assertEquals

class ArtistCreditsTest {

    private fun song(artist: String, id: String = artist) = Song(videoId = id, title = id, artist = artist, thumbnailUrl = null)

    @Test
    fun featureMarkersAlwaysSplit() {
        assertEquals(listOf("Drake", "Future"), ArtistCredits.split("Drake feat. Future"))
        assertEquals(listOf("Drake", "Rihanna"), ArtistCredits.split("Drake (ft. Rihanna)"))
        assertEquals(listOf("Drake", "A", "B", "C"), ArtistCredits.split("Drake featuring A, B & C"))
        assertEquals(listOf("A", "B"), ArtistCredits.split("A; B"))
    }

    @Test
    fun ambiguousSeparatorsOnlySplitIntoKnownArtists() {
        assertEquals(listOf("Simon & Garfunkel"), ArtistCredits.split("Simon & Garfunkel"))
        assertEquals(listOf("Tyler, The Creator"), ArtistCredits.split("Tyler, The Creator", setOf("tyler")))
        assertEquals(listOf("Drake", "Future"), ArtistCredits.split("Drake & Future", setOf("drake", "future")))
    }

    @Test
    fun featuresOnOneAlbumFileUnderTheMainArtist() {
        val songs = listOf(
            song("Drake", "1"),
            song("Drake feat. Future", "2"),
            song("Drake ft. Rihanna", "3"),
            song("drake & Future", "4"),
        )
        val index = ArtistCredits.index(songs)
        assertEquals(setOf("Drake", "Future", "Rihanna"), index.keys)
        assertEquals(listOf("1", "2", "3", "4"), index.getValue("Drake").map { it.videoId })
        assertEquals(listOf("2", "4"), ArtistCredits.songsBy("future", songs).map { it.videoId })
        // A whole credit, as a track's "Open artist" passes it, opens the main artist.
        assertEquals(listOf("1", "2", "3", "4"), ArtistCredits.songsBy("Drake feat. Future", songs).map { it.videoId })
    }
}
