package com.music.bitchord.ui.player

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.PlayerStyle
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.BitChordIcons
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/*
 * Mochy's other player styles (realidkroo/Mochy-Music, GPL-3.0): the Turntable, the Poster,
 * the Timeline, the Lyrics stage, the Big clock and the Click wheel. The looks are Mochy's;
 * the code is Sonara's own, drawn over the same song, scrub, lyrics and transport callbacks
 * the classic player and Flow use. See the branch in [NowPlayingScreen].
 */

/** Everything a style reads from the player and can ask it to do. */
internal class StyleDeck(
    val song: Song,
    val artRequest: ImageRequest?,
    val isPlaying: Boolean,
    val isLoading: Boolean,
    /** The playhead as a fraction, read where it is drawn. */
    val shown: () -> Float,
    val durationMs: Long,
    val onScrub: (Float) -> Unit,
    val onScrubFinished: () -> Unit,
    val lyrics: List<LyricLine>?,
    val lyricsLooking: Boolean,
    val playhead: LyricPlayhead,
    /** Null where this song can't be liked (signed out). */
    val liked: Boolean?,
    val onToggleLike: () -> Unit,
    val previousEnabled: Boolean,
    val nextEnabled: Boolean,
    val onPrevious: () -> Unit,
    val onPlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onOpenLyrics: () -> Unit,
    val onOpenQueue: () -> Unit,
    val onOpenMenu: () -> Unit,
    val onOpenArtist: () -> Unit,
    val showHandle: Boolean,
)

@Composable
internal fun MochyStylePlayer(style: PlayerStyle, deck: StyleDeck, modifier: Modifier = Modifier) {
    // Every style is laid out for an upright phone. In a wide window (the desktop, a tablet on
    // its side) it plays on an upright stage in the middle, the blurred cover filling the rest,
    // rather than a record bigger than the window or a wheel lost at its foot.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val stageWidth = minOf(maxWidth, maxHeight * STAGE_ASPECT)
        if (stageWidth < maxWidth * 0.92f) {
            StyleBackdrop(deck, Modifier) {}
            CompositionLocalProvider(LocalStyleStaged provides true) {
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .width(stageWidth)
                        .fillMaxHeight(),
                ) { StyleFace(style, deck, Modifier) }
            }
        } else {
            StyleFace(style, deck, Modifier)
        }
    }
}

/** Width over height of the upright stage a style plays on in a wide window. */
private const val STAGE_ASPECT = 0.62f

/** Inside a stage the window's backdrop already shows, so a style draws none of its own. */
private val LocalStyleStaged = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
private fun StyleFace(style: PlayerStyle, deck: StyleDeck, modifier: Modifier) {
    when (style) {
        PlayerStyle.TURNTABLE -> TurntableStyle(deck, modifier)
        PlayerStyle.POSTER -> PosterStyle(deck, modifier)
        PlayerStyle.TIMELINE -> TimelineStyle(deck, modifier, lyricsStage = false)
        PlayerStyle.LYRICS -> TimelineStyle(deck, modifier, lyricsStage = true)
        PlayerStyle.BEDSIDE -> BedsideStyle(deck, modifier)
        PlayerStyle.WHEEL -> WheelStyle(deck, modifier)
        // Drawn elsewhere: the classic sleeve and [FlowPlayerLayout].
        PlayerStyle.CLASSIC, PlayerStyle.FLOW -> Unit
    }
}

// ---- Turntable ----------------------------------------------------------------------------

/** 33⅓ turns a minute. */
private const val RECORD_DEGREES_PER_SECOND = 200f
private const val GROOVE_OUTER = 0.93f
private const val GROOVE_INNER = 0.47f

/**
 * A record player: the cover is the label of a record that turns while the song plays, and
 * the arm resting in its groove is the seek bar. It moves in as the song goes on; drag the
 * record to set the needle down somewhere else.
 */
@Composable
private fun TurntableStyle(deck: StyleDeck, modifier: Modifier) {
    val spin = rememberSpin(deck.isPlaying)
    StyleBackdrop(deck, modifier) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            StyleTopBar(deck)
            Spacer(Modifier.weight(0.4f))
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).padding(horizontal = 12.dp)) {
                val density = LocalDensity.current
                val w = with(density) { maxWidth.toPx() }
                val center = Offset(w * 0.45f, w * 0.5f)
                val radius = w * 0.42f
                val pivot = Offset(w * 0.9f, w * 0.14f)
                val labelSize = maxWidth * (0.42f * 0.84f)
                var dragging by remember { mutableStateOf(false) }
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(deck.durationMs) {
                            if (deck.durationMs <= 0) return@pointerInput
                            fun fraction(at: Offset): Float {
                                val d = (at - center).getDistance() / radius
                                return ((GROOVE_OUTER - d) / (GROOVE_OUTER - GROOVE_INNER)).coerceIn(0f, 1f)
                            }
                            detectDragGestures(
                                onDragStart = { dragging = true; deck.onScrub(fraction(it)) },
                                onDragEnd = { dragging = false; deck.onScrubFinished() },
                                onDragCancel = { dragging = false; deck.onScrubFinished() },
                            ) { change, _ -> deck.onScrub(fraction(change.position)) }
                        },
                ) {
                    // The record: black vinyl, its grooves, and a sheen that stays where the light is.
                    drawCircle(Color(0xFF0C0C0C), radius, center)
                    var r = radius * 0.98f
                    val step = 3.2.dp.toPx()
                    while (r > radius * 0.44f) {
                        drawCircle(Color.White.copy(alpha = 0.035f), r, center, style = Stroke(1f))
                        r -= step
                    }
                    drawCircle(
                        Brush.sweepGradient(
                            0f to Color.Transparent,
                            0.08f to Color.White.copy(alpha = 0.10f),
                            0.16f to Color.Transparent,
                            0.5f to Color.Transparent,
                            0.58f to Color.White.copy(alpha = 0.08f),
                            0.66f to Color.Transparent,
                            1f to Color.Transparent,
                            center = center,
                        ),
                        radius, center,
                    )
                    drawCircle(Color.White.copy(alpha = 0.08f), radius, center, style = Stroke(1.5f))
                }
                // The label: the cover, cut round, turning with the record.
                AsyncImage(
                    model = deck.artRequest ?: deck.song.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .offset { IntOffset((center.x - labelSize.toPx() / 2).roundToInt(), (center.y - labelSize.toPx() / 2).roundToInt()) }
                        .size(labelSize)
                        .graphicsLayer { rotationZ = spin() }
                        .clip(CircleShape),
                )
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Color(0xFF0C0C0C), 5.dp.toPx(), center)
                    drawCircle(Color.White.copy(alpha = 0.5f), 2.dp.toPx(), center)
                    // The arm: from its pivot to the groove the song has reached.
                    val played = deck.shown().coerceIn(0f, 1f)
                    val groove = radius * (GROOVE_OUTER - (GROOVE_OUTER - GROOVE_INNER) * played)
                    val toCenter = center - pivot
                    val span = toCenter.getDistance()
                    val length = span * 1.02f
                    val cosA = ((span * span + length * length - groove * groove) / (2 * span * length)).coerceIn(-1f, 1f)
                    // The solution that brings the arm down onto the record's right side, as a real one rests.
                    val heading = atan2(toCenter.y, toCenter.x) - acos(cosA)
                    val dir = Offset(cos(heading), sin(heading))
                    val needle = pivot + dir * length
                    val lift = if (dragging) 1.6f else 1f
                    drawLine(Color.Black.copy(alpha = 0.35f), pivot + Offset(6f, 10f), needle + Offset(6f, 10f) * lift, 7.dp.toPx(), StrokeCap.Round)
                    drawLine(Color(0xFF8A8A8A), pivot - dir * (length * 0.16f), pivot, 6.dp.toPx(), StrokeCap.Round)
                    drawCircle(Color(0xFF2C2C2C), 11.dp.toPx(), pivot - dir * (length * 0.17f))
                    drawLine(Color(0xFFD6D6D6), pivot, needle - dir * 14.dp.toPx(), 4.5.dp.toPx(), StrokeCap.Round)
                    drawLine(Color(0xFFE0E0E0), needle - dir * 18.dp.toPx(), needle, 11.dp.toPx(), StrokeCap.Round)
                    drawCircle(Color(0xFF333333), 18.dp.toPx(), pivot)
                    drawCircle(Color(0xFFB0B0B0), 8.dp.toPx(), pivot)
                }
            }
            Spacer(Modifier.weight(0.3f))
            StyleTitle(deck, Modifier.padding(horizontal = 28.dp))
            Spacer(Modifier.height(20.dp))
            StylePills(deck, Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(30.dp))
        }
    }
}

/** The record's angle, turning only while the song plays and resting where it stopped. */
@Composable
private fun rememberSpin(playing: Boolean): () -> Float {
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            angle = (angle + (now - last) / 1e9f * RECORD_DEGREES_PER_SECOND) % 360f
            last = now
        }
    }
    return { angle }
}

// ---- Poster -------------------------------------------------------------------------------

/**
 * The cover cut into a great circle swung in from the top left, the song's words performed
 * big under it and the title and artist small beneath them. The seek bar runs along the
 * circle's rim.
 */
@Composable
private fun PosterStyle(deck: StyleDeck, modifier: Modifier) {
    val line = rememberCurrentLine(deck)
    StyleBackdrop(deck, modifier) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val w = with(density) { maxWidth.toPx() }
            val coverHeight = maxWidth * 1.22f
            val big = (maxWidth.value * 0.11f).coerceIn(32f, 54f).sp
            val center = Offset(0.13f * w, 0.06f * w)
            val radius = 1.14f * w
            val rim = radius + with(density) { 12.dp.toPx() }
            // Where the rim crosses the screen's edges, in degrees clockwise from three o'clock.
            val rightEdge = Math.toDegrees(acos(((w - center.x) / rim).toDouble().coerceIn(-1.0, 1.0))).toFloat()
            val leftEdge = Math.toDegrees(acos(((0f - center.x) / rim).toDouble().coerceIn(-1.0, 1.0))).toFloat()
            AsyncImage(
                model = deck.artRequest ?: deck.song.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(coverHeight)
                    .clip(GenericShape { _, _ -> addOval(Rect(center, radius)) }),
            )
            var scrubbing by remember { mutableStateOf(false) }
            val glow by animateFloatAsState(if (scrubbing) 1f else 0f, tween(220), label = "posterRim")
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(coverHeight + 40.dp)
                    .pointerInput(deck.durationMs, rim) {
                        if (deck.durationMs <= 0) return@pointerInput
                        val reach = 40.dp.toPx()
                        fun fraction(at: Offset): Float {
                            val deg = Math.toDegrees(atan2((at.y - center.y).toDouble(), (at.x - center.x).toDouble())).toFloat()
                            return ((leftEdge - deg) / (leftEdge - rightEdge)).coerceIn(0f, 1f)
                        }
                        var onRim = false
                        detectDragGestures(
                            onDragStart = {
                                onRim = abs((it - center).getDistance() - rim) < reach
                                if (onRim) { scrubbing = true; deck.onScrub(fraction(it)) }
                            },
                            onDragEnd = { if (onRim) deck.onScrubFinished(); scrubbing = false },
                            onDragCancel = { if (onRim) deck.onScrubFinished(); scrubbing = false },
                        ) { change, _ -> if (onRim) deck.onScrub(fraction(change.position)) }
                    },
            ) {
                val sweep = leftEdge - rightEdge
                val topLeft = center - Offset(rim, rim)
                val box = Size(rim * 2, rim * 2)
                val stroke = (3.dp + 3.dp * glow).toPx()
                drawArc(Color.White.copy(alpha = 0.22f), leftEdge, -sweep, false, topLeft, box, style = Stroke(stroke, cap = StrokeCap.Round))
                val played = deck.shown().coerceIn(0f, 1f)
                drawArc(Color.White, leftEdge, -sweep * played, false, topLeft, box, style = Stroke(stroke, cap = StrokeCap.Round))
                val at = Math.toRadians((leftEdge - sweep * played).toDouble())
                drawCircle(Color.White, (6.dp + 3.dp * glow).toPx(), center + Offset(cos(at).toFloat(), sin(at).toFloat()) * rim)
            }
            Column(Modifier.fillMaxWidth().statusBarsPadding()) { StyleTopBar(deck, scrim = true) }
            Column(
                Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(top = (coverHeight + 34.dp).coerceAtMost(maxHeight * 0.62f), start = 28.dp, end = 22.dp + 56.dp + 16.dp, bottom = 34.dp),
            ) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    AnimatedContent(
                        targetState = line.text ?: deck.song.title,
                        transitionSpec = { (fadeIn(tween(260)) + slideInVertically(tween(320)) { it / 3 }) togetherWith fadeOut(tween(180)) },
                        label = "posterWords",
                    ) { words ->
                        Text(
                            text = words,
                            color = Color.White,
                            fontSize = big,
                            lineHeight = big * 1.04f,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (line.text != null) {
                    Text(deck.song.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    text = deck.song.artist,
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = deck.onOpenArtist),
                )
            }
            StylePills(
                deck,
                Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 22.dp, bottom = 34.dp),
                vertical = true,
            )
        }
    }
}

// ---- Timeline and Lyrics stage ------------------------------------------------------------

/**
 * The song as time: the screen split into what has played and what is left, the playhead the
 * line between them, the elapsed and total times riding either side of it in huge type. Drag
 * up or down to move it. As the Lyrics stage the current line is sung through, letter by
 * letter, at the top.
 */
@Composable
private fun TimelineStyle(deck: StyleDeck, modifier: Modifier, lyricsStage: Boolean) {
    StyleBackdrop(deck, modifier) {
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val density = LocalDensity.current
            val timeSize = (maxWidth.value * 0.185f).coerceIn(56f, 96f)
            val timeHeight = (timeSize * 1.12f).dp
            val stageHeight = maxHeight * 0.3f
            val headerHeight = if (lyricsStage) maxHeight * 0.3f + 64.dp else 56.dp + 76.dp
            val controlsHeight = 36.dp + 56.dp + 18.dp
            val lo = with(density) { (headerHeight + timeHeight).toPx() }
            val hi = with(density) { (maxHeight - controlsHeight - timeHeight).toPx() }.coerceAtLeast(lo)
            val line = { lo + (hi - lo) * deck.shown().coerceIn(0f, 1f) }
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(deck.durationMs, lo, hi) {
                        if (deck.durationMs <= 0) return@pointerInput
                        fun fraction(y: Float) = ((y - lo) / (hi - lo)).coerceIn(0f, 1f)
                        detectVerticalDragGestures(
                            onDragStart = { deck.onScrub(fraction(it.y)) },
                            onDragEnd = deck.onScrubFinished,
                            onDragCancel = deck.onScrubFinished,
                        ) { change, _ -> deck.onScrub(fraction(change.position.y)) }
                    },
            ) {
                val y = line()
                drawRect(Color.White.copy(alpha = 0.07f), size = Size(size.width, y))
                drawLine(Color.White, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
            }
            // In the theme's face, tabular so the digits don't jitter as they change.
            val timeStyle = androidx.compose.material3.MaterialTheme.typography.displayLarge.merge(
                TextStyle(fontSize = timeSize.sp, lineHeight = timeSize.sp, fontWeight = FontWeight.Bold, color = Color.White, fontFeatureSettings = "tnum", letterSpacing = 0.sp),
            )
            ElapsedTime(
                deck, timeStyle,
                Modifier.offset { IntOffset(24.dp.roundToPx(), (line() - timeHeight.toPx()).roundToInt()) },
            )
            Text(
                text = clockTime(deck.durationMs),
                style = timeStyle.copy(color = Color.White.copy(alpha = 0.78f)),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.offset { IntOffset(24.dp.roundToPx(), (line() + 4.dp.toPx()).roundToInt()) },
            )
            Column(Modifier.fillMaxWidth()) {
                StyleTopBar(deck)
                if (lyricsStage) {
                    SungLine(deck, Modifier.fillMaxWidth().height(stageHeight).padding(horizontal = 24.dp))
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp),
                    ) {
                        AsyncImage(
                            model = deck.artRequest ?: deck.song.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(60.dp).clip(RoundedCornerShape(15.dp)),
                        )
                        StyleTitle(deck, Modifier.padding(start = 14.dp), small = true)
                    }
                }
            }
            StylePills(deck, Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp))
        }
    }
}

/** The played time on its own, so the second ticking over recomposes this and nothing else. */
@Composable
private fun ElapsedTime(deck: StyleDeck, style: TextStyle, modifier: Modifier) {
    val seconds by remember(deck) { derivedStateOf { (deck.shown().coerceIn(0f, 1f) * deck.durationMs / 1000).toLong() } }
    Text(clockTime(seconds * 1000), style = style, maxLines = 1, softWrap = false, modifier = modifier)
}

/** The current line, huge, the letters already sung in white and the rest still faint. */
@Composable
private fun SungLine(deck: StyleDeck, modifier: Modifier) {
    val line = rememberCurrentLine(deck)
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        val text = line.text
        if (text == null) {
            Column {
                Text(deck.song.title, color = Color.White.copy(alpha = 0.55f), fontSize = 38.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (!deck.lyricsLooking) {
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(Res.string.no_lyrics_for_track), color = Color.White.copy(alpha = 0.55f), fontSize = 14.sp)
                }
            }
        } else {
            AnimatedContent(
                targetState = line.index,
                transitionSpec = { (fadeIn(tween(240)) + slideInVertically(tween(320)) { it / 4 }) togetherWith (fadeOut(tween(160)) + slideOutVertically(tween(240)) { -it / 4 }) },
                label = "stageLine",
            ) { index ->
                val shownText = deck.lyrics?.getOrNull(index)?.text.orEmpty()
                val sung = if (index == line.index) line.sungLetters else shownText.length
                Text(
                    text = sungText(shownText, sung),
                    fontSize = 42.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun sungText(text: String, sung: Int): AnnotatedString = buildAnnotatedString {
    val cut = sung.coerceIn(0, text.length)
    withStyle(SpanStyle(color = Color.White)) { append(text.substring(0, cut)) }
    withStyle(SpanStyle(color = Color.White.copy(alpha = 0.3f))) { append(text.substring(cut)) }
}

private class CurrentLine(val index: Int, val text: String?, val sungLetters: Int)

/**
 * The synced line being sung now and how many of its letters are through. Its own frame
 * clock runs between the player's readings, and it changes only when a letter does.
 */
@Composable
private fun rememberCurrentLine(deck: StyleDeck): CurrentLine {
    val lines = deck.lyrics?.takeIf { it.isNotEmpty() && it.any { line -> line.timeMs > 0 } }
    val playhead by rememberUpdatedState(deck.playhead)
    var now by remember { mutableLongStateOf(System.nanoTime()) }
    LaunchedEffect(deck.isPlaying, lines) {
        if (!deck.isPlaying || lines == null) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            now = System.nanoTime()
        }
    }
    val current by remember(lines) {
        derivedStateOf {
            if (lines == null) return@derivedStateOf CurrentLine(-1, null, 0)
            val sampled = playhead.sampledAtNanos
            val ahead = if (deck.isPlaying && sampled > 0) ((now - sampled) / 1_000_000L).coerceIn(0L, 2_000L) else 0L
            val position = playhead.positionMs + ahead
            val index = lines.indexOfLast { it.timeMs <= position && !it.isGap }
            if (index < 0) return@derivedStateOf CurrentLine(-1, null, 0)
            val at = lines[index]
            val end = at.sungUntilMs ?: lines.getOrNull(index + 1)?.timeMs ?: (at.timeMs + 4_000L)
            val through = ((position - at.timeMs).toFloat() / (end - at.timeMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
            CurrentLine(index, at.text, (at.text.length * through).roundToInt())
        }
    }
    return current
}

// ---- Big clock ----------------------------------------------------------------------------

/**
 * A big quiet clock for the nightstand, soft grey on black so it doesn't light the room,
 * the date under it and the song small at the foot. It drifts a little every minute so
 * nothing stays burned in one place.
 */
@Composable
private fun BedsideStyle(deck: StyleDeck, modifier: Modifier) {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(((60 - value.second) * 1000L).coerceAtLeast(500L))
        }
    }
    val locale = Locale.getDefault()
    val pattern = remember(locale) {
        java.time.format.DateTimeFormatterBuilder.getLocalizedDateTimePattern(
            null, FormatStyle.SHORT, java.time.chrono.IsoChronology.INSTANCE, locale,
        )
    }
    val twelveHour = 'a' in pattern
    val time = now.format(DateTimeFormatter.ofPattern(if (twelveHour) "h:mm" else "HH:mm", locale))
    val marker = if (twelveHour) now.format(DateTimeFormatter.ofPattern("a", locale)) else null
    val date = now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale))
    val drift = (now.minute % 5 - 2) * 6
    Box(modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            StyleTopBar(deck, dim = true)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val size = (maxWidth.value * 0.3f).coerceIn(72f, 160f).sp
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.Center).offset(x = drift.dp, y = (-drift).dp),
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(time, color = Color(0xFF9A9A9A), fontSize = size, lineHeight = size, fontWeight = FontWeight.Light, maxLines = 1, softWrap = false)
                        if (marker != null) {
                            Text(marker, color = Color(0xFF6A6A6A), fontSize = 18.sp, modifier = Modifier.padding(start = 6.dp, bottom = 18.dp))
                        }
                    }
                    Text(date, color = Color(0xFF6A6A6A), fontSize = 17.sp, fontWeight = FontWeight.Medium)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 18.dp, bottom = 28.dp),
            ) {
                AsyncImage(
                    model = deck.artRequest ?: deck.song.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).graphicsLayer { alpha = 0.7f },
                )
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(deck.song.title, color = Color(0xFF9A9A9A), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(deck.song.artist, color = Color(0xFF6A6A6A), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                StyleGlyph(
                    painter = painterResource(Res.drawable.ic_player_previous),
                    contentDescription = stringResource(Res.string.widget_previous),
                    onClick = deck.onPrevious,
                    enabled = deck.previousEnabled,
                    haptic = Haptic.SkipPrevious,
                    dim = true,
                )
                Spacer(Modifier.width(8.dp))
                StylePlay(deck, size = 48.dp, dim = true)
                Spacer(Modifier.width(8.dp))
                StyleGlyph(
                    painter = painterResource(Res.drawable.ic_player_next),
                    contentDescription = stringResource(Res.string.widget_next),
                    onClick = deck.onNext,
                    enabled = deck.nextEnabled,
                    haptic = Haptic.SkipNext,
                    dim = true,
                )
            }
        }
    }
}

// ---- Click wheel --------------------------------------------------------------------------

/** How much of the song one full turn of the wheel moves through. */
private const val WHEEL_TURN_FRACTION = 0.25f
private const val WHEEL_TICK_DEGREES = 15f

/**
 * A pocket player's face: a small screen with the cover, the song and its progress, and a
 * wheel under it. Run a finger round the wheel to move through the song; the four sides
 * are the menu, previous, next and play, and the centre opens the queue.
 */
@Composable
private fun WheelStyle(deck: StyleDeck, modifier: Modifier) {
    val haptics = rememberHaptics()
    StyleBackdrop(deck, modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        ) {
            StyleTopBar(deck)
            // The screen.
            Column(
                Modifier
                    .padding(horizontal = 26.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF1A1A1A))
                    .border(1.dp, Color(0xFF333333), RoundedCornerShape(22.dp))
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = deck.artRequest ?: deck.song.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.weight(0.45f).aspectRatio(1f).clip(RoundedCornerShape(10.dp)),
                    )
                    Column(Modifier.weight(0.55f).padding(start = 14.dp)) {
                        Text(deck.song.title, color = Color(0xFFE0E0E0), fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Text(deck.song.artist, color = Color(0xFFB0B0B0), fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        deck.song.albumName?.takeIf { it.isNotBlank() }?.let {
                            Text(it, color = Color(0xFF8A8A8A), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                    val r = size.height / 2
                    drawRoundRect(Color(0xFF333333), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
                    drawRoundRect(
                        Color(0xFFE0E0E0),
                        size = Size(size.width * deck.shown().coerceIn(0f, 1f), size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    ElapsedTime(deck, androidx.compose.material3.MaterialTheme.typography.labelMedium.merge(TextStyle(color = Color(0xFFB0B0B0), fontSize = 12.sp, fontFeatureSettings = "tnum")), Modifier.weight(1f))
                    Text(clockTime(deck.durationMs), color = Color(0xFFB0B0B0), fontSize = 12.sp)
                }
            }
            // The wheel.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val diameter = minOf(maxWidth * 0.74f, maxHeight * 0.92f)
                val current by rememberUpdatedState(deck.shown)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(diameter)
                        .clip(CircleShape)
                        .background(Color(0xFF2C2C2C))
                        .border(1.dp, Color(0xFF3A3A3A), CircleShape)
                        .pointerInput(deck.durationMs) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            var fraction = 0f
                            var lastAngle = 0f
                            var sinceTick = 0f
                            detectDragGestures(
                                onDragStart = {
                                    fraction = current().coerceIn(0f, 1f)
                                    lastAngle = Math.toDegrees(atan2((it.y - c.y).toDouble(), (it.x - c.x).toDouble())).toFloat()
                                    sinceTick = 0f
                                },
                                onDragEnd = { if (deck.durationMs > 0) deck.onScrubFinished() },
                                onDragCancel = { if (deck.durationMs > 0) deck.onScrubFinished() },
                            ) { change, _ ->
                                val angle = Math.toDegrees(atan2((change.position.y - c.y).toDouble(), (change.position.x - c.x).toDouble())).toFloat()
                                var delta = angle - lastAngle
                                if (delta > 180f) delta -= 360f
                                if (delta < -180f) delta += 360f
                                lastAngle = angle
                                sinceTick += delta
                                if (abs(sinceTick) >= WHEEL_TICK_DEGREES) {
                                    haptics.play(Haptic.Tick)
                                    sinceTick = 0f
                                }
                                if (deck.durationMs > 0) {
                                    fraction = (fraction + delta / 360f * WHEEL_TURN_FRACTION).coerceIn(0f, 1f)
                                    deck.onScrub(fraction)
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures { at ->
                                val c = Offset(size.width / 2f, size.height / 2f)
                                val d = at - c
                                if (d.getDistance() < size.width * 0.2f) return@detectTapGestures
                                val horizontal = abs(d.x) > abs(d.y)
                                when {
                                    horizontal && d.x < 0 -> if (deck.previousEnabled) { haptics.play(Haptic.SkipPrevious); deck.onPrevious() }
                                    horizontal -> if (deck.nextEnabled) { haptics.play(Haptic.SkipNext); deck.onNext() }
                                    d.y < 0 -> { haptics.play(Haptic.Tap); deck.onOpenMenu() }
                                    else -> { haptics.play(if (deck.isPlaying) Haptic.Pause else Haptic.Resume); deck.onPlayPause() }
                                }
                            }
                        },
                ) {
                    val mark = Color(0xFFB0B0B0)
                    Icon(rememberVectorPainter(Icons.Rounded.MoreHoriz), stringResource(Res.string.more), tint = mark, modifier = Modifier.align(Alignment.TopCenter).padding(top = diameter * 0.08f).size(26.dp))
                    Icon(painterResource(Res.drawable.ic_player_previous), stringResource(Res.string.widget_previous), tint = mark, modifier = Modifier.align(Alignment.CenterStart).padding(start = diameter * 0.08f).size(22.dp))
                    Icon(painterResource(Res.drawable.ic_player_next), stringResource(Res.string.widget_next), tint = mark, modifier = Modifier.align(Alignment.CenterEnd).padding(end = diameter * 0.08f).size(22.dp))
                    Icon(
                        painterResource(if (deck.isPlaying) Res.drawable.ic_player_pause else Res.drawable.ic_player_play),
                        stringResource(if (deck.isPlaying) Res.string.pause else Res.string.play),
                        tint = mark,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = diameter * 0.08f).size(20.dp),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(diameter * 0.38f)
                            .clip(CircleShape)
                            .background(Color(0xFF1A1A1A))
                            .border(1.dp, Color(0xFF333333), CircleShape)
                            .clickable { haptics.play(Haptic.Tap); deck.onOpenQueue() },
                    ) {
                        if (deck.isLoading) {
                            CircularProgressIndicator(color = mark, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                        } else {
                            Icon(rememberVectorPainter(BitChordIcons.Queue), stringResource(Res.string.queue), tint = mark, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }
    }
}

// ---- shared pieces ------------------------------------------------------------------------

/** The cover, blurred far out and darkened, behind a style; black where blur isn't drawn. */
@Composable
private fun StyleBackdrop(deck: StyleDeck, modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    if (LocalStyleStaged.current) {
        Box(modifier.fillMaxSize(), content = content)
        return
    }
    Box(modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            model = deck.artRequest ?: deck.song.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(80.dp).graphicsLayer { alpha = 0.85f },
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.66f)))
        content()
    }
}

/** The handle, and lyrics, queue and more at the top right, as Flow has them. */
@Composable
private fun StyleTopBar(deck: StyleDeck, scrim: Boolean = false, dim: Boolean = false) {
    Box(Modifier.fillMaxWidth().height(56.dp)) {
        if (deck.showHandle) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
                    .size(width = 36.dp, height = 5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = if (dim) 0.25f else 0.5f)),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp, top = 8.dp),
        ) {
            StyleGlyph(rememberVectorPainter(BitChordIcons.Lyrics), stringResource(Res.string.open_lyrics), deck.onOpenLyrics, scrim = scrim, dim = dim)
            StyleGlyph(rememberVectorPainter(BitChordIcons.Queue), stringResource(Res.string.queue), deck.onOpenQueue, scrim = scrim, dim = dim)
            StyleGlyph(rememberVectorPainter(Icons.Rounded.MoreHoriz), stringResource(Res.string.more), deck.onOpenMenu, scrim = scrim, dim = dim)
        }
    }
}

@Composable
private fun StyleTitle(deck: StyleDeck, modifier: Modifier = Modifier, small: Boolean = false) {
    Column(modifier) {
        Text(
            text = deck.song.title,
            color = Color.White,
            fontSize = if (small) 17.sp else 24.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = deck.song.artist,
            color = Color.White.copy(alpha = 0.62f),
            fontSize = if (small) 14.sp else 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable(onClick = deck.onOpenArtist),
        )
    }
}

/** Like, previous, play and next as Mochy's pills, in a row or a column. */
@Composable
private fun StylePills(deck: StyleDeck, modifier: Modifier = Modifier, vertical: Boolean = false) {
    val pills: @Composable () -> Unit = {
        deck.liked?.let { liked ->
            StyleGlyph(
                painter = rememberVectorPainter(if (liked) BitChordIcons.StarFilled else BitChordIcons.Star),
                contentDescription = stringResource(if (liked) Res.string.remove_from_liked else Res.string.like),
                onClick = deck.onToggleLike,
                haptic = if (liked) Haptic.ToggleOff else Haptic.ToggleOn,
                lit = liked,
                size = 52.dp,
            )
        }
        StyleGlyph(
            painter = painterResource(Res.drawable.ic_player_previous),
            contentDescription = stringResource(Res.string.widget_previous),
            onClick = deck.onPrevious,
            enabled = deck.previousEnabled,
            haptic = Haptic.SkipPrevious,
            size = 52.dp,
        )
        StylePlay(deck, size = 60.dp)
        StyleGlyph(
            painter = painterResource(Res.drawable.ic_player_next),
            contentDescription = stringResource(Res.string.widget_next),
            onClick = deck.onNext,
            enabled = deck.nextEnabled,
            haptic = Haptic.SkipNext,
            size = 52.dp,
        )
    }
    if (vertical) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) { pills() }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) { pills() }
    }
}

@Composable
private fun StyleGlyph(
    painter: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    haptic: Haptic = Haptic.Tap,
    lit: Boolean = false,
    size: Dp = 40.dp,
    scrim: Boolean = false,
    dim: Boolean = false,
) {
    val haptics = rememberHaptics()
    val ink = if (dim) Color(0xFF9A9A9A) else Color.White
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (scrim) Color.Black.copy(alpha = 0.32f) else ink.copy(alpha = if (lit) 0.3f else if (dim) 0.08f else 0.14f))
            .clickable(enabled = enabled) {
                haptics.play(haptic)
                onClick()
            },
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = ink.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(size * 0.46f),
        )
    }
}

@Composable
private fun StylePlay(deck: StyleDeck, size: Dp, dim: Boolean = false) {
    val haptics = rememberHaptics()
    val face = if (dim) Color(0xFF9A9A9A) else Color.White
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(face)
            .clickable {
                haptics.play(if (deck.isPlaying) Haptic.Pause else Haptic.Resume)
                deck.onPlayPause()
            },
    ) {
        if (deck.isLoading) {
            CircularProgressIndicator(color = Color.Black, strokeWidth = 2.5.dp, modifier = Modifier.size(size * 0.4f))
        } else {
            Icon(
                painter = painterResource(if (deck.isPlaying) Res.drawable.ic_player_pause else Res.drawable.ic_player_play),
                contentDescription = stringResource(if (deck.isPlaying) Res.string.pause else Res.string.play),
                tint = Color.Black,
                modifier = Modifier.size(size * 0.4f),
            )
        }
    }
}

private fun clockTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val seconds = ms / 1000
    return "%d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60)
}

