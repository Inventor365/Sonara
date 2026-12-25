package com.music.bitchord.data

import com.music.bitchord.data.model.Song
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/**
 * The log has to outlive its process: a song that stops because the phone
 * ended Sonara is reported from the run after it.
 */
class TrackLogPersistenceTest {

    @Test
    fun `the previous run's file reaches Copy log and this run's lines reach the disk`() = runBlocking {
        val dir = Files.createTempDirectory("tracklog").toFile()
        File(dir, "tracklog-current.txt").writeText(
            "12-23 19:39:10.000 D player ready at 55000ms\n" +
                "12-23 19:39:12.000 I pause: the audio output went away at 56000ms\n",
        )
        TrackLog.previousExit = "LOW_MEMORY (the phone ran short of memory) at 12-23 19:39:20"
        TrackLog.persistTo(dir)
        TrackLog.i("Sonara", "after the restart", about = "vid")
        TrackLog.drain(5, TimeUnit.SECONDS)

        assertEquals(
            "12-23 19:39:10.000 D player ready at 55000ms\n" +
                "12-23 19:39:12.000 I pause: the audio output went away at 56000ms",
            TrackLog.previousRun,
        )
        assertTrue(File(dir, "tracklog-previous.txt").readText().contains("audio output went away"))
        assertTrue(File(dir, "tracklog-current.txt").readText().contains("I after the restart"))

        val pasted = TrackLog.forTrack(Song("vid", "Runaway", "AURORA", null), null)
        assertTrue(pasted, pasted.contains("previous run ended: LOW_MEMORY"))
        assertTrue(pasted, pasted.contains("process: started "))
        assertTrue(pasted, pasted.contains("── before Sonara started again: the previous run's last lines ──"))
        assertTrue(pasted, pasted.contains("pause: the audio output went away at 56000ms"))
        dir.deleteRecursively()
        Unit
    }
}
