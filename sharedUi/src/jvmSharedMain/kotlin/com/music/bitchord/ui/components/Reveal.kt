package com.music.bitchord.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/*
 * Reveal on appear, after Mochy's (GPL-3.0, credited in the licences): the first time a row or a
 * shelf comes into view it fades in and rises into place, and rows arriving together follow one
 * another a beat apart, so a page settles in rather than snapping on. Each page remembers what it
 * has shown for as long as the app runs, so going back to a tab finds it already in place.
 */

/** False holds everything in place: Low Power Mode, or the app's own animations off. */
val LocalRevealMotion = compositionLocalOf { true }

// rows that start revealing within this long of the first are one arrival, and cascade
private const val BATCH_MS = 140L
private val Rise = 20.dp

/** What one page has already revealed, and the cascade in progress. */
class RevealMemory private constructor() {
    private val seen = HashSet<Any>()
    private var batchStart = 0L
    private var inBatch = 0

    internal fun firstTime(key: Any): Boolean = synchronized(this) { seen.add(key) }

    internal fun nextDelay(now: Long): Long = synchronized(this) {
        if (now - batchStart > BATCH_MS) {
            batchStart = now
            inBatch = 0
        }
        minOf(inBatch++, Motion.STAGGER_CAP) * Motion.STAGGER_MS
    }

    companion object {
        private val pages = HashMap<String, RevealMemory>()

        /** The memory for the page called [page], kept while the app runs. */
        fun of(page: String): RevealMemory = synchronized(pages) { pages.getOrPut(page) { RevealMemory() } }
    }
}

/**
 * Fades this in and lifts it [Rise] into place the first time [key] shows on the page that owns
 * [memory]; after that, and with motion held, it's drawn as it is.
 */
fun Modifier.reveal(memory: RevealMemory, key: Any): Modifier = composed {
    val motion = LocalRevealMotion.current
    val first = remember(memory, key) { motion && memory.firstTime(key) }
    if (!first) {
        Modifier
    } else {
        val progress = remember(memory, key) { Animatable(0f) }
        val rise = with(LocalDensity.current) { Rise.toPx() }
        LaunchedEffect(memory, key) {
            delay(memory.nextDelay(System.currentTimeMillis()))
            progress.animateTo(1f, tween(Motion.REVEAL_MS, easing = Motion.Emphasized))
        }
        Modifier.graphicsLayer {
            alpha = progress.value
            translationY = rise * (1f - progress.value)
        }
    }
}

/** A list item that [reveal]s itself the first time it shows. */
fun androidx.compose.foundation.lazy.LazyListScope.revealItem(
    memory: RevealMemory,
    key: Any,
    content: @androidx.compose.runtime.Composable androidx.compose.foundation.lazy.LazyItemScope.() -> Unit,
) = item(key = key) {
    val scope = this
    androidx.compose.foundation.layout.Box(Modifier.reveal(memory, key)) { scope.content() }
}
