package com.music.bitchord.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.HomeFeedFilter
import com.music.bitchord.data.HomeFeedPolicy
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.withoutBlocked
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.stats.ReplayPeriod
import com.music.bitchord.ui.components.shelvesWithDeviceCovers
import kotlinx.coroutines.flow.StateFlow

/** The Home feed with what Settings hides taken out and the preferred languages' rows put in. */
@Composable
internal fun rememberVisibleHome(
    feed: UiState<List<HomeShelf>>,
    languageShelves: StateFlow<List<HomeShelf>>,
): UiState<List<HomeShelf>> {
    val home = shelvesWithDeviceCovers(feed)
    val zen by AppSettings.zenMode.collectAsStateWithLifecycle()
    val hideRecents by AppSettings.hideRecents.collectAsStateWithLifecycle()
    val hideVideos by AppSettings.hideHomeVideos.collectAsStateWithLifecycle()
    val hideTrending by AppSettings.hideTrending.collectAsStateWithLifecycle()
    val hideNewReleases by AppSettings.hideHomeNewReleases.collectAsStateWithLifecycle()
    val speedDialOn by AppSettings.homeSpeedDial.collectAsStateWithLifecycle()
    val speedDial = if (speedDialOn) stringResource(R.string.speed_dial) else null
    val mostPlayed = if (speedDialOn) rememberMostPlayed(home) else emptyList()
    val blocked by AppSettings.blockedFeedItems.collectAsStateWithLifecycle()
    val inLanguages by languageShelves.collectAsStateWithLifecycle()
    val filter = HomeFeedFilter(zen, hideRecents, hideVideos, hideTrending, hideNewReleases)
    return remember(home, filter, blocked, inLanguages, speedDial, mostPlayed) {
        val loaded = home as? UiState.Success ?: return@remember home
        val blockedArtists = blocked.filter { it.kind == "ARTIST" }
            .mapNotNullTo(HashSet()) { it.title.trim().lowercase().takeIf(String::isNotEmpty) }
        val shown = HomeFeedPolicy.apply(loaded.data, filter, inLanguages)
            .withoutBlocked(blocked.mapTo(HashSet()) { it.key }, blockedArtists)
        UiState.Success(if (speedDial == null) shown else HomeFeedPolicy.withSpeedDial(shown, speedDial, mostPlayed))
    }
}

/** This app's most played songs of the year, counted again each time [feed] loads. */
@Composable
private fun rememberMostPlayed(feed: UiState<List<HomeShelf>>): List<ShelfItem> {
    val listener by ListeningStats.scopeRevision.collectAsStateWithLifecycle()
    return produceState(emptyList<ShelfItem>(), feed, listener) {
        val songs = runCatching { ListeningStats.summary(ReplayPeriod.THIS_YEAR) }.getOrNull()?.songs.orEmpty().map { it.song }
        value = AppSettings.hiddenMusic().filter(songs)
            .filter { it.localUri == null && it.localPath == null }
            .take(SPEED_DIAL_SONGS)
            .map { ShelfItem(it.title, it.artist, it.thumbnailUrl, it.videoId, browseId = null, isExplicit = it.isExplicit) }
    }.value
}

private const val SPEED_DIAL_SONGS = 18

/** Whether Home leaves out Find Your Mood: its own switch, or Zen Mode. */
@Composable
internal fun rememberMoodsHidden(): Boolean {
    val hidden by AppSettings.hideHomeMoods.collectAsStateWithLifecycle()
    val zen by AppSettings.zenMode.collectAsStateWithLifecycle()
    return hidden || zen
}
