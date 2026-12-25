# Sonara `v2.3.0.1` (`versionCode = 64`)

**A hotfix: the music no longer stops by itself on some Android 17 phones.**

## What's fixed in 2.3.0.1

- **Sonara closing in the middle of your music on Android 17.** Android 17 brought new audio decoders that run inside the app. On some phones they crash, and they took Sonara down with them, often around a song change. Sonara now uses the decoders that run outside the app, so a fault there no longer closes it.
- **Your decoder settings are safe.** If you had changed the order in **Settings › Audio decoders**, *In-process* moves to the bottom once. You can drag it back up.

## Better at explaining itself

- **Copy log** now remembers what happened before Sonara closed, includes Android's own crash report, and says why the music paused. If songs still stop for you, reopen Sonara, tap **⋯ › Copy log** in the player within 15 minutes and paste it into an [issue](https://github.com/Inventor365/Sonara/issues).

The decoder fix is for Android. The Windows, macOS and Linux apps are updated to the same version.

## A note from Yuki

> Hi, it's Yuki. Pranav had the text box for one release and spent it on reindeer knees. I have taken it back.
>
> Sit down. I need to tell you about furakumar. The myth. The legend. The audiophile. This man's earphones are plugged in for more hours a day than the sun is up. The sun has asked him to slow down. He was not born, he was plugged in.
>
> So when his music stopped, it was not a bug report. It was a medical emergency. We built him a special Sonara whose only job was to die more informatively. He installed it, on purpose, and listened to music AT it until it confessed.
>
> furakumar, we can't pay you. We considered a statue, but we couldn't work out how to carve the cable. Please accept this update, and drink some water.

The whole note is in Encore, after you update.

Everything from [2.3.0](https://github.com/Inventor365/Sonara/releases/tag/v2.3.0) is here too: Christmas, Encore, every look redone, Zen Mode, Speed dial and 8D audio.

Installs over 2.3.0 and every earlier Sonara or BitChord PlusPC build in place: same app, same signature, same data.

---

# Sonara `v2.3.0` (`versionCode = 63`)

**Christmas is here, every look got dressed up, and Pranav got the text box back.**

![Sonara 2.3.0: Home in Christmas, Vice, Doom, Winter and Space, and Encore](https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.3.0/strip.jpg)

## Christmas

A cabin under fairy lights, snow falling in three depths, and a sleigh that crosses your Home screen every twenty seconds or so. It has its own app icon and its own greetings at every Humour level. Pick it in **Settings › Appearance › Theme**.

## Encore

The Update successful screen has a name and a show. When an update has installed, Sonara takes a bow: lights, confetti in your look's colours, the version you're on, what's new, and a note from whoever got to the text box first. On Android a quiet notification tells you it's ready. It's in **Settings › Miscellaneous › Encore** whenever you want one more.

## Every look, redone

- **Vice**: an Ocean Drive evening with traffic, a speedboat and pelicans, and a softer app icon.
- **Doom**: a burning city under ravens, mist and much more lightning.
- **Winter**: snow with depth, and the aurora higher in the sky.
- **Space**: a Milky Way, a comet and a passing satellite, and no empty gap on Home.
- **Top Picks** takes the look's colours too, and **Windows, macOS and Linux have every look**, live scenes included.

## Also new

- **Zen Mode** keeps Home to your own rows. Hide new releases, or choose the languages your music is in.
- **Speed dial**, the songs you play most at the top of Home, and **8D audio**, best with headphones.
- **Library**: search, a list view, and your own covers for playlists.
- **Lyrics** from a `.lrc` file next to a local track, and romanized lyrics in the car.
- **On TV**: crossfade up to 12 seconds, covers for M4A files, and channel keys that skip.
- **Reset only the settings**, and keep your sign-ins, downloads and playlists.

## Fixed

- **Songs that stopped at random.** Turning off the Discord status could cut Sonara's connection until you restarted it. That's one cause found and fixed. If it still happens, open the player, tap **⋯ › Copy log** and paste it into an [issue](https://github.com/Inventor365/Sonara/issues).
- When YouTube refuses a song, Sonara tries more ways to get it, including over IPv4.
- Playback progress is saved again after your queue is restored, downloaded songs show their covers offline, and what you hid from Home stays out of AutoPlay.

## A note from Pranav

> Hi, it's Pranav. My ban on writing these has been lifted. I appealed, the judge was also me, and I was very moved by my own testimony.
>
> There is a Christmas look. Santa flies over your Home screen every twenty seconds like he's stuck in a holding pattern. To draw the reindeer I had to learn which way a reindeer's knees bend. I know now. I can't un-know it. My search history is 40% knees and the ads have started asking if I'm okay.
>
> No reindeer were harmed in the making of this update. One was refactored.
>
> Now play something loud. It's an encore. Somebody has to scream, and the neighbours have already started.

The rest of it is in Encore, after you update.

Installs over 2.2.2.1 and every earlier Sonara or BitChord PlusPC build in place: same app, same signature, same data.

---

# Sonara `v2.2.2.1` (`versionCode = 62`)

**A hotfix: songs that sat loading forever play again.**

<p align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/app/2.2.2.1/update-successful-desktop.jpg" alt="Update successful in Sonara 2.2.2.1, build 62, with a note from Yuki" width="380"></p>

## What's fixed in 2.2.2.1

- **Songs that never started on some phones play again.** For some listeners every song sat on the loading spinner, or stopped about a minute in. The part of Sonara that gets songs from YouTube was out of date and YouTube had stopped answering it for most tracks. It's up to date now, and songs start in under a second.
- **No more endless spinner when YouTube refuses a song.** Sonara now checks every stream before playing it, tries a fresh one when it's refused, and moves on with a message if it still can't play, instead of spinning.
- **The desktop apps get the same fix**: Windows, macOS and Linux. The Windows app installs it by itself.

If a song still spins for more than ten seconds, open the player, tap **⋯ › Copy log** and paste it into an [issue](https://github.com/Inventor365/Sonara/issues).

## A note from Yuki

> Hi, it's Yuki. Pranav has been banned from writing these until the eleventh coffee wears off, so you get me.
>
> Some of you pressed play and got a loading spinner doing a slow, smug little dance. It wasn't buffering. It was judging you. We have since had a very long talk with it, and it has agreed to see other people.
>
> This is a hotfix, which is developer for "fixed at 2am in pyjamas". Go play something loud.

The whole note is on the Update successful screen after you update.

Everything from [2.2.2](https://github.com/Inventor365/Sonara/releases/tag/v2.2.2) is here too: music that keeps playing when YouTube refuses your sign-in, Update successful, Humour, tabs that glide, Resync lyrics, Artist radio, Mono, Swedish and Persian.

Installs over 2.2.2 and every earlier Sonara or BitChord PlusPC build in place: same app, same signature, same data.

---

# Sonara `v2.2.2` (`versionCode = 61`)

**Music keeps playing when YouTube refuses your sign-in, a Windows app that updates itself, and a note from Pranav.**

![Sonara 2.2.2: Update successful, the Humour setting, Resync lyrics, Artist radio and Mono](https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.2/strip.jpg)

## What's fixed in 2.2.2

- **"YouTube Music rejected the request. Try signing in again."** no longer locks you out. When YouTube refuses your session, Sonara retries without the session ids it can't match; if it still says no, Sonara carries on signed out, so Home, Search and playback keep working, and asks you once to sign in again.
- **Mac downloads are signed all the way in**, every library included, and each release is installed, opened and checked on an Apple silicon and an Intel Mac before it goes out. Both builds are here again: pick `arm64` for M1 and later.

## What's new in 2.2.2

- **Update successful.** After an update Sonara shows what you now have, the build number, a note from Pranav and what changed. **Settings › Miscellaneous › Show changelog** brings it back.
- **Humour**, in Settings › Miscellaneous: Home's greeting on five levels, from Polite to Dark.
- **The Windows app updates itself**: it downloads in the background, checks the file and installs when you quit.
- **Tabs glide** the way Apple Music's do. **Mono** wears the monochrome icon.
- **Resync** in the lyrics, **Artist radio**, **M3U8 export**, **audio decoder priority**, **Dolby Atmos** detection, ListenBrainz **Jams** and **Swedish and Persian** in full.

Installs over 2.2.1 and every earlier Sonara or BitChord PlusPC build in place: same app, same signature, same data.

---

# Sonara `v2.2.1` (`versionCode = 60`)

**Songs start at once again when you're signed in.**

## What's fixed in 2.2.1

- **No more 30 to 90 seconds of loading before every song.** Signed in at High or Lossless quality (the default), Sonara asked YouTube for Premium audio before each track, and for an account without Premium that ask found nothing and took most of a minute. Sonara now works it out in the background while the song is already playing, and only asks first on an account that really has Premium. Songs and skips start in about two seconds again.

Everything new in 2.2.0 is below: eight player styles, the new Library, Settings in categories and Sonara in the car.

Installs over 2.2.0 and every earlier Sonara or BitChord PlusPC build in place: same app, same signature, same data.

---

# Sonara `v2.2.0` (`versionCode = 59`)

**Eight player styles, a Library that sorts what you imported, and Sonara's own app in the car.**

![Sonara 2.2.0: the Flow, Turntable, Poster and Click wheel player styles, and Library's Imported tab](https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/strip.jpg)

## What's new in 2.2.0

- **Eight player styles.** Classic, Flow, Turntable, Poster, Timeline, Lyrics stage, Big clock and Click wheel. Switch from the player's **⋯ → Player style**, or in Settings → Appearance.
- **A Library that sorts itself.** All, On device, Imported and Together, with a count of what came over from Spotify, Apple Music, Amazon Music and YouTube Music.
- **Settings in categories,** with a few picks for you at the top, on the phone and the desktop.
- **Sonara in the car.** Android Auto gets a Home with a greeting for the time of day, and lyrics that follow the song line by line.
- **A new search page, Explore tiles, lyrics that glow** the way you like, a Flow lyrics screen and a tour of the player's gestures when you first open Sonara.

## What's fixed

- **Add account lets you choose the account.** It used to press *Use this profile* on its own and add the same account again. Now you pick, and Sonara won't save an account that's already there.
- **Status-bar islands and lock-screen players** on vivo, iQOO and other phones show Sonara, with vivo's music card in full.
- **Desktop lyrics** find the right match without turning lyrics off and on.

### The eight player styles

<table>
  <tr>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/player-classic.jpg" alt="Classic" width="100%" /><br/><sub>Classic</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/player-flow.jpg" alt="Flow" width="100%" /><br/><sub>Flow</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/player-turntable.jpg" alt="Turntable" width="100%" /><br/><sub>Turntable</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/player-poster.jpg" alt="Poster" width="100%" /><br/><sub>Poster</sub></td>
  </tr>
</table>

<table>
  <tr>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/player-timeline.jpg" alt="Timeline" width="100%" /><br/><sub>Timeline</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/player-lyrics-stage.jpg" alt="Lyrics stage" width="100%" /><br/><sub>Lyrics stage</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/player-big-clock.jpg" alt="Big clock" width="100%" /><br/><sub>Big clock</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/player-click-wheel.jpg" alt="Click wheel" width="100%" /><br/><sub>Click wheel</sub></td>
  </tr>
</table>

### Switching from the player, and the new Library

<table>
  <tr>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/player-menu.jpg" alt="⋯ menu: Player style" width="100%" /><br/><sub>⋯ menu: Player style</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/player-style-picker.jpg" alt="Player style list" width="100%" /><br/><sub>Player style list</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/library-tabs.jpg" alt="Library tabs" width="100%" /><br/><sub>Library tabs</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/library-imported.jpg" alt="Imported tally" width="100%" /><br/><sub>Imported tally</sub></td>
  </tr>
</table>

### On the desktop

<table>
  <tr>
    <td width="40%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/desktop-library-imported.jpg" alt="Library: Imported" width="100%" /><br/><sub>Library: Imported</sub></td>
    <td width="40%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/desktop-library-all.jpg" alt="Library: All" width="100%" /><br/><sub>Library: All</sub></td>
    <td width="20%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.2.0/desktop-settings-sidebar.jpg" alt="Settings in categories" width="100%" /><br/><sub>Settings in categories</sub></td>
  </tr>
</table>

See every style and screen at **[sonara.yukiverse.in](https://sonara.yukiverse.in/)**.

Installs over 2.1.9 and every earlier Sonara or BitChord PlusPC build in place: same app, same signature, same data.

---

# Sonara `v2.1.9` (`versionCode = 58`)

**Adding a second Google account picks the right one, Android Auto is rebuilt, and your Pass comes back after a reinstall.**

![Sonara 2.1.9: Library with the Sonara Pass, Home in Winter, the player and word-synced lyrics](https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.9/strip.jpg)

## What's new in 2.1.9

- **Add account picks the account you chose.** With two Google accounts on the phone, *Add account* signed in as the first one every time. Sonara now checks with Google which account the page is signed in as, switches to the one you picked, or asks Google to add it. It never takes another account's session.
- **Android Auto, rebuilt.** Icon tabs (Quick picks, Recents, Lyrics, Library), cover grids, Shuffle on any list, Explore's moods and genres, and Listen Together from the car with the invite QR on screen. The queue stays where you scroll it, and the "For you" card on the dashboard works after a restart. Thanks to @ciaranwhiteside.
- **Your Sonara Pass comes back after a reinstall,** along with your listening stats, Replay, settings, history and the last song, from the phone's Google backup.
- **Backups carry your Sonara playlists** too (Settings → Backup and Restore → Export data).
- **Google Drive backup** is now registered with Google and opens Google's own account sheet. It's open to everyone once Google finishes reviewing Sonara.

<table>
  <tr>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/site/library.jpg" alt="Library with the Sonara Pass" width="100%" /><br/><sub>Your Pass, kept</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/site/home-winter.jpg" alt="Home in the Winter theme" width="100%" /><br/><sub>Home in Winter</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/site/player.jpg" alt="The player" width="100%" /><br/><sub>Now Playing</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/site/lyrics.jpg" alt="Word-synced lyrics" width="100%" /><br/><sub>Word-synced lyrics</sub></td>
  </tr>
</table>

See every screen in every theme at **[inventor365.github.io/Sonara](https://inventor365.github.io/Sonara/)**.

Installs over 2.1.8 and every earlier Sonara or BitChord PlusPC build in place: same app, same signature, same data.

---

## Sonara `v2.1.8` (`versionCode = 57`)

**Google sign-in works again, Replay says Sonara, and the desktop player shows the song you're hearing.**

![Sonara 2.1.8: Play all on Home, Replay in Sonara, and proxy settings](https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.8/strip.jpg)

## What's fixed in 2.1.8

- **Signing in, adding an account and switching accounts work again.** In 2.1.7, tapping *Use this profile* did nothing for most accounts, so nobody could sign in, add a second account or switch. Update and sign in as usual: your saved accounts, library, stats and settings are all still there.
- **Replay says Sonara.** The year story and the images and videos you save from it no longer say BitChord.
- **Desktop:** the player no longer shows one song's banner while another one plays, and lyrics no longer go missing for a song after a hiccup in the connection.

## What's new

- **Play all** on Home's song shelves, and tapping a song there now plays the rest of the shelf after it.
- **Custom lyrics:** add your own, import an `.lrc` file, or fix a provider's lyrics, per song, from the lyrics source sheet.
- **Proxy:** send Sonara through an HTTP or SOCKS5 proxy (*Settings → Network → Proxy*), with per-source overrides for addons and modules.
- **Resonance scrobbling** to your own server, beside Last.fm and ListenBrainz.
- **Hide the player's drag handle** for a cleaner full-screen player.
- **Android Auto:** the queue stays where you scrolled it while music plays.
- **Wear OS:** play and pause show the right way round.
- Under the hood, everything merged into BitChord since 2.1.7: downloads that resume after the app is closed, scrobbles that wait until the service takes them, updates checked against their published checksum, safer addons and modules, and many playback and audio fixes. Musixmatch and PaxSenix are no longer lyrics sources, as in BitChord.
- On the web player: a sleep timer and a 7-band equalizer.

<table>
  <tr>
    <td width="33%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.8/play-all.jpg" alt="Play all on Home's Recents shelf" width="100%" /><br/><sub>Play all</sub></td>
    <td width="33%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.8/replay-sonara.jpg" alt="The Replay year story, now in Sonara" width="100%" /><br/><sub>Replay, in Sonara</sub></td>
    <td width="33%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.8/proxy.jpg" alt="Proxy settings" width="100%" /><br/><sub>Proxy</sub></td>
  </tr>
</table>

Thanks to everyone contributing to [kushagrasinghx/BitChord](https://github.com/kushagrasinghx/BitChord); each change keeps its author in Sonara's history.

Installs over 2.1.7 and every earlier Sonara or BitChord PlusPC build in place: same app, same signature, same data.

---

## Sonara `v2.1.7` (`versionCode = 56`)

**Karaoke, DLNA speakers, a better Google sign-in, and 50 improvements from the BitChord community.**

![Sonara 2.1.7: Karaoke and sing-along lyrics, Hide from Home, Export as CSV, automatic cache cleanup](https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.7/strip.jpg)

## What's new in 2.1.7

### Playback
- **Karaoke.** The microphone beside the output button turns down the vocals in the stereo mix and opens the synced lyrics for singing along, with a slider from fully reduced to the original.
- **DLNA / UPnP speakers** on your Wi-Fi show up in the output drawer next to Cast.
- **The next song is ready before you get to it:** it's preloaded into the cache while the current one plays, and a song that upgraded to lossless mid-play keeps that copy for next time.
- **Audio focus:** pause for other apps' sounds, or keep playing and pause only for calls.
- **Remember shuffle**, and **Play** on a playlist now replaces what was queued instead of playing your old queue after the first song. Shuffle mixes in a long playlist's later pages too.
- **Volume keys** move the player's own slider, without Android's volume pop-up (a switch under Playback).

### Lyrics
- **Synced lyrics on Wear OS**, and a **synced-lyrics home-screen widget**.
- The lyrics provider and timing you pick are **remembered per song**.
- Lyric videos export at 60 fps; translation into Arabic works again.

### Home, Library and storage
- **Hide from Home:** long-press an artist, album, playlist or song to keep it off Home; Settings → Content preferences → Hidden from Home brings it back. **Hide Trending** removes the trending shelves altogether.
- **Export as CSV** from any playlist or album menu, and an **A–Z fast scroller** on playlists sorted by title.
- **Data usage:** how much streaming and downloads used today, this week and this month, on Wi-Fi and mobile data.
- **Automatic cache cleanup** on a schedule or past a size you choose; downloads are never touched.
- Listening history kept on the device when YouTube's history is off, and listening stats are no longer cut off after three years.

### Sign-in
- **Adding another Google account works.** Signing out never fully cleared Google's login before, so a second sign-in landed back on the first account. Accounts you've added before now go straight through, Sonara opens YouTube Music as the account you picked, and an account with brand channels lets you pick the profile in Sonara's own sheet.
- **Native Google sign-in** (Settings → Miscellaneous): Google's own account sheet, one tap, no password. It needs Sonara's Google sign-in to be registered first; until then Sonara uses the web sign-in.
- **Last.fm** now connects through Last.fm's own page in your browser; its password logins had stopped working.

### Fixes
- The player's star shows liked songs as liked again (YouTube changed how it reports it).
- Music videos with square thumbnails are shown as videos.
- WebDAV passwords are never sent to addons; the TV sign-in server, stream URLs and the party connection are hardened.
- Smoother AutoMix artwork, including over Bluetooth; animated covers no longer go black behind sheets; a playlist's song count no longer doubles; the first tap after scrolling a menu works; the "Playing from" caption stays readable over light covers.

Every new setting and message is translated into all 18 of Sonara's languages. The web player gains keyboard shortcuts, a floating mini-player, a sleep timer and more.

<table>
  <tr>
    <td width="20%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.7/karaoke.jpg" alt="The Karaoke drawer" width="100%" /><br/><sub>Karaoke</sub></td>
    <td width="20%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.7/sing-along.jpg" alt="Sing-along lyrics with Karaoke on" width="100%" /><br/><sub>Sing along</sub></td>
    <td width="20%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.7/home-menu.jpg" alt="Hide from Home and Export as CSV in a playlist menu" width="100%" /><br/><sub>Hide from Home · Export as CSV</sub></td>
    <td width="20%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.7/hidden-from-home.jpg" alt="The list of items hidden from Home" width="100%" /><br/><sub>Hidden from Home</sub></td>
    <td width="20%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.7/cache-settings.jpg" alt="Automatic cache cleanup settings" width="100%" /><br/><sub>Automatic cache cleanup</sub></td>
  </tr>
</table>

Thanks to everyone who opened these pull requests on [kushagrasinghx/BitChord](https://github.com/kushagrasinghx/BitChord/pulls); each change keeps its author in Sonara's history.

Installs over 2.1.6 and every earlier Sonara or BitChord PlusPC build in place: same app, same signature, same data.

---

## Sonara `v2.1.6` (`versionCode = 55`)

**Rename your Sonara Pass, start over from Settings, see every theme at once, and a quicker Google sign-in.**

![Sonara 2.1.6: every theme in view, renaming the Pass, and Reset Sonara](https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.6/strip.jpg)

## What's new in 2.1.6

- **Rename your Pass.** A pencil on the Sonara Pass in Library changes the name on it, and the Library title follows at once. It's the same name friends see in Listen Together. A name restored from your phone's backup after a reinstall can now be changed in two taps.
- **Reset Sonara.** *Settings → Miscellaneous → Reset Sonara* has two choices:
  - *Show the welcome screen again*: your library, stats, settings and sign-ins stay.
  - *Erase everything and start fresh*: clears everything Sonara keeps on the phone (settings, listening stats, downloads and sign-ins), then reopens the app on the welcome screen, as on a new install.
- **Every theme in view.** *Settings → Appearance → Theme* is now a grid that fits the screen: three across a phone, all five in a row on a tablet. Space is no longer hidden past the edge.
- **A quicker Google sign-in.**
  - **No "Use this profile" tap.** After Google, an account with a single YouTube channel is signed in straight away. An account with brand channels still picks one.
  - **Next is pressed for you.** With the account you picked from your phone, Sonara presses Google's *Next* on the pre-filled email. It does the same on a password your password manager filled in, but never on one you are typing.
  - **Google's own check stays.** You'll still see "Verify it's you" on another of your devices; Google asks for it when a sign-in comes from a browser it hasn't seen, and no app outside Google can skip it.
- **Under the hood:** the sign-in screen and the update sheet are their own components, keeping the app's main screen under Android's method size limit.

<table>
  <tr>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.6/themes.jpg" alt="Every theme in view in Settings, Appearance" width="100%" /><br/><sub>Every theme in view</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.6/pass-rename.jpg" alt="Renaming the Sonara Pass" width="100%" /><br/><sub>Rename your Pass</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.6/pass-renamed.jpg" alt="The renamed Pass and Library title" width="100%" /><br/><sub>The name follows at once</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.6/reset.jpg" alt="Reset Sonara with its two choices" width="100%" /><br/><sub>Reset Sonara</sub></td>
  </tr>
</table>

Installs over 2.1.5 and every earlier Sonara or BitChord PlusPC build in place: same app, same signature, same data.

---

## Sonara `v2.1.5` (`versionCode = 54`)

**Everything new in BitChord, merged in: AutoMix artwork transitions, a new queue, a Radio tab and much more. Plus 17 community fixes and features, a plain player again in Space, and your listening back after a reinstall.**

![Sonara 2.1.5: the player with and without the black hole, the new queue, Library's new links, and the new switch](https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.5/strip.jpg)

## What's new in 2.1.5

### Your listening comes back after a reinstall
- Uninstall, reinstall, and your **listening time, plays, top artists, Replay, settings, Sonara Pass name and last song** come back by themselves from the phone's own Google backup (Android Settings → Google → Backup has to be on).
- The backup no longer carries 11 MB of player cache. Downloads and the AutoMix models are left out too, so they can never push it past Android's 25 MB limit; past that limit Android skips an app's backup entirely.
- Your Google sign-in is not part of the backup, as before. Sign in again after reinstalling; your YouTube Music history and playlists come back with your account.

### Space: the player is the normal one again
- The black hole behind the player is now a switch, **off by default**. Under Space the player looks the same as in every other theme: full artwork over the cover's own colours.
- To get it back: *Settings → Appearance → Space effects → Black hole behind the player*. The audio-reactive disk is only offered while it's on.

### From BitChord (272 changes merged)
- **AutoMix artwork transitions.** Covers and Spotify Canvas clips dissolve into the next song with an organic reveal, in the full player and the mini players. The seek bar glows through the mix, and the *Mixing* badge has a light sweep. Each part has its own switch under AutoMix.
- **A new queue.**
  - Swipe a song to remove it or to play it next.
  - *Select* for bulk actions, *Save as playlist*, and *Undo* after any removal.
  - It opens at what's coming up, not at history.
- **Radio**, its own tab.
- **Player:**
  - Apple Music-style play/pause and skip animations.
  - Song details slide in when the song changes.
  - Lyrics can be shared as an animated video synced to the song.
  - A setting to show the total duration instead of the time remaining.
  - Song credits in *Song info*.
  - High-res covers for video tracks.
- **Lyrics:** YouTube Music's own timed lyrics, and a *Hide lyrics* switch for the preview.
- **Search** can be limited to your library, and song results can be swiped into the queue while you type.
- **Playlists:**
  - *Add to playlist* has a search.
  - Albums can be added to playlists.
  - Liked songs can be kept downloaded.
- **Also:**
  - A sleep timer that fades out over its last 30 seconds.
  - A Quick Settings tile that plays or pauses.
  - Tapping the current tab scrolls to the top.
  - YouTube Premium audio for Premium accounts.
  - AC-4 decoding.
  - Listening on remote speakers counts in your stats.
  - Fixed Android Auto and notification buttons.
  - A smaller APK.

### Community pull requests (17)
- **Library** links to *Liked songs* and *Import Spotify* (#1761).
- **New settings:**
  - *Keep screen on* while the player is open (#1684).
  - *Hide the status bar everywhere* (#1760).
  - *Disable gradient on albums and playlists* (#1744).
  - *Auto decrease DAC volume* for USB DACs (#1776).
- **Fixes:**
  - "Recently added" puts a playlist's newest songs on top (#1864).
  - Long titles scroll in the mini players and the queue header (#1815).
  - Search keeps album and playlist results above the keyboard (#1604), and the keyboard hides when you scroll (#1602).
  - Wi-Fi is detected correctly for download restrictions (#1628).
  - Sign-in works with a blank channel name (#1823).
  - Discord links for local songs (#1824).
  - Replay keeps artists with "&" or commas in their names whole (#1826).
  - Titles written fully in brackets are now matched (#1855).
  - Web crossfade fixes (#1847).
  - The total-duration setting moved to Miscellaneous (#1813).
- **In-app updates** download the APK built for your phone's CPU, about half the size of the universal one (#1473).

### Changed
- **Search uses your signed-in account**, as BitChord does. Your searches show up in your YouTube history and results follow your taste.
- The Diwali screen is gone; BitChord removed its festive screens.

<table>
  <tr>
    <td width="20%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.5/player-plain.jpg" alt="The player under Space, without the black hole" width="100%" /><br/><sub>Player · Space (default)</sub></td>
    <td width="20%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.5/player-black-hole.jpg" alt="The player with the black hole switched on" width="100%" /><br/><sub>Black hole on</sub></td>
    <td width="20%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.5/queue.jpg" alt="The new queue" width="100%" /><br/><sub>The new queue</sub></td>
    <td width="20%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.5/library-links.jpg" alt="Liked songs and Import Spotify in Library" width="100%" /><br/><sub>Library links</sub></td>
    <td width="20%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.5/settings-player-hole.jpg" alt="The black hole switch in Settings" width="100%" /><br/><sub>The new switch</sub></td>
  </tr>
</table>

Installs over 2.1.4 and every earlier Sonara or BitChord PlusPC build in place: same app, same signature, same data.

---

## Sonara `v2.1.4` (`versionCode = 53`)

**Two new looks: Winter, with a live aurora over the glaciers, and Space, with a ray-traced black hole. Listen Together stays in time, desktop lyrics follow the song, and big playlist imports go all the way.**

![Sonara 2.1.4: the Winter and Space themes, with their app icons](https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.4/themes-strip.jpg)

## What's new in 2.1.4

- **Winter.** An arctic scene behind every page. At night a live aurora moves over backlit glaciers, with stars, snowfall and two penguins far out on the ice; by day a small sun crosses the sky with the time of day. Its own type (Quicksand), frosted glass, and a night icon and a day icon.
- **Space.** A black hole in the void, ray traced through curved spacetime like a still from a space film. Its lensed disk turns faster inside than out, matter falls in and the odd star is torn apart, stars bend around it, and shooting stars cross the sky. Library has a spiral galaxy rising over a planet, Explore a nebula, Search the Hubble Ultra Deep Field, and in the player the cover floats in front of its own black hole. The skies are real ESO, Hubble and Webb images, credited in the app.
- **Every effect is a switch.** Settings → Appearance shows Winter's and Space's effects while that theme is on, each taking effect live, plus a shooting-star frequency and a moving-stars count for Space. Low Power Mode, Data Saver, battery saver and "remove animations" hold everything still.
- **The app icon changes the moment you pick a theme**, now for every theme, and the app stays open.
- **Listen Together stays in sync.** Devices that started a song before it had buffered used to play about a second behind; small gaps are now closed by playing a touch faster or slower, larger ones by an aimed seek. Listen Together is also in Library now.
- **Desktop lyrics follow the song** that is actually playing, and stay in time with it.
- **Big playlist imports finish.** Spotify and Apple Music playlists of any length are read in full, songs are added in batches YouTube accepts, and a summary lists anything that couldn't be matched, with *Retry unmatched*.
- **Sign in with an account on your phone** opens Google's sign-in already filled in, instead of a refused one-time link.
- **Android Auto** gets Albums and Artists folders, and the car always shows the real title and artist, never a lyric line.
- **Also:** a one-liner under the Home greeting that changes every visit, lyrics on the lock screen (Settings → Lyrics, off by default), and long screenshots no longer repeat the top of Home.

<table>
  <tr>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/app/explore-space.jpg" alt="Explore in Space" width="100%" /><br/><sub>Explore · Space</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/app/search-space.jpg" alt="Search in Space" width="100%" /><br/><sub>Search · Space</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/app/library-winter.jpg" alt="Library in Winter" width="100%" /><br/><sub>Library · Winter</sub></td>
    <td width="25%" align="center"><img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/app/settings-space.jpg" alt="Space effects settings" width="100%" /><br/><sub>Space effects</sub></td>
  </tr>
</table>

Installs over 2.1.3 and every earlier Sonara or BitChord PlusPC build in place: same app, same signature, same data.

---

## Sonara `v2.1.3` (`versionCode = 52`)

**Two new looks, Vice and Doom; Data Saver and Low Power Mode; smoother motion; sign in with the accounts already on your phone.**

![Sonara 2.1.3: the Vice and Doom themes](https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/2.1.3/themes-strip.jpg)

## What's new in 2.1.3

- **Themes.** Settings → Appearance → *Theme* now offers **Vice** — neon dusk, a synthwave sun over palms, hot pink and sunset orange — and **Doom** — cold steel, chamfered plates and an emerald glow — beside the original **Sonara**. Each theme restyles every screen, the player's progress bar and lyric glow, the Sonara Pass and the welcome screen, and brings its own home-screen icon (changed when you leave the app; turn *Match app icon* off to keep yours). You can also pick a theme from the first screen of a fresh install.
- **Data Saver.** Off, On or *On mobile data* (it also follows Android's own Data Saver). It caps audio quality, turns music video into a still banner, loads smaller artwork, preloads only the next song and holds updates and background sync for Wi-Fi.
- **Low Power Mode.** Manual or automatic — at a battery level you choose or with the system battery saver — and off again when you plug in. It caps the screen at 60 Hz, reduces animation and blur, stills animated covers and the idle Home page, and pauses background work. Playback itself is never limited.
- **A modes button in the top bar** shows which of Data Saver, Low Power and High Performance is on and switches them in one tap.
- **Smoother motion.** A *Refresh rate* setting (Adaptive, or a fixed rate your screen supports); Adaptive rests at 60 Hz and goes to the top rate the moment you touch or something moves. Page and tab changes have new transitions. High Performance now boosts on motion instead of holding the top rate, which was the cause of judder.
- **Video off.** The video quality menu has a *Video off (static banner)* choice that releases the video entirely while the audio keeps playing.
- **Sign in with an account already on your phone.** *Sign in with Google* opens Android's account chooser; the web sign-in is still there behind it.
- **Import from Amazon Music** by pasting a playlist's track list or a CSV export.
- **Tab labels** under the bottom bar's icons, on by default.
- **Fixed:** the full player could show a different song from the one actually playing after a track switched to its audio or video version mid-way.

---

## Sonara `v2.1.2`

**Import from Apple Music, a calmer player, clearer tiles.**

## What's new in 2.1.2

- **Import Apple Music playlists.** A new *Import Apple Music* tile beside *Import Spotify* in Library. Paste a public playlist link (`music.apple.com/…/playlist/…`, editorial or shared from your library); its songs are matched on YouTube Music and saved as a new playlist, with any that couldn't be found listed. Either link works in either dialog, on Android and desktop.
- **The player's type, back in one family.** *Playing from …* and the elapsed and remaining times are set in the player's own face again rather than in monospace; the times use tabular figures, so they still hold their place as they tick.
- **Explore and Search tiles** hold their cover art further back, so words printed on a cover never compete with the tile's own title.
- **Category pages** carry the same *EXPLORE · N PLAYLISTS* label as Explore.
- The development build is named *Sonara Dev* everywhere, including the permission prompts.

---

## Sonara `v2.1.1`

**Explore and the player join the redesign; collaborative playlists find every playlist, ride out YouTube's hiccups, and stay compatible with BitChord PlusPC.**

<p align="center">
  <img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/explore.png" alt="Explore" width="30%" />
  <img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/search.png" alt="Search" width="30%" />
  <img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/player-controls.png" alt="Player controls" width="30%" />
</p>

## What's new in 2.1.1

- **Explore, redrawn.** A ticket-print header with the number of moods and genres, a wide *Featured* card, and YouTube's own groupings (*Moods & moments*, *Genres*) as titled sections. Every tile is now the category's colour as a gradient with its cover fading into it, a numbered index and the title at the foot — the same tiles appear on Search's empty page and on TV.
- **The player, in Sonara's hand.** Play and pause sit in a solid white disc that gives under the finger (the loading spinner turns inside it, so the controls never jump); elapsed and remaining time are fixed-width so the digits stop jostling; *Playing from …* is set in ticket print.
- **Collaborative playlists**
  - **Every playlist is found.** Discovery looked at only your first 30 library playlists (24 on the web), so one joined on another device or in an older BitChord build could stay hidden; it now checks up to 150, and remembers which playlists are plain so a refresh doesn't browse them all again.
  - **Riding out YouTube's hiccups.** A *429 Too Many Requests* or a momentary 5xx from YouTube Music is asked again after the pause the server names (or a doubling one), instead of silently dropping that playlist from your list — on Android, desktop and web.
  - **Right song counts.** Playlists over a hundred songs showed their first page's count until opened; the count now comes from the playlist's own header.
  - **Compatible with BitChord PlusPC.** Invite links stay the plain `music.youtube.com` links every version (and YouTube Music itself) opens, and the old `bitchord://` links still work. On Windows, 2.0.0 and 2.1.0 had moved the collaborative state to a new `Sonara` folder, so an upgraded install lost its tracked playlists and invite links; it reads the original `BitChord` folder again, and keeps anything already saved under `Sonara`. Desktop downloads go to your existing `Music/BitChord` folder when you have one.

---

## Sonara `v2.1.0`

**Sonara's own look — Android, Android Auto, Android TV, Wear OS, macOS (Apple Silicon & Intel), Windows, Linux & Web**

<p align="center">
  <img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/welcome.png" alt="Welcome to Sonara" width="23%" />
  <img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/pass.png" alt="Making your Sonara Pass" width="23%" />
  <img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/library-profile.png" alt="Library as your profile" width="23%" />
  <img src="https://raw.githubusercontent.com/Inventor365/Sonara/main/docs/screenshots/settings-tiles.png" alt="Settings tiles" width="23%" />
</p>

This is where Sonara stops looking like the player it grew out of. BitChord PlusPC became Sonara in `v2.0.0`; this release gives it a face of its own, and it installs over any BitChord PlusPC or Sonara build in place.

## What's new in 2.1.0

- **A design language of its own.** Ink and grey, the mark's red used sparingly, monospace "ticket print" for small labels, and floating cards with generous corners in place of iOS-style lists. Switches glow Sonara red; the tab bar shows icons only (labels can be turned back on in *Settings → Appearance*).
- **The Sonara Pass.** Your card: your name, a pass number, the month you joined, and a *soundprint* — a bar code of sound drawn from your pass number, so no two are alike.
- **A new welcome.** A title page with the mark drawn live; then *Make it yours*, where the Pass fills in as you type your name; then sign-in, with your finished Pass beside it.
- **Library is your profile.** Your Pass at the top, then your listening time in hours and minutes with plays, artists and your top artist — one tap from the full stats.
- **Settings** opens on a grid of tiles, each with its own colour and a large faint glyph; group headings are set in ticket print and cards have softer corners.
- **Tiles for actions.** *New playlist*, *Import Spotify*, *New collaborative* and *Join via invite* are drawn as tiles of their own rather than blank grey squares.
- **Home** greets you by the name on your Pass, and its sign-in card is made from the Pass's materials.

## From 2.0.0

- Home greets you by time of day; Search opens on a grid of moods and genres; Settings leads with your account.
- Collaborative playlists: any Google account can join; removing, leaving and deleting ask first.

---

## A new name

Sonara is the app that was BitChord PlusPC, a fork of [`kushagrasinghx/BitChord`](https://github.com/kushagrasinghx/BitChord). It now has its own name, mark and roadmap, and is developed by Pranav ([`@Inventor365`](https://github.com/Inventor365)). The player core, lyrics and streaming it is built on are the work of Kushagra Singh and the BitChord contributors, used under the GPL-3.0 with thanks.

**Updating from BitChord PlusPC keeps everything.** Same application id, same signing certificate: on Android, Windows and Linux this installs over `v1.10.x` in place, with your library, downloads, settings and sign-in intact. Existing `bitchord://` invite and party links keep working.

## What's new

- **A new mark and a livelier welcome**: the first screen draws the Sonara arcs in and lets them breathe.
- **Home** greets you by the time of day and by name, under the mark in its own red, with a soft glow at the head of the page. Shelf headings are larger, and *Show all* is a pill you can actually hit.
- **Search** opens on a question rather than a blank page — *What do you want to hear?* — with a grid of mood and genre categories to browse (tap one to open it in Explore). Result sections have clearer headings.
- **Settings** leads with your account card (picture, name, address) and gives every category a coloured icon tile, so a row is found by colour before it is read. The foot of the page is signed with the Sonara mark and credits the BitChord project it is built on.
- **Library**: the folder list is now a grid of tinted cards that ease in and give under the finger.
- **Motion you can feel**: shelf, top-pick and mood cards respond to touch throughout the app, on 60, 90 and 120 Hz displays alike (*Settings → Appearance* keeps the high-refresh switch).
- **Collaborative playlists**
  - The page glows in the playlist's own colour, the cover sits on a soft shadow, and rows slide into place as songs are added, removed or moved.
  - Any Google account can join: one that has never used YouTube is given its YouTube channel automatically.
  - Removing a song, leaving a playlist and deleting one ask first, with haptics and a confirmation.
  - Everything from 1.10.x: reliable invite joins, conversion that carries every song, title / description / cover editing, instant adds.
- **Discord**: the card shows the album when there is no audio-format line to show.

## macOS

The `.dmg`, `.pkg` and `.zip` are built on macOS and each is installed and launched on a Mac before release. The app is ad-hoc signed and **not notarized by Apple**, so macOS asks once:

1. Open the `.dmg` and drag **Sonara** to **Applications** (or run the `.pkg`).
2. Open Sonara once; macOS will refuse.
3. **System Settings → Privacy & Security → Open Anyway**. (Or in Terminal: `xattr -dr com.apple.quarantine /Applications/Sonara.app`.)

Sonara installs as its own app on macOS; an older `BitChord.app` can be moved to the Bin afterwards. Pick `arm64` for Apple Silicon and `x64` for Intel.

## Downloads

- **Android phone & Auto**: `Sonara-v2.0.0.apk` (universal) or the `arm64-v8a` / `armeabi-v7a` / `x86_64` build
- **Android TV / Fire TV**: `SonaraTV-v2.0.0.apk` or the per-ABI builds
- **Wear OS**: `SonaraWear-v2.0.0.apk` (also bundled in the phone app)
- **macOS**: `Sonara-2.0.0-macos-arm64.dmg` / `.pkg` / `.zip`, `Sonara-2.0.0-macos-x64.dmg` / `.pkg` / `.zip`
- **Windows**: `Sonara-2.0.0-windows-x64-setup.exe`, `.msi`, `-portable.zip`
- **Linux**: `Sonara-2.0.0-linux-x86_64.AppImage`, `-linux-amd64.deb`, `-linux-x86_64.rpm`

Signed with the permanent release certificate (`SHA-256: d6d9c697c070a5ca5f4e172a13b6263fe2f3a35fff5d110596509126320c3bb2`).

Full history: [`CHANGELOG.md`](https://github.com/Inventor365/Sonara/blob/main/CHANGELOG.md)
