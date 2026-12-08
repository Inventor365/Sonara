package com.music.bitchord.ui.screens

import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchTopPickTest {
    private fun song(id: String, title: String, artist: String, video: Boolean = false) =
        Song(id, title, artist, null, isVideo = video)

    private val rows = listOf(
        SearchResult.TopTrack(song("v0", "Daylight", "David Kushner")),
        SearchResult.Track(song("v1", "Daylight", "Harbour Lights")),
        SearchResult.Track(song("v2", "Night Drive", "Harbour Lights")),
        SearchResult.Browse(BrowseItem("a0", "Daylight", "Artist", null, BrowseType.ARTIST)),
        SearchResult.Browse(BrowseItem("a1", "Harbour Lights", "Artist", null, BrowseType.ARTIST)),
        SearchResult.Browse(BrowseItem("a2", "Beyoncé", "Artist", null, BrowseType.ARTIST)),
    )

    private fun id(row: SearchResult?) = when (row) {
        is SearchResult.TopTrack -> row.song.videoId
        is SearchResult.Track -> row.song.videoId
        is SearchResult.Browse -> row.item.browseId
        null -> null
    }

    @Test
    fun aSongTitledExactlyAsTypedKeepsYouTubesPlaceOverASameNamedArtist() {
        assertEquals("v0", id(pickTopResult(rows, "Daylight")))
    }

    @Test
    fun anArtistNamedExactlyAsTypedWins() {
        assertEquals("a1", id(pickTopResult(rows, "harbour  lights")))
    }

    @Test
    fun titleAndArtistWordsTogetherFindTheSong() {
        assertEquals("v1", id(pickTopResult(rows, "daylight harbour lights")))
    }

    @Test
    fun accentsDoNotMatter() {
        assertEquals("a2", id(pickTopResult(rows, "beyonce")))
    }

    @Test
    fun nothingMatchingFallsBackToYouTubesFirst() {
        assertEquals("v0", id(pickTopResult(rows, "zzz")))
    }

    @Test
    fun theSongBeatsItsMusicVideo() {
        val clip = listOf(
            SearchResult.Track(song("m", "Ashes", "Stellar", video = true)),
            SearchResult.Track(song("s", "Ashes", "Stellar")),
        )
        assertEquals("s", id(pickTopResult(clip, "ashes stellar")))
    }
}
