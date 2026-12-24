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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.music.bitchord.sharedui.resources.*
import org.jetbrains.compose.resources.imageResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Vice's painted plates; see scripts/vice/render_backplates.py. */
@Composable
fun rememberViceArt(): WinterArt {
    val sky = imageResource(Res.drawable.vice_dusk_sky)
    val land = imageResource(Res.drawable.vice_dusk_land)
    return remember(sky, land) { WinterArt(sky, land) }
}

/**
 * Ocean Drive at dusk over the top of every page, under the content. Back to front —
 *
 * 1. the sky plate: indigo into magenta and coral, stratus lit from below, the sun half set;
 * 2. the first stars, twinkling ([effects].stars);
 * 3. now and then a small plane towing a banner along the top (stars, moving);
 * 4. the sea, turquoise where it meets the sky, the beach hotels, Ocean Drive's lamps and a pastel
 *    lifeguard stand (plate); pelicans gliding over now and then (stars, moving);
 * 5. the sun's road shimmering on the water, the hotels' neon, one tube stuttering, cars' lights
 *    running both ways along Ocean Drive and, every half minute or so, a speedboat cutting across
 *    the sun's road with its wake opening behind it ([effects].aurora — Vice's switch for its lights);
 * 6. the palms framing the page, their fronds swaying ([effects].snow — its switch for the breeze).
 *
 * With [ThemeEffects.moving] false, all of it holds still and the neon burns steady.
 */
@Composable
fun ViceScene(
    effects: ThemeEffects,
    time: State<Float>,
    background: Color,
    modifier: Modifier = Modifier,
) {
    val art = rememberViceArt()
    val measurer = rememberTextMeasurer()
    Box(modifier.fillMaxWidth().aspectRatio(VICE_ASPECT)) {
        Image(art.sky, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        if (effects.stars) {
            val stars = remember { SkyStars(46, 1984, 0.24f, arrayOf(Color(0xFFFFE6F6), Color(0xFFE8E2FF), Color(0xFFFFF4E0))) }
            val plane = remember { BannerPlane(measurer) }
            val pelicans = remember { Pelicans() }
            Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                val t = time.value
                stars.draw(this, t, twinkle = effects.moving)
                if (effects.moving) {
                    plane.draw(this, t)
                    pelicans.draw(this, t)
                }
            }
        }
        Image(art.land, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        val lights = remember { ViceLights() }
        Canvas(Modifier.fillMaxSize().graphicsLayer()) { lights.draw(this, time.value, live = effects.moving && effects.aurora) }
        if (effects.moving && effects.aurora) {
            val drive = remember { OceanDrive() }
            Canvas(Modifier.fillMaxSize().graphicsLayer()) { drive.draw(this, time.value) }
        }
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(0.80f to Color.Transparent, 1f to background))
            // Dusk gathers on the side the greeting is on: a second line of it reaches down into the
            // brightest band of the sky, which white type can't be read on. The sun keeps its side.
            val corner = Offset(size.width * 0.12f, size.height * 0.36f)
            val reach = size.width * 0.78f
            drawCircle(
                Brush.radialGradient(0f to DUSK.copy(alpha = 0.66f), 0.5f to DUSK.copy(alpha = 0.44f), 1f to DUSK.copy(alpha = 0f), center = corner, radius = reach),
                radius = reach,
                center = corner,
            )
        }
        val palms = remember { Palms() }
        Canvas(Modifier.fillMaxSize().graphicsLayer()) { palms.draw(this, time.value, sway = effects.moving && effects.snow) }
    }
}

/** For the look's previews (picker, welcome): the plates and the palms, still. */
internal fun DrawScope.drawViceStill(art: WinterArt) {
    drawWinterArt(art)
    StillPalms.draw(this, 0f, sway = false)
}

private val StillPalms = Palms()

private val DUSK = Color(0xFF22062F)
private const val VICE_ASPECT = 1080f / 1380f
private const val SUN_X = 0.64f
private const val HORIZON = 0.512f

/** The hotels' neon: x0, y0, x1, y1 (shares of the plate) and a colour, from the plate script. */
private val NEON = floatArrayOf(
    0.0257f, 0.4321f, 0.0257f, 0.4705f, 0f,
    -0.0109f, 0.4673f, 0.0623f, 0.4673f, 1f,
    0.0839f, 0.4777f, 0.1402f, 0.4777f, 2f,
    0.2179f, 0.4651f, 0.2179f, 0.4945f, 3f,
    0.1675f, 0.4900f, 0.2683f, 0.4900f, 0f,
    0.3427f, 0.5217f, 0.3427f, 0.5346f, 1f,
    0.3042f, 0.5312f, 0.3812f, 0.5312f, 2f,
    0.4118f, 0.5354f, 0.4785f, 0.5354f, 3f,
    0.5488f, 0.5413f, 0.5488f, 0.5488f, 0f,
    0.5044f, 0.5448f, 0.5932f, 0.5448f, 1f,
)

/** Ocean Drive's two lanes, along the hotels' feet (the plate script's ROAD_Y). */
private const val ROAD_Y = 0.566f

/**
 * Life on the water's edge: cars' lights both ways along Ocean Drive — headlamps warm white at the
 * front, tail lamps red behind — and the speedboat, a silhouette with a running light, its bow
 * throwing spray and its wake opening in a V that fades behind it. A pure function of time.
 */
private class OceanDrive {
    private val phase = FloatArray(CARS)
    private val speed = FloatArray(CARS)
    private val boatStarts = FloatArray(30)
    private val boatPeriod: Float
    private val hull = Path()

    init {
        val rnd = java.util.Random(1985)
        for (i in 0 until CARS) {
            phase[i] = rnd.nextFloat()
            speed[i] = (0.018f + rnd.nextFloat() * 0.016f) * if (i % 2 == 0) 1f else -1f
        }
        var at = 5f
        for (i in boatStarts.indices) {
            boatStarts[i] = at
            at += 22f + rnd.nextFloat() * 16f
        }
        boatPeriod = at
    }

    fun draw(scope: DrawScope, t: Float) = with(scope) {
        val w = size.width
        val h = size.height
        val end = 0.54f
        for (i in 0 until CARS) {
            val dir = if (speed[i] > 0f) 1f else -1f
            val u = ((phase[i] + t * speed[i]) % 1f + 1f) % 1f
            val x = (-0.04f + u * (end + 0.08f)) * w
            val y = h * (ROAD_Y + if (dir > 0f) 0.0024f else -0.0006f)
            val len = w * 0.016f
            val head = Offset(x + dir * len / 2, y)
            val tail = Offset(x - dir * len / 2, y)
            // The far end of the drive narrows into the beach; lights fade as they reach it.
            val fade = ((end - x / w) / 0.06f).coerceIn(0f, 1f) * (x / w / 0.03f).coerceIn(0f, 1f)
            if (fade <= 0f) continue
            drawLine(Color(0xFF1A0A22).copy(alpha = 0.8f * fade), tail, head, strokeWidth = 2.6f * density, cap = StrokeCap.Round)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF2D6).copy(alpha = 0.55f * fade), Color.Transparent), head, 6f * density), 6f * density, head)
            drawCircle(Color(0xFFFFF6E6).copy(alpha = fade), 1.1f * density, head)
            drawCircle(Color(0xFFFF2E4E).copy(alpha = 0.85f * fade), 0.9f * density, tail)
        }
        // The speedboat.
        val local = t % boatPeriod
        val start = boatStarts.firstOrNull { local >= it && local < it + BOAT_S } ?: return@with
        val u = (local - start) / BOAT_S
        val bx = w * (1.06f - 0.56f * u)
        val by = h * (HORIZON + 0.022f)
        val bl = w * 0.034f
        // The wake: two lines opening behind the stern, foam fading with distance.
        for (k in 1..14) {
            val back = k * bl * 0.55f
            val spread = k * h * 0.0011f
            val a = (1f - k / 15f) * 0.35f
            drawCircle(Color.White.copy(alpha = a), (1.2f - k * 0.05f).coerceAtLeast(0.4f) * density, Offset(bx + bl * 0.5f + back, by + spread))
            drawCircle(Color.White.copy(alpha = a * 0.8f), (1.0f - k * 0.05f).coerceAtLeast(0.4f) * density, Offset(bx + bl * 0.5f + back, by - spread * 0.4f))
        }
        hull.reset()
        hull.moveTo(bx - bl * 0.5f, by - bl * 0.05f)
        hull.lineTo(bx + bl * 0.5f, by - bl * 0.12f)
        hull.lineTo(bx + bl * 0.45f, by + bl * 0.06f)
        hull.lineTo(bx - bl * 0.38f, by + bl * 0.06f)
        hull.close()
        hull.moveTo(bx - bl * 0.05f, by - bl * 0.10f)
        hull.lineTo(bx + bl * 0.10f, by - bl * 0.26f)
        hull.lineTo(bx + bl * 0.30f, by - bl * 0.26f)
        hull.lineTo(bx + bl * 0.32f, by - bl * 0.11f)
        hull.close()
        drawPath(hull, Color(0xFF14081C))
        // Spray off the bow, and the running light.
        drawCircle(Color.White.copy(alpha = 0.55f + 0.25f * sin(t * 17f)), 1.6f * density, Offset(bx - bl * 0.52f, by - bl * 0.02f))
        drawCircle(Color(0xFF7FF4F6), 1.0f * density, Offset(bx + bl * 0.2f, by - bl * 0.30f))
    }

    companion object {
        const val CARS = 9
        const val BOAT_S = 16f
    }
}

/**
 * A line of pelicans gliding over the bay, low and unhurried: a few slow beats, then a long glide,
 * every 30–50 s. Silhouettes in the dusk's plum.
 */
private class Pelicans {
    private val starts = FloatArray(30)
    private val period: Float
    private val wing = Path()

    init {
        val rnd = java.util.Random(1958)
        var at = 12f
        for (i in starts.indices) {
            starts[i] = at
            at += 30f + rnd.nextFloat() * 20f
        }
        period = at
    }

    fun draw(scope: DrawScope, t: Float) = with(scope) {
        val local = t % period
        val start = starts.firstOrNull { local >= it && local < it + FLIGHT_S } ?: return@with
        val u = (local - start) / FLIGHT_S
        val w = size.width
        val h = size.height
        for (i in 0 until COUNT) {
            // A loose echelon: each bird a little behind and below the one ahead.
            val x = w * (-0.12f + 1.26f * u - i * 0.045f)
            val y = h * (0.300f + i * 0.010f + 0.006f * sin(u * 6f + i))
            val sz = w * 0.016f
            val beat = if (sin(t * 0.9f - i * 0.5f) > 0.4f) sin(t * 5f - i * 0.6f) * 0.45f else 0.05f
            wing.reset()
            wing.moveTo(x - sz, y - sz * beat)
            wing.quadraticTo(x - sz * 0.45f, y - sz * 0.25f, x, y)
            wing.quadraticTo(x + sz * 0.45f, y - sz * 0.25f, x + sz, y - sz * beat)
            drawPath(wing, Color(0xFF2A0F34).copy(alpha = 0.85f), style = Stroke(width = sz * 0.20f, cap = StrokeCap.Round))
            drawCircle(Color(0xFF2A0F34).copy(alpha = 0.85f), sz * 0.14f, Offset(x + sz * 0.12f, y + sz * 0.02f))
        }
    }

    companion object {
        const val COUNT = 5
        const val FLIGHT_S = 22f
    }
}

private val NEON_COLOURS = arrayOf(Color(0xFFFF3EA5), Color(0xFF2DE2E6), Color(0xFFFF8A3D), Color(0xFFB978FF))

/** The neon tubes and the shimmer on the sun's road. */
private class ViceLights {
    private val gx = FloatArray(GLINTS)
    private val gy = FloatArray(GLINTS)
    private val gw = FloatArray(GLINTS)
    private val gp = FloatArray(GLINTS)

    init {
        val rnd = java.util.Random(305)
        for (i in 0 until GLINTS) {
            val depth = rnd.nextFloat()
            gy[i] = HORIZON + 0.004f + depth * depth * 0.10f
            // The road widens toward the viewer.
            gx[i] = SUN_X + (rnd.nextFloat() - 0.5f) * (0.08f + depth * 0.30f)
            gw[i] = 0.006f + depth * 0.03f
            gp[i] = rnd.nextFloat() * 6.283f
        }
    }

    fun draw(scope: DrawScope, t: Float, live: Boolean) = with(scope) {
        val w = size.width
        val h = size.height
        for (i in 0 until GLINTS) {
            val a = if (live) (0.5f + 0.5f * sin(t * (2.2f + (i % 5) * 0.4f) + gp[i])).let { it * it } else 0.45f
            val y = gy[i] * h
            val x = gx[i] * w
            drawLine(GLINT.copy(alpha = 0.75f * a), Offset(x - gw[i] * w, y), Offset(x + gw[i] * w, y), strokeWidth = 1.1f * density, cap = StrokeCap.Round)
        }
        var k = 0
        while (k < NEON.size) {
            val c = NEON_COLOURS[NEON[k + 4].toInt() % NEON_COLOURS.size]
            val index = k / 5
            // A steady hum, and one tube on the blink, as old neon is.
            val level = when {
                !live -> 0.9f
                index == 3 -> if (((t * 7f).toInt() * 2654435761L ushr 7) % 5L == 0L) 0.15f else 0.95f
                else -> 0.86f + 0.14f * sin(t * 1.3f + index)
            }
            val a = Offset(NEON[k] * w, NEON[k + 1] * h)
            val b = Offset(NEON[k + 2] * w, NEON[k + 3] * h)
            drawLine(c.copy(alpha = 0.22f * level), a, b, strokeWidth = 6f * density, cap = StrokeCap.Round)
            drawLine(c.copy(alpha = 0.95f * level), a, b, strokeWidth = 1.2f * density, cap = StrokeCap.Round)
            k += 5
        }
    }

    companion object {
        const val GLINTS = 70
        val GLINT = Color(0xFFFFD9A6)
    }
}

/**
 * Palms framing the page, in silhouette against the dusk: a curved, tapering trunk with ring
 * marks and a crown of feathered fronds that droop at the tips. In a breeze each frond lifts and
 * falls on its own phase and the crown leans a little.
 */
private class Palms {
    private val trunk = Path()
    private val fronds = Path()
    private val bodies = Path()

    fun draw(scope: DrawScope, t: Float, sway: Boolean) = with(scope) {
        for (p in PALMS) palm(p, t, sway)
    }

    private fun DrawScope.palm(p: FloatArray, t: Float, sway: Boolean) {
        val w = size.width
        val h = size.height
        val base = Offset(p[0] * w, p[1] * h)
        val lean = if (sway) sin(t * 0.55f + p[0] * 9f) * 0.004f * w else 0f
        val crown = Offset(p[2] * w + lean, p[3] * h)
        val scale = p[4] * w
        // The trunk: a gentle curve, wide at the foot, slim under the crown.
        val ctrl = Offset((base.x + crown.x) / 2f + (crown.x - base.x) * 0.25f + scale * 0.25f * p[5], (base.y + crown.y) / 2f)
        trunk.reset()
        val steps = 18
        val left = ArrayList<Offset>(steps + 1)
        val right = ArrayList<Offset>(steps + 1)
        for (i in 0..steps) {
            val u = i / steps.toFloat()
            val q = quad(base, ctrl, crown, u)
            val tangent = quadTangent(base, ctrl, crown, u)
            val len = kotlin.math.sqrt(tangent.x * tangent.x + tangent.y * tangent.y).coerceAtLeast(1e-3f)
            val nx = -tangent.y / len
            val ny = tangent.x / len
            val half = scale * (0.060f - 0.032f * u)
            left.add(Offset(q.x + nx * half, q.y + ny * half))
            right.add(Offset(q.x - nx * half, q.y - ny * half))
        }
        trunk.moveTo(left[0].x, left[0].y)
        for (o in left) trunk.lineTo(o.x, o.y)
        for (o in right.asReversed()) trunk.lineTo(o.x, o.y)
        trunk.close()
        drawPath(trunk, SILHOUETTE)
        // Ring marks down the trunk, catching a little of the sunset on the sunward side.
        for (i in 2 until steps step 1) {
            val a = left[i]
            val b = right[i]
            drawLine(RIM.copy(alpha = 0.22f), a, Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f), strokeWidth = 0.8f * density)
        }
        // The crown.
        fronds.reset()
        bodies.reset()
        val n = 12
        for (f in 0 until n) {
            val base0 = -PI.toFloat() * 0.98f + f * (PI.toFloat() * 1.96f / (n - 1))
            val flutter = if (sway) sin(t * (0.9f + (f % 3) * 0.17f) + f * 1.3f + p[0] * 5f) * 0.07f else 0f
            val angle = base0 + flutter
            val length = scale * (0.78f + 0.22f * ((f * 37) % 7) / 6f)
            frond(crown, angle, length, sway, t, f)
        }
        drawPath(bodies, SILHOUETTE)
        drawPath(fronds, SILHOUETTE, style = Stroke(width = (1.3f + p[4] * 6f) * density, cap = StrokeCap.Round))
        drawCircle(SILHOUETTE, scale * 0.06f, crown)
    }

    /**
     * One frond: a spine that arcs out and droops, a slim filled body along it, and leaflets swept
     * back from both edges, dense enough to read as one feathered silhouette.
     */
    private fun DrawScope.frond(origin: Offset, angle: Float, length: Float, sway: Boolean, t: Float, f: Int) {
        val dir = Offset(cos(angle), sin(angle))
        // Gravity: the further out, the more it hangs.
        val droop = length * (0.38f + 0.25f * (1f - kotlin.math.abs(dir.y)))
        val end = Offset(origin.x + dir.x * length, origin.y + dir.y * length * 0.50f + droop)
        val mid = Offset(origin.x + dir.x * length * 0.55f, origin.y + dir.y * length * 0.55f - length * 0.12f)
        val leaves = 22
        val left = ArrayList<Offset>(leaves + 1)
        val right = ArrayList<Offset>(leaves + 1)
        for (i in 0..leaves) {
            val u = i / leaves.toFloat()
            val q = quad(origin, mid, end, u)
            val tg = quadTangent(origin, mid, end, u)
            val len = kotlin.math.sqrt(tg.x * tg.x + tg.y * tg.y).coerceAtLeast(1e-3f)
            val tx = tg.x / len
            val ty = tg.y / len
            val half = length * 0.035f * (1f - u * 0.85f)
            left.add(Offset(q.x - ty * half, q.y + tx * half))
            right.add(Offset(q.x + ty * half, q.y - tx * half))
            if (i < 2) continue
            // Leaflets: longest mid-frond, swept back toward the crown and hanging under gravity.
            val leaf = length * 0.24f * kotlin.math.sin(PI.toFloat() * (0.15f + 0.85f * u)).coerceAtLeast(0.2f)
            val ripple = if (sway) sin(t * 2.6f + i * 0.7f + f) * 0.10f else 0f
            for (side in intArrayOf(-1, 1)) {
                val nx = -ty * side
                val ny = tx * side
                val lx = q.x + (nx * 0.70f - tx * 0.62f) * leaf
                val ly = q.y + (ny * 0.70f - ty * 0.62f + 0.55f + ripple) * leaf
                fronds.moveTo(q.x, q.y)
                fronds.lineTo(lx, ly)
            }
        }
        bodies.moveTo(left[0].x, left[0].y)
        for (o in left) bodies.lineTo(o.x, o.y)
        for (o in right.asReversed()) bodies.lineTo(o.x, o.y)
        bodies.close()
    }

    companion object {
        /** base x, base y, crown x, crown y, size (of the width), trunk bow; shares of the plate. */
        val PALMS = listOf(
            floatArrayOf(0.02f, 1.02f, 0.03f, 0.34f, 0.30f, 1f),
            floatArrayOf(1.05f, 1.00f, 0.99f, 0.14f, 0.27f, -1f),
            floatArrayOf(0.95f, 0.80f, 0.85f, 0.425f, 0.16f, -0.6f),
        )
        val SILHOUETTE = Color(0xFF0A0514)
        val RIM = Color(0xFFFF8A9A)
    }
}

private fun quad(a: Offset, b: Offset, c: Offset, u: Float): Offset {
    val v = 1f - u
    return Offset(v * v * a.x + 2 * v * u * b.x + u * u * c.x, v * v * a.y + 2 * v * u * b.y + u * u * c.y)
}

private fun quadTangent(a: Offset, b: Offset, c: Offset, u: Float): Offset =
    Offset(2 * (1 - u) * (b.x - a.x) + 2 * u * (c.x - b.x), 2 * (1 - u) * (b.y - a.y) + 2 * u * (c.y - b.y))

/**
 * A small plane towing a banner along the top of the page, as they do over Miami Beach: one
 * every 50–80 s (the first after 6 s), a blinking light on its tail, the banner rippling.
 */
private class BannerPlane(private val measurer: TextMeasurer) {
    private val starts = FloatArray(40)
    private val period: Float
    private val body = Path()
    private val banner = Path()

    init {
        val rnd = java.util.Random(808)
        var at = 6f
        for (i in starts.indices) {
            starts[i] = at
            at += 50f + rnd.nextFloat() * 30f
        }
        period = at
    }

    fun draw(scope: DrawScope, t: Float) = with(scope) {
        val local = t % period
        val start = starts.firstOrNull { local >= it && local < it + FLIGHT_S } ?: return@with
        val u = (local - start) / FLIGHT_S
        val dp = density
        val x = -size.width * 0.35f + size.width * 1.7f * u
        val y = size.height * 0.085f + sin(u * 5f) * 2f * dp
        // The plane, heading right.
        body.reset()
        body.moveTo(x + 9f * dp, y)
        body.lineTo(x - 7f * dp, y - 1.6f * dp)
        body.lineTo(x - 9f * dp, y - 4.5f * dp)
        body.lineTo(x - 10f * dp, y + 0.4f * dp)
        body.lineTo(x - 7f * dp, y + 1.6f * dp)
        body.close()
        drawPath(body, PLANE)
        drawLine(PLANE, Offset(x + 1f * dp, y - 0.4f * dp), Offset(x - 2.5f * dp, y + 3.2f * dp), strokeWidth = 1.4f * dp)
        if (((t * 2.2f).toInt() % 2) == 0) drawCircle(Color(0xFFFF3B3B), 1.1f * dp, Offset(x - 9.5f * dp, y - 4.2f * dp))
        // The tow line and the banner behind it.
        val bw = 64f * dp
        val bh = 10f * dp
        val bx = x - 22f * dp - bw
        drawLine(PLANE.copy(alpha = 0.7f), Offset(x - 10f * dp, y), Offset(bx + bw, y), strokeWidth = 0.6f * dp)
        banner.reset()
        val segs = 12
        for (i in 0..segs) {
            val s = i / segs.toFloat()
            val wave = sin(t * 9f - s * 6f) * 1.2f * dp * s
            val px = bx + bw * (1f - s)
            if (i == 0) banner.moveTo(px, y - bh / 2 + wave) else banner.lineTo(px, y - bh / 2 + wave)
        }
        for (i in segs downTo 0) {
            val s = i / segs.toFloat()
            val wave = sin(t * 9f - s * 6f) * 1.2f * dp * s
            banner.lineTo(bx + bw * (1f - s), y + bh / 2 + wave)
        }
        banner.close()
        drawPath(banner, BANNER)
        val text = measurer.measure("SONARA", TextStyle(color = Color(0xFFE0287F), fontSize = 7.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp))
        drawText(text, topLeft = Offset(bx + (bw - text.size.width) / 2f, y - text.size.height / 2f))
    }

    companion object {
        const val FLIGHT_S = 16f
        val PLANE = Color(0xFF1A0B26)
        val BANNER = Color(0xFFFFF1E2)
    }
}
