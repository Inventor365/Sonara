package com.music.bitchord.ui.encore

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.ic_logo
import com.music.bitchord.ui.theme.ThemeId
import com.music.bitchord.ui.theme.ThemeTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

/** The name of the screen Sonara shows after an update. A name, so the same in every language. */
const val ENCORE = "Encore"

private val StrongOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

/** How long the crowd stays on its feet, in seconds. After that nothing asks for another frame. */
private const val SHOW_SECONDS = 7f

/** The colours a look plays its encore in: three for the lights and paper, one for the crowd. */
internal class EncoreColours(val left: Color, val right: Color, val spark: Color, val crowd: Color, val floor: Color)

internal fun encoreColours(tokens: ThemeTokens): EncoreColours = when (tokens.id) {
    // Sonara's own three pinks are one light; an encore wants a warm side and a cool one.
    ThemeId.SONARA -> EncoreColours(Color(0xFFFF2D55), Color(0xFFFF8A5B), Color(0xFFFFE1C9), Color(0xFFFF4A6B), Color(0xFF2A0711))
    ThemeId.SPACE -> EncoreColours(Color(0xFFFFB454), Color(0xFFFF7A3D), Color(0xFFFFF1D6), Color(0xFFE79A45), Color(0xFF1A0F06))
    else -> EncoreColours(tokens.accent, tokens.accent2, tokens.accent3, tokens.accent, lerp(tokens.ink, tokens.accentDeep, 0.45f))
}

/**
 * Encore's stage: the lights swing in and find the mark, the crowd (Sonara's own equaliser)
 * jumps to its feet, paper goes up in the look's colours, and the name is sung in the way a
 * lyric is. It plays once and comes to rest; a tap on the stage asks for one more.
 *
 * With [still] (reduce motion) it is drawn at rest: lights up, crowd standing, no paper.
 */
@Composable
fun EncoreStage(
    tokens: ThemeTokens,
    titleStyle: TextStyle,
    modifier: Modifier = Modifier,
    still: Boolean = false,
    onReplay: () -> Unit = {},
) {
    val colours = remember(tokens) { encoreColours(tokens) }
    var show by remember { mutableIntStateOf(0) }
    val lights = remember { Animatable(if (still) 1f else 0f) }
    val mark = remember { Animatable(if (still) 1f else 0f) }
    val sung = remember { Animatable(if (still) 1f else 0f) }
    // Seconds since this show began; read only while drawing.
    val clock = remember { mutableFloatStateOf(if (still) SHOW_SECONDS else 0f) }
    LaunchedEffect(show, still) {
        if (still) {
            lights.snapTo(1f); mark.snapTo(1f); sung.snapTo(1f); clock.floatValue = SHOW_SECONDS
            return@LaunchedEffect
        }
        if (show == 0) lights.snapTo(0f)
        mark.snapTo(if (show == 0) 0f else 0.72f)
        sung.snapTo(0f)
        clock.floatValue = 0f
        launch { lights.animateTo(1f, tween(1_000, easing = StrongOut)) }
        launch { mark.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 170f)) }
        launch { sung.animateTo(1f, tween(1_150, delayMillis = 420, easing = LinearEasing)) }
        val start = withFrameNanos { it }
        while (clock.floatValue < SHOW_SECONDS) {
            clock.floatValue = withFrameNanos { (it - start) / 1_000_000_000f }.coerceAtMost(SHOW_SECONDS)
        }
    }
    val replay by rememberUpdatedState(onReplay)
    BoxWithConstraints(
        modifier
            .clipToBounds()
            // One more. Decoration, so it is not announced: everything it shows is in the text below.
            .pointerInput(still) { if (!still) detectTapGestures { show++; replay() } },
    ) {
        val tall = maxHeight
        val confetti = remember(tokens, show) { Confetti(tokens.id, colours, seed = 41L + show) }
        val beam = remember { Path() }
        Canvas(Modifier.fillMaxSize()) {
            val swing = lights.value
            drawSpot(beam, from = Offset(size.width * 0.06f, -size.height * 0.08f), startDegrees = 34f, swing = swing, colour = colours.left)
            drawSpot(beam, from = Offset(size.width * 0.94f, -size.height * 0.08f), startDegrees = -34f, swing = swing, colour = colours.right)
            drawCrowd(clock.floatValue, colours, risen = swing)
            drawRings(clock.floatValue, colours.spark, Offset(size.width / 2f, size.height * MARK_Y))
        }
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = tall * (MARK_Y - 0.115f)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painterResource(Res.drawable.ic_logo),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .height(tall * 0.17f)
                    .aspectRatio(730f / 484f)
                    .graphicsLayer {
                        val s = 0.55f + 0.45f * mark.value
                        scaleX = s
                        scaleY = s
                        alpha = (mark.value * 1.6f).coerceIn(0f, 1f)
                    },
            )
            Spacer(Modifier.height(tall * 0.05f))
            SungTitle(titleStyle, progress = { sung.value })
        }
        Canvas(Modifier.fillMaxSize()) { confetti.draw(this, clock.floatValue) }
    }
}

/** Where the mark's middle sits, as a share of the stage's height. */
private const val MARK_Y = 0.34f

/** "Encore", filled from left to right as it is sung, over its own unlit letters. */
@Composable
private fun SungTitle(style: TextStyle, progress: () -> Float) {
    Text(
        ENCORE,
        style = style,
        color = Color.White,
        maxLines = 1,
        modifier = Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithSweep(progress)
            // Room inside the layer for a script face's last letter, which leans past its own width.
            .padding(horizontal = 16.dp),
    )
}

private fun Modifier.drawWithSweep(progress: () -> Float): Modifier = drawWithContent {
    drawContent()
    val edge = progress() * 1.25f
    drawRect(
        Brush.horizontalGradient(
            (edge - 0.25f).coerceIn(0f, 1f) to Color.White,
            edge.coerceIn(0f, 1f) to Color.White.copy(alpha = if (edge >= 1.25f) 1f else 0.24f),
        ),
        blendMode = BlendMode.DstIn,
    )
}

/** A beam from a lamp over the stage, soft along both edges, swinging until it rests on the mark. */
private fun DrawScope.drawSpot(path: Path, from: Offset, startDegrees: Float, swing: Float, colour: Color) {
    val target = Offset(size.width / 2f, size.height * MARK_Y)
    val dx = target.x - from.x
    val dy = target.y - from.y
    val reach = kotlin.math.hypot(dx, dy)
    val along = Offset(dx / reach, dy / reach)
    val across = Offset(-along.y, along.x)
    val length = reach * 2.1f
    rotate(startDegrees * (1f - swing), pivot = from) {
        // Three nested cones: brightest down the middle, so the edge falls away rather than ending.
        for ((spread, alpha) in BeamLayers) {
            val half = size.minDimension * spread
            val tip = size.minDimension * 0.012f
            val end = Offset(from.x + along.x * length, from.y + along.y * length)
            path.reset()
            path.moveTo(from.x + across.x * tip, from.y + across.y * tip)
            path.lineTo(end.x + across.x * half, end.y + across.y * half)
            path.lineTo(end.x - across.x * half, end.y - across.y * half)
            path.lineTo(from.x - across.x * tip, from.y - across.y * tip)
            path.close()
            drawPath(
                path,
                Brush.linearGradient(
                    0f to colour.copy(alpha = alpha * swing),
                    0.5f to colour.copy(alpha = alpha * 0.55f * swing),
                    1f to colour.copy(alpha = 0f),
                    start = from,
                    end = end,
                ),
                blendMode = BlendMode.Plus,
            )
        }
    }
    val pool = size.minDimension * 0.42f
    drawCircle(
        Brush.radialGradient(listOf(colour.copy(alpha = 0.26f * swing), Color.Transparent), center = target, radius = pool),
        radius = pool,
        center = target,
        blendMode = BlendMode.Plus,
    )
}

private val BeamLayers = listOf(0.44f to 0.10f, 0.32f to 0.12f, 0.19f to 0.14f)

/** Sonara's mark is sound going outward; so is the moment the band walks back on. */
private fun DrawScope.drawRings(t: Float, colour: Color, centre: Offset) {
    for (i in 0 until 3) {
        val age = (t - 0.18f - i * 0.17f) / 1.25f
        if (age <= 0f || age >= 1f) continue
        val out = 1f - (1f - age) * (1f - age) * (1f - age)
        drawCircle(
            colour.copy(alpha = 0.42f * (1f - age)),
            radius = size.minDimension * (0.14f + 0.52f * out),
            center = centre,
            style = Stroke(width = (2.6f - 1.8f * age).dp.toPx()),
        )
    }
}

/**
 * The crowd: a row of rounded bars along the foot of the stage, as an equaliser. They jump
 * together on each beat while the show is on, louder toward the middle, and settle standing.
 */
private fun DrawScope.drawCrowd(t: Float, colours: EncoreColours, risen: Float) {
    val slot = max(9.dp.toPx(), size.width / 46f)
    val count = (size.width / slot).toInt()
    val inset = (size.width - count * slot) / 2f
    val width = slot * 0.52f
    val tallest = size.height * 0.30f
    val energy = (1f - t / SHOW_SECONDS).coerceIn(0f, 1f)
    val beat = BEATS_PER_SECOND * 2f * PI.toFloat()
    for (i in 0 until count) {
        val u = if (count > 1) i / (count - 1f) else 0.5f
        // Everyone is a different height.
        val own = 0.34f + 0.30f * fract(sin(i * 12.9898f) * 43758.547f)
        val hall = 0.62f + 0.38f * sin(u * PI.toFloat())
        val jump = max(0f, sin(t * beat + i * 0.42f)) * 0.42f * energy + 0.10f * sin(t * beat * 0.5f + i * 1.7f) * energy
        val h = tallest * hall * (own + jump) * risen
        val left = inset + i * slot + (slot - width) / 2f
        drawRoundRect(
            Brush.verticalGradient(
                listOf(colours.crowd.copy(alpha = 0.95f), colours.floor),
                startY = size.height - h,
                endY = size.height,
            ),
            topLeft = Offset(left, size.height - h),
            size = Size(width, h + width),
            cornerRadius = CornerRadius(width / 2f),
        )
    }
}

private const val BEATS_PER_SECOND = 2.1f

private fun fract(x: Float) = x - kotlin.math.floor(x)

/**
 * The paper that goes up: strips and dots in the look's colours, snow for Christmas and Winter,
 * embers for Doom, stars for Space. Seeded and a pure function of time.
 */
private class Confetti(private val look: ThemeId, private val colours: EncoreColours, seed: Long) {
    private val rnd = java.util.Random(seed)
    private val pieces = List(PIECES) { i ->
        val fromLeft = i % 2 == 0
        Piece(
            x = if (fromLeft) 0.02f else 0.98f,
            vx = (0.14f + 0.62f * rnd.nextFloat()) * if (fromLeft) 1f else -1f,
            vy = -(0.95f + 0.95f * rnd.nextFloat()),
            spin = (rnd.nextFloat() - 0.5f) * 900f,
            turn = rnd.nextFloat() * 360f,
            size = 0.7f + 0.8f * rnd.nextFloat(),
            delay = 0.30f + 0.22f * rnd.nextFloat(),
            flutter = rnd.nextFloat() * 6.28f,
            colour = rnd.nextInt(4),
        )
    }

    fun draw(scope: DrawScope, t: Float) = with(scope) {
        if (t <= 0f || t >= SHOW_SECONDS) return@with
        val round = look == ThemeId.CHRISTMAS || look == ThemeId.WINTER || look == ThemeId.SPACE || look == ThemeId.DOOM
        for (p in pieces) {
            val age = t - p.delay
            if (age <= 0f) continue
            // Thrown hard, slowed by the air, then drifting down.
            val drag = 1f - kotlin.math.exp(-2.1f * age)
            val x = (p.x + p.vx * drag * 0.86f + 0.012f * sin(age * 3.2f + p.flutter)) * size.width
            val y = (0.92f + p.vy * drag * 0.62f + 0.10f * age + 0.035f * age * age) * size.height
            if (y > size.height * 1.05f) continue
            val alpha = ((SHOW_SECONDS - t) / 1.6f).coerceIn(0f, 1f) * 0.95f
            val colour = when (p.colour) {
                0 -> colours.left
                1 -> colours.right
                2 -> colours.spark
                else -> Color.White
            }
            if (round) {
                val r = p.size * 2.3f * density
                val soft = if (look == ThemeId.DOOM) 0.55f + 0.45f * sin(age * 9f + p.flutter) else 1f
                drawCircle(colour.copy(alpha = alpha * 0.22f * soft), r * 2.2f, Offset(x, y))
                drawCircle(colour.copy(alpha = alpha * soft), r, Offset(x, y))
            } else {
                // A strip turning over: its height is how much of it faces us.
                val face = 0.25f + 0.75f * kotlin.math.abs(cos(age * 5.5f + p.flutter))
                val w = p.size * 4.2f * density
                val h = p.size * 8.4f * density * face
                rotate(p.turn + p.spin * drag, pivot = Offset(x, y)) {
                    drawRoundRect(colour.copy(alpha = alpha), Offset(x - w / 2f, y - h / 2f), Size(w, h), CornerRadius(density))
                }
            }
        }
    }

    private class Piece(
        val x: Float, val vx: Float, val vy: Float, val spin: Float, val turn: Float,
        val size: Float, val delay: Float, val flutter: Float, val colour: Int,
    )

    private companion object {
        const val PIECES = 84
    }
}
