# Sonara Next — progress log

Branch `experimental/sonara-next`. See [PLAN.md](PLAN.md) for scope and phases.

## Done

### Phase 1 — audit
- Sonara modules, both player UIs, lyrics clock and lookup paths reviewed; Mochy (GPL-3.0, Android) reviewed: player styles, `LyricsScreen`/`LyricsGlowLine`, onboarding, settings tree; both supplied recordings sampled (desktop 2:38, Android 9:00). Findings in PLAN.md.

### Phase 3 — lyrics (first slices)
- **Desktop lyrics drifting until toggled — fixed.** Cause: a source slower than the 2.5 s length wait made the lookup match on the catalogue's length (often another recording). The lookup now reruns when the stream's real length arrives and differs by > 2 s (`desktopLyricsNeedRematch`, `DesktopLyricsRematchTest`, 5 tests).
- **Lyric clock regression tests** (`LyricClockStallTest`, 5 tests): buffering stalls of 3 s and 8 s, stuttering at 0.3×–0.7×, rushing at 1.8×, and minutes of playback after a stall; the clock is within 300 ms in every case.
- **Lyrics glow styles** on Android and desktop: *Held notes* (Sonara's letter bloom, the default), *Whole line* (Mochy-style: everything sung so far lit, 11 dp halo, word by word on word-synced lyrics), *Off*; plus *Glow strength* 0–100 %. Settings → Lyrics on both platforms, persisted (`lyrics_glow_style`, `lyrics_bloom`), strings in all 20 locales. Built with portable Compose blur, so desktop renders the same as Android.

### Desktop moved to Rust (`desktop-rs/`)
- Mochy Desktop imported with its GPL notice and credit ([desktop-rs/NOTICE.md](../../desktop-rs/NOTICE.md)); Android/iOS shells and the onboarding character left out.
- Renamed throughout: crates `sonara-core`/`sonara-desktop`, app name, data folder `Sonara Desktop`, `SONARA_*` variables, file names; Sonara icons (ico, icns, png), the Sonara mark in the rail, tray and GNOME panel (filled outlines, as symbolic icons need).
- Updater: only releases carrying `Sonara-Desktop-*` files count, so the Compose desktop and Android releases are never offered to it; version 2.2.0.
- Removed: unofficial Tidal mirrors (`monochrome.tf`), a third-party SimpMusic mirror, Musixmatch.
- Phase 2 on desktop: **Sonara Graphite** tokens (`native/src/theme.rs`): graphite ramp, Sonara red as the only accent, darker glass, radii and motion timings; **Sora ExtraBold** as the display face for page titles, the hero, the player's song, onboarding and profiles.
- Onboarding: Sonara's mark floating on a breathing red glow in place of the character.
- Workflow `Sonara Desktop (native)` (`.github/workflows/desktop-native.yml`): Windows (x64, x86), macOS (arm64, x64, universal), Linux (tarball, deb, rpm) as artifacts; runs on pushes to this branch that touch `desktop-rs/`, versioned `2.2.0-exp.<run>`.
- Checked headless (software Vulkan): Home, onboarding and the full player with synced lyrics render with the new identity.

### Desktop (Rust): Sonara features ported
- **YouTube Music sign-in** (`core/src/youtube/account.rs`): reads the cookies of a Firefox or Chromium profile already signed in on the computer (Linux keyring or Chromium's fixed key, macOS Keychain, Windows DPAPI with AES-GCM), or a pasted Cookie, cURL, fetch, PowerShell, cookies.txt, DevTools table or Cookie-Editor export: the same formats the Compose app accepts. music.youtube.com requests are signed with SAPISIDHASH and `X-Goog-AuthUser`. A session is kept only after `account/account_menu` answers for an account; it is saved per profile, owner-only. Settings → Integrations → YouTube Music.
- **System media controls on Windows and macOS** (`native/src/media_controls.rs`, souvlaki): SMTC (volume flyout, lock screen, media keys) and Now Playing, fed by the same snapshots and commands as Linux's MPRIS.
- **Replay** (`core/src/library/replay.rs`): listening time in monthly buckets (per song, hour of day, per day) inside the library file; Library → Replay (or tap the stats card) for this month, this year or all time: time, plays, when in the day, busiest day, top songs, artists and albums. Listening from before Replay counts once, for all time.
- **Playlist import** (`core/src/playlist_import.rs`, `native/src/shell/import_sheet.rs`): Library → Playlists → Import playlist, and the onboarding importer's Spotify and Apple Music cards (which used to say "coming soon"). Spotify reads the embed page, then pages the rest through the web player's query (Web API as fallback); Apple Music reads the page's embedded data, then the catalog API with the web app's token; Amazon links are explained, and a copied track list, `Title - Artist` lines or a CSV are read instead. Songs are found on YouTube Music five at a time with the matcher; a search's first hit stands in only when its title shares a word with the one wanted. Checked live: Today's Top Hits 50/50 with every match the right song, All Out 2000s read to 150 past the embed's 100. Apple's paging past 100 is ported but not yet tried on a playlist that long.
- **JioSaavn** (`core/src/jiosaavn.rs`, `core/src/matcher.rs`): Settings → Playback → Sources, off by default. A YouTube audio track is looked up in JioSaavn and played from its 320 kbps AAC only when the matcher (a port of DesktopTrackMatcher) says it's the same recording: same core title, same version markers (live, remix, slowed, …), an overlapping artist, within 30 s. Installed modules still go first; a retry after a failed file goes to YouTube. Checked live: "Tum Hi Ho" matched, decrypted to the `_320.mp4` file, and symphonia decoded all 262 s.
- **Lyrics translation** (`core/src/lyrics/translate.rs`): Sonara's LyricsTranslation ported (batched with numbered markers, split back including the Chinese and Arabic marker quirks, native-script retry for Latin-script Hindi/Urdu, 2 MB cache). Settings → Now playing → Translate lyrics, 16 languages; each line's translation shows under it.
- **Playback speed** (`native/src/audio/speed.rs`): the Compose app's WSOLA stretcher ported; 0.25×–3× in Settings → Playback, pitch unchanged; Discord shows wall-clock times and listening time counts song time.

### Parity: Compose desktop → Rust desktop
| Feature | Rust |
|---|---|
| Search, home, artists, albums, playlists, library, local files | had it (Mochy) |
| Lyrics (synced, word-synced), per-song offsets | had it |
| Equaliser, crossfade/gapless, output device | had it |
| Discord, Last.fm, ListenBrainz | had it |
| Linux MPRIS, tray, GNOME panel | had it |
| Sleep timer, profiles, updater, downloads | had it |
| YouTube Music sign-in | **ported** |
| Windows/macOS media controls | **ported** |
| Replay / listening stats | **ported** |
| Playback speed | **ported** |
| Listen Together | to do |
| Collaborative playlists | to do |
| Sonara addons, JioSaavn | **ported** (addons install as modules, same protocol; their HLS/DASH streams are skipped) |
| Playlist import (Spotify, Apple Music, Amazon / pasted lists) | **ported** |
| Spotify Canvas | to do (the Apple Music animated covers are in) |
| AutoMix transitions | to do |
| Lyrics translation | **ported** |

## Test results
| Suite | Result |
|---|---|
| `:sharedUi:jvmTest` LyricClock* | pass |
| `:desktopApp:test` DesktopLyricsRematchTest | 5/5 |
| `:app:compileDevDebugKotlin`, `:desktopApp:compileKotlin` | pass |
| `:app:assembleProdRelease` (release lint) | pass |
| `desktop-rs/core` cargo test | 78 passed (+3 live, by hand) |
| `desktop-rs/native` cargo test | 120 passed |

## Outstanding
- **On-device check of the Android glow styles** (phone not connected when built).
- **Desktop (Rust) feature parity** before it replaces the Compose app: the "to do" rows above. Windows and macOS code (DPAPI, SMTC, Now Playing) is compile-checked only by the workflow; sign-in needs a check on a real Windows machine with Chrome and Firefox.
- Phase 2 remainder: glass and card components carried onto every desktop page; Graphite on Android (as a sixth theme, alongside Sonara, Vice, Doom, Winter, Space).
- Phase 3 remainder: player styles (desktop and Android), mini → full expansion motion, the lyrics-source popover with timing nudges in Sonara's look, music video on desktop (the Rust app already plays artist and canvas video), queue panel polish.
- Phases 4–6: Explore, platform shells, settings tree, onboarding tutorial.

## Known issues
- `desktopUi` duplicates the player UI; every player change lands twice until the Compose versions are aligned.
