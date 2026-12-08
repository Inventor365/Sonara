package com.music.bitchord.playback

import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.greetings_afternoon
import com.music.bitchord.sharedui.resources.greetings_evening
import com.music.bitchord.sharedui.resources.greetings_morning
import com.music.bitchord.sharedui.resources.greetings_night
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import org.jetbrains.compose.resources.getStringArray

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

    /**
     * The phone's greeting for this part of the day, from the same lines. One line per part of
     * the day, so a car list that reloads keeps its heading. Null if the lines can't be read.
     */
    suspend fun greeting(): String? {
        val hour = LocalTime.now().hour
        val (part, lines) = when (hour) {
            in 5..11 -> 0 to Res.array.greetings_morning
            in 12..16 -> 1 to Res.array.greetings_afternoon
            in 17..21 -> 2 to Res.array.greetings_evening
            else -> 3 to Res.array.greetings_night
        }
        val all = runCatching { getStringArray(lines) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        return all[Math.floorMod(LocalDate.now().toEpochDay() * 4 + part, all.size.toLong()).toInt()]
    }
}
