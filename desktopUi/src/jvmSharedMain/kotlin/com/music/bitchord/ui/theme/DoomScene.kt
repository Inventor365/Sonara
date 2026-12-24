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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.music.bitchord.sharedui.resources.*
import org.jetbrains.compose.resources.imageResource
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.PI
import kotlin.math.sin

/** Doom's painted plates; see scripts/doom/render_backplates.py. */
@Composable
fun rememberDoomArt(): WinterArt {
    val sky = imageResource(Res.drawable.doom_storm_sky)
    val land = imageResource(Res.drawable.doom_storm_land)
    return remember(sky, land) { WinterArt(sky, land) }
}

/**
 * Doomsday over the top of every page, under the content. Back to front —
 *
 * 1. the sky plate: storm cloud lit emerald around an eclipsed sun, the horizon burning;
 * 2. the corona breathing and its streamers turning, slowly ([effects].aurora);
 * 3. lightning: a forked bolt to the plain every 4–9 s, the sky flashing behind the citadel, and
 *    sheet lightning glowing inside the cloud between strikes (aurora, moving);
 * 4. the citadel, a far city in the haze and the burning ruins (plate); the citadel's windows
 *    pulsing, the fires flickering, two banks of mist drifting across the plain at their own pace,
 *    and ravens wheeling round the tallest spire (aurora, moving);
 * 5. embers rising off the fires ([effects].stars) and ash falling ([effects].snow).
 *
 * With [ThemeEffects.moving] false, all of it holds still: no flash, no embers, no ash.
 */
@Composable
fun DoomScene(
    effects: ThemeEffects,
    time: State<Float>,
    snowScale: Float,
    background: Color,
    modifier: Modifier = Modifier,
) {
    val art = rememberDoomArt()
    Box(modifier.fillMaxWidth().aspectRatio(DOOM_ASPECT)) {
        Image(art.sky, null, Modifier.fillMaxSize().skyDropped(), contentScale = ContentScale.FillBounds)
        if (effects.aurora) {
            val storm = remember { Storm() }
            // The lightning strikes the plain, so it isn't lowered with the sky; and it goes under the
            // eclipse, or a flash would wash the black sun grey.
            if (effects.moving) Canvas(Modifier.fillMaxSize().graphicsLayer()) { storm.drawLightning(this, time.value) }
            Canvas(Modifier.fillMaxSize().skyDropped()) { storm.drawEclipse(this, time.value, effects.moving) }
        }
        if (effects.aurora && effects.moving) {
            val ravens = remember { Ravens() }
            // Behind the citadel's spires as they pass round the far side, so drawn under the land.
            Canvas(Modifier.fillMaxSize().graphicsLayer()) { ravens.draw(this, time.value, far = true) }
        }
        Image(art.land, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val t = time.value
            drawWindows(t, effects.moving)
            drawFires(t, effects.moving)
            if (effects.aurora && effects.moving) drawMist(t)
        }
        if (effects.aurora && effects.moving) {
            val ravens = remember { Ravens() }
            Canvas(Modifier.fillMaxSize().graphicsLayer()) { ravens.draw(this, time.value, far = false) }
        }
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(0.80f to Color.Transparent, 1f to background))
        }
        if (effects.moving && snowScale > 0f) {
            if (effects.stars) {
                val embers = remember(snowScale) {
                    DepthFlakes(snowScale * 0.5f, 1667, Color(0xFFFF8A3A), max = 70, rise = true, speed = 0.8f, alphas = floatArrayOf(0.55f, 0.75f, 0.28f))
                }
                Canvas(Modifier.fillMaxSize().graphicsLayer()) { embers.draw(this, time.value, flicker = true) }
            }
            if (effects.snow) {
                val ash = remember(snowScale) {
                    DepthFlakes(snowScale * 0.7f, 1668, Color(0xFFA8ADA6), max = 90, speed = 0.55f, alphas = floatArrayOf(0.30f, 0.45f, 0.16f))
                }
                Canvas(Modifier.fillMaxSize().graphicsLayer()) { ash.draw(this, time.value) }
            }
        }
    }
}

private const val DOOM_ASPECT = 1080f / 1380f
private const val ECLIPSE_X = 0.575f
private const val ECLIPSE_Y = 0.118f
private const val ECLIPSE_R = 0.042f
private const val HORIZON = 0.585f

/** The citadel's lit windows, x and y as shares of the plate, from the plate script. */
private val WINDOWS = floatArrayOf(
    0.6287f, 0.4218f,
    0.6319f, 0.4334f,
    0.7023f, 0.3984f,
    0.7024f, 0.4100f,
    0.6980f, 0.4331f,
    0.6951f, 0.4447f,
    0.7757f, 0.3416f,
    0.7666f, 0.3531f,
    0.7677f, 0.3763f,
    0.7643f, 0.3995f,
    0.7627f, 0.4227f,
    0.7715f, 0.4343f,
    0.7668f, 0.4459f,
    0.8302f, 0.3668f,
    0.8298f, 0.3784f,
    0.8376f, 0.4016f,
    0.8363f, 0.4363f,
    0.8282f, 0.4479f,
    0.9552f, 0.3981f,
    0.9625f, 0.4097f,
    1.0006f, 0.4234f,
    0.9890f, 0.4350f,
)

/** Each window glows and fades on its own slow beat, as if something inside were breathing. */
private fun DrawScope.drawWindows(t: Float, moving: Boolean) {
    var i = 0
    while (i < WINDOWS.size) {
        val c = Offset(WINDOWS[i] * size.width, WINDOWS[i + 1] * size.height)
        val k = i / 2
        val level = if (moving) 0.55f + 0.45f * sin(t * (0.6f + (k % 4) * 0.13f) + k * 1.7f) else 0.8f
        val r = 7f * density
        drawCircle(
            Brush.radialGradient(listOf(EMERALD.copy(alpha = 0.40f * level), Color.Transparent), c, r),
            radius = r,
            center = c,
        )
        i += 2
    }
}

private val EMERALD = Color(0xFF2BE07F)

/** The fires at the ruins' feet, x and y as shares of the plate, from the plate script. */
private val FIRES = floatArrayOf(
    0.0968f, 0.5850f,
    0.1327f, 0.5850f,
    0.2431f, 0.5850f,
    0.3398f, 0.5850f,
    0.3803f, 0.5850f,
    0.5792f, 0.5850f,
)

/** Each fire breathes on two beats at once, so no two flicker alike and none in a loop you can see. */
private fun DrawScope.drawFires(t: Float, moving: Boolean) {
    var i = 0
    while (i < FIRES.size) {
        val k = i / 2
        val c = Offset(FIRES[i] * size.width, FIRES[i + 1] * size.height)
        val flick = if (moving) 0.62f + 0.22f * sin(t * (7.1f + k) + k * 2.3f) + 0.16f * sin(t * (12.7f + k * 0.6f) + k) else 0.8f
        val r = size.width * 0.045f * (0.85f + 0.3f * flick)
        drawOval(
            Brush.radialGradient(listOf(Color(0xFFFF8A3A).copy(alpha = 0.34f * flick), Color(0xFFFF4A1A).copy(alpha = 0.10f * flick), Color.Transparent), c, r),
            topLeft = Offset(c.x - r, c.y - r * 0.55f),
            size = androidx.compose.ui.geometry.Size(r * 2f, r * 1.1f),
        )
        i += 2
    }
}

/**
 * Two banks of mist across the plain, the near one faster: depth you feel rather than see. Each is
 * a row of soft ellipses that wraps round, so it never ends.
 */
private fun DrawScope.drawMist(t: Float) {
    val w = size.width
    val h = size.height
    for (bank in 0..1) {
        val y = h * (HORIZON + 0.010f + bank * 0.030f)
        val speed = if (bank == 0) 0.0035f else 0.0080f
        val alpha = if (bank == 0) 0.10f else 0.14f
        val rw = w * (0.30f + bank * 0.10f)
        val rh = h * (0.016f + bank * 0.010f)
        for (k in 0..4) {
            var x = ((k * 0.27f + t * speed + bank * 0.13f) % 1.35f) - 0.20f
            x *= w
            drawOval(
                Brush.radialGradient(listOf(Color(0xFF6C6C62).copy(alpha = alpha), Color.Transparent), Offset(x, y), rw / 2),
                topLeft = Offset(x - rw / 2, y - rh / 2),
                size = androidx.compose.ui.geometry.Size(rw, rh),
            )
        }
    }
}

/**
 * Ravens wheeling round the tallest spire on tilted orbits: on the near half of each orbit they are
 * drawn in front of the citadel, on the far half behind it ([far]). Wings beat, then glide.
 */
private class Ravens {
    private val wing = Path()

    fun draw(scope: DrawScope, t: Float, far: Boolean) = with(scope) {
        val cx = size.width * 0.765f
        val cy = size.height * 0.300f
        for (i in 0 until COUNT) {
            val speed = 0.20f + i * 0.035f
            val a = t * speed + i * (6.2832f / COUNT)
            val behind = sin(a) < 0f
            if (behind != far) continue
            val rx = size.width * (0.07f + 0.018f * (i % 3))
            val ry = size.height * (0.018f + 0.006f * (i % 2))
            val p = Offset(cx + cos(a) * rx, cy + sin(a) * ry - size.height * 0.012f * i)
            // Nearer looks bigger: the orbit's front is a touch larger than its back.
            val scale = size.width * 0.0105f * (0.85f + 0.25f * (sin(a) + 1f) / 2f)
            val beat = sin(t * 9f + i * 1.3f)
            val flap = if (sin(t * 0.8f + i) > 0.2f) beat * 0.55f else 0.12f
            wing.reset()
            wing.moveTo(p.x - scale, p.y - scale * flap)
            wing.quadraticTo(p.x - scale * 0.4f, p.y - scale * 0.15f, p.x, p.y + scale * 0.12f)
            wing.quadraticTo(p.x + scale * 0.4f, p.y - scale * 0.15f, p.x + scale, p.y - scale * flap)
            drawPath(wing, Color(0xFF050707).copy(alpha = if (far) 0.75f else 0.92f), style = Stroke(width = scale * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    companion object {
        const val COUNT = 5
    }
}

/** The eclipse's corona and the lightning. */
private class Storm {
    private val starts = FloatArray(80)
    private val period: Float
    private val bolt = Path()
    private val branch = Path()

    init {
        val rnd = java.util.Random(13)
        var at = 4f
        for (i in starts.indices) {
            starts[i] = at
            at += 4f + rnd.nextFloat() * 5f
        }
        period = at
    }

    fun drawEclipse(scope: DrawScope, t: Float, moving: Boolean) = with(scope) {
        val w = size.width
        val h = size.height
        val c = Offset(ECLIPSE_X * w, ECLIPSE_Y * h)
        val r = ECLIPSE_R * w
        // The corona breathes, and its streamers turn a degree or two a second.
        val breathe = if (moving) 0.85f + 0.15f * sin(t * 0.7f) else 1f
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFF7CFFC4).copy(alpha = 0.22f * breathe), Color(0xFF2BE07F).copy(alpha = 0.06f), Color.Transparent), c, r * 5f),
            radius = r * 5f,
            center = c,
        )
        val spin = if (moving) t * 0.03f else 0f
        for (k in 0 until 14) {
            val a = spin + k * (6.2832f / 14) + sin(k * 2.3f) * 0.2f
            val len = r * (2.2f + 1.4f * ((k * 7) % 5) / 4f) * breathe
            drawLine(
                Brush.linearGradient(listOf(Color(0xFFCFFFE6).copy(alpha = 0.30f), Color.Transparent), Offset(c.x + cos(a) * r, c.y + sin(a) * r), Offset(c.x + cos(a) * len, c.y + sin(a) * len)),
                Offset(c.x + cos(a) * r * 1.05f, c.y + sin(a) * r * 1.05f),
                Offset(c.x + cos(a) * len, c.y + sin(a) * len),
                strokeWidth = r * 0.10f,
                cap = StrokeCap.Round,
            )
        }
        // Re-ink the disc over the streamers' roots.
        drawCircle(Color(0xFF010202), r * 0.985f, c)
    }

    fun drawLightning(scope: DrawScope, t: Float) = with(scope) {
        val w = size.width
        val h = size.height
        // Sheet lightning: the cloud lit from inside, somewhere over the plain, every couple of
        // seconds; no bolt, just a soft glow that swells and goes.
        run {
            val beat = 2.6f
            val n = floor(t / beat)
            val rs = java.util.Random(n.toLong() * 104729L + 17)
            val since = t - n * beat - rs.nextFloat() * 1.2f
            if (since in 0f..0.5f) {
                val g = (sin(since / 0.5f * PI.toFloat()) * (0.5f + 0.5f * rs.nextFloat())).coerceAtLeast(0f)
                val sc = Offset(w * (0.05f + rs.nextFloat() * 0.9f), h * (0.10f + rs.nextFloat() * 0.28f))
                val sr = w * (0.18f + rs.nextFloat() * 0.16f)
                drawOval(
                    Brush.radialGradient(listOf(Color(0xFFBFFFE0).copy(alpha = 0.20f * g), Color(0xFF2BE07F).copy(alpha = 0.06f * g), Color.Transparent), sc, sr),
                    topLeft = Offset(sc.x - sr, sc.y - sr * 0.6f),
                    size = androidx.compose.ui.geometry.Size(sr * 2f, sr * 1.2f),
                )
            }
        }
        val local = t % period
        val index = starts.indexOfFirst { local >= it && local < it + STRIKE_S }
        if (index < 0) return@with
        val since = local - starts[index]
        // Two flickers and a fade: how a strike looks from far off.
        val flash = (exp(-since * 9f) + 0.7f * exp(-((since - 0.16f) * 14f).let { it * it })).coerceIn(0f, 1f)
        drawRect(Color(0xFFBFFFE0).copy(alpha = 0.30f * flash))
        val rnd = java.util.Random(index * 7919L + 3)
        val x0 = w * (0.08f + rnd.nextFloat() * 0.44f)
        val y0 = h * (0.10f + rnd.nextFloat() * 0.08f)
        val y1 = h * HORIZON
        bolt.reset()
        branch.reset()
        bolt.moveTo(x0, y0)
        var x = x0
        var y = y0
        val steps = 14
        for (s in 1..steps) {
            y = y0 + (y1 - y0) * s / steps
            x += (rnd.nextFloat() - 0.5f) * w * 0.05f
            bolt.lineTo(x, y)
            if (s == 5 || s == 9) {
                branch.moveTo(x, y)
                var bx = x
                var by = y
                val dir = if (rnd.nextBoolean()) 1f else -1f
                for (b in 1..4) {
                    bx += dir * w * (0.015f + rnd.nextFloat() * 0.02f)
                    by += h * 0.018f
                    branch.lineTo(bx, by)
                }
            }
        }
        val a = flash
        drawPath(bolt, Color(0xFF7CFFC4).copy(alpha = 0.22f * a), style = Stroke(width = 14f * density, join = StrokeJoin.Round))
        drawPath(bolt, Color(0xFF7CFFC4).copy(alpha = 0.45f * a), style = Stroke(width = 6f * density, join = StrokeJoin.Round))
        drawPath(bolt, Color.White.copy(alpha = a), style = Stroke(width = 2.0f * density, join = StrokeJoin.Round))
        drawPath(branch, Color(0xFFDFFFF0).copy(alpha = 0.75f * a), style = Stroke(width = 1.2f * density, join = StrokeJoin.Round))
    }

    companion object {
        const val STRIKE_S = 0.9f
    }
}
