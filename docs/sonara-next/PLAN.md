# Sonara Next — audit and implementation plan

Branch: `experimental/sonara-next`. Nothing here ships through OTA or a release until the Windows build and the Android APKs from this branch have been tried by hand. Progress, test results and open problems are kept in [PROGRESS.md](PROGRESS.md).

## 1. Audit

### Sonara today
| Area | Where | State |
|---|---|---|
| Shared logic | `shared` (KMP) | Innertube client and parser, lyrics providers (`LyricsRepository`, 13 sources after upstream dropped Musixmatch/PaxSenix), collab engine, queue logic |
| Shared UI | `sharedUi` (Compose MP, Android) | Player (`NowPlayingScreen`, `PlayerControls`, `PlayerLyrics`, `LyricClock`), Home, Explore, Library, sheets, five themes with tokens (`LocalThemeTokens`) |
| Desktop UI | `desktopUi` | Its own copy of the player and shared screens on a different Compose version (Windows 1.10.3, Linux/macOS 1.12.0); not a shared source set |
| Android | `app` | `MainActivity`/`MainViewModel`, `PlaybackService` (Media3, crossfade, AutoMix, Android Auto), settings sheet, onboarding (welcome, Pass) |
| Desktop | `desktopApp` | Shell (`DesktopApp.kt`, 8k lines), audio engine (FFmpeg decode, own sink, crossfade/AutoMix), lyrics client, settings dialogs |
| Lyrics rendering | `PlayerLyrics.kt` (both UIs) | Word sweep, letter-by-letter bloom on held notes, distance blur and dim, scale, translation and romanisation lines, offsets per song, provider sheet, custom lyrics (#2073) |
| Video | `NowPlayingScreen` + Android `PlaybackService` | Music-video version swap (audio ⇄ video), artist videos, Spotify Canvas; desktop plays canvas video but not the music video |

### Mochy (realidkroo/Mochy-Music, GPL-3.0, Android only)
- Compose app with pluggable *modules* (sources, lyrics packs, cover packs) and *skins*: `ui/player/styles` holds ~30 player-style pieces (`ModulePlayerStyle`, `SkinFlowLyrics`, `SkinCoverMedia`, `CoverRing`, …) chosen from a styles carousel.
- Lyrics: `LyricsScreen.kt` + `LyricsGlowLine.kt` (2.3k lines). The active line glows across its whole width ("high quality bloom"), inactive lines blur in three stages by distance (0 / 5 / 12 px) using Android 12+ `RenderEffect` and AGSL shaders; a 15 Hz position provider read in draw. Lyrics come from a provider registry with auto-sync helpers (`LyricsAutoSync`, `VideoLyricsSync`, `CaptionAligner`).
- Onboarding: welcome → terms → new/returning → import → profile card → module pack → tutorial on a live mock player → done.
- Settings: Audio Lab (EQ, effects, quality, transitions, DAC), Playback, Now playing (lyrics: translation, romanisation, bloom, tinted, floating lyrics), App behaviour, Customisation (fonts, cover rounding, playlist styles), Integrations, Modules, Storage, Device integration, gestures.
- The desktop app shown in the recording is not in this repository; its patterns are taken from the recording: an icon rail, a floating mini-player pill in the title bar, a full-bleed blurred-artwork home hero, a fullscreen player with the cover as backdrop and large lyrics on the right, popovers for lyrics source (with ±0.1/0.5 s timing nudges), song menu, stream info and song details, and a modal settings window with a category rail.

### Licences
Both projects are GPL-3.0, so adapting Mochy code is permitted with attribution; Mochy's assets (mascot art, its name, its icons) are not used. Rendering tricks that need Android 12+ shaders are reimplemented with portable Compose (blur, layered text) so desktop gets the same result.

## 2. Findings that change the plan

- **Desktop lyrics drifting until toggled.** The lyric clock (`LyricClock`) recovers from stalls and drift in every simulated case (`LyricClockStallTest`). The real fault was the lookup: lyrics were matched on the catalogue's length when the stream took longer than 2.5 s to open, picking another recording's timings; toggling lyrics re-ran the lookup with the real length. Fixed on this branch: the lookup reruns itself when the stream's length arrives and differs by more than 2 s (`desktopLyricsNeedRematch`).
- **Two copies of the player UI.** `desktopUi` duplicates `sharedUi` on another Compose version, so every player/lyrics change lands twice. Unifying them is its own project (Compose version alignment for Windows); until then changes go to both, kept identical where the files are mirrors.
- **YouTube video.** Android already swaps a song to its music-video version through `PlaybackService`; the desktop has no video decode path into the player. Desktop music video needs a video surface fed by the engine (the canvas decoder is the starting point). No unsupported extraction is added: videos come through the same InnerTube resolution the app already uses.

## 2a. Decision: the desktop app moves to Rust

The Compose desktop app (JVM, ~340 MB installers) is replaced by a native Rust app drawn on the GPU, `desktop-rs/`, built on Mochy Desktop (GPL-3.0) and given Sonara's identity. Both codebases live in this repository: Kotlin for Android, TV and Wear OS; Rust for Windows, macOS and Linux. The Compose desktop app keeps shipping until the Rust app has its features (AutoMix and crossfade, addons, collab playlists, Listen Together, Discord, JioSaavn, downloads, equaliser). Desktop work in phases 2–7 now targets `desktop-rs/`; Android work stays in `sharedUi`/`app`.

## 3. Phases

| Phase | Scope | Exit criteria |
|---|---|---|
| 1. Audit | This document; recordings and Mochy reviewed | Done |
| 2. Design system | Monochrome "Sonara Graphite" tokens alongside the existing themes: surfaces, glass levels, radii, type scale, motion durations/easings; shared `GlassSurface`, card, chip and control components in both UIs | Tokens used by the player and Explore without per-screen colours |
| 3. Player and lyrics | Lyrics glow styles (held notes / whole line / off) with bloom intensity, alignment and size; provider sheet with timing nudges; player styles (Classic, Full-bleed, Flow lyrics, Poster); smoother mini → full expansion; queue panel | Desktop sync test plan passes over long playback, seeks, skips, provider switches |
| 4. Discovery | Explore rebuilt around artwork-led rows (trending, charts, moods, genres, regional, new releases) on both UIs; desktop grid density | Explore renders real data on phone and at 1440 px |
| 5. Platform shells | Desktop: icon rail, title-bar mini player, fullscreen player, context menus, keyboard shortcuts, smooth scrolling. Android: edge-to-edge, gesture player, back handling | Manual pass on Windows and Android |
| 6. Settings and onboarding | Settings categories with search and subpages (Lyrics, Player styles, Appearance with blur/transparency, Playback); welcome with import; skippable tutorial that can be replayed | Every setting changes behaviour; nothing decorative |
| 7. Validation | Tests, desktop offscreen renders, on-device checks, Windows EXE and Android APKs built from the branch for hand testing | Builds handed over; known issues listed |

## 4. Rules for this branch
- Keep Sonara's identity: name, Pass, Replay, themes, Listen Together, AutoMix, collab, every existing feature.
- No setting without behaviour; no Mochy assets; no unsupported YouTube extraction.
- Each change lands with tests where it has logic, and is looked at (device, offscreen render) where it has pixels.
- Strings go into every locale; `CollabPlaylistsUi.kt` and other mirrors stay identical between `sharedUi` and `desktopUi`.
