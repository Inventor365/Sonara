# Sonara Next — progress log

Branch `experimental/sonara-next`. See [PLAN.md](PLAN.md) for scope and phases.

## Done

### Phase 1 — audit
- Sonara modules, both player UIs, lyrics clock and lookup paths reviewed; Mochy (GPL-3.0, Android) reviewed: player styles, `LyricsScreen`/`LyricsGlowLine`, onboarding, settings tree; both supplied recordings sampled (desktop 2:38, Android 9:00). Findings in PLAN.md.

### Phase 3 — lyrics (first slices)
- **Desktop lyrics drifting until toggled — fixed.** Cause: a source slower than the 2.5 s length wait made the lookup match on the catalogue's length (often another recording). The lookup now reruns when the stream's real length arrives and differs by > 2 s (`desktopLyricsNeedRematch`, `DesktopLyricsRematchTest`, 5 tests).
- **Lyric clock regression tests** (`LyricClockStallTest`, 5 tests): buffering stalls of 3 s and 8 s, stuttering at 0.3×–0.7×, rushing at 1.8×, and minutes of playback after a stall; the clock is within 300 ms in every case.
- **Lyrics glow styles** on Android and desktop: *Held notes* (Sonara's letter bloom, the default), *Whole line* (Mochy-style: everything sung so far lit, 11 dp halo, word by word on word-synced lyrics), *Off*; plus *Glow strength* 0–100 %. Settings → Lyrics on both platforms, persisted (`lyrics_glow_style`, `lyrics_bloom`), strings in all 20 locales. Built with portable Compose blur, so desktop renders the same as Android.

## Test results
| Suite | Result |
|---|---|
| `:sharedUi:jvmTest` LyricClock* | pass |
| `:desktopApp:test` DesktopLyricsRematchTest | 5/5 |
| `:app:compileDevDebugKotlin`, `:desktopApp:compileKotlin` | pass |
| `:app:assembleProdRelease` (release lint) | pass |

## Outstanding
- **On-device check of the glow styles** (phone not connected when built).
- Phase 2 design system (Graphite monochrome tokens, glass components) — not started.
- Phase 3: player styles, expansion motion, queue panel, provider popover with timing nudges, desktop music-video surface — not started.
- Phases 4–6 (Explore, platform shells, settings tree, onboarding) — not started.

## Known issues
- `desktopUi` duplicates the player UI; every player change lands twice until the Compose versions are aligned.
