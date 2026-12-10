package com.music.bitchord.data.lyrics

import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LyricsMissesTest {
    @AfterTest fun reset() = LyricsMisses.clear()

    private val sources = listOf(LyricsSource.LRCLIB, LyricsSource.KUGOU)

    @Test
    fun `a miss stands for a week and then lapses`() {
        val key = LyricsMisses.key("abcdefghijk", sources)
        LyricsMisses.recordMiss(key, now = 1_000L)
        assertTrue(LyricsMisses.isKnownMiss(key, now = 1_000L + LyricsMisses.KEPT_MS - 1))
        assertFalse(LyricsMisses.isKnownMiss(key, now = 1_000L + LyricsMisses.KEPT_MS))
    }

    @Test
    fun `another set of sources asks again`() {
        val two = LyricsMisses.key("abcdefghijk", sources)
        val three = LyricsMisses.key("abcdefghijk", sources + LyricsSource.GENIUS)
        assertNotEquals(two, three)
        LyricsMisses.recordMiss(two)
        assertFalse(LyricsMisses.isKnownMiss(three))
        // Order is a preference, not a different set.
        assertTrue(LyricsMisses.isKnownMiss(LyricsMisses.key("abcdefghijk", sources.reversed())))
    }

    @Test
    fun `misses survive a restart and lyrics found later forget them`() {
        val dir = Files.createTempDirectory("misses").toFile()
        LyricsMisses.init(dir)
        val key = LyricsMisses.key("abcdefghijk", sources)
        LyricsMisses.recordMiss(key)
        LyricsMisses.clearMemoryForTest()
        LyricsMisses.init(dir)
        assertTrue(LyricsMisses.isKnownMiss(key))
        LyricsMisses.forget("abcdefghijk")
        assertFalse(LyricsMisses.isKnownMiss(key))
        dir.deleteRecursively()
    }
}
