package com.music.bitchord.data.whatsnew

/**
 * What the "Update successful" screen shows after Sonara has been updated, on the phone and the
 * desktop: a note from Pranav, then the changelog. The newest release goes first.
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
    )

    val releases: List<Release> = listOf(
        Release(
            version = "2.2.2",
            title = "Tabs that glide, a Windows app that updates itself, and Sonara in Swedish and Persian",
            note = """
                Hi, it's Pranav.

                This update was built on dangerous amounts of chai, one (1) existential crisis and a test phone that has played Sweet Dreams more times than any phone should. If it had feelings, it would have filed a complaint.

                The Windows app now updates itself, which makes it officially more responsible than me. I have had "Restart to install updates" on my own laptop since March.

                I fixed the bugs you found, the ones you didn't, and probably made two new ones so we both have something to look forward to. If anything breaks, it was a feature. If it breaks twice, it's a tradition.

                Now go play something loud. Your neighbours called — they asked for the bass.
            """.trimIndent(),
            sections = listOf(
                Section(
                    "New",
                    listOf(
                        "Tabs change the way Apple Music's do: the new page fades in and settles into place instead of jumping.",
                        "Humour, in Settings › Miscellaneous: five levels for Home's greeting, from Polite through Playful (the one you know) and Cheeky to Unhinged and Dark.",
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
