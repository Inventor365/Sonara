package com.music.bitchord.ui.player

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.PlayerStyle
import com.music.bitchord.playback.PlaybackPosition
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/** Renders Mochy's player styles at a desktop window's size. Skipped unless -Dbitchord.renderScreenshots=<dir>. */
class StyleScreenshotRenderer {
    @Test
    fun renderStyles() {
        val out = System.getProperty("bitchord.renderScreenshots")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        out.mkdirs()
        val position = PlaybackPosition().apply { report(72_000L) }
        val playhead = LyricPlayhead(position, mutableIntStateOf(0))
        val lyrics = listOf(
            LyricLine(60_000L, "The city hums beneath the rain"),
            LyricLine(70_000L, "I keep your number like a flame"),
            LyricLine(80_000L, "And every light that passes by"),
        )
        listOf(PlayerStyle.TURNTABLE, PlayerStyle.POSTER, PlayerStyle.TIMELINE, PlayerStyle.BEDSIDE, PlayerStyle.WHEEL).forEach { style ->
            val deck = StyleDeck(
                song = Song("v1", "Night Drive", "Harbour Lights", null, durationText = "3:44"),
                artRequest = null, isPlaying = true, isLoading = false, shown = { 0.32f }, durationMs = 224_000L,
                onScrub = {}, onScrubFinished = {}, lyrics = lyrics, lyricsLooking = true, playhead = playhead,
                liked = true, onToggleLike = {}, previousEnabled = true, nextEnabled = true, onPrevious = {},
                onPlayPause = {}, onNext = {}, onOpenLyrics = {}, onOpenQueue = {}, onOpenMenu = {}, onOpenArtist = {},
                showHandle = false,
            )
            val scene = ImageComposeScene(1280, 800, density = Density(1f)) {
                MaterialTheme(colorScheme = darkColorScheme()) { MochyStylePlayer(style, deck) }
            }
            try {
                var image = scene.render(0)
                repeat(10) { i -> runBlocking { kotlinx.coroutines.delay(60) }; image = scene.render((i + 1) * 60_000_000L) }
                File(out, "style-${style.name.lowercase()}.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            } finally {
                scene.close()
            }
        }
    }
}
