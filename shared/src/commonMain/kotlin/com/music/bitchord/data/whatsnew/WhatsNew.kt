package com.music.bitchord.data.whatsnew

/**
 * What Encore shows after Sonara has been updated, on the phone and the desktop: a note from
 * [Release.author] (Yuki or Pranav, whoever is let near the text box), then the changelog. The
 * newest release goes first.
 *
 * Kept in English, like CHANGELOG.md, which these lines summarise. The screen's own labels
 * ("Update successful", "What's new", …) are translated.
 */
object WhatsNew {

    data class Section(val heading: String, val items: List<String>)

    data class Release(
        val version: String,
        val title: String,
        val note: String,
        val sections: List<Section>,
        /** Who signs the note: its label, initial and signature. */
        val author: String = "Pranav",
    )

    val releases: List<Release> = listOf(
        Release(
            version = "2.3.0.1",
            author = "Yuki",
            title = "Android 17 phones stop dropping the music, and furakumar gets a statue",
            note = """
                Hi, it's Yuki. Pranav had the text box for one release and spent it on reindeer knees. I have taken it back.

                Sit down. I need to tell you about furakumar. The myth. The legend. The audiophile. This man's earphones are plugged in for more hours a day than the sun is up. The sun has asked him to slow down. Doctors no longer look in his ears, they check the input. He was not born, he was plugged in. If he ever takes them out, a small voice says "Bluetooth disconnected" and a village loses power.

                So when his music stopped, it was not a bug report. It was a medical emergency.

                Here's what happened. Android 17 has a shiny new audio decoder that lives inside the app, rent-free. We gave it the good chair. On furakumar's phone it would play a few songs beautifully, then faint, and take the entire building down with it. No error. No goodbye. Just silence, and one man alone with his own thoughts for the first time since 2019.

                He sent us a log. We said "lovely, one more". He sent another. We built him a special Sonara whose only job was to die more informatively. He installed it, on purpose, and listened to music AT it until it confessed. Three crash reports, one culprit, zero complaints. Scientists have won prizes for less, and they got to sit down.

                The decoder now lives outside, in its own little house. If it faints there, Sonara steps over it and carries on.

                furakumar, we can't pay you. We considered a statue, but we couldn't work out how to carve the cable. Please accept this update, and drink some water.

                Everyone else: go play something loud. He already is. He never stopped. He can't hear us.
            """.trimIndent(),
            sections = listOf(
                Section(
                    "Fixed",
                    listOf(
                        "On some phones with Android 17, Sonara could close by itself in the middle of your music, often around a song change. Android's new in-app audio decoder was crashing and taking Sonara with it. Sonara now uses the decoder that runs outside the app.",
                        "If you changed the order in Settings › Audio decoders before, In-process moves to the bottom once. You can still drag it back up.",
                    ),
                ),
                Section(
                    "Copy log",
                    listOf(
                        "It remembers what happened before Sonara closed, and includes Android's own crash report, so \"it just stopped\" is something we can now look up.",
                        "It says why the music paused: you, another app, or headphones that went away.",
                    ),
                ),
            ),
        ),
        Release(
            version = "2.3.0",
            title = "Christmas is here, every look got dressed up, and Pranav got the text box back",
            note = """
                Hi, it's Pranav. My ban on writing these has been lifted. I appealed, the judge was also me, and I was very moved by my own testimony.

                Welcome to Encore. That's this screen's name now. The update finished, nobody screamed, so the band comes back out for one more: what's new, what's fixed, and one of us left alone with a text box. Tap the stage up there. It does it again. I have done it two hundred times. I am a grown adult with rent.

                So. There is a Christmas look. There are fairy lights, there is snow, and Santa flies over your Home screen every twenty seconds like he's stuck in a holding pattern. To draw the reindeer I had to learn which way a reindeer's knees bend. I know now. I can't un-know it. My search history is 40% knees and the ads have started asking if I'm okay.

                Vice got an actual Miami evening, with traffic and pelicans. The pelicans pay no rent either. Doom has lightning, ravens and things on fire, so it's basically my inbox. Space got a black hole, and that is where November went.

                Now, the bug. Some of you had songs stop at random, and we caught one culprit red-handed: turn off your Discord status and Sonara hung up on the entire internet. Not just Discord. Everyone. I have never related to software more. It has been told to use its words.

                There's also Zen Mode if Home talks too much, and 8D audio, which walks the music around your head like it's looking for its keys.

                No reindeer were harmed in the making of this update. One was refactored.

                Now play something loud. It's an encore. Somebody has to scream, and the neighbours have already started.
            """.trimIndent(),
            sections = listOf(
                Section(
                    "Christmas",
                    listOf(
                        "A new look, Christmas: a cabin under fairy lights, snow falling in three depths, and a sleigh with reindeer crossing the sky. It has its own app icon and its own greetings at every Humour level.",
                        "Pick it in Settings › Appearance › Theme.",
                    ),
                ),
                Section(
                    "Every look, redone",
                    listOf(
                        "Vice: an Ocean Drive evening with traffic, a speedboat and pelicans, and a softer app icon.",
                        "Doom: a burning city under ravens, mist and much more lightning.",
                        "Winter: snow with depth, and the aurora higher in the sky.",
                        "Space: a Milky Way, a comet and a passing satellite, with no empty gap on Home.",
                        "Top Picks wears the look too: mood, station and artist cards take its colours.",
                        "The Windows, macOS and Linux apps have every look now, each with its live scene.",
                    ),
                ),
                Section(
                    "New",
                    listOf(
                        "Encore: this screen, and a quiet notification when an update has installed. It's in Settings › Miscellaneous whenever you want one more.",
                        "Zen Mode keeps Home to your own rows. You can also hide new releases and choose the languages your music is in.",
                        "Speed dial, the songs you play most as a grid at the top of Home. Turn it on in Settings.",
                        "8D audio, which turns the sound slowly around you. Best with headphones.",
                        "Search and a list view on the Library's Show all pages.",
                        "Your own covers for saved, imported and downloaded playlists, kept on this device.",
                        "Reset only the settings, and keep your sign-ins, downloads and playlists.",
                        "Lyrics from a .lrc file next to a local track, and romanized lyrics in the car.",
                        "On TV: crossfade up to 12 seconds, covers for M4A files, and channel keys that skip.",
                    ),
                ),
                Section(
                    "Fixed",
                    listOf(
                        "Turning off the Discord status could cut Sonara's connection until you restarted it, so songs stopped at random. It can't any more.",
                        "When YouTube refuses a song, Sonara tries more ways to get it, including over IPv4.",
                        "Playback progress is saved again after your queue is restored.",
                        "Covers of downloaded songs show without a network.",
                        "What you hid from Home stays out of AutoPlay too.",
                        "Song lengths in search, download dates, Bluetooth codec names and leftover playlist pins are right again.",
                    ),
                ),
            ),
        ),
        Release(
            version = "2.2.2.1",
            author = "Yuki",
            title = "Songs that wouldn't start play again",
            note = """
                Hi, it's Yuki. Pranav has been banned from writing these until the eleventh coffee wears off, so you get me.

                Some of you pressed play and got a loading spinner doing a slow, smug little dance. It wasn't buffering. It was judging you. We have since had a very long talk with it, and it has agreed to see other people.

                Here's what actually happened. The part of Sonara that asks YouTube for your songs was three months old, which in YouTube years is a fossil. YouTube changed the locks, our key still had September written on it, and Sonara stood at the door knocking, politely, forever. New key. Door open. Music.

                Also: when YouTube slammed a door, Sonara used to hand the player the slammed door and say "good luck". It now checks the door first, tries another one, and if they're all shut it moves on instead of spinning until the heat death of the universe. Growth.

                Enormous thanks to the friend whose phone refused to play a single song and who sent screen recordings instead of a one-star review. You are the entire QA department. We cannot pay you. We could name a bug after you. We won't. But we could.

                This is a hotfix, which is developer for "fixed at 2am in pyjamas". Go play something loud. If it spins, it's dancing. If it dances for more than ten seconds, open the player, tap ⋯ › Copy log and send it to us. We read every one. Out loud. With voices.
            """.trimIndent(),
            sections = listOf(
                Section(
                    "Fixed",
                    listOf(
                        "Songs that sat loading forever on some phones play again. The part of Sonara that gets songs from YouTube is up to date, so most songs now start in under a second.",
                        "When YouTube refuses a song's stream, Sonara tries a fresh one, and if that fails too it says so and moves on instead of spinning.",
                        "The same fix is in the Windows, macOS and Linux apps.",
                    ),
                ),
            ),
        ),
        Release(
            version = "2.2.2",
            title = "Tabs that glide, a Windows app that updates itself, and Sonara in Swedish and Persian",
            note = """
                Hi, it's Pranav.

                This update was powered by an irresponsible amount of coffee, one (1) existential crisis and a test phone that has played Sweet Dreams so many times it now hums it in standby. My barista knows my order, my name and, I suspect, my commit history.

                The Windows app now updates itself, which makes it officially more responsible than me. My own laptop has said "Restart to install updates" since March. We don't talk about it.

                I squashed the bugs you found, the ones you didn't, and probably planted two new ones so we both have something to look forward to. If anything breaks, it's a feature. If it breaks twice, it's a tradition. Three times? That's lore.

                Oh, and there's a Humour setting now. If you pick Dark, that's between you and your playlist.

                Now go play something loud. Your neighbours called. They asked for more bass.
            """.trimIndent(),
            sections = listOf(
                Section(
                    "New",
                    listOf(
                        "Tabs change the way Apple Music's do: the new page fades in and settles into place instead of jumping.",
                        "Humour, in Settings › Miscellaneous: five levels for Home's greeting, from Polite through Playful (the one you know) and Cheeky to Unhinged and Dark.",
                        "This screen, which comes back whenever you like: Settings › Miscellaneous › Show changelog.",
                        "The Windows app updates itself. It downloads in the background, checks the file, installs quietly when you quit and opens again. No installer windows.",
                        "Mono puts the monochrome Sonara icon on your home screen and draws its Replay badge in grey.",
                        "Resync: scroll away in the lyrics and one tap brings you back to the line that's playing. Lyrics also open on the current line.",
                        "Start an artist's radio straight from their page.",
                        "Export playlists and albums as M3U8.",
                        "Select several downloads and delete them in one go. Downloads can upgrade to lossless.",
                        "SponsorBlock (optional) skips intros, outros and sponsor segments in YouTube tracks, without telling anyone which video you're watching.",
                        "Choose which audio decoder plays each format, turn on hardware audio offload, and get Android 15's loudness normalisation.",
                        "ListenBrainz Daily and Weekly Jams on Home, and a lyrics strip that scrolls with the song.",
                        "Top Picks learns which artists you like and changes from day to day.",
                    ),
                ),
                Section(
                    "Languages",
                    listOf(
                        "Swedish and Persian, translated in full. Persian reads right to left.",
                        "Better Korean.",
                        "The Sonara Pass and the Library page are translated into every language.",
                    ),
                ),
                Section(
                    "Fixed",
                    listOf(
                        "\"YouTube Music rejected the request\" no longer stops the music: Sonara carries on signed out and asks you once to sign in again.",
                        "Chromecast volume works with Sonara in the background.",
                        "Shorter gaps before lyrics start, and LRC lyrics show their punctuation properly.",
                        "Songs whose titles are only symbols are found again.",
                        "Playback doesn't stall when two songs load at once.",
                        "USB DACs keep their high-resolution float output.",
                        "Covers survive when Android clears the app's cache.",
                        "The Replay badge reads correctly in right-to-left languages.",
                        "The downloads selection bar fits on a phone screen.",
                    ),
                ),
            ),
        ),
    )

    /** The notes for [version], or the newest there are when it has none of its own. */
    fun forVersion(version: String): Release =
        releases.firstOrNull { it.version == version.substringBefore('-') } ?: releases.first()
}
