package com.music.bitchord.desktop

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Discord drops a presence with the connection that set it, so each new one must be told again. */
class DesktopDiscordLocalTest {
    private class Fake(override val label: String) : DiscordConnection {
        var alive = true
        var closed = false
        val shown = mutableListOf<JsonObject?>()
        override fun setActivity(activity: JsonObject?) {
            if (!alive) throw IOException("The pipe is being closed")
            shown += activity
        }
        override fun ping() = alive
        override fun close() { closed = true }
    }

    private var running: Fake? = null
    private var probes = 0
    private var clock = 0L
    private val local = DesktopDiscordLocal(now = { clock }) { probes++; running }
    private val song = buildJsonObject { put("details", "A song") }

    @Test
    fun `looking for Discord from settings keeps the presence up`() {
        val discord = Fake("a").also { running = it }
        assertTrue(local.show(song))
        assertTrue(local.check("settings"))
        assertFalse(discord.closed)
        assertEquals(1, probes)
        assertEquals(listOf<JsonObject?>(song), discord.shown)
    }

    @Test
    fun `a Discord restarted mid-song is given the song again`() {
        val before = Fake("a").also { running = it }
        local.show(song)
        before.alive = false
        running = null
        assertFalse(local.check("watch"))
        assertFalse(local.connected)
        val after = Fake("b").also { running = it }
        assertTrue(local.check("watch"))
        assertEquals(listOf<JsonObject?>(song), after.shown)
    }

    @Test
    fun `a Discord started mid-song is given the song`() {
        assertFalse(local.show(song))
        val discord = Fake("a").also { running = it }
        assertTrue(local.check("watch"))
        assertEquals(listOf<JsonObject?>(song), discord.shown)
    }

    @Test
    fun `a line that died is replaced on the next track at once`() {
        val before = Fake("a").also { running = it }
        local.show(song)
        before.alive = false
        val after = Fake("b").also { running = it }
        assertTrue(local.show(song))
        assertTrue(before.closed)
        assertEquals(listOf<JsonObject?>(song), after.shown)
    }

    @Test
    fun `skipping with no Discord does not scan every time`() {
        repeat(5) { local.show(song) }
        assertEquals(1, probes)
        clock += DesktopDiscordLocal.PROBE_BACKOFF_MS
        local.show(song)
        assertEquals(2, probes)
    }

    @Test
    fun `nothing is shown again once cleared`() {
        val before = Fake("a").also { running = it }
        local.show(song)
        local.clear()
        assertEquals(listOf(song, null), before.shown)
        before.alive = false
        val after = Fake("b").also { running = it }
        assertTrue(local.check("settings"))
        assertTrue(after.shown.isEmpty())
    }

    @Test
    fun `a pause keeps the card and a change of song does not blink`() {
        val song = com.music.bitchord.data.model.Song(videoId = "a", title = "A song", artist = "Someone", thumbnailUrl = null, fromAutoplay = false)
        val playing = DesktopPlaybackState(song = song, isPlaying = true)
        assertEquals(DiscordMoment.PLAYING, discordMoment(playing))
        assertEquals(DiscordMoment.PAUSED, discordMoment(playing.copy(isPlaying = false)))
        assertEquals(DiscordMoment.KEEP, discordMoment(playing.copy(isPlaying = false, isLoading = true)))
        assertEquals(DiscordMoment.CLEAR, discordMoment(playing.copy(isPlaying = false, error = "no stream")))
        assertEquals(DiscordMoment.CLEAR, discordMoment(DesktopPlaybackState()))
    }

    @Test
    fun `text is kept to what Discord accepts`() {
        assertEquals("X\u200B", discordText("X"))
        assertNull(discordText("  "))
        assertEquals("Song", discordText("Song"))
        assertEquals(128, discordText("a".repeat(128))!!.length)
        assertEquals(128, discordText("a".repeat(300))!!.length)
        assertEquals("a".repeat(126) + "…", discordText("a".repeat(126) + "\uD83C\uDFB5".repeat(4)))
        assertNull(discordLabel(" "))
        assertEquals(32, discordLabel("b".repeat(33))!!.length)
    }
}
