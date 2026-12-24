package com.music.bitchord.data

import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeFeedPolicyTest {
    private fun card(id: String, isVideo: Boolean = false) = ShelfItem(
        title = "Track $id", subtitle = "Artist $id", thumbnailUrl = null, videoId = id, browseId = null, isVideo = isVideo,
    )

    private fun titles(shelves: List<HomeShelf>) = shelves.map { it.title }

    private val feed = listOf(
        HomeShelf(YtMusicRepository.RECENT_TITLE, listOf(card("1")), layout = ShelfLayout.LIST),
        HomeShelf("Your playlists", listOf(card("2")), leading = true),
        HomeShelf("Albums & singles", listOf(card("3"))),
        HomeShelf("Novedades", listOf(card("4")), moreBrowseId = "FEmusic_new_releases_albums"),
        HomeShelf("Music videos", listOf(card("5", isVideo = true)), layout = ShelfLayout.VIDEO),
        HomeShelf("Trending", listOf(card("6"))),
        HomeShelf("Mixed for you", listOf(card("7"), card("8", isVideo = true))),
    )

    @Test
    fun `nothing hidden leaves the feed alone`() {
        assertEquals(feed, HomeFeedPolicy.apply(feed, HomeFeedFilter()))
    }

    @Test
    fun `zen keeps only what is the listener's own`() {
        val shown = HomeFeedPolicy.apply(feed, HomeFeedFilter(zen = true))
        assertEquals(listOf(YtMusicRepository.RECENT_TITLE, "Your playlists", "Mixed for you"), titles(shown))
        assertEquals(listOf("7"), shown.last().items.map { it.videoId })
    }

    @Test
    fun `language rows follow the leading rows and replace the charts even in zen`() {
        val rows = listOf(HomeShelf("Hindi trending", listOf(card("9"))))
        assertEquals(
            listOf(YtMusicRepository.RECENT_TITLE, "Your playlists", "Hindi trending", "Mixed for you"),
            titles(HomeFeedPolicy.apply(feed, HomeFeedFilter(zen = true), rows)),
        )
        assertFalse("Trending" in titles(HomeFeedPolicy.apply(feed, HomeFeedFilter(), rows)))
        assertEquals("Hindi trending", HomeFeedPolicy.apply(feed.drop(2), HomeFeedFilter(), rows).first().title)
    }

    @Test
    fun `languages survive being stored and songs are shared out without repeats`() {
        val parsed = MusicLanguage.parseCsv("hi, ta, invalid, hi, en")
        assertEquals(listOf(MusicLanguage.HINDI, MusicLanguage.TAMIL, MusicLanguage.ENGLISH), parsed)
        assertEquals("hi,ta,en", MusicLanguage.toCsv(parsed))
        val songs = LanguageShelves.interleaveDistinctSongs(
            listOf(
                listOf(Song("v1", "Song One", "Artist A", null), Song("v2", "Song Two", "Artist B", null)),
                listOf(Song("v1-dup", "Song One", "Artist A", null), Song("v3", "Song Three", "Artist C", null)),
            ),
        )
        assertEquals(listOf("v1", "v3", "v2"), songs.map { it.videoId })
        assertTrue(HomeFeedPolicy.isNoisyTitle("Movie Title Announcement (Promo)"))
        assertFalse(HomeFeedPolicy.isNoisyTitle("Ennamo Yeadho"))
    }
}
