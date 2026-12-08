package com.music.bitchord.ui.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.Song
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.BitChordIcons
import java.util.Locale
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The Flow player style: the cover fills the screen, the lyrics run large over
 * its lower half, and the controls stand in a column down the right. The idea
 * is Mochy's flow-lyrics skin (realidkroo/Mochy-Music, GPL-3.0); the code is
 * Sonara's own and reuses its lyrics panel, scrub and transport callbacks.
 *
 * The lyrics button raises the lyrics over the cover (Flow's lyrics screen);
 * the queue opens the classic player's panel, and closing it comes back here.
 * See the branch in [NowPlayingScreen].
 */
@Composable
internal fun FlowPlayerLayout(
    song: Song,
    artRequest: ImageRequest?,
    isPlaying: Boolean,
    isLoading: Boolean,
    /** The playhead as a fraction, read where it is drawn — see [PlayerScrub.shown]. */
    shown: () -> Float,
    durationMs: Long,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    lyrics: List<LyricLine>?,
    lyricsLooking: Boolean,
    playhead: LyricPlayhead,
    onSeekToLine: (Long) -> Unit,
    /** Null where this song can't be liked (signed out). */
    liked: Boolean?,
    onToggleLike: () -> Unit,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    /** What plays after this, for the card under the raised lyrics. */
    nextSong: Song?,
    onOpenLyricsSource: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenArtist: () -> Unit,
    showHandle: Boolean,
    modifier: Modifier = Modifier,
) {
    // The lyrics screen: the lyrics rise over the cover, which darkens under
    // them; the song moves up into a header and what's next takes its place.
    var lyricsUp by rememberSaveable { mutableStateOf(false) }
    PlayerBackHandler(enabled = lyricsUp) { lyricsUp = false }
    val up by animateFloatAsState(
        targetValue = if (lyricsUp) 1f else 0f,
        animationSpec = tween(520, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
        label = "flowLyricsUp",
    )
    Box(modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            model = artRequest ?: song.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Light at the top for the status bar, clear over the face of the cover,
        // then deepening under the lyrics so white type reads on any sleeve.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.42f),
                        0.16f to Color.Transparent,
                        0.36f to Color.Black.copy(alpha = 0.18f),
                        0.58f to Color.Black.copy(alpha = 0.66f),
                        1f to Color.Black.copy(alpha = 0.9f),
                    ),
                ),
        )
        // Over the whole cover once the lyrics are up.
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = up }.background(Color.Black.copy(alpha = 0.55f)))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(56.dp)) {
                if (showHandle) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                            .size(width = 36.dp, height = 5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.White.copy(alpha = 0.5f)),
                    )
                }
                if (up > 0.01f) {
                    FlowHeader(
                        song = song,
                        artRequest = artRequest,
                        onOpenArtist = onOpenArtist,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 20.dp, top = 8.dp, end = 170.dp)
                            .graphicsLayer {
                                alpha = up
                                translationY = (1f - up) * 24.dp.toPx()
                            },
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp, top = 8.dp),
                ) {
                    if (lyricsUp) {
                        FlowGlyph(
                            painter = rememberVectorPainter(Icons.Rounded.Tune),
                            contentDescription = stringResource(Res.string.choose_lyrics_provider),
                            onClick = onOpenLyricsSource,
                        )
                    }
                    FlowGlyph(
                        painter = rememberVectorPainter(BitChordIcons.Lyrics),
                        contentDescription = stringResource(Res.string.open_lyrics),
                        onClick = { lyricsUp = !lyricsUp },
                        lit = lyricsUp,
                    )
                    if (!lyricsUp) {
                        FlowGlyph(
                            painter = rememberVectorPainter(BitChordIcons.Queue),
                            contentDescription = stringResource(Res.string.queue),
                            onClick = onOpenQueue,
                        )
                    }
                    FlowGlyph(
                        painter = rememberVectorPainter(Icons.Rounded.MoreHoriz),
                        contentDescription = stringResource(Res.string.more),
                        onClick = onOpenMenu,
                    )
                }
            }
            // The cover's own face, left clear, and given up as the lyrics rise.
            Spacer(Modifier.weight(0.5f * (1f - up) + 0.0001f))
            FlowProgressArc(
                shown = shown,
                durationMs = durationMs,
                onScrub = onScrub,
                onScrubFinished = onScrubFinished,
                modifier = Modifier.fillMaxWidth().height(78.dp),
            )
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Box(Modifier.weight(1f).fillMaxWidth().fadedEdges()) {
                        if (!lyrics.isNullOrEmpty()) {
                            LyricsPanel(
                                lines = lyrics,
                                trackKey = song.videoId,
                                playhead = playhead,
                                looking = lyricsLooking,
                                isPlaying = isPlaying,
                                onSeekToLine = onSeekToLine,
                                controlsOpen = true,
                                onRevealControls = {},
                                onHideControls = {},
                                // Inside the fade's layer, which clips: the glow
                                // needs the margin to spill into.
                                modifier = Modifier.fillMaxSize().padding(start = 24.dp),
                            )
                        } else if (!lyricsLooking) {
                            // Nothing to sing along to: the title takes the lyrics' place.
                            Text(
                                text = song.title,
                                color = Color.White,
                                fontSize = 38.sp,
                                lineHeight = 42.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 24.dp, end = 8.dp, top = 12.dp),
                            )
                        }
                    }
                    Crossfade(
                        targetState = lyricsUp && nextSong != null,
                        animationSpec = tween(320),
                        label = "flowFoot",
                        modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 22.dp),
                    ) { showNext ->
                        if (showNext && nextSong != null) {
                            FlowNextCard(nextSong, enabled = nextEnabled, onClick = onNext)
                        } else {
                            Column(Modifier.padding(start = 4.dp)) {
                                Text(
                                    text = song.artist,
                                    color = Color.White.copy(alpha = 0.66f),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = onOpenArtist,
                                    ),
                                )
                                Text(
                                    text = song.title,
                                    color = Color.White,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.Bottom),
                    modifier = Modifier.width(84.dp).fillMaxHeight().padding(bottom = 24.dp),
                ) {
                    if (liked != null) {
                        FlowGlyph(
                            painter = rememberVectorPainter(if (liked) BitChordIcons.StarFilled else BitChordIcons.Star),
                            contentDescription = stringResource(if (liked) Res.string.remove_from_liked else Res.string.like),
                            onClick = onToggleLike,
                            haptic = if (liked) Haptic.ToggleOff else Haptic.ToggleOn,
                            lit = liked,
                        )
                    }
                    FlowGlyph(
                        painter = painterResource(Res.drawable.ic_player_previous),
                        contentDescription = stringResource(Res.string.widget_previous),
                        onClick = onPrevious,
                        enabled = previousEnabled,
                        haptic = Haptic.SkipPrevious,
                        size = 48.dp,
                    )
                    FlowPlayDisc(isPlaying = isPlaying, isLoading = isLoading, onClick = onPlayPause)
                    FlowGlyph(
                        painter = painterResource(Res.drawable.ic_player_next),
                        contentDescription = stringResource(Res.string.widget_next),
                        onClick = onNext,
                        enabled = nextEnabled,
                        haptic = Haptic.SkipNext,
                        size = 48.dp,
                    )
                }
            }
        }
    }
}

// The song, small, at the top of the lyrics screen.
@Composable
private fun FlowHeader(song: Song, artRequest: ImageRequest?, onOpenArtist: () -> Unit, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        AsyncImage(
            model = artRequest ?: song.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)),
        )
        Column(Modifier.padding(start = 10.dp)) {
            Text(song.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                song.artist,
                color = Color.White.copy(alpha = 0.66f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpenArtist,
                ),
            )
        }
    }
}

// What plays next, under the raised lyrics; a tap goes to it.
@Composable
private fun FlowNextCard(next: Song, enabled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(8.dp),
    ) {
        AsyncImage(
            model = next.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)),
        )
        Column(Modifier.padding(start = 10.dp)) {
            Text(stringResource(Res.string.up_next), color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, maxLines = 1)
            Text(
                "${next.title} · ${next.artist}",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// The lyrics fade in under the arc and out above the title, rather than being cut off.
private fun Modifier.fadedEdges(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.08f to Color.Black,
                0.88f to Color.Black,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

@Composable
private fun FlowGlyph(
    painter: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    haptic: Haptic = Haptic.Tap,
    lit: Boolean = false,
    size: Dp = 40.dp,
) {
    val haptics = rememberHaptics()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (lit) 0.3f else 0.14f))
            .clickable(enabled = enabled) {
                haptics.play(haptic)
                onClick()
            },
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(size * 0.46f),
        )
    }
}

@Composable
private fun FlowPlayDisc(isPlaying: Boolean, isLoading: Boolean, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(60.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable {
                haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                onClick()
            },
    ) {
        if (isLoading) {
            CircularProgressIndicator(color = Color.Black, strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
        } else {
            Icon(
                painter = painterResource(if (isPlaying) Res.drawable.ic_player_pause else Res.drawable.ic_player_play),
                contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                tint = Color.Black,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** Where the arc runs, as fractions of its box: low on the left, curving up into the right edge. */
private const val ARC_START_Y = 0.62f
private const val ARC_END_Y = 0.3f
private val ARC_INSET = 24.dp

/**
 * The seek bar, bent into a curve that rises into the right edge. Drag or tap
 * along it to seek; the fraction is taken across its width, which is what a
 * finger moving along it means.
 */
@Composable
private fun FlowProgressArc(
    shown: () -> Float,
    durationMs: Long,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    val inset = ARC_INSET.toPx()
                    fun fraction(x: Float) = ((x - inset) / (size.width - inset * 2)).coerceIn(0f, 1f)
                    detectTapGestures { offset ->
                        onScrub(fraction(offset.x))
                        onScrubFinished()
                    }
                }
                .pointerInput(Unit) {
                    val inset = ARC_INSET.toPx()
                    fun fraction(x: Float) = ((x - inset) / (size.width - inset * 2)).coerceIn(0f, 1f)
                    detectHorizontalDragGestures(
                        onDragStart = { onScrub(fraction(it.x)) },
                        onDragEnd = onScrubFinished,
                        onDragCancel = onScrubFinished,
                    ) { change, _ -> onScrub(fraction(change.position.x)) }
                },
        ) {
            val inset = ARC_INSET.toPx()
            val start = Offset(inset, size.height * ARC_START_Y)
            val end = Offset(size.width - inset, size.height * ARC_END_Y)
            val path = Path().apply {
                moveTo(start.x, start.y)
                quadraticTo(size.width * 0.74f, size.height * 0.7f, end.x, end.y)
            }
            val stroke = 3.dp.toPx()
            drawPath(path, Color.White.copy(alpha = 0.28f), style = Stroke(stroke, cap = StrokeCap.Round))
            val measure = PathMeasure().apply { setPath(path, false) }
            val played = measure.length * shown().coerceIn(0f, 1f)
            val playedPath = Path()
            measure.getSegment(0f, played, playedPath, true)
            drawPath(playedPath, Color.White, style = Stroke(stroke, cap = StrokeCap.Round))
            drawCircle(Color.White, radius = 5.5.dp.toPx(), center = measure.getPosition(played))
        }
        FlowTimes(shown, durationMs)
    }
}

// In a scope of its own: the labels change every second and nothing else needs to hear about it.
@Composable
private fun androidx.compose.foundation.layout.BoxScope.FlowTimes(shown: () -> Float, durationMs: Long) {
    val elapsed = (shown().coerceIn(0f, 1f) * durationMs).toLong()
    Text(
        text = flowTime(elapsed),
        color = Color.White.copy(alpha = 0.8f),
        fontSize = 12.sp,
        modifier = Modifier.align(Alignment.BottomStart).padding(start = ARC_INSET, bottom = 2.dp),
    )
    Text(
        text = flowTime(durationMs),
        color = Color.White.copy(alpha = 0.8f),
        fontSize = 12.sp,
        modifier = Modifier.align(Alignment.TopEnd).padding(end = ARC_INSET),
    )
}

private fun flowTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val seconds = ms / 1000
    return "%d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60)
}
