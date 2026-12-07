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
- Workflow `Sonara Desktop (native)` (`.github/workflows/desktop-native.yml`): Windows (x64, x86), macOS (arm64, x64, universal), Linux (tarball, deb, rpm) as artifacts; manual runs only.
- Checked headless (software Vulkan): Home, onboarding and the full player with synced lyrics render with the new identity.

## Test results
| Suite | Result |
|---|---|
| `:sharedUi:jvmTest` LyricClock* | pass |
| `:desktopApp:test` DesktopLyricsRematchTest | 5/5 |
| `:app:compileDevDebugKotlin`, `:desktopApp:compileKotlin` | pass |
| `:app:assembleProdRelease` (release lint) | pass |
| `desktop-rs/core` cargo test | 44 passed |
| `desktop-rs/native` cargo test | 115 passed |

## Outstanding
- **On-device check of the glow styles** (phone not connected when built).
- Phase 2 design system (Graphite monochrome tokens, glass components) — not started.
- Phase 3: player styles, expansion motion, queue panel, provider popover with timing nudges, desktop music-video surface — not started.
- Phases 4–6 (Explore, platform shells, settings tree, onboarding) — not started.

## Known issues
- `desktopUi` duplicates the player UI; every player change lands twice until the Compose versions are aligned.
