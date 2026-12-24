package com.music.bitchord.data

import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.withoutTrending
import com.music.bitchord.data.model.withoutVideos
import java.util.Locale
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The languages a listener can ask Home to lean towards: two rows of songs in them, one of picks
 * and one of what is trending, take the place of YouTube's own charts, and mood stations take the
 * hint too.
 */
enum class MusicLanguage(
    val code: String,
    val label: String,
    val recommendationQueries: List<String>,
    val indiaTrendingQueries: List<String>,
    val moodHints: List<String>,
) {
    HINDI(
        code = "hi",
        label = "Hindi",
        recommendationQueries = listOf("Latest Hindi Hit Songs", "Best Hindi Bollywood Hits"),
        indiaTrendingQueries = listOf("Top Hindi Songs India Trending", "Bollywood Trending Hits India"),
        moodHints = listOf("hindi", "bollywood", "indian", "desi"),
    ),
    TAMIL(
        code = "ta",
        label = "Tamil",
        recommendationQueries = listOf("Latest Tamil Hit Songs", "Best Kollywood Tamil Hits"),
        indiaTrendingQueries = listOf("Top Tamil Songs India Trending", "Tamil Hits India Top 50"),
        moodHints = listOf("tamil", "kollywood"),
    ),
    TELUGU(
        code = "te",
        label = "Telugu",
        recommendationQueries = listOf("Latest Telugu Hit Songs", "Best Tollywood Telugu Hits"),
        indiaTrendingQueries = listOf("Top Telugu Songs India Trending", "Telugu Hits India Top 50"),
        moodHints = listOf("telugu", "tollywood"),
    ),
    MALAYALAM(
        code = "ml",
        label = "Malayalam",
        recommendationQueries = listOf("Latest Malayalam Hit Songs", "Best Malayalam Songs"),
        indiaTrendingQueries = listOf("Top Malayalam Songs India Trending", "Malayalam Hits India"),
        moodHints = listOf("malayalam", "mollywood"),
    ),
    KANNADA(
        code = "kn",
        label = "Kannada",
        recommendationQueries = listOf("Latest Kannada Hit Songs", "Best Kannada Songs"),
        indiaTrendingQueries = listOf("Top Kannada Songs India Trending", "Kannada Hits India"),
        moodHints = listOf("kannada", "sandalwood"),
    ),
    PUNJABI(
        code = "pa",
        label = "Punjabi",
        recommendationQueries = listOf("Latest Punjabi Hit Songs", "Best Punjabi Hits"),
        indiaTrendingQueries = listOf("Top Punjabi Songs India Trending", "Punjabi Hits India Top 50"),
        moodHints = listOf("punjabi"),
    ),
    BENGALI(
        code = "bn",
        label = "Bengali",
        recommendationQueries = listOf("Latest Bengali Hit Songs", "Best Bengali Songs"),
        indiaTrendingQueries = listOf("Top Bengali Songs India Trending", "Bengali Hits India"),
        moodHints = listOf("bengali", "bangla"),
    ),
    MARATHI(
        code = "mr",
        label = "Marathi",
        recommendationQueries = listOf("Latest Marathi Hit Songs", "Best Marathi Songs"),
        indiaTrendingQueries = listOf("Top Marathi Songs India Trending", "Marathi Hits India"),
        moodHints = listOf("marathi"),
    ),
    ENGLISH(
        code = "en",
        label = "English",
        recommendationQueries = listOf("Top English Pop Hits", "Popular English Songs"),
        indiaTrendingQueries = listOf("Top English Songs India Trending", "Global Top Pop Hits"),
        moodHints = listOf("english", "pop"),
    );

    companion object {
        fun parseCsv(raw: String): List<MusicLanguage> {
            if (raw.isBlank()) return emptyList()
            val byCode = entries.associateBy { it.code }
            return raw.split(',')
                .mapNotNull { token -> byCode[token.trim().lowercase(Locale.ROOT)] }
                .distinct()
        }

        fun toCsv(languages: List<MusicLanguage>): String =
            languages.distinct().joinToString(",") { it.code }

        fun moodHints(languages: List<MusicLanguage>): List<String> =
            languages.flatMap { it.moodHints }.distinct()
    }
}

/** What the listener wants kept off Home. [zen] is every one of these but the recents. */
data class HomeFeedFilter(
    val zen: Boolean = false,
    val hideRecents: Boolean = false,
    val hideVideos: Boolean = false,
    val hideTrending: Boolean = false,
    val hideNewReleases: Boolean = false,
)

object HomeFeedPolicy {
    private val NOISY_TITLES = listOf(
        "title announcement", "teaser", "trailer", "(promo)", "promo)", "reaction video", "#video", "#short",
    )

    /** Song titles that are really an advert for one, which language searches turn up. */
    fun isNoisyTitle(title: String): Boolean {
        val lower = title.trim().lowercase(Locale.ROOT)
        return lower.isEmpty() || NOISY_TITLES.any { it in lower }
    }

    /**
     * The feed as Home shows it: what [filter] hides taken out, and [languageShelves], if any, put
     * after Recently played and the app's own leading rows. Those stand in for YouTube's charts, so
     * the charts go when they are there.
     */
    fun apply(
        shelves: List<HomeShelf>,
        filter: HomeFeedFilter,
        languageShelves: List<HomeShelf> = emptyList(),
    ): List<HomeShelf> {
        var shown = shelves
        if (filter.hideRecents) shown = shown.filterNot { it.title == YtMusicRepository.RECENT_TITLE }
        if (filter.zen || filter.hideVideos) shown = shown.withoutVideos()
        if (filter.zen || filter.hideTrending || languageShelves.isNotEmpty()) {
            shown = shown.withoutTrending().filterNot { it.moreBrowseId == CHARTS || it.title.trim().equals("Charts", true) }
        }
        if (filter.zen || filter.hideNewReleases) shown = shown.filterNot(::isNewReleases)
        if (languageShelves.isEmpty()) return shown
        val at = 1 + shown.indexOfLast { it.leading || it.title == YtMusicRepository.RECENT_TITLE }
        return shown.take(at) + languageShelves + shown.drop(at)
    }

    /**
     * YouTube's Listen again as Speed dial: a grid under [title], first on the page. The web feed
     * this app reads still sends the shelf its apps now call Speed dial under the old name. Not every
     * account gets it, so without one the grid holds [mostPlayed], this app's own count.
     */
    fun withSpeedDial(
        shelves: List<HomeShelf>,
        title: String,
        mostPlayed: List<ShelfItem> = emptyList(),
    ): List<HomeShelf> {
        val source = shelves.firstOrNull { it.title.trim().lowercase(Locale.ROOT) in LISTEN_AGAIN_TITLES }
        val dial = source?.copy(title = title, subtitle = "", layout = ShelfLayout.GRID)
            ?: HomeShelf(title, mostPlayed, layout = ShelfLayout.GRID).takeIf { mostPlayed.size >= SPEED_DIAL_MIN }
            ?: return shelves
        // Recently played is no longer the first row, but still comes ahead of Find Your Mood.
        return listOf(dial) + shelves.filter { it !== source }.map {
            if (it.title == YtMusicRepository.RECENT_TITLE) it.copy(leading = true) else it
        }
    }

    private fun isNewReleases(shelf: HomeShelf): Boolean =
        shelf.moreBrowseId?.startsWith("FEmusic_new_releases") == true ||
            shelf.title.trim().lowercase(Locale.ROOT) in NEW_RELEASE_TITLES

    /** Fewer songs than a column's worth twice over make no grid. */
    private const val SPEED_DIAL_MIN = 6

    /** The shelf's name in the languages YouTube sends it in; nothing else marks it. */
    private val LISTEN_AGAIN_TITLES = setOf(
        "speed dial", "listen again", "nochmal anhören", "escuchar de nuevo", "volver a escuchar", "à réécouter",
        "ascolta di nuovo", "ouvir novamente", "posłuchaj ponownie", "dengarkan lagi", "putar ulang",
        "panggilan cepat", "lyssna igen", "tekrar dinle", "nghe lại", "quay số nhanh", "слушать снова",
        "האזנה חוזרת", "دوباره گوش دهید", "फिर से सुनें", "ฟังอีกครั้ง", "もう一度聴く", "スピードダイヤル",
        "다시 듣기", "스피드 다이얼", "再听一次", "再聽一次",
    )

    private const val CHARTS = "FEmusic_charts"
    private val NEW_RELEASE_TITLES = setOf("albums & singles", "new albums & singles", "new releases")
}

/** Songs in the listener's [MusicLanguage]s, found by searching YouTube Music for playlists of them. */
object LanguageShelves {
    private const val CACHE_TTL_MS = 20 * 60 * 1_000L
    private const val FETCH_TIMEOUT_MS = 12_000L
    private const val MAX_SONGS_PER_SHELF = 20

    data class Rows(val picks: List<Song>, val trending: List<Song>)

    private class Cached(val languages: List<MusicLanguage>, val atMs: Long, val rows: Rows)

    @Volatile
    private var cached: Cached? = null

    /** The two rows for [languages]; empty ones when nothing could be fetched. [fresh] skips the cache. */
    suspend fun load(languages: List<MusicLanguage>, fresh: Boolean = false): Rows {
        if (languages.isEmpty()) return Rows(emptyList(), emptyList())
        cached?.takeIf { !fresh && it.languages == languages && System.currentTimeMillis() - it.atMs < CACHE_TTL_MS }
            ?.let { return it.rows }
        val rows = coroutineScope {
            val picks = async { row(languages.map { it.recommendationQueries }) }
            val trending = async { row(languages.map { it.indiaTrendingQueries }) }
            Rows(picks.await(), trending.await())
        }
        if (rows.picks.isNotEmpty() && rows.trending.isNotEmpty()) {
            cached = Cached(languages, System.currentTimeMillis(), rows)
        }
        return rows
    }

    fun shelf(title: String, songs: List<Song>): HomeShelf? = songs.takeIf { it.isNotEmpty() }?.let {
        HomeShelf(
            title = title,
            items = songs.map { song ->
                ShelfItem(
                    title = song.title,
                    subtitle = song.artist,
                    thumbnailUrl = song.thumbnailUrl,
                    videoId = song.videoId,
                    browseId = null,
                    artist = song.artist,
                )
            },
            layout = ShelfLayout.LIST,
        )
    }

    private suspend fun row(queriesPerLanguage: List<List<String>>): List<Song> = withTimeoutOrNull(FETCH_TIMEOUT_MS) {
        coroutineScope {
            interleaveDistinctSongs(queriesPerLanguage.map { async { fetchSongsForQueries(it) } }.awaitAll())
                .filterNot { HomeFeedPolicy.isNoisyTitle(it.title) }
                .take(MAX_SONGS_PER_SHELF)
        }
    }.orEmpty()

    private suspend fun fetchSongsForQueries(queries: List<String>): List<Song> {
        val collected = mutableListOf<Song>()
        for (query in queries) {
            val playlistResults = YtMusicRepository.search(query, SearchFilter.PLAYLISTS)
                .getOrNull()
                .orEmpty()
                .mapNotNull { (it as? SearchResult.Browse)?.item?.browseId }
                .take(2)

            for (browseId in playlistResults) {
                val playlistId = browseId.removePrefix("VL")
                val tracks = YtMusicRepository.playlistAsAudio(playlistId)
                    .getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?: YtMusicRepository.browseSongs(browseId).getOrNull()?.songs.orEmpty()
                collected += tracks
                if (collected.size >= MAX_SONGS_PER_SHELF) break
            }
            if (collected.size >= MAX_SONGS_PER_SHELF) break
        }

        if (collected.size < 8 && queries.isNotEmpty()) {
            val fallbackSongs = YtMusicRepository.search(queries.first(), SearchFilter.SONGS)
                .getOrNull()
                .orEmpty()
                .mapNotNull { row ->
                    when (row) {
                        is SearchResult.TopTrack -> row.song
                        is SearchResult.Track -> row.song
                        is SearchResult.Browse -> null
                    }
                }
            collected += fallbackSongs
        }
        return collected
    }

    fun interleaveDistinctSongs(groups: List<List<Song>>): List<Song> {
        if (groups.isEmpty()) return emptyList()
        val seenIds = HashSet<String>()
        val seenTitleArtist = HashSet<String>()
        val iterators = groups.map { it.iterator() }
        val result = mutableListOf<Song>()
        var progressed = true
        while (progressed) {
            progressed = false
            for (iterator in iterators) {
                while (iterator.hasNext()) {
                    val song = iterator.next()
                    val key = "${song.title.trim().lowercase(Locale.ROOT)}|${song.artist.trim().lowercase(Locale.ROOT)}"
                    if (seenIds.add(song.videoId) && seenTitleArtist.add(key)) {
                        result += song
                        progressed = true
                        break
                    }
                }
            }
        }
        return result
    }
}
