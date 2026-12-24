package com.music.bitchord.ui.screens

import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.christmas_greetings
import com.music.bitchord.sharedui.resources.christmas_greetings_cheeky
import com.music.bitchord.sharedui.resources.christmas_greetings_dark
import com.music.bitchord.sharedui.resources.christmas_greetings_unhinged
import com.music.bitchord.sharedui.resources.christmas_quotes
import com.music.bitchord.sharedui.resources.christmas_quotes_cheeky
import com.music.bitchord.sharedui.resources.christmas_quotes_dark
import com.music.bitchord.sharedui.resources.christmas_quotes_unhinged
import com.music.bitchord.sharedui.resources.greetings_afternoon
import com.music.bitchord.sharedui.resources.greetings_afternoon_cheeky
import com.music.bitchord.sharedui.resources.greetings_afternoon_dark
import com.music.bitchord.sharedui.resources.greetings_afternoon_unhinged
import com.music.bitchord.sharedui.resources.greetings_evening
import com.music.bitchord.sharedui.resources.greetings_evening_cheeky
import com.music.bitchord.sharedui.resources.greetings_evening_dark
import com.music.bitchord.sharedui.resources.greetings_evening_unhinged
import com.music.bitchord.sharedui.resources.greetings_morning
import com.music.bitchord.sharedui.resources.greetings_morning_cheeky
import com.music.bitchord.sharedui.resources.greetings_morning_dark
import com.music.bitchord.sharedui.resources.greetings_morning_unhinged
import com.music.bitchord.sharedui.resources.greetings_night
import com.music.bitchord.sharedui.resources.greetings_night_cheeky
import com.music.bitchord.sharedui.resources.greetings_night_dark
import com.music.bitchord.sharedui.resources.greetings_night_unhinged
import com.music.bitchord.sharedui.resources.home_quotes
import com.music.bitchord.sharedui.resources.home_quotes_cheeky
import com.music.bitchord.sharedui.resources.home_quotes_dark
import com.music.bitchord.sharedui.resources.home_quotes_unhinged
import kotlinx.coroutines.flow.MutableStateFlow
import org.jetbrains.compose.resources.StringArrayResource

/**
 * How cheeky Home's greeting and the line under it are, from 1 (Polite) to 5 (Dark). Playful, 2,
 * is the voice Sonara has always had. The app keeps [level] in step with its setting.
 */
object GreetingHumour {
    const val POLITE = 1
    const val PLAYFUL = 2
    const val CHEEKY = 3
    const val UNHINGED = 4
    const val DARK = 5
    val LEVELS = POLITE..DARK

    val level = MutableStateFlow(PLAYFUL)

    /** Polite keeps the plain greetings and the gentle lines at the head of Playful's lists. */
    private const val POLITE_GREETINGS = 2
    private const val POLITE_QUOTES = 17

    /**
     * Cheeky, Unhinged and Dark are written in English only. A joke rarely survives translation,
     * so another language keeps Playful's translated lines rather than switching to English.
     */
    fun effective(level: Int, language: String): Int {
        val clamped = level.coerceIn(POLITE, DARK)
        return if (clamped >= CHEEKY && language != "en") PLAYFUL else clamped
    }

    /**
     * Whether Home speaks in its Christmas voice: in the Christmas look, in English (the lines
     * are written in English only; other languages keep their everyday greetings).
     */
    fun christmas(lookIsChristmas: Boolean, language: String): Boolean = lookIsChristmas && language == "en"

    /** [christmas]: the Christmas set for [level], the same at any hour (no "good morning" at 2 a.m.). */
    fun greetings(hour: Int, level: Int, christmas: Boolean = false): StringArrayResource {
        if (christmas) {
            return when (level) {
                CHEEKY -> Res.array.christmas_greetings_cheeky
                UNHINGED -> Res.array.christmas_greetings_unhinged
                DARK -> Res.array.christmas_greetings_dark
                else -> Res.array.christmas_greetings
            }
        }
        val part = when (hour) {
            in 5..11 -> 0
            in 12..16 -> 1
            in 17..21 -> 2
            else -> 3
        }
        val sets = when (level) {
            CHEEKY -> listOf(Res.array.greetings_morning_cheeky, Res.array.greetings_afternoon_cheeky, Res.array.greetings_evening_cheeky, Res.array.greetings_night_cheeky)
            UNHINGED -> listOf(Res.array.greetings_morning_unhinged, Res.array.greetings_afternoon_unhinged, Res.array.greetings_evening_unhinged, Res.array.greetings_night_unhinged)
            DARK -> listOf(Res.array.greetings_morning_dark, Res.array.greetings_afternoon_dark, Res.array.greetings_evening_dark, Res.array.greetings_night_dark)
            else -> listOf(Res.array.greetings_morning, Res.array.greetings_afternoon, Res.array.greetings_evening, Res.array.greetings_night)
        }
        return sets[part]
    }

    fun quotes(level: Int, christmas: Boolean = false): StringArrayResource = if (christmas) {
        when (level) {
            CHEEKY -> Res.array.christmas_quotes_cheeky
            UNHINGED -> Res.array.christmas_quotes_unhinged
            DARK -> Res.array.christmas_quotes_dark
            else -> Res.array.christmas_quotes
        }
    } else when (level) {
        CHEEKY -> Res.array.home_quotes_cheeky
        UNHINGED -> Res.array.home_quotes_unhinged
        DARK -> Res.array.home_quotes_dark
        else -> Res.array.home_quotes
    }

    /** The lines a level draws from, once its array is read. */
    fun trim(lines: List<String>, level: Int, quotes: Boolean): List<String> =
        if (level == POLITE) lines.take(if (quotes) POLITE_QUOTES else POLITE_GREETINGS).ifEmpty { lines } else lines
}
