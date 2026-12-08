package com.music.bitchord.data.settings

/**
 * Stream bitrate ceiling on the YouTube fallback path — MEDIUM, HIGH and
 * LOSSLESS all mean "whatever the best available Opus format is" there; what
 * actually tells them apart is which other sources are allowed to answer
 * *before* YouTube gets asked. That part is [permits], and the rungs read:
 *
 * - [LOSSLESS] — the user's own addons and JioSaavn both asked.
 * - [HIGH] — the addons skipped, JioSaavn asked.
 * - [MEDIUM] and [LOW] — both skipped; YouTube's own Opus ladder is all there
 *   is, capped at [maxKbps].
 *
 * [hourly] is what the ceiling costs in data over an hour of listening, which
 * is the only part of this a user actually cares about on a metered plan.
 */
enum class AudioQuality(
    val maxKbps: Int,
    val label: String,
    val detail: String,
    val hourly: String,
) {
    LOW(64, "Low", "~64 kbps · smallest download", "29 MB/hr"),
    MEDIUM(Int.MAX_VALUE, "Medium", "Best available · ~171 kbps Opus", "77 MB/hr"),
    HIGH(Int.MAX_VALUE, "High", "JioSaavn up to 320kbps, YouTube fallback", "144 MB/hr"),
    LOSSLESS(Int.MAX_VALUE, "Lossless", "Your addons + JioSaavn, bit-exact where available", "300+ MB/hr"),
    ;
}

/** What the phone's main player stands on, below the artwork. */
enum class PlayerTheme {
    /** The artwork's own colours hung off its bottom edge, as a mesh. */
    DEFAULT,

    /** v1.5's four quantised blobs, drifting behind the whole screen. */
    LEGACY,

    /** The cover blurred across the whole screen, as the lyrics and queue are. */
    SIMPLE,
}

/** The surface that was last open inside the expanded player. */
enum class LastPlayerScreen {
    MAIN,
    LYRICS,
    QUEUE,
}

/**
 * How the line being sung lights up.
 *
 * [HELD_NOTES] is Sonara's original bloom: light only on the letters of a note being carried.
 * [WHOLE_LINE] lights everything sung so far, word by word on word-synced lyrics and the whole
 * line on line-synced ones, with a wider halo. [OFF] draws no glow at all.
 */
enum class LyricsGlowStyle { HELD_NOTES, WHOLE_LINE, OFF }

/**
 * The expanded player's face on a phone held upright.
 *
 * [CLASSIC] is Sonara's player: the sleeve, the controls under it, lyrics and the queue
 * opening in place. [FLOW] is the cover across the whole screen with the lyrics running
 * large over its lower half and the controls in a column on the right (after Mochy's
 * flow-lyrics skin). Landscape, tablets and music videos keep the classic layouts.
 */
enum class PlayerStyle {
    CLASSIC,
    FLOW,
    /** Mochy's record player: the cover is the label, the arm the seek bar. */
    TURNTABLE,
    /** Mochy's poster: the cover cut into a great circle, the words big beneath it. */
    POSTER,
    /** Mochy's timeline: the screen split into played and left, the times riding the line. */
    TIMELINE,
    /** Mochy's lyrics stage: the timeline with the current line sung through at the top. */
    LYRICS,
    /** Mochy's bedside clock: a big quiet clock, the song small under it. */
    BEDSIDE,
    /** A pocket player's click wheel. */
    WHEEL,
}

/** The bloom strength the glow starts at: the alpha the original held-note bloom always used. */
const val DEFAULT_LYRICS_BLOOM = 0.62f

