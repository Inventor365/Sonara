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
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay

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
    /** The services the Imported tab counts and the banner's marks drift past; empty hides both. */
    services: List<LibraryService> = emptyList(),
    /** The tab the page opens on the first time. */
    initialTab: LibraryTab = LibraryTab.ALL,
) {
    val pinnedPlaylists by AppUi.host.pinnedPlaylists.collectAsStateWithLifecycle()
    val onDevice = stringResource(Res.string.on_device)
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    val searching = query.isNotBlank()
    fun HomeShelf.matching(): HomeShelf =
        if (searching) copy(items = filterPlaylists(items, query) { it.title }) else this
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
            if (showTitle) {
                item {
                    Text(
                        text = stringResource(Res.string.library),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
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
            if (!searching) {
                item(key = "tabs") {
                    LibraryTabChips(selected = tab, onSelect = { tab = it }, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
                }
                fun rowsOf(vararg tabs: LibraryTab) = links.filter { it.tab in tabs }.map { link ->
                    LibraryCategoryRow(link.item.title, link.icon, link.count, link.logo) { onShelfItemClick(link.item) }
                }
                val banner: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
                    if (services.isNotEmpty() && onImportSpotifyPlaylist != null) {
                        item(key = "import-banner") {
                            LibraryImportBanner(
                                services = services,
                                status = null,
                                onImport = onImportSpotifyPlaylist,
                                onOpenStatus = {},
                                modifier = Modifier.padding(bottom = 28.dp),
                            )
                        }
                    }
                }
                when (tab) {
                    LibraryTab.ALL -> {
                        item(key = "links") {
                            // Apple Music's list: liked and the folders, then the account's own parts with how many are in each.
                            val page = (state as? UiState.Success)?.data
                            val names = mapOf(
                                PLAYLISTS to stringResource(Res.string.playlists),
                                "Albums" to stringResource(Res.string.albums),
                                "Artists" to stringResource(Res.string.artists),
                                "Subscriptions" to stringResource(Res.string.subscriptions),
                            )
                            LibraryCategoryRows(
                                rowsOf(LibraryTab.ALL) + libraryFeedRows(page, names, onShowAll) + rowsOf(LibraryTab.ON_DEVICE),
                                Modifier.padding(top = 4.dp, bottom = 22.dp),
                            )
                        }
                        item(key = "replay") { replay() }
                        banner()
                    }
                    LibraryTab.ON_DEVICE -> {
                        item(key = "device-rows") { LibraryCategoryRows(rowsOf(LibraryTab.ON_DEVICE), Modifier.padding(bottom = 22.dp)) }
                        if (deviceItems.isNotEmpty()) {
                            item(key = "device-title") { LibrarySectionTitle(onDevice, Modifier.padding(bottom = 12.dp)) }
                            item(key = "device-grid") {
                                LibraryArtworkGrid(deviceItems, onShelfItemClick, onShelfItemLongPress, modifier = Modifier.padding(bottom = 26.dp))
                            }
                        }
                        return@LazyColumn
                    }
                    LibraryTab.IMPORTED -> {
                        banner()
                        desktopImportedTab(
                            services = services,
                            importedRows = rowsOf(LibraryTab.IMPORTED),
                            onShelfItemClick = onShelfItemClick,
                            onImport = onImportSpotifyPlaylist ?: {},
                            onOpenOwn = {
                                (state as? UiState.Success)?.data?.shelves?.firstOrNull { it.title == PLAYLISTS }?.let(onShowAll)
                            },
                        )
                        return@LazyColumn
                    }
                    LibraryTab.TOGETHER -> {
                        links.filter { it.tab == LibraryTab.TOGETHER }.forEach { link ->
                            item(key = "together:${link.item.browseId}") {
                                LibraryFeatureCard(
                                    LibraryCardEntry(
                                        title = link.item.title,
                                        count = null,
                                        covers = emptyList(),
                                        onClick = { onShelfItemClick(link.item) },
                                        icon = link.icon,
                                        subtitle = link.item.subtitle,
                                    ),
                                    Modifier.padding(bottom = 24.dp),
                                )
                            }
                        }
                        if (collabSection != null) item(key = "collab-section") { collabSection(query) }
                        return@LazyColumn
                    }
                }
            }
            // Searching, the collaborative playlists that match come first; otherwise they live on Together.
            if (searching && collabSection != null) {
                item(key = "collab-section") {
                    collabSection(query)
                }
            }
            val deviceMatches = HomeShelf(title = onDevice, items = deviceItems).matching()
            if (searching && deviceMatches.items.isNotEmpty()) {
                item(key = "shelf:$onDevice") {
                    val onDeviceShelf = deviceMatches
                    LibraryGridShelf(
                        shelf = onDeviceShelf,
                        onItemClick = onShelfItemClick,
                        onItemLongPress = onShelfItemLongPress,
                        onShowAll = { onShowAll(onDeviceShelf) },
                    )
                }
            }
            if (!signedIn) {
                item(key = "shelf:$PLAYLISTS") {
                    val emptyPlaylists = HomeShelf(PLAYLISTS, emptyList())
                    PlaylistShelf(
                        shelf = emptyPlaylists,
                        onItemClick = onShelfItemClick,
                        onItemLongPress = onShelfItemLongPress,
                        onNewPlaylist = onNewPlaylist,
                        onImportSpotifyPlaylist = onImportSpotifyPlaylist,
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
                return@LazyColumn
            }
            when (state) {
                is UiState.Loading -> librarySkeleton()
                is UiState.Error -> item {
                    MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
                }
                is UiState.Success -> {
                    // A fresh account has no Playlists shelf at all, and that
                    // is exactly the account most in need of the button that
                    // makes one — so the row is drawn either way, empty but
                    // for the tile that creates the first playlist.
                    val shelves = state.data.shelves.map { it.matching() }
                        .filter { !searching || it.items.isNotEmpty() }
                    if (searching && shelves.isEmpty() && deviceMatches.items.isEmpty()) {
                        item(key = "no-matches") {
                            MessageState(stringResource(Res.string.library_no_matches, query.trim()))
                        }
                    }
                    if (!searching && shelves.none { it.title == PLAYLISTS }) {
                        item(key = "shelf:$PLAYLISTS") {
                            val emptyPlaylists = HomeShelf(PLAYLISTS, emptyList())
                            PlaylistShelf(
                                shelf = emptyPlaylists,
                                onItemClick = onShelfItemClick,
                                onItemLongPress = onShelfItemLongPress,
                                onNewPlaylist = onNewPlaylist,
                                onImportSpotifyPlaylist = onImportSpotifyPlaylist,
                                onShowAll = { onShowAll(emptyPlaylists) },
                            )
                        }
                    }
                    shelves.forEach { shelf ->
                        item(key = "shelf:${shelf.title}") {
                            if (shelf.title == PLAYLISTS) {
                                val pinnedFirst = shelf.pinnedFirst(pinnedPlaylists)
                                PlaylistShelf(
                                    shelf = pinnedFirst,
                                    onItemClick = onShelfItemClick,
                                    onItemLongPress = onShelfItemLongPress,
                                    onNewPlaylist = onNewPlaylist,
                                    onImportSpotifyPlaylist = onImportSpotifyPlaylist,
                                    onShowAll = { onShowAll(pinnedFirst) },
                                    pinnedPlaylists = pinnedPlaylists,
                                )
                            } else {
                                LibraryGridShelf(
                                    shelf = shelf,
                                    onItemClick = onShelfItemClick,
                                    onItemLongPress = onShelfItemLongPress,
                                    onShowAll = { onShowAll(shelf) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One of the Library's folder rows: the page [item] opens, behind [icon]. */
/** [logo], when set, is drawn in place of [icon] — a service's own mark. */
data class LibraryLink(
    val item: ShelfItem,
    val icon: ImageVector,
    val logo: DrawableResource? = null,
    /** How many are in it, said in grey at the end of its row; null says nothing. */
    val count: String? = null,
    /** Which of the Library's tabs it belongs on. */
    val tab: LibraryTab = LibraryTab.ON_DEVICE,
)

/** One row of the Library's list: what it is, its glyph or mark, how many are in it, and where it goes. */
class LibraryCategoryRow(
    val title: String,
    val icon: ImageVector,
    val count: String?,
    val logo: DrawableResource? = null,
    val onClick: () -> Unit,
)

/** The folders as Apple Music's list of rows; kept under this name for the screenshot renderer. */
@Composable
fun LibraryLinkGrid(links: List<LibraryLink>, onClick: (ShelfItem) -> Unit) {
    LibraryCategoryRows(links.map { LibraryCategoryRow(it.item.title, it.icon, it.count, it.logo) { onClick(it.item) } })
}

/** The account's feeds as rows, each with its count, in Apple Music's order. */
private fun libraryFeedRows(page: LibraryPage?, names: Map<String, String>, onShowAll: (HomeShelf) -> Unit): List<LibraryCategoryRow> {
    if (page == null) return emptyList()
    val icons = mapOf(
        PLAYLISTS to androidx.compose.material.icons.Icons.AutoMirrored.Rounded.QueueMusic,
        "Artists" to androidx.compose.material.icons.Icons.Rounded.Mic,
        "Albums" to androidx.compose.material.icons.Icons.Rounded.Album,
        "Subscriptions" to androidx.compose.material.icons.Icons.Rounded.Person,
    )
    val order = listOf(PLAYLISTS, "Artists", "Albums", "Subscriptions", "Podcasts")
    return page.shelves
        .sortedBy { order.indexOf(it.title).let { i -> if (i < 0) order.size else i } }
        .map { shelf ->
            val name = names[shelf.title] ?: shelf.title
            LibraryCategoryRow(
                title = name,
                icon = icons[shelf.title] ?: androidx.compose.material.icons.Icons.Rounded.LibraryMusic,
                count = shelf.items.size.toString(),
            ) { onShowAll(shelf.copy(title = name)) }
        }
}

/**
 * Apple Music's list of a library's parts: the accent-coloured glyph, the name, the count in
 * grey (Mochy's touch), a chevron, and a hairline under each row from the name on.
 */
@Composable
fun LibraryCategoryRows(rows: List<LibraryCategoryRow>, modifier: Modifier = Modifier) {
    val accent = com.music.bitchord.ui.components.SonaraAccent
    val hairline = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
    Column(modifier.fillMaxWidth()) {
        rows.forEachIndexed { i, row ->
            val interaction = remember { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (hovered) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f) else Color.Transparent)
                    .hoverable(interaction)
                    .clickable(onClick = row.onClick)
                    .padding(start = PAGE_GUTTER)
                    .heightIn(min = 48.dp)
                    .drawBehind {
                        if (i < rows.lastIndex) {
                            val x = 40.dp.toPx()
                            drawLine(hairline, Offset(x, size.height), Offset(size.width, size.height), strokeWidth = 1f)
                        }
                    }
                    .padding(end = PAGE_GUTTER),
            ) {
                Box(Modifier.width(40.dp), contentAlignment = Alignment.CenterStart) {
                    if (row.logo != null) {
                        Icon(painterResource(row.logo), contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    } else {
                        Icon(row.icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    }
                }
                Text(
                    text = row.title,
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                row.count?.let {
                    Text(it, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp))
                }
                Icon(
                    androidx.compose.material.icons.Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(start = 4.dp).size(20.dp),
                )
            }
        }
    }
}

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
/** The Imported tab: each service's tally, then the imports themselves as rows. */
private fun androidx.compose.foundation.lazy.LazyListScope.desktopImportedTab(
    services: List<LibraryService>,
    importedRows: List<LibraryCategoryRow>,
    onShelfItemClick: (ShelfItem) -> Unit,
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
    if (importedRows.isNotEmpty()) {
        item(key = "imported-links") { LibraryCategoryRows(importedRows, Modifier.padding(top = 14.dp)) }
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
                LibraryPill(stringResource(Res.string.library_import_action), onClick = onImport)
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

private const val PLAYLISTS = YtMusicRepository.PLAYLISTS_SHELF
