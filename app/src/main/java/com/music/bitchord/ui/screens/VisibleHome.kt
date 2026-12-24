package com.music.bitchord.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.HomeFeedFilter
import com.music.bitchord.data.HomeFeedPolicy
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.withoutBlocked
import com.music.bitchord.data.settings.AppSettings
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
    val blocked by AppSettings.blockedFeedItems.collectAsStateWithLifecycle()
    val inLanguages by languageShelves.collectAsStateWithLifecycle()
    val filter = HomeFeedFilter(zen, hideRecents, hideVideos, hideTrending, hideNewReleases)
    return remember(home, filter, blocked, inLanguages) {
        val loaded = home as? UiState.Success ?: return@remember home
        val blockedArtists = blocked.filter { it.kind == "ARTIST" }
            .mapNotNullTo(HashSet()) { it.title.trim().lowercase().takeIf(String::isNotEmpty) }
        UiState.Success(
            HomeFeedPolicy.apply(loaded.data, filter, inLanguages)
                .withoutBlocked(blocked.mapTo(HashSet()) { it.key }, blockedArtists),
        )
    }
}

/** Whether Home leaves out Find Your Mood: its own switch, or Zen Mode. */
@Composable
internal fun rememberMoodsHidden(): Boolean {
    val hidden by AppSettings.hideHomeMoods.collectAsStateWithLifecycle()
    val zen by AppSettings.zenMode.collectAsStateWithLifecycle()
    return hidden || zen
}
