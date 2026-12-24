package com.music.bitchord.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.whatsnew.WhatsNew
import com.music.bitchord.ui.theme.LocalThemeTokens
import com.music.bitchord.ui.theme.SpaceScreen
import com.music.bitchord.ui.theme.ThemeId
import java.io.File
import kotlin.test.Test
import org.jetbrains.skia.EncodedImageFormat

/**
 * Draws Encore's window to PNGs, in each look and at a few moments of its show. Off in the normal
 * run; see CollabScreenshotRenderer for the switch.
 */
class EncoreScreenshotRenderer {
    /** The colours, type and tokens the app's own window sets up for a look. */
    @Composable
    private fun LookTheme(look: ThemeId, content: @Composable () -> Unit) {
        val tokens = desktopLookTokens(look)
        MaterialTheme(colorScheme = desktopLookColorScheme(look), typography = desktopTypography().withLookHeadings(tokens)) {
            CompositionLocalProvider(LocalThemeTokens provides tokens, content = content)
        }
    }

    @Test
    fun `render encore`() {
        val out = System.getProperty("bitchord.renderScreenshots") ?: return
        val dir = File(out, "encore").apply { mkdirs() }
        ThemeId.entries.forEach { look ->
            val moments = if (look == ThemeId.SONARA || look == ThemeId.CHRISTMAS) listOf(0.5f, 0.9f, 1.4f, 2.2f, 7.2f) else listOf(1.4f)
            val scene = ImageComposeScene(980 * 2, 800 * 2, Density(2f)) {
                LookTheme(look) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF17171A)).padding(20.dp), Alignment.Center) {
                        DesktopEncoreCard(desktopLookTokens(look), WhatsNew.releases.first().version, "63", still = false, onDone = {})
                    }
                }
            }
            try {
                var t = 0L
                // A few frames first, for the fonts and the mark to load.
                repeat(20) { scene.render(0L); Thread.sleep(15) }
                moments.forEach { at ->
                    val end = (at * 1_000_000_000L).toLong()
                    while (t < end) { t += 33_000_000L; scene.render(t) }
                    val png = scene.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes
                    File(dir, "${look.key}-${(at * 10).toInt()}.png").writeBytes(png)
                }
            } finally {
                scene.close()
            }
        }
    }

    /**
     * The looks' live scenes as numbered frames, for the loops on the website: 13 s at 24 fps, so
     * the last second can be dissolved into the first. scripts/site/encode_scenes.sh turns them
     * into video. Asked for by `-Dbitchord.renderScenes=<dir>`, with `bitchord.renderLooks` naming
     * which.
     */
    @Test
    fun `render scenes`() {
        val out = System.getProperty("bitchord.renderScenes") ?: return
        val looks = (System.getProperty("bitchord.renderLooks") ?: "christmas,vice,doom,winter,space").split(',')
        looks.map(ThemeId::fromKey).forEach { look ->
            val dir = File(out, look.key).apply { mkdirs() }
            val scene = ImageComposeScene(1600, 900, Density(1.3f)) {
                LookTheme(look) {
                    DesktopLookScene(desktopLookTokens(look), desktopLookEffects(look, moving = true), desktopLookColorScheme(look).background, SpaceScreen.HOME, shaded = false)
                }
            }
            try {
                repeat(12) { scene.render(1L); Thread.sleep(20) }
                for (i in 0 until 13 * 24) {
                    val image = scene.render(1_500_000_000L + i * 1_000_000_000L / 24)
                    File(dir, "%04d.jpg".format(i)).writeBytes(image.encodeToData(EncodedImageFormat.JPEG, 93)!!.bytes)
                    image.close()
                }
            } finally {
                scene.close()
            }
        }
    }
}
