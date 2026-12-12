package com.music.beatchord.data.model

/**
 * Splits a track's artist tag into the people on it, so "Drake feat. Future"
 * and "Drake ft. Rihanna" both file under Drake (and under Future and Rihanna)
 * instead of each becoming an artist of its own.
 *
 * Two kinds of separator, trusted differently:
 * - A feature marker (feat., ft., featuring) and `;` always split. Nobody's
 *   name contains them.
 * - `,`, `&`, ` x ` and ` / ` split only when every piece is an artist the
 *   library already knows on their own. That keeps "Simon & Garfunkel",
 *   "Tyler, The Creator" and "Earth, Wind & Fire" whole, while "Drake & Future"
 *   splits when both have tracks of their own.
 */
object ArtistCredits {

    private val FEATURE = Regex("""\s*[(\[]?\s*\b(?:feat\.?|ft\.?|featuring)\s+""", RegexOption.IGNORE_CASE)
    private val HARD = Regex("""\s*;\s*""")
    private val SOFT = Regex("""\s*,\s*|\s+&\s+|\s+x\s+|\s+/\s+""", RegexOption.IGNORE_CASE)

    /** The artists named on [artist], first-billed first. [known] is lower-cased names. */
    fun split(artist: String, known: Set<String> = emptySet()): List<String> {
        val parts = FEATURE.split(artist, limit = 2)
        val main = parts[0]
        val featured = parts.getOrNull(1)?.trim()?.trimEnd(')', ']')?.trim()
        val names = mutableListOf<String>()
        for (chunk in HARD.split(main)) names += softSplit(chunk, known)
        // Featured lists are lists by definition: "A, B & C" there is three people.
        if (!featured.isNullOrBlank()) {
            for (chunk in HARD.split(featured)) names += SOFT.split(chunk)
        }
        return names.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
    }

    private fun softSplit(chunk: String, known: Set<String>): List<String> {
        val pieces = SOFT.split(chunk).map { it.trim() }.filter { it.isNotEmpty() }
        if (pieces.size < 2) return listOf(chunk)
        return if (pieces.all { it.lowercase() in known }) pieces else listOf(chunk)
    }

    /**
     * Names the library has on their own: whole tags with no feature marker,
     * plus everyone credited after one. Lower-cased.
     */
    fun knownArtists(songs: List<Song>): Set<String> {
        val known = HashSet<String>()
        for (song in songs) {
            val parts = FEATURE.split(song.artist, limit = 2)
            for (chunk in HARD.split(parts[0])) chunk.trim().takeIf { it.isNotEmpty() }?.let { known += it.lowercase() }
            parts.getOrNull(1)?.trim()?.trimEnd(')', ']')?.let { featured ->
                for (name in HARD.split(featured).flatMap { SOFT.split(it) }) {
                    name.trim().takeIf { it.isNotEmpty() }?.let { known += it.lowercase() }
                }
            }
        }
        return known
    }

    /**
     * Every artist → their tracks, a track listed under each artist on it.
     * Keys use the spelling seen first; matching ignores case.
     */
    fun index(songs: List<Song>): Map<String, List<Song>> {
        val known = knownArtists(songs)
        val display = HashMap<String, String>()
        val byArtist = LinkedHashMap<String, MutableList<Song>>()
        for (song in songs) {
            for (name in split(song.artist, known)) {
                val key = name.lowercase()
                val shown = display.getOrPut(key) { name }
                byArtist.getOrPut(shown) { mutableListOf() } += song
            }
        }
        return byArtist
    }

    /**
     * The tracks that credit [artist] anywhere on them. A whole credit
     * ("Drake feat. Future", from a track's own menu) means its first-billed artist.
     */
    fun songsBy(artist: String, songs: List<Song>): List<Song> {
        val known = knownArtists(songs)
        val wanted = primary(artist.trim(), known).lowercase()
        return songs.filter { song -> split(song.artist, known).any { it.lowercase() == wanted } }
    }

    /** The first-billed artist, for an album's subtitle. */
    fun primary(artist: String, known: Set<String> = emptySet()): String = split(artist, known).firstOrNull() ?: artist
}
