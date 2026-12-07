# Sonara Next — progress log

Branch `experimental/sonara-next`. See [PLAN.md](PLAN.md) for scope and phases.

## Done

### Phase 1 — audit
- Sonara modules, both player UIs, lyrics clock and lookup paths reviewed; Mochy (GPL-3.0, Android) reviewed: player styles, `LyricsScreen`/`LyricsGlowLine`, onboarding, settings tree; both supplied recordings sampled (desktop 2:38, Android 9:00). Findings in PLAN.md.

### Phase 3 — lyrics (first slices)
- **Desktop lyrics drifting until toggled — fixed.** Cause: a source slower than the 2.5 s length wait made the lookup match on the catalogue's length (often another recording). The lookup now reruns when the stream's real length arrives and differs by > 2 s (`desktopLyricsNeedRematch`, `DesktopLyricsRematchTest`, 5 tests).
- **Lyric clock regression tests** (`LyricClockStallTest`, 5 tests): buffering stalls of 3 s and 8 s, stuttering at 0.3×–0.7×, rushing at 1.8×, and minutes of playback after a stall; the clock is within 300 ms in every case.
- **Lyrics glow styles** on Android and desktop: *Held notes* (Sonara's letter bloom, the default), *Whole line* (Mochy-style: everything sung so far lit, 11 dp halo, word by word on word-synced lyrics), *Off*; plus *Glow strength* 0–100 %. Settings → Lyrics on both platforms, persisted (`lyrics_glow_style`, `lyrics_bloom`), strings in all 20 locales. Built with portable Compose blur, so desktop renders the same as Android.

- **Checked on a phone** (Xiaomi 2201116PI, Android 16, dev build, 2026-12-07): word-synced lyrics, *Held notes* and *Whole line* both render as designed; the setting persists across restarts; Settings search finds both controls. Frame times in the lyrics view (debug build, 120 Hz, 10 s): Held notes p50 13 ms / p90 32 ms, Whole line p50 14 ms / p90 27 ms, so Whole line costs nothing extra.
- **Seen, not yet confirmed:** finishing onboarding with *Skip sign in* once landed on the Radio tab. The button sits right above the Radio tab, so the tap probably reached the tab bar as the welcome slid away.
- **Player style: Flow** (Android, `sharedUi/.../player/FlowPlayer.kt`): Settings → Appearance → Player style, Classic or Flow (`player_style`, strings in all 20 locales). Flow is Mochy's flow-lyrics face done in Sonara's own code: the cover across the whole screen, the lyrics panel (with its glow styles and blur) large over the lower half, a seek bar curving up into the right edge (drag or tap to seek), artist and title under the lyrics, and like, back, play and next in a column on the right; with no lyrics the title takes their place. Lyrics and queue buttons open the classic player's panels, and closing them comes back to Flow. Landscape, tablets and music videos keep their own layouts. Checked on the phone (release-signed build installed over the app): lyrics follow word by word, the arc seeks, queue opens and returns.
- **Not done yet on Android:** the rest of the Mochy-style redesign (lyrics screen, onboarding, settings tree). The Android app on this branch is otherwise 2.1.9.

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
- **Listen Together** (`core/src/party.rs`, `native/src/shell/party.rs`): the same server and wire format as the phones (`backend/README.md`), so a desktop and phones share one party. The group button in the rail (or the player's ⋯ → Listen together) starts a party or joins one by code or invite link, as the signed-in YouTube Music account; the sheet shows the code, copies the invite, lists members, and lets the host keep control. Ported: ServerClock (min-RTT offset), the socket with its ping burst and jittered reconnect, `seq`/`queueSeq` ordering, PartyQueueReading, PartyDriftCorrector (seek-only, learned seek lead) and DesktopPartySync's reconcile (load the party's song from its queue, pause, start at the scheduled time, land on each new control, publish local gestures after a quiet window). Speed is held at 1× in a party, and a song that fails here no longer auto-skips the whole party. Checked live against the public server with a scripted host: joined, landed on the party's position, held within ~40 ms for 36 s (one correction, lead learned to 24 ms), followed the host's pause, and a pause here paused the party at this computer's exact position. `SONARA_SILENT_OUTPUT=1` plays into nothing at a real speaker's pace, which is what made the timing measurable without a sound card.
- **Automix** (`core/src/automix/`, `native/src/automix.rs`, `native/src/audio/mix.rs`, `native/src/shell/automix.rs`): Settings → Playback → Transition → Automix, with Auto / 8 bars / 16 bars. Orchard's C++ analyzer (as on Android) measures each song once its download is whole, on its own thread (a 4-minute song in about 2 s), and keeps the result under `automix/` so a song is measured once. TransitionPolicy and TransitionPlanner are ported line for line (AGPL notice kept), with the Kotlin planner tests (20, all pass). The decoder mixes a plan the way DesktopAudioEngine does: the next song cued where the plan says, sped up to meet the tempo (up to 1.1×, eased back by 0.75% a beat afterwards), the ride's filters and fader shapes (bass swap, filter sweep, bass handoff, vocal separation), and the beat roll, reverb and texture sends ringing out past the faders; the player switches to the next song at the handoff, counted from where it really is. The seek bar marks the planned mix and the player says what kind it is. Off in a party, on repeat and with the sleep timer ending the song, as in Compose. Differences: the Compose desktop also runs a beat-tracking model (`BeatTracker`) whose grid wins over the analyzer's, which isn't ported, so the grid here is the analyzer's own; and the mix bends into a soft knee above 0.9 where Compose lets the sink clip. LoopMix is Android-only and not ported. **Automix on skip** (the toggle under Transition): Next blends into the following song over 15 s (equal power, switching halfway) instead of cutting, when that song is already fetched, which it is from the start of each song unless Data Saver is on; checked live, the switch landing 7.5 s after the press and the queue moving on. Checked: mixes of a real song into itself, into and out of a synthetic 100 BPM track (switch point and position within 0.07 s of the plan, no dropouts, no clipping), and live headless on YouTube (One More Time → Harder, Better, Faster, Stronger: both measured at ~123 BPM, a 5.2 s filter blend from 311.1 s, cued 5.7 s in, the switch landing where planned).
- **Collaborative playlists** (`core/src/collab/`, `native/src/shell/collab.rs`): YouTube Music's own collaborative playlists, as the Compose desktop used them (it never had a collaboration server set), ported from CollabManager, Innertube and InnertubeParser. Library → Playlists → Collaborative lists the ones the account owns or has joined (a playlist joined on the phone is found by its page), with New collaborative and Join with a link. A playlist opens on the usual playlist page with its members, an Invite button (copy the `…&jct=` link, or make a new one) and a menu to rename, stop sharing, leave or delete; an Added by column says who added each song, and the page is read again every 5 s so a friend's additions show up. Songs go in from any song's Add to a playlist; your own playlists get Make collaborative (a copy on YouTube Music, topped up if made again). Joining treats YouTube's 401 as ambiguous, as CLAUDE.md describes: write access is checked after it, and it's retried across the ~20 s a token takes to spread, through the invite page music.youtube.com itself opens. The invite and collaborators-panel params match the captured samples byte for byte (tests). Not ported: the Compose app's retries through www.youtube.com's client, cover upload, and its optional collaboration server. Not yet run against real accounts: the two-device check in CLAUDE.md applies here too.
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
| Listen Together | **ported** (not yet tried against a phone in the same party) |
| Collaborative playlists | **ported** (YouTube Music's own; not yet tried with real accounts) |
| Sonara addons, JioSaavn | **ported** (addons install as modules, same protocol; their HLS/DASH streams are skipped) |
| Playlist import (Spotify, Apple Music, Amazon / pasted lists) | **ported** |
| Spotify Canvas | **not ported**: Spotify's web-player token endpoint now refuses the app's TOTP secret (`totpVerExpired`, valid until 2025-10-18) and states that using it isn't permitted under its developer terms, so the Compose desktop's Spotify Canvas (which signs that request itself) has stopped working too. Android mints its token by running open.spotify.com in an offscreen WebView, which the Rust app would need a browser engine for. Animated covers come from Apple Music, Tidal and the community sources. |
| AutoMix transitions | **ported** (without Compose's beat-tracking model; not yet heard on speakers) |
| Lyrics translation | **ported** |

## Test results
| Suite | Result |
|---|---|
| `:sharedUi:jvmTest` LyricClock* | pass |
| `:desktopApp:test` DesktopLyricsRematchTest | 5/5 |
| `:app:compileDevDebugKotlin`, `:desktopApp:compileKotlin` | pass |
| `:app:assembleProdRelease` (release lint) | pass |
| `desktop-rs/core` cargo test | 107 passed (+5 live, by hand) |
| `desktop-rs/native` cargo test | 126 passed (+2 by hand: analyse a file, mix two files) |

## Outstanding
- **On-device check of the Android glow styles** (phone not connected when built).
- **Desktop (Rust) feature parity** before it replaces the Compose app: the "to do" rows above. Windows and macOS code (DPAPI, SMTC, Now Playing) is compile-checked only by the workflow; sign-in needs a check on a real Windows machine with Chrome and Firefox.
- Phase 2 remainder: glass and card components carried onto every desktop page; Graphite on Android (as a sixth theme, alongside Sonara, Vice, Doom, Winter, Space).
- Phase 3 remainder: player styles (desktop and Android), mini → full expansion motion, the lyrics-source popover with timing nudges in Sonara's look, music video on desktop (the Rust app already plays artist and canvas video), queue panel polish.
- Phases 4–6: Explore, platform shells, settings tree, onboarding tutorial.

## Known issues
- **Spotify Canvas is dead in the Compose desktop app**: `DesktopSpotifyToken` signs `open.spotify.com/api/token` itself with TOTP secret v12, which now answers 400 `totpVerExpired` (valid until 2025-10-18) with a note that the endpoint isn't permitted under Spotify's terms. A new secret would have to be pulled out of Spotify's obfuscated web player, so it wasn't done. Its Spotify Canvas setting does nothing now. Android's WebView route is unaffected by this and wasn't re-checked.
- `desktopUi` duplicates the player UI; every player change lands twice until the Compose versions are aligned.
