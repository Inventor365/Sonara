package com.music.bitchord.data.lyrics

import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Songs no lyrics source had anything for, remembered for a week.
 *
 * Without this an instrumental, or a song no catalogue has, asked every
 * enabled source again on every play: eight or more requests for an answer
 * that was "nothing" last time too. A week is long enough to spare the
 * servers and short enough to pick up lyrics someone adds later.
 *
 * A miss is kept per set of sources, so turning another one on asks again.
 * Picking a single source by hand is never answered from here.
 *
 * Idea from Mochy Music (mochyy), rebuilt for Sonara's lyrics pipeline.
 */
object LyricsMisses {
    const val KEPT_MS = 7L * 24 * 60 * 60 * 1000
    private const val MAX_ENTRIES = 2_000

    private val missedAt = ConcurrentHashMap<String, Long>()
    @Volatile private var file: File? = null

    /** Where misses outlive the process. Without it they last the session. */
    fun init(directory: File) {
        val target = File(directory, "lyrics-misses.tsv")
        file = target
        runCatching {
            if (!target.exists()) return
            val now = System.currentTimeMillis()
            target.readLines().forEach { line ->
                val tab = line.lastIndexOf('\t')
                if (tab <= 0) return@forEach
                val at = line.substring(tab + 1).toLongOrNull() ?: return@forEach
                if (now - at < KEPT_MS) missedAt[line.substring(0, tab)] = at
            }
        }
    }

    fun key(videoId: String, sources: List<LyricsSource>): String =
        videoId + "|" + sources.map { it.name }.sorted().joinToString(",")

    fun isKnownMiss(key: String, now: Long = System.currentTimeMillis()): Boolean {
        val at = missedAt[key] ?: return false
        if (now - at < KEPT_MS) return true
        missedAt.remove(key)
        return false
    }

    fun recordMiss(key: String, now: Long = System.currentTimeMillis()) {
        missedAt[key] = now
        if (missedAt.size > MAX_ENTRIES) {
            missedAt.entries.sortedBy { it.value }.take(missedAt.size - MAX_ENTRIES)
                .forEach { missedAt.remove(it.key) }
        }
        save()
    }

    /** Lyrics turned up after all (a custom file, a source picked by hand). */
    fun forget(videoId: String) {
        if (missedAt.keys.removeIf { it.startsWith("$videoId|") }) save()
    }

    fun clear() {
        missedAt.clear()
        save()
    }

    internal fun clearMemoryForTest() = missedAt.clear()

    @Synchronized private fun save() {
        val target = file ?: return
        runCatching {
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.writeText(missedAt.entries.joinToString("") { "${it.key}\t${it.value}\n" })
            if (!tmp.renameTo(target)) {
                target.delete()
                tmp.renameTo(target)
            }
        }
    }
}
