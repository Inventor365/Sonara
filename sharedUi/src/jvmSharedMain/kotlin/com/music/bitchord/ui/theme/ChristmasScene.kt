package com.music.bitchord.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.music.bitchord.sharedui.resources.*
import org.jetbrains.compose.resources.imageResource
import kotlin.math.PI
import kotlin.math.sin

/** Christmas's painted plates; see scripts/christmas/render_backplates.py. */
@Composable
fun rememberChristmasArt(): WinterArt {
    val sky = imageResource(Res.drawable.christmas_eve_sky)
    val land = imageResource(Res.drawable.christmas_eve_land)
    return remember(sky, land) { WinterArt(sky, land) }
}

/**
 * Christmas Eve over the top of every page, under the content. Back to front —
 *
 * 1. the sky plate: deep night, faint stars, the moon low on the right, the village's warm glow;
 * 2. the bright stars, twinkling ([effects].stars);
 * 3. the sleigh crossing the moon, once every 45–75 s, a trail of gold behind it (stars, moving);
 * 4. the landscape plate: three ridges of snowy pines, the cabin, the moonlit snowfield;
 * 5. the cabin's windows flickering like a fire inside, and smoke from its chimney (moving);
 * 6. snow in three depths: fine and far, soft, and big out-of-focus flakes close by ([effects].snow);
 * 7. the fairy lights strung across the top, swaying a little, twinkling ([effects].aurora — the
 *    one switch Christmas has in place of an aurora).
 *
 * Each moving part is its own layer, so a tick redraws only it. With [ThemeEffects.moving] false
 * the lights burn steady, the windows hold, and nothing falls or flies.
 */
@Composable
fun ChristmasScene(
    effects: ThemeEffects,
    time: State<Float>,
    snowScale: Float,
    background: Color,
    modifier: Modifier = Modifier,
) {
    val art = rememberChristmasArt()
    Box(modifier.fillMaxWidth().aspectRatio(EVE_ASPECT)) {
        Image(art.sky, null, Modifier.fillMaxSize().skyDropped(), contentScale = ContentScale.FillBounds)

        if (effects.stars) {
            val stars = remember { EveStars() }
            val sleigh = remember { Sleigh() }
            Canvas(Modifier.fillMaxSize().skyDropped()) {
                stars.ensure(size)
                val t = time.value
                stars.draw(this, t, twinkle = effects.moving)
                if (effects.moving) sleigh.draw(this, t)
            }
        }

        Image(art.land, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)

        val hearth = remember { Hearth() }
        Canvas(Modifier.fillMaxSize().graphicsLayer()) { hearth.draw(this, time.value, effects.moving) }

        // The foot melts into the page colour: no edge where the scene ends.
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(0.80f to Color.Transparent, 1f to background))
        }

        if (effects.snow && effects.moving && snowScale > 0f) {
            val flakes = remember(snowScale) { EveSnow(snowScale) }
            Canvas(Modifier.fillMaxSize().graphicsLayer()) { flakes.draw(this, time.value) }
        }

        val lights = remember { FairyLights() }
        Canvas(Modifier.fillMaxSize().skyDropped()) {
            lights.draw(this, time.value, sway = effects.moving, twinkle = effects.moving && effects.aurora)
        }
    }
}

/** The plates' width over height (1080 x 1380), as Winter's. */
private const val EVE_ASPECT = 1080f / 1380f

// Landmarks, as shares of the plate: the same numbers as scripts/christmas/render_backplates.py.
private const val MOON_X = 0.575f
private const val MOON_Y = 0.118f
private const val MOON_R = 0.045f
private val WINDOWS = floatArrayOf(0.232f, 0.712f, 0.281f, 0.712f)
private const val CHIMNEY_X = 0.2834f
private const val CHIMNEY_Y = 0.659f

/** The sky's share of the scene's height: where the live stars may be. */
private const val EVE_SKY = 0.58f

/** The bright stars, seeded once per size; none over the moon or its halo. */
private class EveStars {
    private var built = Size.Zero
    private val x = FloatArray(COUNT)
    private val y = FloatArray(COUNT)
    private val r = FloatArray(COUNT)
    private val b = FloatArray(COUNT)
    private val phase = FloatArray(COUNT)
    private val speed = FloatArray(COUNT)
    private val warm = BooleanArray(COUNT)

    fun ensure(size: Size) {
        if (size == built) return
        built = size
        val rnd = java.util.Random(2412)
        val mx = MOON_X * size.width
        val my = MOON_Y * size.height
        val clear = MOON_R * size.width * 3.2f
        for (i in 0 until COUNT) {
            var px: Float
            var py: Float
            do {
                px = rnd.nextFloat() * size.width
                // Thicker toward the zenith, as the haze over the valley hides the low ones.
                py = rnd.nextFloat().let { it * it } * size.height * EVE_SKY
            } while ((px - mx) * (px - mx) + (py - my) * (py - my) < clear * clear)
            x[i] = px
            y[i] = py
            val m = rnd.nextFloat()
            b[i] = 0.45f + 0.55f * m
            r[i] = 0.6f + 1.1f * m * m
            phase[i] = rnd.nextFloat() * 6.283f
            speed[i] = 0.6f + rnd.nextFloat() * 2.0f
            warm[i] = rnd.nextFloat() < 0.25f
        }
    }

    fun draw(scope: DrawScope, t: Float, twinkle: Boolean) = with(scope) {
        for (i in 0 until COUNT) {
            val tw = if (twinkle) 0.68f + 0.32f * sin(t * speed[i] + phase[i]) else 1f
            val c = if (warm[i]) WARM_STAR else COOL_STAR
            val radius = r[i] * density
            drawCircle(c.copy(alpha = (b[i] * tw).coerceIn(0f, 1f)), radius, Offset(x[i], y[i]))
            if (b[i] > 0.85f) drawCircle(c.copy(alpha = 0.14f * tw), radius * 3.6f, Offset(x[i], y[i]))
        }
    }

    companion object {
        const val COUNT = 70
        val COOL_STAR = Color(0xFFDCE6FF)
        val WARM_STAR = Color(0xFFFFEBC8)
    }
}

/**
 * The sleigh: four reindeer in two pairs and the sleigh, in silhouette, crossing in front of the
 * moon from right to left on a seeded schedule (the first after 3 s, then every 14–24 s), each pass
 * at its own height — across the moon's face, a little above it or lower over the greeting — with
 * a thin trail of gold that twinkles out behind it. A pure function of time.
 */
private class Sleigh {
    private val starts = FloatArray(EVENTS)
    /** Each pass's height off the moon's line, as a share of the scene's height. */
    private val lifts = FloatArray(EVENTS)
    private var lift = 0f
    private val period: Float
    private val deer = Path()
    private val deerLines = Path()
    private val sled = Path()
    private val sledLines = Path()

    init {
        val rnd = java.util.Random(1224)
        var at = 3f
        for (i in 0 until EVENTS) {
            starts[i] = at
            // Every other pass on the moon's line; the rest a touch above it or down over the greeting.
            lifts[i] = if (i % 2 == 0) 0f else -0.035f + rnd.nextFloat() * 0.10f
            at += 14f + rnd.nextFloat() * 10f
        }
        period = at
        buildDeer()
        buildSled()
    }

    fun draw(scope: DrawScope, t: Float) = with(scope) {
        val local = t % period
        var start = -1f
        for (i in starts.indices) {
            val s = starts[i]
            if (local >= s && local < s + FLIGHT_S + TRAIL_S) {
                start = s
                lift = lifts[i]
                break
            }
        }
        if (start < 0f) return@with
        val u = (local - start) / FLIGHT_S
        val unit = size.width * 0.036f
        // The trail first: where the sleigh was, a few gold sparks fading and twinkling.
        for (k in 1..TRAIL) {
            val uk = u - k * 0.012f
            if (uk < 0f || uk > 1f) continue
            val p = pathAt(uk, size)
            val fade = 1f - k / (TRAIL + 1f)
            val tw = 0.55f + 0.45f * sin(t * 13f + k * 1.7f)
            val tail = Offset(p.x + unit * 3.55f, p.y + unit * 0.32f)
            drawCircle(SPARK.copy(alpha = 0.75f * fade * tw), (0.6f + 0.9f * fade) * density, tail)
        }
        if (u > 1f) return@with
        val p = pathAt(u, size)
        // A slight bob as they run on air.
        val bob = sin(u * 26f) * 1.2f * density
        translate(p.x, p.y + bob) {
            scale(unit, unit, pivot = Offset.Zero) {
                // Two pairs, the far one of each a touch higher and behind.
                for ((dx, dy) in PAIRS) {
                    translate(dx, dy) {
                        drawPath(deer, SILHOUETTE)
                        drawPath(deerLines, SILHOUETTE, style = Stroke(width = 0.055f, cap = StrokeCap.Round))
                    }
                }
                // The reins, from the sleigh to the lead pair.
                drawLine(SILHOUETTE, Offset(-0.25f, -0.05f), Offset(2.30f, 0.05f), strokeWidth = 0.035f)
                translate(2.35f, -0.08f) {
                    drawPath(sled, SILHOUETTE)
                    drawPath(sledLines, SILHOUETTE, style = Stroke(width = 0.07f, cap = StrokeCap.Round))
                }
            }
        }
    }

    /**
     * Right to left, past the moon's face about a fifth of the way through, then on across the
     * top of the page, descending a little: over the greeting, never through the fairy lights.
     */
    private fun pathAt(u: Float, size: Size): Offset {
        val x = size.width * (1.10f - 1.32f * u)
        val crossing = (1.10f - MOON_X) / 1.32f
        val y = size.height * (MOON_Y + 0.004f + lift + (u - crossing) * 0.05f) - size.height * 0.012f * sin(u * PI.toFloat())
        return Offset(x, y)
    }

    /** One reindeer leaping, facing left, about one unit nose to tail. */
    private fun buildDeer() {
        deer.addOval(androidx.compose.ui.geometry.Rect(-0.30f, -0.13f, 0.32f, 0.13f))
        deer.moveTo(-0.22f, -0.06f); deer.lineTo(-0.38f, -0.30f); deer.lineTo(-0.28f, -0.35f); deer.lineTo(-0.10f, -0.09f); deer.close()
        deer.moveTo(-0.30f, -0.37f); deer.lineTo(-0.52f, -0.31f); deer.lineTo(-0.54f, -0.25f); deer.lineTo(-0.34f, -0.24f); deer.close()
        deer.moveTo(0.29f, -0.07f); deer.lineTo(0.41f, -0.17f); deer.lineTo(0.37f, -0.03f); deer.close()
        // Legs: the fore pair reaching forward, the hind pair kicked back.
        deerLines.moveTo(-0.20f, 0.07f); deerLines.lineTo(-0.38f, 0.21f); deerLines.lineTo(-0.48f, 0.17f)
        deerLines.moveTo(-0.13f, 0.09f); deerLines.lineTo(-0.27f, 0.29f)
        deerLines.moveTo(0.21f, 0.07f); deerLines.lineTo(0.42f, 0.19f); deerLines.lineTo(0.54f, 0.17f)
        deerLines.moveTo(0.16f, 0.10f); deerLines.lineTo(0.33f, 0.29f)
        // Antlers.
        deerLines.moveTo(-0.31f, -0.36f); deerLines.lineTo(-0.25f, -0.53f); deerLines.lineTo(-0.15f, -0.60f)
        deerLines.moveTo(-0.27f, -0.47f); deerLines.lineTo(-0.36f, -0.58f)
        deerLines.moveTo(-0.24f, -0.55f); deerLines.lineTo(-0.27f, -0.66f)
    }

    /** The sleigh, facing left: a curled runner, the body, a high back and a full sack. */
    private fun buildSled() {
        sled.moveTo(0.05f, 0.0f); sled.lineTo(0.16f, 0.20f); sled.lineTo(0.92f, 0.20f)
        sled.lineTo(1.08f, -0.30f); sled.lineTo(0.94f, -0.30f); sled.lineTo(0.80f, -0.02f); sled.close()
        // The driver and the sack.
        sled.addOval(androidx.compose.ui.geometry.Rect(0.48f, -0.30f, 0.74f, 0.02f))
        sled.addOval(androidx.compose.ui.geometry.Rect(0.54f, -0.46f, 0.68f, -0.30f))
        sled.addOval(androidx.compose.ui.geometry.Rect(0.72f, -0.48f, 1.02f, -0.12f))
        sledLines.moveTo(-0.02f, 0.12f)
        sledLines.quadraticTo(-0.06f, 0.32f, 0.12f, 0.32f)
        sledLines.lineTo(1.02f, 0.32f)
        sledLines.moveTo(0.30f, 0.20f); sledLines.lineTo(0.30f, 0.32f)
        sledLines.moveTo(0.78f, 0.20f); sledLines.lineTo(0.78f, 0.32f)
    }

    companion object {
        const val EVENTS = 48
        const val FLIGHT_S = 11f
        const val TRAIL_S = 1.2f
        const val TRAIL = 16
        val PAIRS = listOf(0f to 0f, 0.14f to -0.07f, 1.12f to 0f, 1.26f to -0.07f)
        val SILHOUETTE = Color(0xF2070B14)
        val SPARK = Color(0xFFFFD27A)
    }
}

/** The cabin: its windows flicker like a fire is lit inside, and smoke rises from the chimney. */
private class Hearth {
    fun draw(scope: DrawScope, t: Float, moving: Boolean) = with(scope) {
        // Three detuned waves make a flicker that never visibly repeats.
        val flicker = if (moving) 0.80f + 0.10f * sin(t * 7.3f) + 0.06f * sin(t * 12.9f + 1.3f) + 0.04f * sin(t * 3.1f) else 0.86f
        val half = size.width * 0.0115f
        for (k in WINDOWS.indices step 2) {
            val c = Offset(WINDOWS[k] * size.width, WINDOWS[k + 1] * size.height)
            val glow = half * 4.2f
            drawCircle(
                Brush.radialGradient(listOf(EMBER.copy(alpha = 0.30f * flicker), Color.Transparent), c, glow),
                radius = glow,
                center = c,
            )
            drawRect(FIRE.copy(alpha = 0.32f * flicker), Offset(c.x - half, c.y - half), Size(half * 2, half * 2))
        }
        if (!moving) return@with
        // Smoke: soft puffs that rise, drift with the air and thin out.
        val base = Offset(CHIMNEY_X * size.width, CHIMNEY_Y * size.height)
        for (i in 0 until PUFFS) {
            val life = ((t / SMOKE_S) + i / PUFFS.toFloat()) % 1f
            val rise = size.height * 0.07f * life
            val drift = size.width * 0.035f * life * life + sin(t * 0.7f + i) * 2f * density
            val r = (3f + 11f * life) * density
            drawCircle(SMOKE.copy(alpha = 0.16f * (1f - life) * (life * 6f).coerceAtMost(1f)), r, Offset(base.x + drift, base.y - rise))
        }
    }

    companion object {
        const val PUFFS = 7
        const val SMOKE_S = 7f
        val EMBER = Color(0xFFFFA24A)
        val FIRE = Color(0xFFFFE2A6)
        val SMOKE = Color(0xFFA6B2C4)
    }
}

/**
 * Snow in three depths, each falling at its own speed: fine distant flakes, soft middle ones and
 * a few large near ones out of focus. Seeded; positions are a pure function of time.
 */
private class EveSnow(scale: Float) {
    private val count = (MAX * scale).toInt().coerceAtLeast(12)
    private val x = FloatArray(count)
    private val y = FloatArray(count)
    private val r = FloatArray(count)
    private val fall = FloatArray(count)
    private val sway = FloatArray(count)
    private val layer = IntArray(count)

    init {
        val rnd = java.util.Random(1225)
        for (i in 0 until count) {
            // Half far, a third middle, the rest near.
            val roll = rnd.nextFloat()
            layer[i] = when {
                roll < 0.50f -> 0
                roll < 0.84f -> 1
                else -> 2
            }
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
            } * (0.85f + rnd.nextFloat() * 0.3f)
            sway[i] = rnd.nextFloat() * 6.283f
        }
    }

    fun draw(scope: DrawScope, t: Float) = with(scope) {
        for (i in 0 until count) {
            val d = layer[i]
            val py = ((y[i] + fall[i] * t) % 1f) * size.height
            val amp = (3f + d * 5f) * density
            val px = x[i] * size.width + sin(t * (0.3f + d * 0.18f) + sway[i]) * amp
            // Thinner toward the foot, where the scene meets the page.
            val fade = (1f - (py / size.height - 0.55f).coerceAtLeast(0f) / 0.45f).coerceIn(0f, 1f)
            val radius = r[i] * density
            val a = when (d) {
                0 -> 0.42f
                1 -> 0.62f
                else -> 0.20f
            } * fade
            if (d == 2) {
                // Near flakes are out of focus: a soft disc with no hard edge.
                drawCircle(
                    Brush.radialGradient(
                        0f to FLAKE.copy(alpha = a),
                        0.45f to FLAKE.copy(alpha = a * 0.45f),
                        1f to Color.Transparent,
                        center = Offset(px, py),
                        radius = radius * 2.4f,
                    ),
                    radius = radius * 2.4f,
                    center = Offset(px, py),
                )
            } else {
                drawCircle(FLAKE.copy(alpha = a), radius, Offset(px, py))
            }
        }
    }

    companion object {
        const val MAX = 110
        val FLAKE = Color(0xFFF3F6FF)
    }
}

/**
 * The fairy lights: a dark wire in two shallow swags across the top of the page, and old-style
 * bulbs hanging from it in a repeating run of colours. The wire breathes a little, as if in a
 * draught, and the bulbs swing with it; each bulb glows, and a slow wave of brightness travels
 * along the string with a few bulbs twinkling on their own. Steady when nothing may move.
 */
private class FairyLights {
    fun draw(scope: DrawScope, t: Float, sway: Boolean, twinkle: Boolean) = with(scope) {
        val dp = density
        val top = 6f * dp
        val sagBase = 24f * dp
        val swags = 2
        val span = size.width / swags
        val wire = Path()
        val spacing = 30f * dp
        var index = 0
        for (s in 0 until swags) {
            val x0 = s * span - (if (s == 0) 8f * dp else 0f)
            val x1 = (s + 1) * span + (if (s == swags - 1) 8f * dp else 0f)
            val breathe = if (sway) 1f + 0.05f * sin(t * 0.55f + s * 1.9f) else 1f
            val sag = sagBase * breathe
            val shift = if (sway) sin(t * 0.42f + s) * 3f * dp else 0f
            fun yAt(u: Float) = top + sag * 4f * u * (1f - u) + shift * sin(u * PI.toFloat()) * 0.4f
            wire.moveTo(x0, yAt(0f))
            val steps = 24
            for (k in 1..steps) {
                val u = k / steps.toFloat()
                wire.lineTo(x0 + (x1 - x0) * u, yAt(u))
            }
            val n = ((x1 - x0) / spacing).toInt().coerceAtLeast(4)
            for (k in 1 until n) {
                val u = k / n.toFloat()
                val px = x0 + (x1 - x0) * u
                val py = yAt(u)
                // The bulb hangs plumb but swings a few degrees as the wire moves.
                val slope = sag * 4f * (1f - 2f * u) / (x1 - x0)
                val swing = (if (sway) sin(t * 1.1f + index * 0.9f) * 6f else 0f) + slope * 8f
                val colour = BULBS[index % BULBS.size]
                val level = when {
                    !twinkle -> 0.92f
                    else -> {
                        val wave = 0.5f + 0.5f * sin(t * 0.9f - index * 0.55f)
                        val own = if (index % 5 == 2) 0.5f + 0.5f * sin(t * 3.7f + index) else 1f
                        (0.45f + 0.55f * wave) * (0.6f + 0.4f * own)
                    }
                }
                bulb(Offset(px, py), colour, level, swing)
                index++
            }
        }
        drawPath(wire, WIRE, style = Stroke(width = 1.3f * dp, cap = StrokeCap.Round))
    }

    private fun DrawScope.bulb(at: Offset, colour: Color, level: Float, swing: Float) {
        val dp = density
        val centre = Offset(at.x, at.y + 6.5f * dp)
        val halo = 15f * dp
        drawCircle(
            Brush.radialGradient(
                listOf(colour.copy(alpha = 0.42f * level), colour.copy(alpha = 0.10f * level), Color.Transparent),
                centre,
                halo,
            ),
            radius = halo,
            center = centre,
        )
        rotate(swing, pivot = at) {
            // The socket, then the glass: a slim teardrop, its hot core paler than its rim.
            drawRect(WIRE, Offset(at.x - 1.4f * dp, at.y), Size(2.8f * dp, 2.6f * dp))
            val glass = Path().apply {
                moveTo(at.x - 2.2f * dp, at.y + 2.4f * dp)
                cubicTo(at.x - 3.6f * dp, at.y + 6f * dp, at.x - 2.2f * dp, at.y + 10f * dp, at.x, at.y + 10.6f * dp)
                cubicTo(at.x + 2.2f * dp, at.y + 10f * dp, at.x + 3.6f * dp, at.y + 6f * dp, at.x + 2.2f * dp, at.y + 2.4f * dp)
                close()
            }
            val dim = 0.55f + 0.45f * level
            drawPath(glass, colour.copy(alpha = dim))
            drawCircle(Color.White.copy(alpha = 0.55f * level), 1.1f * dp, Offset(at.x - 0.6f * dp, at.y + 5.6f * dp))
        }
    }

    companion object {
        val WIRE = Color(0xFF0B1A14)
        // Old-style C7 colours: warm white, holly berry, gold, holly green, a cool blue.
        val BULBS = arrayOf(
            Color(0xFFFFE9C4),
            Color(0xFFFF4D5E),
            Color(0xFFFFC65A),
            Color(0xFF5FD69A),
            Color(0xFF8EC8FF),
        )
    }
}
