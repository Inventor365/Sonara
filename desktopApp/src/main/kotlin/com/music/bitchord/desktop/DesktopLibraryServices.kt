package com.music.bitchord.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.service_amazon_music
import com.music.bitchord.sharedui.resources.service_apple_music
import com.music.bitchord.sharedui.resources.service_youtube_music
import com.music.bitchord.sharedui.resources.spotify_logo
import com.music.bitchord.ui.screens.LibraryService

/**
 * The services the desktop Library counts, as the phone's do: Spotify, Apple Music and Amazon Music by what was
 * imported from them here ([DesktopImportEntry]), less any playlist since deleted, and YouTube
 * Music by the account's own library. Amazon Music's come from a pasted song list.
 */
@Composable
internal fun desktopLibraryServices(
    ledger: List<DesktopImportEntry>,
    page: LibraryPage?,
    localPlaylistIds: Set<String>,
    signedIn: Boolean,
    onImport: () -> Unit,
): List<LibraryService> {
    val ytmPlaylists = page?.shelves?.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }?.items.orEmpty()
    val alive = remember(ledger, ytmPlaylists, localPlaylistIds, page != null) {
        val remote = ytmPlaylists.mapNotNull { it.browseId }.toHashSet()
        ledger.filter { entry ->
            when {
                entry.browseId.startsWith(LOCAL_PLAYLIST_PREFIX) -> entry.browseId in localPlaylistIds
                page != null && signedIn -> entry.browseId in remote || entry.browseId.removePrefix("VL") in remote
                else -> true
            }
        }
    }
    fun imported(key: String, name: String, mark: org.jetbrains.compose.resources.DrawableResource, tile: Brush, tint: Color?): LibraryService {
        val entries = alive.filter { it.service == key }
        return LibraryService(
            key = key,
            name = name,
            mark = mark,
            tile = tile,
            markTint = tint,
            songs = entries.sumOf { it.songs },
            playlists = entries.size,
            covers = entries.take(2).map { it.cover },
            playlistItems = entries.map {
                ShelfItem(
                    title = it.title,
                    subtitle = if (it.songs == 1) "1 song" else "${it.songs} songs",
                    thumbnailUrl = it.cover,
                    videoId = null,
                    browseId = it.browseId,
                )
            },
            onImport = onImport,
        )
    }
    return listOfNotNull(
        imported("SPOTIFY", "Spotify", Res.drawable.spotify_logo, SolidColor(Color(0xFF121212)), Color(0xFF1ED760)),
        imported(
            "APPLE_MUSIC",
            "Apple Music",
            Res.drawable.service_apple_music,
            Brush.verticalGradient(listOf(Color(0xFFFA5C70), Color(0xFFFA2D48))),
            null,
        ),
        imported(
            "AMAZON_MUSIC",
            "Amazon Music",
            Res.drawable.service_amazon_music,
            Brush.linearGradient(listOf(Color(0xFF0A2540), Color(0xFF1A98FF))),
            null,
        ),
        LibraryService(
            key = "YOUTUBE_MUSIC",
            name = "YouTube Music",
            mark = Res.drawable.service_youtube_music,
            tile = SolidColor(Color(0xFFFF0000)),
            songs = page?.let { it.likedSongs.size + it.librarySongs.size } ?: 0,
            playlists = ytmPlaylists.size,
            covers = emptyList(),
            playlistItems = emptyList(),
            onImport = null,
        ).takeIf { signedIn },
    )
}
