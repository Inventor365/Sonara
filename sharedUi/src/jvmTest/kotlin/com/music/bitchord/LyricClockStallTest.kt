package com.music.bitchord

import com.music.bitchord.ui.player.LyricClock
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * The desktop lyrics drifted out of sync until they were switched off and on.
 *
 * A stall — readings that stop moving while the player still says it is playing, as on a
 * buffering desktop stream — taught the clock a crawling rate. Every later reading then
 * disagreed with it and was rejected, and each re-anchor after the rejections kept the bad rate
 * while clearing the history that could have corrected it. Only a new clock (the toggle) fixed it.
 */
class LyricClockStallTest {
    private val frameMs = 1000.0 / 60

    /** Plays from 30 s, freezes the reported position for [stallMs] from 4 s, then plays on. */
    private fun errorAfterStall(stallMs: Double, checkAtMs: Double, reportEveryMs: Double = 500.0): Double {
        val clock = LyricClock(30_000L)
        val stallStart = 4_000.0
        fun trueAt(now: Double): Double = when {
            now < stallStart -> 30_000 + now
            now < stallStart + stallMs -> 30_000 + stallStart
            else -> 30_000 + stallStart + (now - stallStart - stallMs)
        }
        var now = 0.0
        var nextReport = 0.0
        var report = 30_000L
        var sampledAt = 0.0
        var shown = 30_000L
        while (now <= checkAtMs) {
            if (now >= nextReport) {
                report = trueAt(nextReport).toLong()
                sampledAt = nextReport
                nextReport += reportEveryMs
            }
            shown = clock.frame(now, report, sampledAt, discontinuity = 0)
            now += frameMs
        }
        return abs(shown - trueAt(checkAtMs))
    }

    @Test
    fun `a buffering stall does not leave the lyrics drifting`() {
        // Five seconds after a three-second stall ends, the lyrics are back on the song.
        val error = errorAfterStall(stallMs = 3_000.0, checkAtMs = 12_000.0)
        assertTrue("lyrics were ${error.toLong()} ms off five seconds after the stall", error < 300)
    }

    @Test
    fun `a long stall recovers too`() {
        val error = errorAfterStall(stallMs = 8_000.0, checkAtMs = 20_000.0)
        assertTrue("lyrics were ${error.toLong()} ms off after a long stall", error < 300)
    }

    @Test
    fun `they stay on the song for minutes after the stall`() {
        for (check in listOf(30_000.0, 90_000.0, 180_000.0)) {
            val error = errorAfterStall(stallMs = 3_000.0, checkAtMs = check)
            assertTrue("lyrics were ${error.toLong()} ms off at ${check.toLong()} ms", error < 300)
        }
    }

    /** Plays at 1x, then creeps at [slowRate] for [slowMs] from 4 s (a stuttering stream), then plays at 1x again. */
    private fun errorAfterCrawl(slowRate: Double, slowMs: Double, checkAtMs: Double): Double {
        val clock = LyricClock(30_000L)
        val start = 4_000.0
        fun trueAt(now: Double): Double = when {
            now < start -> 30_000 + now
            now < start + slowMs -> 30_000 + start + (now - start) * slowRate
            else -> 30_000 + start + slowMs * slowRate + (now - start - slowMs)
        }
        var now = 0.0
        var next = 0.0
        var report = 30_000L
        var at = 0.0
        var shown = 30_000L
        while (now <= checkAtMs) {
            if (now >= next) { report = trueAt(next).toLong(); at = next; next += 500.0 }
            shown = clock.frame(now, report, at, discontinuity = 0)
            now += frameMs
        }
        return abs(shown - trueAt(checkAtMs))
    }

    @Test
    fun `a stuttering stretch does not teach the clock a slow rate for good`() {
        for (rate in listOf(0.3, 0.5, 0.7)) {
            val error = errorAfterCrawl(slowRate = rate, slowMs = 8_000.0, checkAtMs = 20_000.0)
            assertTrue("after crawling at $rate the lyrics were ${error.toLong()} ms off", error < 300)
        }
    }

    @Test
    fun `a rushing stretch does not teach it a fast rate either`() {
        val error = errorAfterCrawl(slowRate = 1.8, slowMs = 8_000.0, checkAtMs = 20_000.0)
        assertTrue("after rushing the lyrics were ${error.toLong()} ms off", error < 300)
    }
}
