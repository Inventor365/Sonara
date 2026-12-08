package com.music.bitchord.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.spotify.ImportLedger
import com.music.bitchord.data.spotify.PlaylistImport
import com.music.bitchord.sharedui.resources.service_amazon_music
import com.music.bitchord.sharedui.resources.service_apple_music
import com.music.bitchord.sharedui.resources.service_youtube_music
import com.music.bitchord.ui.components.ImportSource
import com.music.bitchord.ui.components.importStatusLine
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.spotify_logo
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.download.Downloads
import com.music.bitchord.download.SavedCollection
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.ReplayCardRowSkeleton
import com.music.bitchord.ui.replay.ReplayCardRow
import com.music.bitchord.ui.replay.ReplayHeroCard
import com.music.bitchord.ui.replay.ReplayStoryPage

// The phone's halves of the shared Library page: its list of folders, what
// sits on its "On device" shelf, and the way in to Replay at its head.

/** Library's Listen Together tile: not a folder, opened by MainActivity's Library click handler. */
const val LISTEN_TOGETHER_BROWSE_ID = "app:listen_together"

/**
 * The phone's folders as the Library's cards: Liked songs (wide, on All), Downloads, Local music,
 * the song cache when Settings has it shown and the remote libraries it can reach (On device),
 * Listen Together (Together) and the connected Spotify account (Imported). Each carries its count
 * and real covers where the phone can know them without a long wait.
 */
@Composable
fun libraryLinks(signedIn: Boolean = true, page: LibraryPage? = null): List<LibraryLink> {
    val context = LocalContext.current
    val webdavConfigured by AppSettings.webdavUrl.collectAsStateWithLifecycle()
    val smbHost by AppSettings.smbHost.collectAsStateWithLifecycle()
    val smbShare by AppSettings.smbShare.collectAsStateWithLifecycle()
    val showCacheFolder by AppSettings.showCacheFolder.collectAsStateWithLifecycle()
    val spotifyConnected by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    val saved by Downloads.saved.collectAsStateWithLifecycle()
    val downloading by Downloads.active.collectAsStateWithLifecycle()
    val offline by OfflinePlaylists.playlists.collectAsStateWithLifecycle()
    val folderUri by AppSettings.localMusicFolderUri.collectAsStateWithLifecycle()
    val filterNonMusic by AppSettings.filterNonMusicAudio.collectAsStateWithLifecycle()
    // Counted off the main thread, once per change of what they read, never on each frame.
    val local by produceState<List<Song>?>(null, folderUri, filterNonMusic, saved.size) {
        value = runCatching { com.music.bitchord.data.LocalMediaRepository.getLocalMusic(context) }.getOrNull()
    }
    val cached by produceState<List<Song>?>(null, showCacheFolder) {
        if (showCacheFolder) {
            value = runCatching { com.music.bitchord.playback.AudioCache.cachedSongs().map { it.song } }.getOrNull()
        }
    }
    val likedBrowseId = if (signedIn) YtMusicRepository.LIKED_MUSIC else OfflinePlaylists.PREFIX + OfflinePlaylists.LIKED_ID
    fun link(
        title: String,
        subtitle: String,
        browseId: String,
        icon: ImageVector = deviceFolderIcon(browseId) ?: Icons.Rounded.Cloud,
        count: String? = null,
        covers: List<String?> = emptyList(),
        tab: LibraryTab = LibraryTab.ON_DEVICE,
    ) = LibraryLink(
        item = ShelfItem(
            title = title,
            subtitle = subtitle,
            thumbnailUrl = null,
            videoId = null,
            browseId = browseId,
        ),
        icon = icon,
        count = count,
        covers = covers,
        tab = tab,
    )
    val liked: Pair<String?, List<String?>> = if (signedIn) {
        val songs = page?.likedSongs
        (songs?.size?.let { if (page.likedContinuation != null) "$it+" else "$it" }) to songs.orEmpty().take(2).map { it.thumbnailUrl }
    } else {
        val songs = offline.firstOrNull { it.isLiked }?.songs.orEmpty()
        songs.size.toString() to songs.take(2).map { it.thumbnailUrl }
    }
    // Listen Together, from Library as well as Settings: a party is something you do with your
    // music, not a setting. Its subtitle says so when you are already in one, and it goes live.
    val party by com.music.bitchord.data.listentogether.ListenTogether.state.collectAsStateWithLifecycle()
    val partyLink = LibraryLink(
        item = ShelfItem(
            title = stringResource(R.string.listen_together),
            subtitle = party.code?.takeIf { party.inParty }
                ?.let { stringResource(R.string.listen_together_in_party, it) }
                ?: stringResource(R.string.listen_together_subtitle),
            thumbnailUrl = null,
            videoId = null,
            browseId = LISTEN_TOGETHER_BROWSE_ID,
        ),
        icon = Icons.Rounded.Groups,
        count = party.members.size.takeIf { party.inParty && it > 0 }?.toString(),
        covers = party.members.map { it.avatarUrl },
        tab = LibraryTab.TOGETHER,
        live = party.inParty,
    )
    return listOfNotNull(
        link(
            stringResource(R.string.auto_liked),
            stringResource(R.string.liked_songs_subtitle),
            likedBrowseId,
            Icons.Rounded.Favorite,
            count = liked.first,
            covers = liked.second,
            tab = LibraryTab.ALL,
        ),
        link(
            stringResource(R.string.downloads),
            stringResource(R.string.downloaded_songs),
            "local:downloads",
            count = saved.size.toString(),
            covers = remember(saved.size) { Downloads.recentCovers() },
        ).copy(live = downloading.isNotEmpty()),
        link(
            stringResource(R.string.local_music),
            stringResource(R.string.audio_files_on_device),
            "local:all",
            count = local?.size?.toString(),
            covers = local.orEmpty().take(2).map { it.thumbnailUrl },
        ),
        partyLink,
        if (spotifyConnected.isNotBlank()) {
            link(
                stringResource(R.string.spotify),
                stringResource(R.string.spotify_library_subtitle),
                SPOTIFY_BROWSE_ID,
                tab = LibraryTab.IMPORTED,
            ).copy(logo = Res.drawable.spotify_logo)
        } else {
            null
        },
        // Opt-in from Settings → Storage: what the song cache is holding from
        // YouTube and JioSaavn. See [com.music.bitchord.playback.AudioCache.cachedSongs].
        link(
            stringResource(R.string.cached_songs),
            stringResource(R.string.cached_songs_subtitle),
            CACHE_FOLDER_BROWSE_ID,
            count = cached?.size?.toString(),
            covers = cached.orEmpty().take(2).map { it.thumbnailUrl },
        ).takeIf { showCacheFolder },
        // Only once set up in Sources; unconfigured, they'd just be dead ends.
        link(
            stringResource(R.string.webdav),
            stringResource(R.string.webdav_subtitle),
            com.music.bitchord.data.webdav.WebDavConfig.BROWSE_ID,
        ).takeIf { webdavConfigured.isNotBlank() },
        link(
            stringResource(R.string.smb),
            stringResource(R.string.smb_subtitle),
            com.music.bitchord.data.smb.SmbConfig.BROWSE_ID,
        ).takeIf { smbHost.isNotBlank() && smbShare.isNotBlank() },
    )
}

/**
 * The services the Library counts, Mochy's way: each one's mark, and how many songs and
 * playlists came from it. YouTube Music is the account's own library; the others are what was
 * imported from them ([ImportLedger]), less any playlist the library no longer holds.
 */
@Composable
fun libraryServices(
    signedIn: Boolean,
    page: LibraryPage?,
    onImport: (ImportSource) -> Unit,
): List<LibraryService> {
    val ledger by ImportLedger.entries.collectAsStateWithLifecycle()
    val localPlaylists by com.music.bitchord.data.spotify.LocalPlaylistStore.playlists.collectAsStateWithLifecycle()
    val resources = LocalContext.current.resources
    val ytmPlaylists = page?.shelves?.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }?.items.orEmpty()
    val ytmSongs = page?.let { it.likedSongs.size + it.librarySongs.size } ?: 0
    // An imported playlist that has since been deleted no longer counts. Only judged where the
    // page can say: the account's playlists once loaded, the device's own store always.
    val alive = remember(ledger, localPlaylists, ytmPlaylists, signedIn) {
        val local = localPlaylists.mapTo(HashSet()) { it.browseId }
        val remote = ytmPlaylists.mapNotNull { it.browseId }.toHashSet()
        ledger.filter { entry ->
            when {
                entry.browseId.startsWith("local:") -> entry.browseId in local
                page != null && signedIn -> entry.browseId in remote || entry.browseId.removePrefix("VL") in remote ||
                    "VL${entry.browseId}" in remote
                else -> true
            }
        }
    }
    fun imported(service: ImportLedger.Service, name: String, mark: org.jetbrains.compose.resources.DrawableResource, tile: Brush, tint: Color?, source: ImportSource): LibraryService {
        val entries = alive.filter { it.service == service }
        return LibraryService(
            key = service.name,
            name = name,
            mark = mark,
            tile = tile,
            markTint = tint,
            songs = entries.sumOf { it.songs },
            playlists = entries.size,
            covers = entries.take(2).map { it.cover },
            playlistItems = entries.map {
                ShelfItem(title = it.title, subtitle = resources.getQuantityString(R.plurals.song_count_plural, it.songs, it.songs), thumbnailUrl = it.cover, videoId = null, browseId = it.browseId)
            },
            onImport = { onImport(source) },
        )
    }
    return listOfNotNull(
        imported(ImportLedger.Service.SPOTIFY, "Spotify", Res.drawable.spotify_logo, SolidColor(Color(0xFF121212)), Color(0xFF1ED760), ImportSource.SPOTIFY),
        imported(
            ImportLedger.Service.APPLE_MUSIC,
            "Apple Music",
            Res.drawable.service_apple_music,
            Brush.verticalGradient(listOf(Color(0xFFFA5C70), Color(0xFFFA2D48))),
            null,
            ImportSource.APPLE_MUSIC,
        ),
        imported(
            ImportLedger.Service.AMAZON_MUSIC,
            "Amazon Music",
            Res.drawable.service_amazon_music,
            Brush.linearGradient(listOf(Color(0xFF0A2540), Color(0xFF1A98FF))),
            null,
            ImportSource.AMAZON_MUSIC,
        ),
        LibraryService(
            key = "YOUTUBE_MUSIC",
            name = "YouTube Music",
            mark = Res.drawable.service_youtube_music,
            tile = SolidColor(Color(0xFFFF0000)),
            songs = ytmSongs,
            playlists = ytmPlaylists.size,
            covers = page?.likedSongs.orEmpty().take(2).map { it.thumbnailUrl },
            playlistItems = emptyList(),
            onImport = null,
        ).takeIf { signedIn },
    )
}

/** The import running now, for the Library's banner; null when none is. */
@Composable
fun libraryImportStatus(): LibraryImportStatus? {
    val job by PlaylistImport.state.collectAsStateWithLifecycle()
    if (!job.working) return null
    val line = importStatusLine(job) ?: return null
    val fraction = when (job.phase) {
        PlaylistImport.Phase.FETCHING -> job.fetchTotal?.takeIf { it > 0 }?.let { job.fetched.toFloat() / it * 0.34f }
        PlaylistImport.Phase.MATCHING -> 0.34f + (job.matchDone.toFloat() / job.fetched.coerceAtLeast(1)) * 0.33f
        PlaylistImport.Phase.ADDING -> 0.67f + (job.added.toFloat() / job.toAdd.coerceAtLeast(1)) * 0.33f
        else -> null
    }
    val title = job.title.takeIf { it.isNotBlank() }
    return LibraryImportStatus(if (title != null) "$title\n$line" else line, fraction?.coerceIn(0f, 1f))
}

/**
 * The phone's "On device" shelf: the playlists and albums downloaded whole —
 * the same promise the folders above it make, here, now, without a network.
 * Nothing is truncated: the shelf is a row that scrolls, so "all of them"
 * costs nothing.
 */
@Composable
fun libraryDeviceItems(downloadedReleases: List<SavedCollection>): List<ShelfItem> {
    val downloadedPlaylist = stringResource(R.string.downloaded_playlist)
    return downloadedReleases.map { release ->
        ShelfItem(
            title = release.title,
            // The credit the release was downloaded with, because this is also
            // what the page it opens bills itself by — see `headerLines`, which
            // reads the kind and the owner back out of it. Saying "Downloaded
            // playlist" here instead would make that header read "Downloaded
            // playlist" over "PLAYLIST • 12 SONGS", and the shelf this card is on
            // already says where it lives.
            subtitle = release.subtitle.ifBlank { if (release.playlist) downloadedPlaylist else "" },
            thumbnailUrl = release.thumbnailUrl,
            videoId = null,
            browseId = Downloads.pageIdFor(release.id),
        )
    }
}

/**
 * The glyph a device folder is drawn with — its row on the Library page, and
 * the placeholder cover its own page opens on. Null for anything that isn't
 * one of the folders.
 */
fun deviceFolderIcon(browseId: String): ImageVector? = when {
    browseId == "local:downloads" -> Icons.Rounded.Download
    browseId == "local:all" -> Icons.Rounded.Folder
    browseId == CACHE_FOLDER_BROWSE_ID -> Icons.Rounded.Storage
    browseId == com.music.bitchord.data.webdav.WebDavConfig.BROWSE_ID -> Icons.Rounded.Cloud
    browseId == com.music.bitchord.data.smb.SmbConfig.BROWSE_ID -> Icons.Rounded.Lan
    browseId == YtMusicRepository.LIKED_MUSIC || OfflinePlaylists.isLikedPage(browseId) -> Icons.Rounded.Favorite
    else -> null
}

/** The Library row that opens the connected Spotify account; handled by the app, not a browse page. */
const val SPOTIFY_BROWSE_ID = "app:spotify"

/** The Library row that opens the Spotify import dialog. */
const val IMPORT_SPOTIFY_BROWSE_ID = "app:import_spotify"

/** The Cached songs folder's page id — one of the `local:` device folders. */
const val CACHE_FOLDER_BROWSE_ID = "local:cache"

/**
 * The phone's way in to Replay: its row of headline cards, placeholders for
 * them while the history is read, and nothing at all while there is not yet
 * enough listening to deal them — Settings still opens Replay either way.
 */
@Composable
fun LibraryReplayEntry(
    cards: List<ReplayHeroCard>,
    loading: Boolean,
    holder: String,
    memberSince: String?,
    onOpenReplay: (ReplayStoryPage) -> Unit,
) {
    if (loading) {
        ReplayCardRowSkeleton()
    } else if (cards.isNotEmpty()) {
        ReplayCardRow(
            cards = cards,
            holder = holder,
            memberSince = memberSince,
            onCardClick = onOpenReplay,
            modifier = Modifier.padding(vertical = 6.dp),
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
        )
    }
}
