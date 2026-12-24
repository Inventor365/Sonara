package com.music.bitchord.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.DevicePlaylistCovers
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.spotify.LocalPlaylistStore
import kotlinx.coroutines.flow.MutableStateFlow

/** Which playlist is being given a cover of its own on this device; [DeviceCoverHost] shows the sheet. */
object DeviceCoverPicker {
    internal class Target(val browseId: String, val songs: List<Song>)

    internal val target = MutableStateFlow<Target?>(null)

    fun open(browseId: String, songs: List<Song>) {
        val known = songs.ifEmpty {
            LocalPlaylistStore.getPlaylist(browseId)?.songs ?: OfflinePlaylists.get(browseId)?.songs.orEmpty()
        }
        target.value = Target(browseId, known)
    }
}

/** The covers picked on this device, by browse id. */
@Composable
private fun deviceCovers(): Map<String, String> {
    DevicePlaylistCovers.ensureInit(LocalContext.current)
    val covers by DevicePlaylistCovers.covers.collectAsStateWithLifecycle()
    return covers
}

/** These cards, each under the cover picked for it here if there is one. */
@Composable
internal fun withDeviceCovers(items: List<ShelfItem>): List<ShelfItem> {
    val covers = deviceCovers()
    return remember(items, covers) { items.covered(covers) }
}

@Composable
internal fun withDeviceCovers(shelf: HomeShelf): HomeShelf {
    val covers = deviceCovers()
    return remember(shelf, covers) { shelf.copy(items = shelf.items.covered(covers)) }
}

@Composable
internal fun shelvesWithDeviceCovers(state: UiState<List<HomeShelf>>): UiState<List<HomeShelf>> {
    val covers = deviceCovers()
    return remember(state, covers) {
        if (covers.isEmpty() || state !is UiState.Success) state
        else UiState.Success(state.data.map { it.copy(items = it.items.covered(covers)) })
    }
}

@Composable
internal fun libraryWithDeviceCovers(state: UiState<LibraryPage>): UiState<LibraryPage> {
    val covers = deviceCovers()
    return remember(state, covers) {
        if (covers.isEmpty() || state !is UiState.Success) state
        else UiState.Success(state.data.copy(shelves = state.data.shelves.map { it.copy(items = it.items.covered(covers)) }))
    }
}

@Composable
internal fun withDeviceCover(page: DetailPage): DetailPage =
    deviceCovers()[page.browseId]?.let { page.copy(thumbnailUrl = it) } ?: page

private fun List<ShelfItem>.covered(covers: Map<String, String>): List<ShelfItem> =
    if (covers.isEmpty()) this else map { item -> covers[item.browseId]?.let { item.copy(thumbnailUrl = it) } ?: item }

@Composable
internal fun DeviceCoverHost() {
    val target by DeviceCoverPicker.target.collectAsStateWithLifecycle()
    val covers = deviceCovers()
    target?.let {
        DeviceCoverSheet(it.browseId, it.songs, it.browseId in covers) { DeviceCoverPicker.target.value = null }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceCoverSheet(
    browseId: String,
    songs: List<Song>,
    hasOwnCover: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            DevicePlaylistCovers.saveFromGallery(context, browseId, uri)
            onDismiss()
        }
    }

    val playlistArtworks = remember(songs) {
        songs.asSequence()
            .mapNotNull { it.thumbnailUrl }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.device_cover_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = stringResource(R.string.playlist_cover_choose),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            if (hasOwnCover) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            DevicePlaylistCovers.clear(context, browseId)
                            onDismiss()
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = stringResource(R.string.device_cover_reset),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            if (playlistArtworks.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "hdr_playlist") {
                        Text(
                            text = stringResource(R.string.device_cover_from_songs),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    items(playlistArtworks, key = { "pl:$it" }) { artUrl ->
                        ArtworkChoiceTile(artUrl) {
                            DevicePlaylistCovers.set(context, browseId, artUrl)
                            onDismiss()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtworkChoiceTile(artUrl: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = artUrl.artworkAt(ROW_ART_PX),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
    }
}
