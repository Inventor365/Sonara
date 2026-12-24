package com.music.bitchord.playback

import com.music.bitchord.data.model.ArtistRef
import com.music.bitchord.data.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HiddenMusicTest {
    private val hidden = HiddenMusic(setOf("browse:UC1", "video:v9", "browse:MPREb_1"), listOf("Nova "))

    private fun song(id: String, artist: String = "Someone", artistId: String? = null, artists: List<ArtistRef> = emptyList(), albumId: String? = null) =
        Song(videoId = id, title = id, artist = artist, thumbnailUrl = null, artistId = artistId, artists = artists, albumId = albumId)

    @Test
    fun `hidden songs and albums and artists are left out`() {
        assertTrue(hidden.hides(song("v9")))
        assertTrue(hidden.hides(song("a", albumId = "MPREb_1")))
        assertTrue(hidden.hides(song("b", artistId = "UC1")))
        assertTrue(hidden.hides(song("c", artist = "nova")))
        assertFalse(hidden.hides(song("d")))
    }

    @Test
    fun `a featured artist counts and a namesake does not`() {
        assertTrue(hidden.hides(song("a", artistId = "UC2", artists = listOf(ArtistRef("Lead", "UC2"), ArtistRef("Nova", "UC1")))))
        assertFalse(hidden.hides(song("b", artist = "Nova", artistId = "UC3", artists = listOf(ArtistRef("Nova", "UC3")))))
        assertFalse(hidden.hides(song("c", artist = "Nova", artistId = "UC3")))
    }

    @Test
    fun `a station from a hidden artist still plays`() {
        val songs = listOf(song("a", artistId = "UC1"), song("b"))
        assertEquals(listOf("b"), hidden.filter(songs, seed = song("x")).map { it.videoId })
        assertEquals(songs, hidden.filter(songs, seed = song("x", artistId = "UC1")))
        assertEquals(songs, HiddenMusic(emptySet()).filter(songs))
    }
}
