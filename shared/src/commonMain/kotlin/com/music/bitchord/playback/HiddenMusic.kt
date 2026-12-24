package com.music.bitchord.playback

import com.music.bitchord.data.model.Song

/**
 * What the listener hid from Home, kept out of AutoPlay, radio and playlist
 * suggestions as well. Nothing they pick themselves is ever blocked.
 *
 * @param keys `video:<id>` and `browse:<id>` for each hidden song, album, playlist or artist
 * @param artistNames the hidden artists' names, for songs that don't link their artists
 */
class HiddenMusic(private val keys: Set<String>, artistNames: Collection<String> = emptyList()) {
    private val names = artistNames.mapNotNullTo(HashSet()) { it.trim().lowercase().ifEmpty { null } }

    fun hides(song: Song): Boolean {
        if (keys.isEmpty()) return false
        if ("video:${song.videoId}" in keys || song.albumId.isHidden() || song.artistId.isHidden()) return true
        // An artist with a page is told by it alone, so a namesake isn't hidden too.
        if (song.artists.isNotEmpty()) {
            return song.artists.any { if (it.browseId != null) it.browseId.isHidden() else it.name.isHiddenName() }
        }
        return song.artistId == null && song.artist.isHiddenName()
    }

    /** [songs] without the hidden ones. A station started from hidden music on purpose plays in full. */
    fun filter(songs: List<Song>, seed: Song? = null): List<Song> =
        if (keys.isEmpty() || (seed != null && hides(seed))) songs else songs.filterNot(::hides)

    private fun String?.isHidden() = this != null && "browse:$this" in keys

    private fun String.isHiddenName() = trim().lowercase() in names
}
