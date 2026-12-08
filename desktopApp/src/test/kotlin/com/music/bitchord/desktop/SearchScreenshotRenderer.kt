package com.music.bitchord.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.ui.screens.SearchScreen
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * Renders the desktop Search page offscreen: the idle categories and a results page with
 * Mochy's top-result pick. Skipped unless -Dbitchord.renderScreenshots=<dir> is set.
 */
class SearchScreenshotRenderer {

    @Test
    fun renderSearchPages() {
        val outDir = System.getProperty("bitchord.renderScreenshots")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        val target = if (outDir.isAbsolute) outDir else File("..", outDir.path)
        target.mkdirs()
        com.music.bitchord.ui.player.PlayerPlatform.install(DesktopPlayerHost)
        com.music.bitchord.ui.AppUi.install(DesktopAppUiHost)
        val moods = listOf("Chill", "Commute", "Focus", "Party", "Romance", "Sleep", "Workout", "Feel good")
        val genres = listOf("Hip-hop", "Indie & alternative", "Pop", "Rock", "Jazz", "Electronic")
        val colors = listOf(0xFF7AAED0, 0xFFCC6A55, 0xFF9C8AC0, 0xFFD0A060, 0xFFC07A92, 0xFF6A88B0, 0xFF86B890, 0xFF8090C8)
        val sections = listOf(
            MoodGenreSection("Moods & moments", moods.mapIndexed { i, t -> MoodGenre(t, "m$i", null, stripeColor = colors[i % colors.size]) }),
            MoodGenreSection("Genres", genres.mapIndexed { i, t -> MoodGenre(t, "g$i", null, stripeColor = colors[(i + 3) % colors.size]) }),
        )
        shoot(File(target, "search-idle.png"), 1100, 820) { page(query = "", results = null, sections = sections) }
        val rows = listOf<SearchResult>(
            SearchResult.TopTrack(Song("v1", "Daylight (Remix)", "Other Band", null, durationText = "3:12")),
            SearchResult.Track(Song("v2", "Daylight", "Harbour Lights", null, durationText = "4:01")),
            SearchResult.Track(Song("v3", "Night Drive", "Harbour Lights", null, durationText = "3:44")),
            SearchResult.Browse(BrowseItem("a1", "Harbour Lights", "Artist", null, BrowseType.ARTIST)),
            SearchResult.Browse(BrowseItem("al1", "Low Tide", "Album • Harbour Lights", null, BrowseType.ALBUM)),
        )
        shoot(File(target, "search-artist-top.png"), 1100, 820) {
            page(query = "harbour lights", results = UiState.Success(rows), sections = sections)
        }
        shoot(File(target, "search-song-top.png"), 1100, 820) {
            page(query = "daylight harbour lights", results = UiState.Success(rows), sections = sections)
        }
    }

    @Composable
    private fun page(query: String, results: UiState<List<SearchResult>>?, sections: List<MoodGenreSection>) {
        SearchScreen(
            query = query, onQueryChange = {}, filter = SearchFilter.ALL, currentSong = null, isPlaying = false,
            onFilterChange = {}, results = results, loadingMore = false, onLoadMore = {},
            listState = rememberLazyListState(), scrollResetTrigger = 0, focusRequested = false, onFocusHandled = {},
            onSongClick = { _, _ -> }, onSongLongPress = {}, onSongSwipe = {}, onTopResultPlay = {}, onTopResultPlaylist = {},
            onBrowseClick = {}, history = emptyList(), suggestions = emptyList(), typeaheadResults = emptyList(),
            onSubmit = {}, onSuggestionClick = {}, onHistoryClick = {}, onHistoryRemove = {}, onHistoryClear = {},
            contentPadding = PaddingValues(0.dp), topPadding = 0.dp, showField = false,
            browseSections = sections, onBrowseCategoryClick = {},
        )
    }

    private fun shoot(file: File, width: Int, height: Int, content: @Composable () -> Unit) {
        val scale = 1f
        val scene = ImageComposeScene(width, height, density = Density(scale)) {
            MaterialTheme(colorScheme = desktopColorScheme()) {
                CompositionLocalProvider(LocalContentColor provides Color.White) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
                }
            }
        }
        try {
            var image = scene.render(0)
            val start = System.nanoTime()
            while (System.nanoTime() - start < 1_500_000_000L) {
                runBlocking { kotlinx.coroutines.delay(100) }
                image = scene.render(System.nanoTime() - start)
            }
            file.writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            println("rendered ${file.absolutePath}")
        } finally {
            scene.close()
        }
    }
}
