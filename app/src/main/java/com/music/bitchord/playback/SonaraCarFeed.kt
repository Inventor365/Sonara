package com.music.bitchord.playback

import com.music.bitchord.data.lyrics.LyricLine
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * What Sonara's own Android Auto screens (see the car package) read from the running
 * [PlaybackService] without reaching into it: the platform session token Android Auto's player
 * is drawn from, and the playing song's lyrics as the service already loads them for the car.
 */
internal object SonaraCarFeed {
    /** Set while the service's session exists. */
    val token = MutableStateFlow<android.media.session.MediaSession.Token?>(null)

    class Lyrics(val videoId: String, val lines: List<LyricLine>, val synced: Boolean)

    /** The playing song's lyrics; null while none are loaded. */
    val lyrics = MutableStateFlow<Lyrics?>(null)
}
