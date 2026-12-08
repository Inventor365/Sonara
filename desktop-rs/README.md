# Sonara Desktop (native)

Sonara for Windows, macOS and Linux, drawn natively on the GPU (wgpu) in Rust: a small, fast app in place of the Compose desktop app, which keeps shipping until this one has its features. The Android, TV and Wear OS apps stay in Kotlin in the rest of this repository.

| Folder | What it is |
|---|---|
| `core/` (`sonara-core`) | Everything that isn't drawing: YouTube Music, lyrics (providers, parsing, TTML), library, local files, profiles |
| `native/` (`sonara-desktop`) | The renderer, the app shell, pages, player, audio (symphonia + cpal) |
| `scripts/` | macOS app bundle and DMG, Linux tarball and packages |

## Build and run

```bash
cd desktop-rs/native
cargo run --release
```

Linux needs `libasound2-dev libfontconfig1-dev libxkbcommon-dev libwayland-dev libx11-dev libxcursor-dev libxrandr-dev libxi-dev libvulkan-dev`.

## See it without a screen

The app renders frames headless, on a software GPU when there is no real one:

```bash
cargo run -- --snapshot home.png --software --size 1440,900 --scale 1 --time 3
cargo run -- --snapshot player.png --software --size 1440,900 --scale 1 --time 25 --search "song name" --play-result --full
cargo run -- --snapshot onboarding.png --software --size 1440,900 --scale 1 --onboarding
```

`SONARA_DATA_DIR` points the app at a scratch data folder for such runs.

## Test builds

GitHub Actions → **Sonara Desktop (native)** → Run workflow builds Windows, macOS and Linux packages as downloadable artifacts. It never publishes a release or touches OTA.

Sonara's interface, on an engine that began as Mochy Desktop; see [NOTICE.md](NOTICE.md).
