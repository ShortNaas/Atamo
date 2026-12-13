package work.naas.atamo.playback

/**
 * How far ahead of the speaker one player's sink is writing, in media
 * microseconds; written by the sink, 0 when it has nothing to say.
 *
 * On a float route the output buffer holds about four seconds — Media3 sizes it
 * for 8x playback once the AudioTrack is doing the speed — so a gain change made
 * in the DSP chain is heard seconds later. [CrossfadeController] reads this to
 * keep its headroom trim in step with what is actually playing.
 */
class SinkLead {
    @Volatile
    var leadUs: Long = 0L
}

/**
 * How far ahead of the speaker each side of a crossfade is writing. An
 * interface so [CrossfadeController] stays testable without an audio sink.
 */
interface SinkLeads {
    /** The session player's sink, in media milliseconds. Zero means "applied as it is heard". */
    fun incomingLeadMs(): Long = 0L

    /** The spare player's sink. */
    fun outgoingLeadMs(): Long = 0L

    /** For callers with no audio sink — tests, and the default wiring. */
    object None : SinkLeads
}
