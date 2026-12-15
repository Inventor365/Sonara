package com.music.bitchord.playback

import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.sharedui.resources.Res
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
        val part = when (hour) {
            in 5..11 -> 0
            in 12..16 -> 1
            in 17..21 -> 2
            else -> 3
        }
        // The same humour level as the phone's Home.
        val humour = com.music.bitchord.ui.screens.GreetingHumour.let {
            it.effective(it.level.value, java.util.Locale.getDefault().language)
        }
        val lines = com.music.bitchord.ui.screens.GreetingHumour.greetings(hour, humour)
        val all = runCatching { getStringArray(lines) }.getOrNull()
            ?.let { com.music.bitchord.ui.screens.GreetingHumour.trim(it, humour, quotes = false) }
            ?.takeIf { it.isNotEmpty() } ?: return null
        return all[Math.floorMod(LocalDate.now().toEpochDay() * 4 + part, all.size.toLong()).toInt()]
    }
}
