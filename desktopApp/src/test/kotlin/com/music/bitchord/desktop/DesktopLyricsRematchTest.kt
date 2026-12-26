package com.music.bitchord.desktop

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Lyrics matched on the catalogue's length are matched again once the stream says otherwise. */
class DesktopLyricsRematchTest {
    @Test
    fun `a fallback match on another recording's length is redone`() {
        assertTrue(desktopLyricsNeedRematch(streamLengthMs = 213_000, matchedOnMs = 245_000, matchedOnEngine = false, manual = false))
    }

    @Test
    fun `a match on the stream's own length stays`() {
        assertFalse(desktopLyricsNeedRematch(streamLengthMs = 213_400, matchedOnMs = 213_000, matchedOnEngine = true, manual = false))
    }

    @Test
    fun `a fallback length within two seconds stays`() {
        assertFalse(desktopLyricsNeedRematch(streamLengthMs = 213_900, matchedOnMs = 213_000, matchedOnEngine = false, manual = false))
    }

    @Test
    fun `a manual pick or search is never second-guessed`() {
        assertFalse(desktopLyricsNeedRematch(streamLengthMs = 213_000, matchedOnMs = 245_000, matchedOnEngine = false, manual = true))
    }

    @Test
    fun `nothing happens before the stream reports a length`() {
        assertFalse(desktopLyricsNeedRematch(streamLengthMs = 0, matchedOnMs = 245_000, matchedOnEngine = false, manual = false))
    }

    @Test
    fun `a lookup that had no length at all is redone once there is one`() {
        assertTrue(desktopLyricsNeedRematch(streamLengthMs = 171_000, matchedOnMs = 0, matchedOnEngine = false, manual = false))
        assertTrue(desktopLyricsNeedRematch(streamLengthMs = 171_000, matchedOnMs = 0, matchedOnEngine = false, manual = true))
    }

    @Test
    fun `a lookup still waiting for the length is not restarted`() {
        assertFalse(desktopLyricsNeedRematch(streamLengthMs = 171_000, matchedOnMs = LYRICS_NOT_MATCHED, matchedOnEngine = false, manual = false))
    }

    @Test
    fun `a song without a catalogue length waits out a slow first start`() {
        assertTrue(desktopLyricsLengthWaitMs(0) >= 15_000)
        assertTrue(desktopLyricsLengthWaitMs(171_000) <= 3_000)
    }
}
