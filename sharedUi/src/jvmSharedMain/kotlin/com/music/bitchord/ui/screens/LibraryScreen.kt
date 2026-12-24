package com.music.bitchord.ui.screens

import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.components.contextClick
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.components.thumbnailBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import com.music.bitchord.sharedui.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.music.bitchord.ui.components.revealItem
import androidx.compose.foundation.lazy.LazyListState
import com.music.bitchord.ui.components.ShelfRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.settings.LibrarySort
import com.music.bitchord.ui.AppUi
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.components.LIBRARY_GRID_SPACING
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.SearchField
import com.music.bitchord.ui.components.filterPlaylists
import com.music.bitchord.ui.components.SHELF_CARD_WIDTH
import com.music.bitchord.ui.components.libraryGrid
import com.music.bitchord.ui.components.librarySkeleton
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay
import com.music.bitchord.ui.theme.themedShape

/**
 * The signed-in library: the saved collections, as shelves of cards.
 *
 * Deliberately only the collections. This page used to end with two runs of
 * track rows — "Liked Music" and "Songs" — which are two overlapping answers
 * to the same question and read as one list that couldn't make up its mind: a
 * track that stopped being liked didn't leave the page, it moved down it, into
 * a section most people had taken for more of the same. Liked Music is a
 * playlist, and it is reached the way every other playlist here is, by opening
 * its card.
 *
 * The liked list is still fetched — it is what the rest of the app reads a
 * track's rating off (see MainViewModel's `likeStatuses`); it just isn't a
 * second place to browse it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    signedIn: Boolean,
    state: UiState<LibraryPage>,
    listState: LazyListState,
    onShelfItemClick: (ShelfItem) -> Unit,
    onShelfItemLongPress: (ShelfItem) -> Unit,
    onNewPlaylist: () -> Unit,
    onImportSpotifyPlaylist: (() -> Unit)? = null,
    /** Opens the import dialog for a public Apple Music playlist link. */
    onImportAppleMusicPlaylist: (() -> Unit)? = null,
    /** Opens the import dialog for an Amazon Music playlist (pasted track list). */
    onImportAmazonMusicPlaylist: (() -> Unit)? = null,
    /**
     * A shelf's "Show all" — every shelf's row here stops at five cards (see
     * [LibraryGridShelf]), so this is the only way to reach whatever didn't
     * fit.
     */
    onShowAll: (HomeShelf) -> Unit,
    /**
     * The way in to Replay at the head of the page — the row of Replay cards,
     * their placeholders while the history is read, or nothing at all.
     */
    replay: @Composable () -> Unit,
    onSignIn: () -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    /**
     * The device's folders — downloads, local files, the remote libraries this
     * build supports — drawn as a list under the Replay cards. Built by the
     * app, since which of those exist is the platform's business.
     */
    links: List<LibraryLink>,
    /**
     * The "On device" shelf under that list: the releases kept on this device
     * whole. Left off the page entirely while there are none.
     */
    deviceItems: List<ShelfItem>,
    /** The big "Library" heading; the desktop's pages carry none. */
    showTitle: Boolean = true,
    collabSection: (@Composable (query: String) -> Unit)? = null,
    /**
     * Takes the big heading's place: the phone's profile head — the listener's Pass and
     * their listening time. Hidden while the page is being searched, like the Replay row.
     */
    header: (@Composable () -> Unit)? = null,
    /** The services the Imported tab counts and the banner's marks drift past; empty hides both. */
    services: List<LibraryService> = emptyList(),
    /** An import running now, shown on the banner in place of its invitation. */
    importStatus: LibraryImportStatus? = null,
    onOpenImportStatus: () -> Unit = {},
) {
    val pinnedPlaylists by AppUi.host.pinnedPlaylists.collectAsStateWithLifecycle()
    val onDevice = stringResource(Res.string.on_device)
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(LibraryTab.ALL) }
    var choosingImport by remember { mutableStateOf(false) }
    val searching = query.isNotBlank()
    fun HomeShelf.matching(): HomeShelf =
        if (searching) copy(items = filterPlaylists(items, query) { it.title }) else this
    val reveal = remember { com.music.bitchord.ui.components.RevealMemory.of("library") }
    val page = (state as? UiState.Success)?.data
    val shelfNames = LibraryShelfNames(
        songs = stringResource(Res.string.library_songs),
        playlists = stringResource(Res.string.playlists),
        albums = stringResource(Res.string.albums),
        artists = stringResource(Res.string.artists),
        subscriptions = stringResource(Res.string.subscriptions),
        podcasts = stringResource(Res.string.library_podcasts),
    )
    if (choosingImport) ImportChooserDialog(services, onDismiss = { choosingImport = false })
    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            if (header != null) {
                if (!searching) revealItem(reveal, "profile-header") { header() }
            } else if (showTitle) {
                item {
                    Text(
                        text = stringResource(Res.string.library),
                        style = MaterialTheme.typography.displayLarge.copy(shadow = com.music.bitchord.ui.theme.heroTextShadow()),
                        color = com.music.bitchord.ui.theme.heroTitleColor(MaterialTheme.colorScheme.onBackground),
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
                    )
                }
            }
            if (signedIn || collabSection != null) {
                item(key = "search") {
                    SearchField(
                        query = query,
                        onQueryChange = { query = it },
                        onSubmit = {},
                        placeholder = stringResource(Res.string.library_search_hint),
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
                    )
                }
            }
            if (searching) {
                librarySearchResults(
                    signedIn = signedIn,
                    state = state,
                    query = query,
                    deviceShelf = HomeShelf(title = onDevice, items = deviceItems).matching(),
                    matching = { it.matching() },
                    collabSection = collabSection,
                    onShelfItemClick = onShelfItemClick,
                    onShelfItemLongPress = onShelfItemLongPress,
                    onShowAll = onShowAll,
                    pinnedPlaylists = pinnedPlaylists,
                )
                return@LazyColumn
            }
            item(key = "tabs") {
                LibraryTabChips(selected = tab, onSelect = { tab = it }, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
            }
            val banner: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
                if (services.isNotEmpty()) {
                    revealItem(reveal, "import-banner") {
                        LibraryImportBanner(
                            services = services,
                            status = importStatus,
                            onImport = { choosingImport = true },
                            onOpenStatus = onOpenImportStatus,
                            modifier = Modifier.padding(bottom = 28.dp),
                        )
                    }
                }
            }
            val rowsOf = { tabOf: LibraryTab -> links.filter { it.tab == tabOf }.map { it.entry(onShelfItemClick, onShelfItemLongPress) } }
            when (tab) {
                LibraryTab.ALL -> {
                    // Apple Music's list: Liked songs, then the account's own parts, then this phone's.
                    val rows = rowsOf(LibraryTab.ALL) +
                        (if (signedIn && page != null) libraryCards(page, shelfNames, onShowAll) else emptyList()) +
                        rowsOf(LibraryTab.ON_DEVICE)
                    revealItem(reveal, "category-list") {
                        LibraryCategoryList(rows, Modifier.padding(bottom = 22.dp))
                    }
                    if (signedIn && state is UiState.Loading) librarySkeleton()
                    if (signedIn && state is UiState.Error) {
                        item { MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry) }
                    }
                    revealItem(reveal, "replay") { replay() }
                    banner()
                    if (!signedIn) {
                        revealItem(reveal, "shelf:$PLAYLISTS") {
                            val emptyPlaylists = HomeShelf(PLAYLISTS, emptyList())
                            PlaylistShelf(
                                shelf = emptyPlaylists,
                                onItemClick = onShelfItemClick,
                                onItemLongPress = onShelfItemLongPress,
                                onNewPlaylist = onNewPlaylist,
                                onImportSpotifyPlaylist = onImportSpotifyPlaylist.takeIf { services.isEmpty() },
                                onImportAppleMusicPlaylist = onImportAppleMusicPlaylist.takeIf { services.isEmpty() },
                                onImportAmazonMusicPlaylist = onImportAmazonMusicPlaylist.takeIf { services.isEmpty() },
                                onShowAll = { onShowAll(emptyPlaylists) },
                            )
                        }
                        item {
                            MessageState(
                                message = stringResource(Res.string.library_sign_in_description),
                                actionLabel = stringResource(Res.string.sign_in),
                                onAction = onSignIn,
                            )
                        }
                    } else if (page != null) {
                        val playlists = page.shelves.firstOrNull { it.title == PLAYLISTS } ?: HomeShelf(PLAYLISTS, emptyList())
                        val pinnedFirst = playlists.pinnedFirst(pinnedPlaylists)
                        // The New playlist tile leads the account's playlists, as before.
                        revealItem(reveal, "shelf:$PLAYLISTS") {
                            PlaylistShelf(
                                shelf = pinnedFirst.copy(title = shelfNames.playlists),
                                onItemClick = onShelfItemClick,
                                onItemLongPress = onShelfItemLongPress,
                                onNewPlaylist = onNewPlaylist,
                                onImportSpotifyPlaylist = onImportSpotifyPlaylist.takeIf { services.isEmpty() },
                                onImportAppleMusicPlaylist = onImportAppleMusicPlaylist.takeIf { services.isEmpty() },
                                onImportAmazonMusicPlaylist = onImportAmazonMusicPlaylist.takeIf { services.isEmpty() },
                                onShowAll = { onShowAll(pinnedFirst) },
                                pinnedPlaylists = pinnedPlaylists,
                            )
                        }
                        // Apple Music's big artwork: the albums and other saved things the feeds put first.
                        val recent = page.shelves.filter { it.title != PLAYLISTS && it.title != "Artists" && it.title != "Subscriptions" }
                            .flatMap { it.items }
                            .distinctBy { it.browseId ?: it.title }
                            .take(6)
                        if (recent.isNotEmpty()) {
                            item(key = "recent-title") {
                                LibrarySectionTitle(stringResource(Res.string.library_recent_activity), Modifier.padding(bottom = 12.dp))
                            }
                            revealItem(reveal, "recent-grid") {
                                LibraryArtworkGrid(recent, onShelfItemClick, onShelfItemLongPress, pinnedPlaylists, Modifier.padding(bottom = 26.dp))
                            }
                        }
                    }
                }
                LibraryTab.ON_DEVICE -> {
                    revealItem(reveal, "device-list") {
                        LibraryCategoryList(rowsOf(LibraryTab.ON_DEVICE), Modifier.padding(bottom = 24.dp))
                    }
                    if (deviceItems.isNotEmpty()) {
                        item(key = "device-title") { LibrarySectionTitle(onDevice, Modifier.padding(bottom = 12.dp)) }
                        revealItem(reveal, "device-grid") {
                            LibraryArtworkGrid(deviceItems, onShelfItemClick, onShelfItemLongPress, modifier = Modifier.padding(bottom = 26.dp))
                        }
                    }
                }
                LibraryTab.IMPORTED -> {
                    banner()
                    importedTab(
                        services = services,
                        importedLinks = links.filter { it.tab == LibraryTab.IMPORTED },
                        onShelfItemClick = onShelfItemClick,
                        onShelfItemLongPress = onShelfItemLongPress,
                        onImport = { choosingImport = true },
                        // The account's own library has nothing to import: its card opens its playlists.
                        onOpenOwn = {
                            page?.shelves?.firstOrNull { it.title == PLAYLISTS }?.let { onShowAll(it.copy(title = shelfNames.playlists)) }
                        },
                    )
                }
                LibraryTab.TOGETHER -> {
                    links.filter { it.tab == LibraryTab.TOGETHER }.forEach { link ->
                        revealItem(reveal, "together:${link.item.browseId}") {
                            LibraryFeatureCard(link.entry(onShelfItemClick, onShelfItemLongPress), Modifier.padding(bottom = 24.dp))
                        }
                    }
                    if (collabSection != null) {
                        revealItem(reveal, "collab-section") { collabSection(query) }
                    }
                }
            }
        }
    }
}

/** The library feeds' names in the listener's language; the feeds themselves are named in English. */
private class LibraryShelfNames(
    val songs: String,
    val playlists: String,
    val albums: String,
    val artists: String,
    val subscriptions: String,
    val podcasts: String,
)

/** Songs and each saved feed as a row of the list, in Apple Music's order; empty feeds are left out. */
private fun libraryCards(page: LibraryPage, names: LibraryShelfNames, onShowAll: (HomeShelf) -> Unit): List<LibraryCardEntry> {
    val cards = mutableListOf<LibraryCardEntry>()
    val order = listOf(PLAYLISTS, "Artists", "Albums", "Subscriptions", "Podcasts")
    val byTitle = page.shelves.associateBy { it.title }
    fun feed(title: String) {
        val shelf = byTitle[title] ?: return
        val (name, icon) = when (title) {
            PLAYLISTS -> names.playlists to androidx.compose.material.icons.Icons.AutoMirrored.Rounded.QueueMusic
            "Artists" -> names.artists to androidx.compose.material.icons.Icons.Rounded.Mic
            "Albums" -> names.albums to androidx.compose.material.icons.Icons.Rounded.Album
            "Subscriptions" -> names.subscriptions to androidx.compose.material.icons.Icons.Rounded.Person
            "Podcasts" -> names.podcasts to androidx.compose.material.icons.Icons.Rounded.Podcasts
            else -> shelf.title to androidx.compose.material.icons.Icons.Rounded.LibraryMusic
        }
        cards += LibraryCardEntry(
            title = name,
            count = shelf.items.size.toString(),
            covers = emptyList(),
            onClick = { onShowAll(shelf.copy(title = name)) },
            icon = icon,
        )
    }
    order.forEach(::feed)
    page.shelves.map { it.title }.filterNot { it in order }.forEach(::feed)
    val songs = page.librarySongs
    if (songs.isNotEmpty()) {
        val shelf = HomeShelf(
            names.songs,
            songs.map { ShelfItem(title = it.title, subtitle = it.artist, thumbnailUrl = it.thumbnailUrl, videoId = it.videoId, browseId = null) },
        )
        // After Playlists, Artists and Albums, as Apple Music orders them.
        val after = cards.indexOfLast { it.title == names.playlists || it.title == names.artists || it.title == names.albums }
        cards.add(
            after + 1,
            LibraryCardEntry(
                title = names.songs,
                count = songs.size.toString(),
                covers = emptyList(),
                onClick = { onShowAll(shelf) },
                icon = androidx.compose.material.icons.Icons.Rounded.MusicNote,
            ),
        )
    }
    return cards
}

/** What a search of the Library finds: the matching shelves and device releases, as before the tabs. */
private fun androidx.compose.foundation.lazy.LazyListScope.librarySearchResults(
    signedIn: Boolean,
    state: UiState<LibraryPage>,
    query: String,
    deviceShelf: HomeShelf,
    matching: (HomeShelf) -> HomeShelf,
    collabSection: (@Composable (query: String) -> Unit)?,
    onShelfItemClick: (ShelfItem) -> Unit,
    onShelfItemLongPress: (ShelfItem) -> Unit,
    onShowAll: (HomeShelf) -> Unit,
    pinnedPlaylists: List<String>,
) {
    if (collabSection != null) item(key = "collab-section") { collabSection(query) }
    if (deviceShelf.items.isNotEmpty()) {
        item(key = "shelf:device") {
            LibraryGridShelf(
                shelf = deviceShelf,
                onItemClick = onShelfItemClick,
                onItemLongPress = onShelfItemLongPress,
                onShowAll = { onShowAll(deviceShelf) },
            )
        }
    }
    val shelves = (state as? UiState.Success)?.data?.shelves.orEmpty().takeIf { signedIn }.orEmpty()
        .map(matching)
        .filter { it.items.isNotEmpty() }
    if (shelves.isEmpty() && deviceShelf.items.isEmpty()) {
        item(key = "no-matches") {
            MessageState(stringResource(Res.string.library_no_matches, query.trim()))
        }
    }
    shelves.forEach { shelf ->
        item(key = "shelf:${shelf.title}") {
            LibraryGridShelf(
                shelf = if (shelf.title == PLAYLISTS) shelf.pinnedFirst(pinnedPlaylists) else shelf,
                onItemClick = onShelfItemClick,
                onItemLongPress = onShelfItemLongPress,
                onShowAll = { onShowAll(shelf) },
                pinnedPlaylists = pinnedPlaylists,
            )
        }
    }
}

/**
 * The Imported tab: each service's tally (Mochy's classification, songs and playlists apiece),
 * Sonara's own account beside them, then the imports themselves as rows.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.importedTab(
    services: List<LibraryService>,
    importedLinks: List<LibraryLink>,
    onShelfItemClick: (ShelfItem) -> Unit,
    onShelfItemLongPress: (ShelfItem) -> Unit,
    onImport: () -> Unit,
    onOpenOwn: () -> Unit,
) {
    if (services.isEmpty()) return
    item(key = "imported-services") {
        LibraryServiceGrid(services) { service ->
            val first = service.playlistItems.firstOrNull()
            when {
                first != null -> onShelfItemClick(first)
                service.onImport != null -> service.onImport.invoke()
                else -> onOpenOwn()
            }
        }
    }
    if (importedLinks.isNotEmpty()) {
        item(key = "imported-links") {
            LibraryCategoryList(importedLinks.map { it.entry(onShelfItemClick, onShelfItemLongPress) }, Modifier.padding(top = 14.dp))
        }
    }
    val rows = services.flatMap { service -> service.playlistItems.map { it to service } }
    item(key = "imported-recent-title") {
        LibrarySectionTitle(stringResource(Res.string.library_recent_imports), Modifier.padding(top = 28.dp, bottom = 8.dp))
    }
    if (rows.isEmpty()) {
        item(key = "imported-none") {
            Column(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(Res.string.library_nothing_imported),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                LibraryPill(stringResource(Res.string.library_import_from), onClick = onImport)
            }
        }
    } else {
        rows.forEachIndexed { i, (item, service) ->
            item(key = "imported:${item.browseId}:$i") {
                ImportedPlaylistRow(item, service, onClick = { onShelfItemClick(item) })
            }
        }
    }
}


/** A folder as a card: its name, its count (or what it is, when there's nothing to count), its covers. */
private fun LibraryLink.entry(onClick: (ShelfItem) -> Unit, onLongClick: (ShelfItem) -> Unit) = LibraryCardEntry(
    title = item.title,
    count = count,
    covers = covers,
    onClick = { onClick(item) },
    icon = if (logo == null) icon else null,
    live = live,
    subtitle = item.subtitle,
)

/** One of the Library's folder rows: the page [item] opens, behind [icon]. */
/** [logo], when set, is drawn in place of [icon] — a service's own mark. */
data class LibraryLink(
    val item: ShelfItem,
    val icon: ImageVector,
    val logo: DrawableResource? = null,
    /** What the card says in big grey figures; null says the subtitle instead. */
    val count: String? = null,
    val covers: List<String?> = emptyList(),
    /** Which of the Library's tabs the card belongs on. */
    val tab: LibraryTab = LibraryTab.ON_DEVICE,
    val live: Boolean = false,
)

/**
 * The one shelf on this page that can be written to: it leads with the tile
 * that creates a playlist, and holding a card gets rename and delete on top of
 * the queue actions every other shelf's menu offers.
 */
@Composable
private fun PlaylistShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onNewPlaylist: () -> Unit,
    onImportSpotifyPlaylist: (() -> Unit)? = null,
    onImportAppleMusicPlaylist: (() -> Unit)? = null,
    onImportAmazonMusicPlaylist: (() -> Unit)? = null,
    onShowAll: () -> Unit,
    pinnedPlaylists: List<String> = emptyList(),
) {
    val creationCards: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING)) {
            NewShelfCard(
                icon = BitChordIcons.Plus,
                label = stringResource(Res.string.new_playlist),
                subtitle = stringResource(Res.string.saved_to_youtube_music),
                onClick = onNewPlaylist,
            )
            if (onImportSpotifyPlaylist != null) {
                NewShelfCard(
                    icon = BitChordIcons.Download,
                    label = stringResource(Res.string.import_spotify),
                    subtitle = stringResource(Res.string.import_spotify_subtitle),
                    onClick = onImportSpotifyPlaylist,
                    logo = Res.drawable.spotify_logo,
                )
            }
            if (onImportAppleMusicPlaylist != null) {
                NewShelfCard(
                    icon = androidx.compose.material.icons.Icons.Rounded.MusicNote,
                    label = stringResource(Res.string.import_apple_music),
                    subtitle = stringResource(Res.string.import_spotify_subtitle),
                    onClick = onImportAppleMusicPlaylist,
                    accent = APPLE_MUSIC_RED,
                )
            }
            if (onImportAmazonMusicPlaylist != null) {
                NewShelfCard(
                    icon = androidx.compose.material.icons.Icons.Rounded.QueueMusic,
                    label = stringResource(Res.string.import_amazon_music),
                    subtitle = stringResource(Res.string.import_amazon_music_subtitle),
                    onClick = onImportAmazonMusicPlaylist,
                    accent = AMAZON_MUSIC_CYAN,
                )
            }
        }
    }

    val hasPlaylists = shelf.items.isNotEmpty()

    LibraryGridShelf(
        shelf = shelf,
        onItemClick = onItemClick,
        onItemLongPress = onItemLongPress,
        onShowAll = onShowAll,
        pinnedPlaylists = pinnedPlaylists,
        leadingCard = if (!hasPlaylists) creationCards else null,
        trailingCard = if (hasPlaylists) creationCards else null,
    )
}

/** A Library shelf's preview row never swipes past this many cards. */
private const val LIBRARY_ROW_MAX_ITEMS = 5

/**
 * A Library shelf: a sideways-scrolling row of [SHELF_CARD_WIDTH] cards, the
 * same as every other shelf, but stopped at [LIBRARY_ROW_MAX_ITEMS] rather
 * than left to run the shelf's whole length — with a "Show all" beside the
 * title whenever there's more than that, opening the rest as a
 * vertically-scrolling grid instead. See [LibraryGridPage].
 *
 * [leadingCard], if given, occupies the first slot and counts against that
 * cap — see [PlaylistShelf].
 */
@Composable
internal fun LibraryGridShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onShowAll: () -> Unit,
    leadingCard: (@Composable () -> Unit)? = null,
    trailingCard: (@Composable () -> Unit)? = null,
    pinnedPlaylists: List<String> = emptyList(),
) {
    val extraCount = (if (leadingCard != null) 1 else 0) + (if (trailingCard != null) 1 else 0)
    val visibleItems = shelf.items.take((LIBRARY_ROW_MAX_ITEMS - extraCount).coerceAtLeast(0))
    val cardKeys = remember(visibleItems) { shelfCardKeys(visibleItems) }
    Column(Modifier.padding(bottom = 26.dp)) {
        SectionHeader(
            title = shelf.title,
            subtitle = shelf.subtitle,
            onShowAll = onShowAll.takeIf { shelf.items.size + extraCount > LIBRARY_ROW_MAX_ITEMS },
        )
        ShelfRow(
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
            flingBehavior = ScrollableDefaults.flingBehavior(),
        ) {
            leadingCard?.let { card -> item(key = "leading") { card() } }
            items(visibleItems.size, key = { cardKeys[it] }) { index ->
                val item = visibleItems[index]
                ShelfCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongPress = { onItemLongPress(item) },
                    isPinned = item.browseId != null && item.browseId in pinnedPlaylists,
                )
            }
            trailingCard?.let { card -> item(key = "trailing") { card() } }
        }
    }
}

/**
 * One key per card in a shelf row, unique however the cards repeat. A lazy row
 * throws on a key it has seen twice, and two cards can share a browse id (a
 * shelf that lists one twice) or, with none, a title. Prefixed so no card's
 * key can be the row's "leading" or "trailing" card's.
 */
internal fun shelfCardKeys(items: List<ShelfItem>): List<String> {
    val seen = HashMap<String, Int>()
    return items.map { item ->
        val base = "card:" + (item.browseId ?: item.videoId ?: item.title)
        val n = (seen[base] ?: 0) + 1
        seen[base] = n
        if (n == 1) base else "$base#$n"
    }
}

/**
 * Everything a Library shelf's "Show all" opens onto — the same cards, at the
 * same [libraryGrid] width, run down the screen instead of stopping at one row.
 */
@Composable
fun LibraryGridPage(
    shelf: HomeShelf,
    gridState: LazyGridState,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onNewPlaylist: (() -> Unit)? = null,
) {
    var query by rememberSaveable(shelf.title) { mutableStateOf("") }
    var listView by rememberSaveable { mutableStateOf(false) }
    // Re-read live rather than trusting [shelf] to already be sorted: this page
    // is opened from a snapshot (see `AppRoute.LibraryShowAll`), and a
    // pin toggled from this page's own long-press menu must move the card
    // immediately rather than waiting for the row underneath to be revisited.
    val pinnedPlaylists by AppUi.host.pinnedPlaylists.collectAsStateWithLifecycle()
    val librarySort by AppUi.host.librarySort.collectAsStateWithLifecycle()
    // Pinning wins over the default order, but an explicit sort is a stronger,
    // more deliberate signal than a pin and is left to reorder the whole grid,
    // pinned cards included.
    val sortedShelf = shelf.pinnedFirst(pinnedPlaylists).sortedForLibrary(librarySort)
    val shown = filterPlaylists(sortedShelf.items, query) { "${it.title} ${it.subtitle}" }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val columns = if (listView) 1 else libraryGrid(maxWidth - PAGE_GUTTER * 2).columns
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
            verticalArrangement = Arrangement.spacedBy(if (listView) 4.dp else 20.dp),
            modifier = Modifier.padding(horizontal = PAGE_GUTTER),
        ) {
            item(key = "search", span = { GridItemSpan(maxLineSpan) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SearchField(
                        query = query,
                        onQueryChange = { query = it },
                        onSubmit = {},
                        placeholder = stringResource(Res.string.library_search_hint),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { listView = !listView }) {
                        Icon(
                            imageVector = if (listView) BitChordIcons.GridView else BitChordIcons.ListView,
                            contentDescription = stringResource(
                                if (listView) Res.string.switch_to_grid_view else Res.string.switch_to_list_view,
                            ),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            // Searching is for what is already there.
            if (onNewPlaylist != null && query.isBlank()) {
                item(key = "leading") {
                    if (listView) {
                        LibraryListRow(
                            title = stringResource(Res.string.new_playlist),
                            subtitle = stringResource(Res.string.saved_to_youtube_music),
                            onClick = onNewPlaylist,
                        ) {
                            Icon(BitChordIcons.Plus, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        NewShelfCard(
                            icon = BitChordIcons.Plus,
                            label = stringResource(Res.string.new_playlist),
                            subtitle = stringResource(Res.string.saved_to_youtube_music),
                            onClick = onNewPlaylist,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            if (shown.isEmpty() && query.isNotBlank()) {
                item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(Res.string.no_results),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                    )
                }
            }
            items(shown, key = { it.browseId ?: it.title }) { item ->
                val pinned = item.browseId != null && item.browseId in pinnedPlaylists
                if (listView) {
                    LibraryListRow(
                        title = item.title,
                        subtitle = localizeCardSubtitle(item.subtitle),
                        onClick = { onItemClick(item) },
                        onLongPress = { onItemLongPress(item) },
                        round = item.browseId?.startsWith("UC") == true,
                        pinned = pinned,
                    ) {
                        AsyncImage(
                            model = item.thumbnailUrl.artworkAt(LIST_ART_PX),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    ShelfCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        onLongPress = { onItemLongPress(item) },
                        modifier = Modifier.fillMaxWidth(),
                        isPinned = pinned,
                    )
                }
            }
        }
    }
}

private const val LIST_ART_PX = 226

/** One row of [LibraryGridPage] as a list: the cover, its name, and what is under it. */
@Composable
private fun LibraryListRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    round: Boolean = false,
    pinned: Boolean = false,
    cover: @Composable () -> Unit,
) {
    val shape = if (round) CircleShape else RoundedCornerShape(8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (onLongPress == null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier.longPressMenuClickable(onClick = onClick, onLongClick = onLongPress).contextClick(onLongPress)
                },
            )
            .padding(vertical = 6.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .clip(shape)
                .thumbnailBorder(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) { cover() }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (pinned) {
            Icon(
                Icons.Rounded.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 10.dp).size(16.dp),
            )
        }
    }
}

/**
 * Moves whichever of this shelf's cards are in [pinned] to the front, in the
 * order they were pinned, leaving everything else in its existing order behind
 * them.
 *
 * A no-op on any shelf that isn't Playlists: [pinned] only ever holds playlist
 * browse ids, so an album or artist shelf never has a card that matches.
 */
private fun HomeShelf.pinnedFirst(pinned: List<String>): HomeShelf {
    if (pinned.isEmpty()) return this
    val byId = items.filter { it.browseId != null }.associateBy { it.browseId }
    val pinnedItems = pinned.mapNotNull { byId[it] }
    if (pinnedItems.isEmpty()) return this
    val pinnedSet = pinnedItems.toSet()
    return copy(items = pinnedItems + items.filter { it !in pinnedSet })
}

/**
 * A card's title is all a Library shelf carries, so [LibrarySort.DEFAULT] is
 * the only option that isn't alphabetical — everything else sorts on it.
 */
private fun HomeShelf.sortedForLibrary(sort: LibrarySort): HomeShelf = when (sort) {
    LibrarySort.DEFAULT -> this
    LibrarySort.TITLE_ASC -> copy(items = items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }))
    LibrarySort.TITLE_DESC -> copy(
        items = items.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title }),
    )
}

/** The library feed whose cards are the account's own — see [PlaylistShelf]. */
private const val PLAYLISTS = YtMusicRepository.PLAYLISTS_SHELF

/** Apple Music's red, for the tile that imports from it. */
private val APPLE_MUSIC_RED = androidx.compose.ui.graphics.Color(0xFFFA2D48)

/** Amazon Music's cyan, for the tile that imports from it. */
private val AMAZON_MUSIC_CYAN = androidx.compose.ui.graphics.Color(0xFF25C7DD)
