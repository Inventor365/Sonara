package com.music.bitchord.data.whatsnew

/**
 * What the "Update successful" screen shows after Sonara has been updated, on the phone and the
 * desktop: a note from [Release.author], then the changelog. The newest release goes first.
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
