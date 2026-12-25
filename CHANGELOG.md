# Changelog

All notable changes to **Sonara** (`https://github.com/Inventor365/Sonara`), formerly BitChord PlusPC, are documented in this file.

---

## [2.3.0.1] - 2026-12-25

A hotfix for music that stopped on Android 17. Build 64. Found with furakumar, who tested every build of it.

### Fixed
- **Sonara no longer closes mid-song on some Android 17 phones.** Android 17's in-process audio decoders (`c2.android.inproc.*`) run inside the app, and Sonara had preferred them since 2.2.2. On one phone the crash reports showed three native crashes in `libcom.android.media.swcodec.apexcodecs.so`, each of which ended Sonara and the music. They now come last for Opus, AAC, MP3 and FLAC, behind the decoders that run in Android's own codec process, where a fault is a playback error the player can recover from. Automix's song analysis avoids them too.
- **Saved decoder orders are moved once.** Unticking any decoder used to save the whole list with *In-process* first, so it goes to the bottom of saved lists too. An order you set after this is kept.

### Added
- **Copy log survives a restart.** The log is also kept on the device (outside backups), so one copied within 15 minutes of Sonara opening again includes the end of the run before it. It adds why Android says that run ended, up to three of Android's native crash reports (the signal and the crashing thread's calls, nothing else), why playback paused, lost connections, USB output errors and battery limits.

### Changed
- Copy log no longer includes YouTube's attestation response, only its length.

---

## [2.3.0] - 2026-12-24

Christmas, every other look redone, and **Encore**, the screen that follows an update. Build 63.

### Added
- **Christmas, the seventh look.** Christmas Eve in a pine valley: a cabin with its lights on, fairy lights strung over every page, snow in three depths, and a sleigh with four reindeer that crosses the sky every 14 to 24 seconds. Headings use Fraunces (OFL). It has its own launcher icon and its own greetings at every Humour level.
- **Encore**, the new name and the new design of the Update successful screen, on the phone and the desktop. Two spotlights find the Sonara mark, the crowd (an equaliser) jumps, confetti goes up in the look's colours and the title is sung in like a lyric. It plays once and rests; tap the stage to see it again. Below it are the version and build, a note from Pranav or Yuki, the pictures and the changelog. With Reduce animation on, it's drawn at rest.
- **The Encore notification** on Android. After an update has installed, one silent notification says so and opens Encore. It needs the notification permission Sonara already asks for, and goes away once Encore is seen.
- **Every look on Windows, macOS and Linux**, each with its live scene, under Settings › Theme.
- **Zen Mode** keeps Home to your own rows. You can also hide new releases, and choose the languages your music is in.
- **Speed dial**: the songs you play most, as a grid at the top of Home. Off until you turn it on.
- **8D audio** turns the sound slowly around you. Best with headphones.
- **Library**: search and a list view on the Show all pages, your own covers for saved, imported and downloaded playlists (kept on the device), and buttons to either end of a long list.
- **Lyrics** from a `.lrc` file next to a local track, `[bg:]` background vocals in LRC, and romanized lyrics in the car.
- **Reset settings only**, which keeps sign-ins, downloads and playlists.
- **Song info shows the stream** that is playing and its format.
- **Android TV**: crossfade in one-second steps up to 12, covers for M4A files, and channel keys that skip.

### Changed
- **Vice** is an evening on Ocean Drive now, with traffic, a speedboat, pelicans and palms in front. Its app icon loses the harsh neon blue and pink.
- **Doom** has a burning city under a citadel, with ravens, mist and embers, and much more lightning: forked bolts every 4 to 9 seconds and sheet lightning inside the cloud in between.
- **Winter** has snow with depth and an aurora higher in the sky.
- **Space** has a Milky Way, a comet and a passing satellite, one typeface throughout, and no empty gap on Home.
- **Top Picks wears the look.** Mood, station, discovery and artist cards take the colours of the look you're in.
- **Words stay readable over the scenes.** Vice's greeting no longer washes out against the sunset, and on the desktop each scene is shaded where shelves and captions sit on it.
- **On the desktop**, Sign in to YouTube Music takes the look's colours.
- **Show changelog is now Encore**, in Settings › Miscellaneous on the phone and Settings › More on the desktop. Searching Settings for "changelog" still finds it.
- InnerTubeX is updated to 0.14.0, on Kotlin 2.4.21.

### Fixed
- **Songs that stopped at random.** Closing the Discord status client shut down the connection pool the whole app shares, so nothing loaded until a restart. The pool now outlives any one client. This is one cause that was found and fixed; if songs still stop for you, *Copy log* in the player's menu shows why.
- **When YouTube refuses a song**, Sonara tries more kinds of stream, and tries the link again over IPv4.
- **Playback progress is saved again** after the queue is restored.
- **Covers of downloaded songs show without a network**, at whichever size was saved.
- **What you hid from Home stays out of AutoPlay.**
- Song lengths over an hour in search, the dates of downloads in the Music folder, the codec of headphones connected before Sonara opened, and playlist pins that no longer exist but still counted.
- Add-ons wait as long as a server asks them to (`Retry-After`).
- The long-press menu is solid when dynamic blur is reduced.
- On the desktop, the *Update available* and Encore windows are set in Sonara's type instead of the system's.
- On TV, holding OK on a song no longer picks the first thing in its menu.

---

## [2.2.2.1] - 2026-12-16

A hotfix for songs that never started.

### Fixed
- **Songs that sat loading forever on some phones and desktops play again.** InnerTubeX, which turns a song into a stream URL, is updated from v0.7.0 to v0.13.2 (`shared`, `app`, `tv`). Its old client catalog was refused by YouTube for most tracks, which sent them down the slow NewPipe fallback; songs now resolve directly in well under a second.
- **A refused NewPipe stream no longer spins forever.** The fallback's URL is now probed like every InnerTubeX URL. A refusal costs one fresh extraction, and when every attempt is refused the track fails visibly instead of sitting in BUFFERING.

### Changed
- **The update note says who wrote it.** `WhatsNew.Release` has an `author`; the label, initial and signature on the phone's and the desktop's Update successful screen and the Show changelog row use it. This one is from Yuki.
- **macOS bundle versions stay at three numbers** (a hotfix's 2.2.2.1 is 2.2.2 in `Info.plist` and the `.pkg`), as macOS expects; the app's own update check keeps the full version.

---

## [2.2.2] - 2026-12-15

### Added
- **"Update successful" after every update**, on the phone and the desktop. It shows the version and build now installed, a note from Pranav, the new features in pictures, then the changelog. It appears once, on the first launch of a new build, and never on a fresh install. **Show changelog** (Settings › Miscellaneous on the phone, Settings › More on the desktop) opens it again at any time.
- **Humour** (Settings › Miscellaneous): five levels for Home's greeting and the line under it: Polite, Playful (what Sonara always said, and the default), Cheeky, Unhinged and Dark. The car's Home greeting follows the same setting. Cheeky, Unhinged and Dark are written in English; in other languages Home stays Playful.
- **The Windows app updates itself.** Installs from the MSI download the new version in the background. Before running it, Sonara checks it against the release's `SHA256SUMS.txt`. It then installs silently with `msiexec`, with no installer windows and no admin prompt, when you quit Sonara or press *Restart to update*, and Sonara opens again afterwards. The dialog shows the download as it comes in, and Settings › More has *Update automatically* and *Check for updates*.
- **Windows code signing** in the release workflow. It turns on once a certificate is added as a secret; see `docs/WINDOWS_SIGNING.md`.
- **Tabs change the way Apple Music's do**: the new page fades in and settles into place instead of jumping. With Reduce animation on, a short crossfade.
- **Mono** puts the monochrome Sonara icon on the home screen and draws its Replay badge, logo glow and Pass accents in grey.
- **Resync** in the lyrics, and lyrics open on the current line. A lyrics strip that scrolls with the song.
- **Artist radio** from the artist page, **M3U8 export** of playlists and albums, and **batch delete** of downloads. Downloads can upgrade to lossless.
- **SponsorBlock** (optional), using the privacy-preserving hash-prefix lookup.
- **Audio decoder priority** per format, **hardware audio offload**, **Dolby Atmos** detection and Android 15's **loudness normalisation**.
- **ListenBrainz Daily and Weekly Jams** on Home. **Top Picks** learns the artists you like and changes from day to day.
- **Swedish and Persian**, translated in full. Better Korean. The Sonara Pass and the Library page are translated into every language.

### Fixed
- **A refused YouTube Music sign-in no longer stops playback.** A read refused with 401 or 403 is asked again without the session's channel ids, then signed out, and the app asks once for a new sign-in. 2.2.1 showed "YouTube Music rejected the request" on every screen.
- **The release page shows only that release's notes**, one picture and a table of which file to download, instead of every past version's screenshots.
- **macOS packages are signed inside out.** The native libraries packed in the app's jars are signed too, every binary in the bundle is signed for the hardened runtime with the JVM's entitlements, and each release checks the DMG, zip and pkg the way a Mac user gets them: quarantined, with every binary built for that Mac's architecture. This is what notarization needs once there is a Developer ID certificate.
- Chromecast volume works with Sonara in the background.
- Shorter gaps before lyrics start; LRC lyrics show escaped punctuation properly.
- Songs whose titles are only symbols are found again. Playback no longer stalls when two songs load at once.
- USB DACs keep their float output. Exported MP4s get a fresh `udta` atom. DASH and HLS addon streams play.
- Covers survive when Android clears the app's cache.
- The Replay badge reads correctly in right-to-left languages. The downloads selection bar fits on a phone.

### Screenshots

![What's new](docs/screenshots/2.2.2/strip.jpg)

<table>
  <tr>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.2/update-successful.jpg" alt="Update successful" width="100%" /><br/><sub>Update successful</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.2/show-changelog.jpg" alt="Show changelog" width="100%" /><br/><sub>Settings › Show changelog</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.2/humour-dark-home.jpg" alt="Humour: Dark" width="100%" /><br/><sub>Humour: Dark</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.2/humour-setting.jpg" alt="Settings › Humour" width="100%" /><br/><sub>Settings › Humour</sub></td>
  </tr>
  <tr>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.2/lyrics-resync.jpg" alt="Resync" width="100%" /><br/><sub>Resync</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.2/artist-radio.jpg" alt="Artist radio" width="100%" /><br/><sub>Artist radio</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.2/mono-home.jpg" alt="Mono" width="100%" /><br/><sub>Mono</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.2/library-persian.jpg" alt="Persian" width="100%" /><br/><sub>Persian</sub></td>
  </tr>
</table>

---

## [2.2.1] — 2026-12-10 (`versionCode = 60`) — Songs start at once again when signed in

### Fixed
- **Songs no longer sit loading for 30 to 90 seconds when you're signed in.** At High or Lossless (the default), every track first asked YouTube for Premium audio: up to three asks, each with its own test download, then the normal lookup from the start. For an account without Premium that found nothing, every time. Sonara now learns it the way Mochy does: a song plays its normal stream at once while one Premium check runs in the background, an account found without Premium isn't asked again for six hours or until the account changes, and an account with Premium asks first once, with a six-second limit. Measured on a Poco F3 at Lossless: 70 s and over 90 s on 2.1.9, 1.9 to 2.7 s now, skips in 2 to 3 s.

---

## [2.2.0] — 2026-12-08 (`versionCode = 59`) — Eight player styles, a Library that sorts what you imported, and Sonara in the car

### Added
- **Eight player styles**: Classic, Flow, Turntable, Poster, Timeline, Lyrics stage, Big clock and Click wheel, chosen in Settings → Appearance or straight from the player's ⋯ menu (*Player style*).
- **Library tabs**: All, On device, Imported and Together, with an import tally for Spotify, Apple Music, Amazon Music and YouTube Music, collab cards and an animated Pass.
- **Settings in categories** with *Recommended for you*, on Android and the desktop.
- **A new search page, Explore's mood and genre tiles**, the Mono theme and reveal-on-appear motion.
- **Flow lyrics screen** and a longer welcome with a tour of the player's gestures.
- **Lyrics glow styles** (held notes, whole line, off) and glow strength, on Android and desktop.
- **Sonara's own Android Auto app** (templated media): Home with a greeting for the time of day, and a Lyrics tab that follows the song instead of one paragraph. The classic browser keeps working and also gets Home.
- **Desktop**: Library tabs, the import tally and Amazon Music lists; Settings in categories.

### Fixed
- **Add account lets you choose.** It opened Google's account chooser for the page's first account and pressed *Use this profile* by itself, so the same account was added again. It now opens Google's account chooser, waits for you, and refuses to save an account that is already in Sonara as a different one.
- **Status-bar islands and lock-screen players** from phone makers connect to Sonara; vivo/iQOO's music card shows in full.
- **Desktop lyrics** match again on the stream's real length, without toggling lyrics off and on.
- The TV app builds without the car app.

### Thanks
- The player styles, Library tabs, search page and category rows are adapted from **Mochy** (see `MOCHY-CREDITS.txt`); Sonara's Apple-Music layout stays the base.

### Screenshots

![Sonara 2.2.0](docs/screenshots/2.2.0/strip.jpg)

#### The eight player styles

<table>
  <tr>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.0/player-classic.jpg" alt="Classic" width="100%" /><br/><sub>Classic</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.0/player-flow.jpg" alt="Flow" width="100%" /><br/><sub>Flow</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.0/player-turntable.jpg" alt="Turntable" width="100%" /><br/><sub>Turntable</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.0/player-poster.jpg" alt="Poster" width="100%" /><br/><sub>Poster</sub></td>
  </tr>
</table>

<table>
  <tr>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.0/player-timeline.jpg" alt="Timeline" width="100%" /><br/><sub>Timeline</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.0/player-lyrics-stage.jpg" alt="Lyrics stage" width="100%" /><br/><sub>Lyrics stage</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.0/player-big-clock.jpg" alt="Big clock" width="100%" /><br/><sub>Big clock</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.0/player-click-wheel.jpg" alt="Click wheel" width="100%" /><br/><sub>Click wheel</sub></td>
  </tr>
</table>

#### Switching from the player, and the new Library

<table>
  <tr>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.0/player-menu.jpg" alt="⋯ menu: Player style" width="100%" /><br/><sub>⋯ menu: Player style</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.0/player-style-picker.jpg" alt="Player style list" width="100%" /><br/><sub>Player style list</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.0/library-tabs.jpg" alt="Library tabs" width="100%" /><br/><sub>Library tabs</sub></td>
    <td width="25%" align="center"><img src="docs/screenshots/2.2.0/library-imported.jpg" alt="Imported tally" width="100%" /><br/><sub>Imported tally</sub></td>
  </tr>
</table>

#### On the desktop

<table>
  <tr>
    <td width="40%" align="center"><img src="docs/screenshots/2.2.0/desktop-library-imported.jpg" alt="Library: Imported" width="100%" /><br/><sub>Library: Imported</sub></td>
    <td width="40%" align="center"><img src="docs/screenshots/2.2.0/desktop-library-all.jpg" alt="Library: All" width="100%" /><br/><sub>Library: All</sub></td>
    <td width="20%" align="center"><img src="docs/screenshots/2.2.0/desktop-settings-sidebar.jpg" alt="Settings in categories" width="100%" /><br/><sub>Settings in categories</sub></td>
  </tr>
</table>

---

## [2.1.9] — 2026-12-02 (`versionCode = 58`) — Add account picks the right one, an Android Auto overhaul, and your data after a reinstall

### Fixed
- **Add account with several Google accounts in the in-app browser.** YouTube Music opened as the browser's first account whichever was picked, and its session was taken at once, so "Add account" re-added the first one. Before taking a session, Google's `ListAccounts` now says which session the picked address is; the page is moved onto it (`authuser`), or to Google's `AddSession` sign-in when the browser isn't signed in to it yet. Another account's session is never taken (`ListAccountsTest`).
- Translations of strings the Android Auto overhaul removed are dropped (lint `ExtraTranslation`).

### Added
- **Android Auto overhaul** (kushagrasinghx/BitChord#2050 by @ciaranwhiteside): icon tabs, cover grids with sharp covers, Shuffle on any list, Explore with moods and genres, Listen Together from the car (invite QR, who's listening), real Now Playing buttons, clear messages for signed-out, offline and empty states, and the dashboard's "For you" card working after a restart. Sonara keeps its synced **Lyrics** tab: the car's tabs are Quick picks, Recents, Lyrics and Library, with Liked songs, Playlists, Albums, Artists, Explore, Downloads and Local music in Library. Recents falls back to the device's own history.
- **The Sonara Pass name comes back after a reinstall.** It lived only in the Listen Together preferences, which the phone's Google backup leaves out (they hold party secrets); it is now mirrored into the main settings, which the Google backup and an exported backup both carry. Checked with `bmgr backupnow`, uninstall and reinstall: listening stats, Replay, settings, history, the Pass name and the last song came back.
- **Exported backups carry Sonara's own playlists** (Spotify imports, saved queues) beside settings and listening.
- **Google Drive backup** is registered with Google (OAuth client for `com.music.bitchord`); it works for the project's test users now and for everyone once Google's review completes.

### Site and docs
- New home page at inventor365.github.io/Sonara in Sonara's own looks (Sonara, Vice, Doom, Winter, Space, Daylight), fresh screenshots, a privacy policy and terms of service; a new README banner and screenshots.

---

## [2.1.8] — 2026-12-01 (`versionCode = 57`) — Sign-in works again, Replay says Sonara, the desktop player follows the song you hear

### Fixed
- **Google sign-in (2.1.7 regression).** The web sign-in refused every session whose YouTube Music account menu named the account by its `@handle` instead of an email address, which is most accounts: "Use this profile" did nothing, and no account could be added or switched to. Only two different email addresses count as a mismatch now (`isSameChosenAccount`, `ChosenAccountTest`). Saved accounts and their data were never touched; an update signs straight back in.
- **Replay** year stories, saved Replay images (`Pictures/Sonara`), lyric videos (`Movies/Sonara`), the ListenBrainz `submission_client`, the DLNA fallback title and the addon rate-limit message say Sonara.
- **Desktop: the player showing one song over another's audio, and lyrics that never appeared.** A track opened off the audio thread could start after the listener had moved on (a cancelled resolve, or a better stream for the song before), so the old song kept playing under the new one's banner, and the lyrics — fetched for the shown song, drawn only against the heard one's clock — never showed. Loads and next-track requests now carry a generation and stale commands are dropped; the screen follows the engine if the two ever part. A lyrics miss is retried after two minutes instead of being cached for twelve hours.

### Added
- **From kushagrasinghx/BitChord** — the 142 commits on its `main` since 2.1.7 are merged: downloads that survive the app being killed (persisted jobs recovered through WorkManager), storage checks before writing, collision-proof file names and orphan clean-up; a durable scrobble queue that keeps listens until the service accepts them; app updates checked against the release's published SHA-256 and package name; addon credentials never replayed across a cross-origin redirect, cleartext addon sources refused, module code HTTPS-only and its JavaScript time- and size-bounded; crossfade, Android Auto resumption, sleep-timer and widget fixes; the USB DAC's volume remembered per device; the download record parsed off the main thread at start-up. Musixmatch and PaxSenix are removed, as upstream did.
- **Open pull requests adopted** (each keeps its author): a configurable HTTP/SOCKS5 **proxy** with per-source routing (#2027); **custom lyrics** — add, import an `.lrc` file, or edit any provider's lyrics per song (#2073); scrobbling to a self-hosted **Resonance** server (#2112); tapping a Home song plays its shelf in order, and song shelves get **Play all** (#2051); **hide the player's drag handle** (#2083); the Android Auto queue no longer jumps to the top while music plays (#2074); the watch shows play and pause the right way round (#2096); a lossless stream's decoded bitrate on the stats line (#2108); libusb fetched from SourceForge when GitHub refuses (#2099); and on the web player a sleep timer (#2060), a 7-band equalizer with 16 presets (#2095) and YouTube's own video type for thumbnail shape (#2093).

### Changed
- The car-connection state comes from the platform's car-connection provider (as in #2074) rather than from connected session controllers, so lyrics stay off the car screen even after Android Auto's controller idles out.
- Upstream's update-integrity checks are layered over Sonara's OTA manifest and resumable download: a finished download is hashed and refused if it doesn't match.

---

## [2.1.7] — 2026-11-28 (`versionCode = 56`) — Karaoke, DLNA, a better Google sign-in, and 50 community changes

### Added
- **From kushagrasinghx/BitChord's open pull requests** (49, merged and adapted):
  - Playback: Karaoke with vocal reduction and sing-along lyrics (#1972); DLNA/UPnP speakers as an output (#1606); the next song preloaded into the cache (#1975); a mid-song lossless upgrade kept whole and replayed from disk (#1475); an Audio focus choice (#1934); Remember shuffle (#1933); playlist Play replaces what's queued (#1946); shuffle mixes a playlist's later pages in (#1938); volume keys move the player's own slider without Android's pop-up (#2015).
  - Lyrics: synced lyrics on Wear OS (#1685); a synced-lyrics home-screen widget (#1762); the lyrics provider and offset remembered per song (#1746); Arabic translation fixed (#1939); 60 fps lyric videos (#1919).
  - Library and Home: hide artists, albums, playlists and songs from Home (#2017); hide Trending (#1904); export a playlist or album as CSV (#2014); an A–Z fast scroller on alphabetical playlists (#2013); on-device listening history (#1812); animated covers can fill the player while still covers stay square (#1753).
  - Storage: data-usage tracking for streaming and downloads (#2018); automatic cache cleanup on a schedule and a size cap (#2016).
  - Sign-ins: Last.fm through its browser authorization, as password logins stopped working (#1935); removing an inactive account no longer signs the active one out of the in-app browser (#2007).
  - Fixes: the player's star reads YouTube's new like-status format (#2020); music videos with square thumbnails are videos (#1993); WebDAV credentials are never sent to addons (#1944); TV sign-in server, stream URL and party WebSocket hardening (#1848); listening stats are no longer cut at 36 months (#1932); the first tap after scrolling a menu works (#1968); AutoMix artwork fixes, including stutter over Bluetooth (#1947); a playlist's count no longer doubles (#1917); animated covers don't go black behind sheets (#1779); the "Playing from" caption stays legible (#1955); higher-resolution avatars (#1940); disc order for local albums (#1308); and more.
  - Web player: keyboard shortcuts and tab title (#1516), Your Playlists and Albums on Home (#1442), play counts (#1441), action toasts (#1428), a floating mini-player (#1464), a sleep timer (#1462).
  - Translations: better Simplified Chinese and Turkish (#1970, #1903). Every string these PRs added is translated into all 18 of Sonara's languages.
- **Native Google sign-in** (opt-in, Settings → Miscellaneous): Google Play services' own account sheet, one tap, no web page, through an OAuth token for YouTube (`Innertube.bearer`). Off until Sonara's OAuth client is registered; any refusal falls back to the web sign-in.

### Changed
- **Web sign-in**: the in-app browser keeps its Google logins, so an account added before goes straight through; the login names the chosen account (`login_hint`) and opens YouTube Music as it (`authuser=<email>`); a session for any other account is refused; the session is taken as soon as YouTube Music lands, and an account with several channels opens Sonara's own profile sheet. Detected brand channels keep their login's `X-Goog-AuthUser`.

### Fixed
- Signing out really clears Google's login cookies (they are expired with `Secure` too); before, `__Secure-`/`__Host-` cookies survived and the next sign-in landed on the old account, which made adding a second account impossible.
- Karaoke's vocal level showed "0%%" (Compose resources don't unescape `%%`).
- Data usage counted nothing (#2018 counted reads Media3 marks as network, and playback reads through the song cache); streaming is now the app's own traffic (`TrafficStats`) less what downloads recorded.
- `BitChordApp` stays under the JVM's 64 KB method limit: the sign-in, update sheet, Last.fm, WebDAV/SMB editors and upload-conflict alert are their own composables.

---

## [2.1.6] — 2026-11-22 (`versionCode = 55`) — Pass rename, Reset Sonara, quicker sign-in

### Added
- **Rename the Sonara Pass**: a pencil on the Pass (`SonaraPassCard(onRename)`) opens `PassRenameAlert`, which sets the Listen Together nickname. `ListenTogether.nicknameState` makes the Pass and the Library title follow at once. The field opens focused (`FocusedTextValueAlert`).
- **Reset Sonara** (Settings → Miscellaneous):
  - *Show the welcome screen again* (`AppSettings.resetOnboarding`).
  - *Erase everything and start fresh* (`AppReset`). The app hands over to `ResetActivity` in its own `:reset` process, which waits for the main process to end, deletes the app's data directory (all but `lib`) and its external files, and relaunches. A separate process because a running app's SharedPreferences write their in-memory map back after a delete, and `clearApplicationUserData()` doesn't reopen the app. `BitChordApplication` skips its start-up in that process.

### Changed
- **Theme picker** (`ThemePickerRow`): a grid that fits the width (cards at least 92 dp, three across a phone, short last row centred) instead of a horizontally scrolling row that hid Space off-screen.
- **Google sign-in** (`YtMusicLoginScreen`):
  - In sign-in mode the page asks YouTube's `account/accounts_list` itself, signed with SAPISIDHASH. A single-channel account is captured without "Use this profile"; brand-channel accounts still choose.
  - For an account picked from the phone (`login_hint`), `AUTO_CONTINUE` presses Google's Next on the pre-filled address, and on a password that was filled in with no key pressed in the field. Each step is pressed once per tab (sessionStorage).
  - Google's "Verify it's you" for an unrecognised browser remains.
- `YtMusicSignInOverlay` and `UpdateNoticeHost` moved out of `BitChordApp`, which had reached the JVM's 64 KB method limit (incremental builds failed with `MethodTooLargeException`).

---

## [2.1.5] — 2026-11-22 (`versionCode = 54`) — BitChord merge, community PRs, stats after a reinstall

### Added
- **Merged 272 commits from `kushagrasinghx/BitChord`** (merge `2bfc5918`): AutoMix artwork transitions (cover and Canvas dissolves with an organic reveal, seek-bar glow, *Mixing* badge sweep, per-part switches), the queue rework (swipe to remove or play next, multi-select, *Save as playlist*, undo, opening at upcoming songs), the Radio tab, Apple Music-style transport animations, the song-info slide, animated lyrics share, YouTube Music timed lyrics, *Hide lyrics*, library-only search, *Add to playlist* search, albums to playlists, keep liked songs downloaded, the sleep-timer fade, the Quick Settings tile, scroll to top on tab tap, Premium audio, AC-4 via FFmpeg, remote-speaker listening in stats and a smaller APK.
  - Kept Sonara's own behaviour where both changed: the queue's *Save as playlist* beside *Select*, the Party continuation (#1466) plus upstream's signature check, Cast's clock plus upstream's queue restore, Lifetime-by-default Replay plus month browsing, and the five-tab bar (Radio between Explore and Library; under Space it uses the void sky).
  - 50 English-only upstream strings translated into Sonara's 17 languages; `zh-rHK` and `b+zh+Hant` filled from `zh-rTW`.
- **17 upstream pull requests**:
  - Library links to Liked songs and Import Spotify (#1761).
  - *Keep screen on* (#1684), *Hide the status bar everywhere* (#1760), *Disable gradient on albums and playlists* (#1744), *Auto decrease DAC volume* (#1776).
  - Newest-first "Recently added" (#1864), scrolling credits in the mini players and queue header (#1815), search results above the keyboard (#1604) and keyboard hiding on scroll (#1602), Wi-Fi detection (#1628), blank channel names (#1823), Discord links for local tracks (#1824), Replay artist names with `&` or commas (#1826), fully bracketed titles (#1855), web crossfade handoff (#1847), the total-duration toggle under Miscellaneous (#1813).
  - The updater picks the APK for the device's ABI (#1473).
  - Their new strings are translated into every locale.
- **Space → *Black hole behind the player*** (`SpaceEffectPrefs.playerHole`, key `space_player_hole`), off by default. Off, the player is the app's usual one; the audio-reactive disk is only offered with it on and no longer keeps the effects clock running by itself.

### Fixed
- **A reinstall restores listening stats, settings and the last song** from Android's own backup. `backup_rules.xml` and `data_extraction_rules.xml` now exclude the InnerTubeX player cache (11 MB), downloads, offline HLS/DASH, download artwork and the AutoMix models, which could push the backup past Android's 25 MB limit; past that limit Android drops the whole backup. `bitchord_last_played` and `bitchord_bounded_context` are now included. Verified with `bmgr` backup, uninstall and reinstall: `listening/`, `bitchord_settings.xml` and the last song came back byte for byte.

### Changed
- Search runs signed in, as upstream does (`SearchSession` `anonymous = false`).
- The festive (Diwali) screen was removed, following upstream.

### Skipped upstream PRs
- #1859 (sleep-timer fade rewrite; conflicts with the fade upstream already ships), #1779 (written against player code since restructured for AutoMix), #1720 (SponsorBlock; changes the silence thresholds), #1880 (custom DNS with a Cloudflare DoH fallback).

---

## [2.1.4] — 2026-11-21 (`versionCode = 53`) — Winter and Space

### Added
- **Space theme**: a black hole in the void, like a still from a space film or a NASA visualisation.
  - **The black hole is ray traced**, offline. `scripts/space/trace_blackhole.py` follows light through the spacetime around the hole (Schwarzschild). That gives the lensed band of the disk's far side over the top of the shadow, the thin ring under it, the photon ring, a pure-black shadow, and the background stars bent into arcs. The approaching side of the disk is brighter and whiter, the receding side dimmer and redder (Doppler and gravitational redshift).
  - **The phone only looks things up.** `scripts/space/bake_space_assets.py` bakes each scene into a plate and a small lookup table of where light crossed the disk. An AGSL shader (Android 13+; the same maths on the CPU on older phones) turns the disk, faster inside as an orbit does: the inner edge once in 24 s, the outer edge in about two and a half minutes. A second layer of plasma turns at a different rate, so filaments form, stretch and dissolve instead of just going round. Matter falls in over 20 to 60 s and lenses exactly as the disk does. Every few minutes a star is torn apart into a faint stream of debris.
  - **Each screen has its own sky.** Home has the black hole, large and off the right edge. Library has a spiral galaxy (M51) rising over a planet's dark limb, slowly turning. Explore has a wide nebula field (Webb's Cosmic Cliffs, regraded). Search has the Hubble Ultra Deep Field. Settings and pushed pages have the void. Twinkling stars and the odd shooting star are drawn over all of them, and the sky drifts a little as you scroll. The skies are real observatory images (ESO, ESA/Hubble, ESA/Webb, CC BY 4.0), credited in `assets/licenses/SPACE-CREDITS.txt` and in *Settings → Space effects → Image credits*.
  - **Player:** the cover floats in front of its own black hole. The lensed band arcs over it and the ring sits under it. The disk takes a faint tint from the cover and, with the audio-reactive switch on, brightens gently with the music. Under Space the cover is always a card, never edge to edge.
  - **Look:** a true deep void, starlight and silver type in SF Pro Display (regular weight, slightly open tracking), and smoked-glass surfaces with hairline edges. There is one accent, a pale white-gold taken from the disk's hot side, used only for the selected tab, progress, switches and primary buttons. Tiles keep their own artwork colours. The glass bars have a crisp highlight along the top edge, the Sonara Pass is black anodised with a nebula foil sheen that moves as you scroll, and the Sonara mark is starlight with a faint warm glow. Space is always dark.
  - **Space effects** settings, each live: black hole animation, infalling matter and flares, shooting stars, twinkle, galaxy drift, glass refraction and the audio-reactive disk. Defaults depend on the device tier; low-end phones start with a still scene. Low Power, Data Saver, battery saver, animations off or the app in the background hold everything still.
  - **Shooting star frequency**: a slider from Rare (about one a minute) through Normal (every 8 to 25 s) to Meteor shower (every 1.5 to 4 s).
  - **Moving stars**: stars that drift slowly across the sky all the time, at three depths, with a slider for how many, from none to 300. On Home they're seen through the black hole's lens: they swing round it in arcs, stretch near the Einstein ring, show a faint second image on the far side, vanish into the shadow and pass behind the disk.
  - **Icon:** the Sonara mark in starlight and pale gold over the void, with a thin photon ring. It switches the moment the theme is picked.
  - The Space assets add 613 KB.
- **The theme picker scrolls**, so five themes fit.
- **Listen Together in Library**, on the phone and the desktop, as well as in Settings.
- **Winter theme**, an arctic scene behind the top of every page, made to look like a film still rather than a drawing. Headings use Quicksand (OFL). Each mode has its own launcher icon in the Sonara mark's shape, and "Match app icon" follows light and dark.
  - *Polar night* (dark mode): a long-exposure sky (Milky Way, thousands of faint stars), glacier peaks backlit by the aurora, mist on the ice field and two emperor penguins far out on it. A live aurora (an AGSL shader on Android 13+, crossfading frames below) shows green-to-violet curtains with drifting rays. Bright stars twinkle, and a shooting star crosses every 8–20 s. Fine soft snow falls in front.
  - *Arctic day* (light mode): a bright sky with cirrus, sunlit glaciers with blue shadows, a faint daytime aurora, and a small sun that crosses from left (sunrise) to right (sunset) with the time of day, warming the horizon morning and evening.
  - The backplates are rendered by `scripts/winter/render_backplates.py` (CC0, see `assets/licenses/WINTER-ARTWORK.txt`). The aurora glows through the nav bar and mini player from the one shared layer, not shaded twice. By day the bars are frosted ice glass.
- **Winter effects** settings (shown while Winter is the theme): Aurora animation, Snowfall, Stars and shooting stars, Liquid-glass blur and Frost edges, each taking effect live. Turning one off removes it. Low Power Mode, Data Saver, battery saver, system animations off, and Sonara being out of sight hold everything still instead of removing it. Low-RAM, under-4 GB or Android 9 phones start with the heavy effects off.
- **Night sky after sunset** (Winter, off by default): in light mode, switches to the polar night from 18:00 to 06:00.
- **Home quotes and greetings**: a one-liner under the greeting (funny, dry or kind) and several greetings for each time of day, changing every time the app is opened. In all 18 languages.
- **Android Auto**: Albums and Artists folders (under More), a "couldn't load" row instead of an empty list when offline, and a translated Lyrics tab.
- **Lyrics on the lock screen** (Settings → Lyrics, off by default): the line being sung in place of the title in the notification.

### Changed
- **Page titles match each theme**: the greeting, its quote and the Library, Settings, Explore and Search headings take the theme's own colours and glow instead of plain black or white over the artwork. Winter day is white on a deeper sky blue, Winter night icy white with an aurora-teal glow, Vice warm white with a neon-pink glow, and Doom emerald-white with a green glow. Sonara is unchanged.
- **Winter's aurora costs a fraction of what it did**: it is now shaded once at quarter resolution into a cached texture that the sky and both bars reuse. It used to be redrawn at full screen size every frame, once more for each bar. Idle Home with every effect on went from 95% to 31% janky frames on a Poco F3.
- **The app icon changes the moment a theme is picked**, for all four themes. It used to wait until the app left the screen, because swapping the launcher entry closed the running app. Every home-screen icon now opens a small entry screen that hands over to the app under its own name, so the swap no longer closes it. On a Xiaomi 11i (Android 16, Launcher3), the swap took 2 ms and the home screen updated within about 0.8 s.
- **Vice and Doom revamped.** Their launcher icons are recoloured versions of the Sonara mark, with no extra shapes. Doom is now forged gunmetal with an emerald glow: a dial with engraved ticks and brass studs behind the header, a velvet green player and rounded corners everywhere. Its medieval font is replaced by Oswald (OFL). Cinzel is removed.
- The thin coloured outline around the nav bar and the mini player in Vice and Doom is gone.
- The Home greeting and quote get a soft halo in the page's colour, so they stay readable over a theme's artwork.

### Fixed
- **The glass switch works with Liquid glass on.** Winter's *Glass* and Space's *Glass refraction* switches, and battery saver, now turn the Liquid glass bars into a plain translucent tint too. Before, only the frosted bars followed them.
- **Audio levels on the bit-perfect output.** The audio-reactive effects read the music's level on the precision (bit-perfect) output path as well. That path skipped the processor where the level was taken, so on phones using it the Space disk never reacted.
- **Winter's sky didn't show with Liquid glass on.** With Liquid glass on, pages draw their own solid floor for the glass to blur, and it covered the aurora, stars, snow and landscape. The scene is now part of that floor too, so it shows and the glass blurs it.
- **Listen Together devices drifted about a second apart.** A device told to start a track it had not buffered yet played on time but stayed silent while the stream loaded, then came in that far behind. Its own corrective seeks re-buffered the same way, and nothing under 1.2 s was ever corrected. Now:
  - gaps up to about 0.45 s are closed by playing up to 3.5% faster or slower, pitch kept;
  - larger gaps are seeked, aimed ahead by each device's own measured re-buffer time;
  - strikes, a cooldown and a per-minute cap stop a slow device from looping on seeks;
  - the clock sync takes 8 opening pings instead of 4.
  
  This applies to the phone app, the desktop app and the web app.
- **Desktop lyrics showed the wrong song or ran out of time.** Lyrics are now matched to the song actually playing. The lookup waits briefly for the real track length instead of matching another recording on the catalogue's. Each seek and track change now reaches the lyric clock with the right stamp, so the lyrics jump with the audio, and the clock follows the engine's play state.
- **Signing in with an account on the phone opened a broken screen.** Google refuses its one-time sign-in link to apps outside Google: it showed an "UnsupportedTokenLabel" consent screen, then an empty login. The chosen account now opens Google's sign-in already filled in, where Google can confirm it with a prompt on this phone instead of a password.
- **Android Auto showed lyrics instead of the song**: the car's now-playing card (and every Bluetooth head unit, speaker and pair of earbuds) now always gets the real title and artist. A lyric only replaces the title on this phone's own notification, only if you turn it on, and never while a car is connected or sound is going to Bluetooth, a car or a dock.
- **Imports sat on "Reading playlist…"**: Spotify's Web API answers the anonymous token with a 429 and a Retry-After of about 7 hours, which was waited out page by page. The web player's own query is now tried first, a Retry-After over 10 s fails over at once, every request has a 20 s deadline, and reading the playlist has a 4-minute one. Reading shows live counts ("Reading playlist (300 / 882)…"), and a failure shows a Retry button.
- **Apple Music imports stopped at 300 songs**: the page's `trackCount` counts the songs on the page, not in the playlist. Paging now follows the page's own next link, and the web player's token is found whichever way its header is written.
- **Import summaries account for every song**: they now say how many Spotify doesn't name in your country (it gives no title for region-restricted tracks), and how many were the same song twice. Signed out, the summary no longer says "Couldn't create it on YouTube Music".
- **Long ("scrolling") screenshots repeated the top of Home**, in every theme: pull-to-refresh took the screenshot's scroll requests for a pull and reported them as scrolled. It now stands aside while a screenshot is taken.
- **Large playlist imports stopped at about 92 songs.**
  - Spotify playlists are read past their first 100 songs through Spotify's paged API, falling back to the web player's own query.
  - Apple Music playlists, which used to stop at the 100 the page holds, are read through Apple's catalog API, including shared `pl.u-` playlists and any storefront.
  - Every page is retried with growing pauses on rate limits and server errors.
  - Songs are added in batches that wait out a new playlist's settling period (a batch sent then used to be lost unseen). Batches YouTube refuses are split until the songs it won't take are found.
  - Matching runs five at a time with visible progress, and the whole import keeps going if you close the dialog or leave the app.
  - It ends with a summary ("Imported 781 of 812 — 31 couldn't be matched"), the unmatched songs, *Retry unmatched* and *Open playlist*. Amazon Music imports get the same matching, adding and summary.
  - Playlists made by hand from a list of songs also wait out the settling period.

---

## [2.0.0] — 2026-11-17 (`versionCode = 48`) — Sonara

### Changed
- **BitChord PlusPC is now Sonara**: new name, mark, icons and repository (`Inventor365/Sonara`). The application id, signing certificate, Windows upgrade code, Linux package name, downloads folder and `bitchord://` links are unchanged, so this installs over `v1.10.x` in place and keeps everything.
- Release files are named `Sonara-…`; the updater also accepts the older `BitChord-…` names.
- Update checks read `Inventor365/Sonara`.

### Added
- Animated welcome screen drawing the Sonara mark.
- Shared motion primitives (`pressScale`, `revealOnAppear`, `topGlow`); Library folder cards; press feedback on shelf, top-pick and mood cards; collaborative playlist page glow, shadowed cover and animated rows.
- Offscreen screenshot renderer for the README and release notes.

---

## [1.10.6] — 2026-11-17 (`versionCode = 47`)

### Fixed
- **Google accounts that never used YouTube can join collaborative playlists**: such an account has no YouTube channel and YouTube Music refuses it as a collaborator. Joining now creates the default channel when YouTube offers to, then joins; otherwise the dialog explains and offers *Set Up YouTube Channel*.
- **Removing a song, leaving and deleting a playlist ask for confirmation**, give haptic feedback, and confirm afterwards with a notice. Failures are shown instead of swallowed.
- macOS packages are built on macOS and left exactly as Apple's tools write them; the `.pkg` is installed and the app launched on the build machine before release.

---

## [1.10.5] — 2026-11-16 (`versionCode = 46`)

### Fixed
- **Creating a collaborative playlist no longer waits 15–25 seconds**: the playlist opens as soon as YouTube Music has created it. Its invite link, which YouTube Music only mints once the new playlist has settled, is fetched in the background instead of in front of the Create button.
- **Invite links are reused**: once a playlist's link is known, *Copy Invite Link* hands it out instantly instead of asking YouTube Music to mint it again (5–10 seconds each time). The button shows progress while a link is still being prepared.
- **Song titles were unreadable in the "Add Songs" search panel** on the dark theme (only the artist and artwork showed): the title now has an explicit colour.
- **Adding a song gives feedback and shows up immediately**: the `+` turns into a spinner and then a check with haptics, the row says "In this playlist", a notice confirms the add, and the song appears in the list at once. It stays there while YouTube Music's page catches up — it used to disappear until the playlist was closed and reopened. A refused add is taken back off and explained.

---

## [1.10.4] — 2026-11-16 (`versionCode = 45`) — test build

Verified against the simulated YouTube Music environment and the unit suites only. The join,
roster and conversion changes still need a two-device check on real accounts before release.

### Fixed
- **Joining a collaborative playlist no longer fails with a raw `HTTP 401` dialog** (Android, Desktop, Web):
  - YouTube Music answers `ACTION_JOIN_COLLABORATION` with `401 "You are not authorized to edit this playlist."` both when the account is *already* a collaborator and while a newly created invite link has not propagated yet. BitChord took the first 401 as final. It now checks write access after a refusal and retries across the propagation window.
  - Write access is checked the way the web client's "Save to playlist" dialog asks (`playlist/get_add_to_playlist` with `videoIds`), plus the edit commands the playlist page itself hands a member.
  - Fallback join through the invite page: the playlist page is requested with the invite's `jct` folded into its `browse` params — the encoding music.youtube.com's own server uses — and the join command on that page is run as served.
  - A join that is really refused is explained in a sentence; response bodies are never shown.
- **Invite / Members / Sharing & Rules chips no longer wrap** into a four-line column on phones: the refresh button moved to the dialog's title row and the chip rows scroll sideways. The Editor/Viewer chooser is hidden for YouTube Music playlists, which have one collaborator role.
- **Member count follows the roster**: the `PAplaylist_collaborate` panel is requested with params built from the playlist id when the header carries none, on `WEB_REMIX` and then `WEB`.
- **"Make Collaborative" carries every song across**:
  - The source playlist is read again in full, every page — the screen starting the conversion only has the first ~100 songs loaded.
  - Songs after the first 50 could be dropped without a word while the new playlist was still settling (YouTube Music refuses edits with `409` for up to ~20 seconds). Each batch is now confirmed, the settling is waited out, and a single song YouTube Music will not accept costs only that song.
  - Converting a playlist that was already converted adds whatever the collaborative copy is missing instead of returning it short.
  - A collaborative playlist's page reads every page of its tracks, so long playlists are no longer listed short.
  - Songs that could not be copied are named in a notice rather than lost silently.
- **Playback controls missing on some phones**: the notification permission was only requested at the first download, so on Android 13+ a listener who never downloaded anything never granted it — and on several vendor skins the lock-screen player and status-bar "island" are built from the media notification. It is now requested the first time something plays, and the media notification is posted under the playback-transport category.

### Added
- **Edit a collaborative playlist's title, description and cover** (owner): tap the cover or the title, or use *Sharing & Rules → Edit title, description & cover*. Until a cover is set, a YouTube Music playlist shows the collage YouTube makes of its first four songs. Android uses the existing cover picker; Desktop opens a file dialog (JPEG/PNG, other formats are converted).

---

## [1.10.1] — 2026-11-16 (`versionCode = 42`)

### Fixed
- **Zero-Config Collaborative Playlists with Built-In Google Sign-In**:
  - Signing into BitChord with your Google / YouTube Music account (Android, Desktop, or Web companion extension) now **automatically unlocks Collaborative Playlists out of the box** — zero separate sign-in, zero `Google OAuth Client ID`, and zero custom server URL required.
  - Removed the accidental fallback of `COLLAB_SERVER` to the upstream Listen Together URL (`bitchord-listen-together.onrender.com`), which caused 404 responses and prompted users for developer OAuth credentials.
- **Native YouTube Music Collaborative Playlist Engine (`Innertube` + `CollabManager` + `ytmCollab.ts`)**:
  - Creates and converts collaborative playlists directly on YouTube Music (`ACTION_CREATE_COLLABORATION_INVITE_LINK`), mints and joins standard `https://music.youtube.com/playlist?list=...&jct=...` collaboration links (`ACTION_JOIN_COLLABORATION`), discovers existing collaborative playlists (`PAplaylist_collaborate` facepile & engagement panel), parses collaborator avatars and track attribution, and supports closing collaboration (`ACTION_SET_CLOSED_TO_CONTRIBUTIONS`) while preserving optional self-hosted PlusPC Collaboration Server mode under **Advanced Settings**.

---

## [1.10.0] — 2026-11-15 (`versionCode = 41`)

### Added
- **First-Party Collaborative Playlists & Contributor Attribution** across **Android**, **Desktop (macOS, Windows, Linux)**, **Web**, and **Backend** ([`docs/COLLABORATIVE_PLAYLISTS.md`](docs/COLLABORATIVE_PLAYLISTS.md)):
  - Create shared playlists, invite friends as **Editors** or **Viewers**, add/remove/reorder songs together, and see contributor avatars + `"Added by you"` / `"Added by <Name>"` attribution on every track (inspired by Apple Music Collaborative Playlists & Spotify Blend).
  - **Existing Personal Playlist Conversion ("Make Collaborative")**: Convert any existing YouTube Music, Local/Device, Desktop, or imported Spotify playlist into a collaborative playlist in place without deleting or duplicating your original personal playlist; existing tracks are attributed to you as the owner.
  - **Reversible Sharing ("Stop Sharing" / "Make Private")**: Revoke all active invite links and remove collaborators at any time while retaining your full playlist and historical contributor attribution privately.
  - **Granular Owner & Editor Controls**: Configure whether editors may remove any track or only tracks they added (`editorCanRemove: "any" | "own"`), toggle track reordering (`editorCanReorder`) and invite generation (`editorCanInvite`), switch member roles, remove members, or transfer ownership.
  - **Activity Feed & Contributor Filter**: Lightweight playlist activity log (`"Saksham added Midnight City"`, etc.) and one-tap contributor filter chips on playlist detail pages.
  - **First-Party Playlist Management Organization**: Dedicated **Collaborative Playlists** and **Shared with Me** shelves alongside personal playlists on Android, Desktop, and Web, plus direct `"Add to Playlist"` picker integration and `bitchord://collab/invite/...` / `/collab/invite/bci_...` deep links.
  - **Portable Playlist Exchange (`PlaylistExchange` / `CsvPlaylistParser`)**: Import and export portable playlists across `.csv`, `.m3u`/`.m3u8`, and `.json` formats.

### Security
- **Server-Verified Google OpenID Connect (OIDC) Authentication (`backend/auth/oidc.go`, `PkceGoogleAuth`)**:
  - Verifies RS256 Google ID tokens against Google's rotating JWKS (`https://www.googleapis.com/oauth2/v3/certs`) and supports **OAuth 2.0 Authorization Code + PKCE (S256)** across Android, Desktop loopback receivers, and Web popups/GSI.
  - Never requests or stores Google passwords; rejects self-declared usernames/emails and ignores client-supplied contributor fields.
  - Issues 256-bit `bcs_<64-hex>` session tokens with `SHA-256` server-side storage, configurable 30-day TTL, instant logout revocation, and constant-time `bci_<base64url>` invite token validation.
  - Guest Mode remains completely unchanged for browsing, searching, streaming, local playback, and Listen Together.

### Improved
- **Player & Lyrics Rendering**:
  - Restored live lyric clock continuity across pause/resume cycles and prevented rewind jumps during main-thread frame stalls.
  - Removed hard box clipping around word-sweep glow in `PlayerLyrics` across `sharedUi` and `desktopUi`.
  - Smoothly crossfaded Apple Music & Spotify animated canvases into the static cover during swipe gestures and prevented static sleeve bleed behind full-bleed album motion art.
- **Audio Quality & Metadata**:
  - Prioritized authenticated YouTube Music Premium `256 kbps` streams when High/Lossless quality is selected (`PremiumAudioPolicy`).
  - Added expandable Song Credits (performers, writers, producers) inside `SongInfoDialog` and track play counts on Album and Artist Top Songs lists.
  - Added inline search across Library shelves across all 19 locales.

### Fixed
- **Android Upgrade Compatibility ("Invalid Signature" Fix)**: Eliminated the ephemeral `keytool -genkeypair` fallback in `.github/workflows/release.yml` and the debug-signing fallback in `tv/build.gradle.kts` that previously caused `INSTALL_FAILED_UPDATE_INCOMPATIBLE` across `v1.8.1`/`v1.9`/`v1.9.2`; provisioned and locked a single permanent RSA-4096 release certificate (`SHA-256: d6d9c697...`) across Phone, Android TV, Wear OS, and GitHub Actions Secrets.
- **macOS DMG `"Invalid argument"` (`EINVAL`) & PKG Integrity**: Enforced `<= 2,048`-sector zlib chunking inside UDIF `blkx` descriptors so `DecompressionBufferRequested` is never exceeded, recomputed `mish`, Master, and Data Fork CRC-32s, verified HFS+ catalogs with `fsck.hfsplus -fn`, and validated XAR raw-`zlib` (`0x78 0xda`) streams, `Bom` POSIX `cksum`s, and Mach-O `LC_CODE_SIGNATURE` / `CodeResources` SHA-256 digests.
- **Playback, Queue & Scrobbling**:
  - Retained played user-queued tracks in history when `Repeat All` is off so **Previous** returns to them (`QueueCoordinator`).
  - Prevented back-to-back boundary track repeats across shuffle cycles (`QueueWindow`).
  - Reported `QueueShuffle` state and unshuffled `ShuffleOrder` from `SessionPlayer` so Android Auto, car head units, and Bluetooth controllers display and toggle shuffle accurately.
  - Counted Cast and Wear OS remote-speaker playback toward local Listening Stats (`PlaybackService`).
  - Restored track number, `sourceHiRes`, and `feedbackToken` across `BoundedContextPersistence` restarts, fixed non-English locale digit formatting in `ListeningStats.dayKey`, and unified `M:SS` / `H:MM:SS` duration parsing in `ScrobbleManager`.
  - Added HTTP `Range` (`206 Partial Content`) resumable downloads with exponential-backoff retry to `AppUpdateChecker`.
  - Added automatic `hqdefault.jpg` fallback when YouTube returns HTTP 404 on upgraded `maxresdefault`/`sddefault` video thumbnails across Android (`YouTubeThumbnailFallback`) and Desktop (`DesktopArtworkCache`).
  - Preserved synced network lyrics lookup when a local MP3 carries untimed `USLT` lyrics, dropped header-only LRC metadata lines, and supported space-separated compressed LRC timestamps.

### Upstream Integrations
Integrated and adapted verified contributions from [`kushagrasinghx/BitChord`](https://github.com/kushagrasinghx/BitChord) with full author attribution:
- **`da93c6f3` (`#1554` follow-up)** — [@kushagrasinghx](https://github.com/kushagrasinghx) & [@uveshm003](https://github.com/uveshm003): Report and toggle app shuffle on external MediaSession / Android Auto controllers.
- **`7f15a6fe` (`#1378` follow-up)** — [@kushagrasinghx](https://github.com/kushagrasinghx) & [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Fold CJK romanized title asides in `TrackMatcher` (Kotlin & Web).
- **`6a05577c` / `#1360`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary) & [@kushagrasinghx](https://github.com/kushagrasinghx): Read MP3 ID3v2 `USLT` lyrics, upgrade untimed embedded lyrics when synced lines exist, and parse space-separated compressed LRC stamps.
- **`a2cd4985`** — [@kushagrasinghx](https://github.com/kushagrasinghx): Fix Hide Lyrics / Synced Lyrics migration, keep Search filter switches anonymous except Library, scope Sleep Timer fade reset to faded player, and reset `PlaylistPickerSheet` scroll on query change.
- **`9f02171f` & `4cb4076e`** — [@kushagrasinghx](https://github.com/kushagrasinghx): Unique `shelfCardKeys` for repeated library shelf items and `YouTubeThumbnailFallback` 404 memoization.
- **PR `#1773`** — [@Galaxyyss](https://github.com/Galaxyyss): Unclipped word-sweep glow in `PlayerLyrics` (ported to `sharedUi` & `desktopUi`).
- **PR `#1768`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Preserve played queued songs for Previous when Repeat All is off.
- **PR `#1745`** — [@aaditya079](https://github.com/aaditya079): CSV playlist parser & portable playlist import (`CsvPlaylistParser`).
- **PR `#1738`** — [@peledson11](https://github.com/peledson11) *(adapted for PlusPC)*: Prioritize `PAGES_ORIGIN` in browser extension `SITE_ORIGINS`.
- **PR `#1735`** — [@Galaxyyss](https://github.com/Galaxyyss): Avoid boundary repeat across small-queue shuffle cycles.
- **PR `#1734`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Locale-independent `Locale.US` formatting in `ListeningStats.dayKey`.
- **PR `#1732`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Shared `durationMillis()` parsing in `ScrobbleManager`.
- **PR `#1729`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Persist `trackNumber`, `sourceHiRes`, and `feedbackToken` in `BoundedContextPersistence`.
- **PR `#1724`** — [@aaditya079](https://github.com/aaditya079): Search filter inside Library screen across all 19 locales (`sharedUi` & `desktopUi`).
- **PR `#1723`** — [@aaditya079](https://github.com/aaditya079): Parse and display track play counts on Album and Artist Top Songs rows.
- **PR `#1691`** — [@Galaxyyss](https://github.com/Galaxyyss): LyricClock pause-resume handoff and monotonic extrapolation (`sharedUi` & `desktopUi`).
- **PR `#1688`** — [@datingesp-hash](https://github.com/datingesp-hash): Count Cast and Wear OS remote speaker playback in Listening Stats.
- **PR `#1683` & `#1603`** — [@Galaxyyss](https://github.com/Galaxyyss): Fade Apple Music animated cover during swipe gestures and prevent static album cover bleed (`sharedUi`, `desktopUi`, & `DetailScreen`).
- **PR `#1642`** — [@aaditya079](https://github.com/aaditya079): Parse YouTube Music song credits and display scrollable credit rows in `SongInfoDialog`.
- **PR `#1640`** — [@aaditya079](https://github.com/aaditya079): Authenticated YouTube Music Premium `256 kbps` stream selection (`PremiumAudioPolicy` on Android & Desktop).
- **PR `#1588`** — [@whymeme](https://github.com/whymeme): Resumable HTTP `Range` APK downloads in `AppUpdateChecker`.
- **PR `#1584`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Restore canonical queue order around current song when disabling shuffle on Web.
- **PR `#1534`** — [@arpankanwer](https://github.com/arpankanwer): Round Listen Together round-trip latency on Web.
- **PR `#1517`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Auto-focus search input on Web Search page.
- **PR `#1455` & `#1454`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Web `aria-keyshortcuts` tooltips and MediaSession album/artwork/`loopMix` playhead integration.
- **PR `#1453`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Persist lyrics translation and romanization preferences on Web.
- **PR `#1445`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Apple Music–style marquee for overflowing LCD track titles on Web.
- **PR `#1440`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): `PageError` route boundary and automatic one-time reload on stale Web chunks.
- **PR `#1427`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Include `non_music_track` music videos in Web playlists.
- **PR `#1333`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Retain same-name Google accounts in Web extension account discovery.
- **PR `#1243`** — [@ArekatlaNishanthchowdary](https://github.com/ArekatlaNishanthchowdary): Step volume up from silence when wheeling while muted on Web.

### Platform and Packaging
- Added `scripts/verify-android-upgrade.sh`, `scripts/macos/package-macos.py`, `scripts/macos/verify-macos-artifacts.py`, and `.github/workflows/ci.yml` cross-platform verification gates.
- Built and verified all 21 release binaries (`Phone x4`, `TV x4`, `Wear OS x1`, `macOS arm64/x64 .dmg/.pkg/.zip x6`, `Windows x64 .exe/.msi/.zip x3`, `Linux x86_64 .AppImage/.deb/.rpm x3`) + `SHA256SUMS.txt`.

### Documentation
- Overhauled [`README.md`](README.md) and [`CONTRIBUTING.md`](CONTRIBUTING.md), and added [`CHANGELOG.md`](CHANGELOG.md), [`docs/COLLABORATIVE_PLAYLISTS.md`](docs/COLLABORATIVE_PLAYLISTS.md), [`docs/SIGNING.md`](docs/SIGNING.md), [`docs/MACOS_PACKAGING.md`](docs/MACOS_PACKAGING.md), and [`docs/RELEASE_PROCESS.md`](docs/RELEASE_PROCESS.md).

---

## [1.9.2] — 2026-11-15 (`versionCode = 40`)
- Merged upstream `v1.9.1` (`acf219a7`) and integrated 58 community pull requests across Android, Desktop, TV, and Wear OS.
- Restored and hardened Windows, macOS, and Linux desktop installers and migrated OTA update endpoints to `Inventor365/Bitchord-OTA` and `Inventor365/BitChord-PlusPC`.
