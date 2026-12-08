package com.music.bitchord.data.stats

import android.content.Context
import com.music.bitchord.R

/**
 * Lines for under Home's greeting that come from the listener's own week: the song they
 * can't stop replaying, the artist they keep going back to, how many hours, how late. Each
 * is only offered when the numbers behind it are real and big enough to be worth saying;
 * a quiet week gives none, and Home falls back to its usual lines.
 */
object HomeLines {
    suspend fun forThisWeek(context: Context): List<String> {
        val week = runCatching { ListeningStats.summary(ReplayPeriod.THIS_WEEK) }.getOrNull() ?: return emptyList()
        if (week.totalPlays < 5) return emptyList()
        val lines = mutableListOf<String>()
        week.songs.firstOrNull()?.takeIf { it.plays >= 5 }?.let {
            lines += context.getString(R.string.home_line_song, it.song.title, it.plays)
        }
        week.artists.firstOrNull()?.takeIf { it.plays >= 8 && it.ms * 3 >= week.totalMs }?.let {
            lines += context.getString(R.string.home_line_artist, it.title)
        }
        if (week.hours >= 5) {
            lines += context.getString(R.string.home_line_hours, week.hours.toInt())
        }
        val late = week.hourOfDay.take(5).sum()
        if (week.totalMs >= 60 * 60_000L && late * 2 > week.totalMs) {
            lines += context.getString(R.string.home_line_night)
        }
        when {
            week.distinctArtists >= 25 -> lines += context.getString(R.string.home_line_explorer, week.distinctArtists)
            week.distinctArtists in 1..3 && week.totalPlays >= 15 ->
                lines += context.getString(R.string.home_line_loyal, week.distinctArtists)
        }
        return lines
    }
}
