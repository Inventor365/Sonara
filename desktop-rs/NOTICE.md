# Notice

Sonara Desktop (this folder) wears **Sonara's own interface**: its Apple Music-style layout, with Mochy's designs as enhancements. Its engine began as **Mochy Desktop** by ryukeicii (https://github.com/ryukeicii/Mochy-Desktop), imported at commit `e206c83159008c49f886e2d69045e265d12204c1`. Through Mochy Desktop it also builds on the lyric and player work of **Mochy Music** by realidkroo (https://github.com/realidkroo/Mochy-Music). Both are licensed under the GNU General Public License v3.0, as is Sonara; the licence is in [LICENSE](LICENSE).

## What comes from Mochy Desktop

The foundation the app runs on:
- The native renderer (wgpu) and the app shell.
- The YouTube Music client, the lyrics providers and their parsing (including TTML), the library, local files and profiles (`core/`).
- The audio playback path (symphonia and cpal).

## What is Sonara's

The interface and much of what the app does now. See the repository history for every change.

- **Sonara's layout, not Mochy's.** A labelled glass sidebar (search, Home, Library, Local files, Liked songs, Listen together, your playlists, Settings and your profile) and the player bar across the top replace Mochy's icon rail and title-bar pill. The full player is Sonara's Apple Music one: a large rounded cover over the moving wash, the song, the timeline and the transport, with lyrics or the queue beside it.
- **Sonara's identity.** The Sonara mark and app icons, the Sonara Graphite palette and motion tokens, and Sora as the display face (SIL Open Font License, `native/assets/fonts/OFL-Sora.txt`). Mochy's onboarding character and art are removed; onboarding shows the Sonara mark.
- **Renamed to Sonara throughout.** Crates `sonara-core` and `sonara-desktop`, the app name, the data folder `Sonara Desktop`, and environment variables `SONARA_*`.
- **Features written for Sonara:**
  - YouTube Music sign-in from a browser profile or pasted cookies.
  - System media controls on Windows and macOS.
  - Replay and listening stats by month.
  - Playback speed without a change of pitch.
  - Lyrics translation.
  - JioSaavn as a playback source.
  - Playlist imports from Spotify, Apple Music and Amazon Music.
  - Listen Together.
  - AutoMix and its analyzer.
  - Collaborative playlists.
- **Updates** come from Sonara's own releases (`Sonara-Desktop-*` files only).
- **Not used:** unofficial Tidal mirrors, a third-party SimpMusic mirror, and Musixmatch.

## Mochy's designs used as enhancements

Where a Mochy design is used on top of Sonara's layout (on Android, the Compose desktop and here), it is listed in `app/src/main/assets/licenses/MOCHY-CREDITS.txt`.
