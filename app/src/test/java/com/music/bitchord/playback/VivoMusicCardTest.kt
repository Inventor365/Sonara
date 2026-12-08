package com.music.bitchord.playback

import androidx.media3.common.HeartRating
import androidx.media3.common.MediaMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class VivoMusicCardTest {

    @Test
    fun `card keys change what media3 compares when the heart or loop changes`() {
        val base = MediaMetadata.Builder().setTitle("Song").build()
        val liked = VivoMusicCard.withCardKeys(base, liked = true, loopMode = VivoMusicCard.LOOP_LIST)
        val unliked = VivoMusicCard.withCardKeys(base, liked = false, loopMode = VivoMusicCard.LOOP_LIST)
        val single = VivoMusicCard.withCardKeys(base, liked = true, loopMode = VivoMusicCard.LOOP_SINGLE)
        // Media3 ignores extras when comparing, so each change must show in a compared field.
        assertNotEquals(liked, unliked)
        assertNotEquals(liked, single)
        assertEquals(HeartRating(true), liked.overallRating)
        assertEquals("Song", liked.title)
    }

    @Test
    fun `lyrics go to the card as lrc`() {
        assertEquals("[01:02.34]Hello there\n[00:00.00]Start", VivoMusicCard.lrc(listOf(62_345L to "Hello\nthere", -5L to "Start")))
    }
}
