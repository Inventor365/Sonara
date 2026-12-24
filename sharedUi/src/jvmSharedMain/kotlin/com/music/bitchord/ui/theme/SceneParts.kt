package com.music.bitchord.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.sin

/**
 * Pieces the painted looks share: twinkling stars over a plate, and snow (or ash) falling in
 * three depths. Seeded, pre-allocated, and a pure function of time, so a still frame is just a
 * frame with the clock stopped.
 */
internal class SkyStars(
    private val count: Int,
    private val seed: Long,
    /** The share of the scene's height the stars may be in, from the top. */
    private val skyShare: Float,
    private val colours: Array<Color>,
) {
    private var built = Size.Zero
    private val x = FloatArray(count)
    private val y = FloatArray(count)
    private val r = FloatArray(count)
    private val b = FloatArray(count)
    private val phase = FloatArray(count)
    private val speed = FloatArray(count)
    private val tint = IntArray(count)

    fun draw(scope: DrawScope, t: Float, twinkle: Boolean) = with(scope) {
        if (size != built) {
            built = size
            val rnd = java.util.Random(seed)
            for (i in 0 until count) {
                x[i] = rnd.nextFloat() * size.width
                // Thicker toward the zenith.
                y[i] = rnd.nextFloat().let { it * it } * size.height * skyShare
                val m = rnd.nextFloat()
                b[i] = 0.40f + 0.60f * m
                r[i] = 0.55f + 1.0f * m * m
                phase[i] = rnd.nextFloat() * 6.283f
                speed[i] = 0.6f + rnd.nextFloat() * 2.0f
                tint[i] = rnd.nextInt(colours.size)
            }
        }
        for (i in 0 until count) {
            val tw = if (twinkle) 0.66f + 0.34f * sin(t * speed[i] + phase[i]) else 1f
            // Fainter as the sky warms toward the horizon.
            val fade = 1f - (y[i] / (size.height * skyShare)) * 0.6f
            val c = colours[tint[i]]
            drawCircle(c.copy(alpha = (b[i] * tw * fade).coerceIn(0f, 1f)), r[i] * density, Offset(x[i], y[i]))
        }
    }
}

/**
 * Flakes in three depths, each falling at its own speed: fine and far, soft and middle, and a
 * few large near ones out of focus (a soft disc, never a ring). [rise] sends them up instead,
 * for embers.
 */
internal class DepthFlakes(
    scale: Float,
    seed: Long,
    private val colour: Color,
    max: Int = 110,
    private val rise: Boolean = false,
    private val speed: Float = 1f,
    /** Alpha of the far, middle and near layers. */
    private val alphas: FloatArray = floatArrayOf(0.42f, 0.62f, 0.20f),
) {
    private val count = (max * scale).toInt().coerceAtLeast(12)
    private val x = FloatArray(count)
    private val y = FloatArray(count)
    private val r = FloatArray(count)
    private val fall = FloatArray(count)
    private val sway = FloatArray(count)
    private val layer = IntArray(count)

    init {
        val rnd = java.util.Random(seed)
        for (i in 0 until count) {
            val roll = rnd.nextFloat()
            layer[i] = if (roll < 0.50f) 0 else if (roll < 0.84f) 1 else 2
            x[i] = rnd.nextFloat()
            y[i] = rnd.nextFloat()
            r[i] = when (layer[i]) {
                0 -> 0.45f + rnd.nextFloat() * 0.35f
                1 -> 0.9f + rnd.nextFloat() * 0.7f
                else -> 2.0f + rnd.nextFloat() * 1.6f
            }
            fall[i] = when (layer[i]) {
                0 -> 0.018f
                1 -> 0.034f
                else -> 0.062f
            } * (0.85f + rnd.nextFloat() * 0.3f) * speed
            sway[i] = rnd.nextFloat() * 6.283f
        }
    }

    fun draw(scope: DrawScope, t: Float, flicker: Boolean = false) = with(scope) {
        for (i in 0 until count) {
            val d = layer[i]
            val p = (y[i] + fall[i] * t) % 1f
            val py = (if (rise) 1f - p else p) * size.height
            val amp = (3f + d * 5f) * density
            val px = x[i] * size.width + sin(t * (0.3f + d * 0.18f) + sway[i]) * amp
            // Thinner toward the foot, where the scene meets the page.
            val fade = (1f - (py / size.height - 0.55f).coerceAtLeast(0f) / 0.45f).coerceIn(0f, 1f)
            val glint = if (flicker) 0.55f + 0.45f * sin(t * (5f + d) + sway[i] * 3f) else 1f
            val a = alphas[d] * fade * glint
            val radius = r[i] * density
            if (d == 2) {
                drawCircle(
                    Brush.radialGradient(
                        0f to colour.copy(alpha = a),
                        0.45f to colour.copy(alpha = a * 0.45f),
                        1f to Color.Transparent,
                        center = Offset(px, py),
                        radius = radius * 2.4f,
                    ),
                    radius = radius * 2.4f,
                    center = Offset(px, py),
                )
            } else {
                drawCircle(colour.copy(alpha = a), radius, Offset(px, py))
            }
        }
    }
}
