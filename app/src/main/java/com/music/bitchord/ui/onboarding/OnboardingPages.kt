package com.music.bitchord.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.stats.Backup
import com.music.bitchord.ui.components.revealOnAppear
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.sonara.MonoLabel
import com.music.bitchord.ui.sonara.SonaraPassCard
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.launch

// The pages the welcome gained after Mochy's setup (realidkroo/Mochy-Music, GPL-3.0): new or
// returning, bringing your music across, a short tour of the gestures, and a last page that
// says it's done. Sonara's own pages and code; nothing of Mochy's art.

// Mochy's motion: a long, soft landing.
private val Landing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Greys for the drawn player in the tour: Mochy's monochrome, on Sonara's ink. */
private val Glass = Color(0xFF161616)
private val Edge = Color(0xFF2C2C2C)
private val Bar = Color(0xFFE0E0E0)

@Composable
internal fun ColumnScope.ReturningPage(onNew: () -> Unit, onRestored: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var restoring by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        restoring = true
        problem = null
        scope.launch {
            Backup.importFrom(context, source).fold(
                onSuccess = { onRestored() },
                onFailure = { problem = context.getString(R.string.onboarding_restore_failed, it.message ?: "") },
            )
            restoring = false
        }
    }
    Spacer(Modifier.height(56.dp))
    Title(stringResource(R.string.onboarding_returning_title))
    Spacer(Modifier.weight(1f))
    ChoiceCard(
        icon = BitChordIcons.Plus,
        title = stringResource(R.string.onboarding_returning_new),
        body = stringResource(R.string.onboarding_returning_new_body),
        onClick = onNew,
        modifier = Modifier.revealOnAppear(order = 1, rise = 24.dp),
    )
    Spacer(Modifier.height(14.dp))
    ChoiceCard(
        icon = BitChordIcons.Clock,
        title = stringResource(if (restoring) R.string.onboarding_restoring else R.string.onboarding_returning_back),
        body = stringResource(R.string.onboarding_returning_back_body),
        onClick = { if (!restoring) picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
        modifier = Modifier.revealOnAppear(order = 2, rise = 24.dp),
    )
    problem?.let {
        Spacer(Modifier.height(12.dp))
        Text(it, color = Color(0xFFFF8A80), fontSize = 14.sp)
    }
    Spacer(Modifier.height(40.dp))
}

@Composable
private fun ChoiceCard(icon: ImageVector, title: String, body: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .padding(20.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(28.dp))
        Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(body, color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp, lineHeight = 19.sp)
    }
}

/** Bringing playlists across from another app, through the importers the Library already has. */
@Composable
internal fun ColumnScope.ImportPage(onImport: (com.music.bitchord.ui.components.ImportSource) -> Unit, onNext: () -> Unit) {
    Spacer(Modifier.height(56.dp))
    Title(stringResource(R.string.onboarding_import_title))
    Spacer(Modifier.height(14.dp))
    Text(
        text = stringResource(R.string.onboarding_import_body),
        style = MaterialTheme.typography.bodyLarge,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        color = Color.White.copy(alpha = 0.66f),
    )
    Spacer(Modifier.weight(1f))
    val sources = listOf(
        com.music.bitchord.ui.components.ImportSource.SPOTIFY to "Spotify",
        com.music.bitchord.ui.components.ImportSource.APPLE_MUSIC to "Apple Music",
        com.music.bitchord.ui.components.ImportSource.AMAZON_MUSIC to "Amazon Music",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White.copy(alpha = 0.08f)),
    ) {
        sources.forEachIndexed { i, (source, name) ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(start = 20.dp).height(1.dp).background(Color.White.copy(alpha = 0.08f)))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onImport(source) }
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .revealOnAppear(order = i + 1, rise = 14.dp),
            ) {
                Text(name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Icon(BitChordIcons.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
            }
        }
    }
    Spacer(Modifier.height(24.dp))
    PillButton(label = stringResource(R.string.onboarding_next), onClick = onNext, primary = true)
    Spacer(Modifier.height(16.dp))
}

private enum class Gesture { SKIP, CLOSE, LYRICS, HOLD }

/**
 * The tour: four of the player's gestures, each acted out on a drawn player by a fingertip.
 * Shown once after the welcome, and again from Settings.
 */
@Composable
internal fun ColumnScope.TutorialPage(onDone: () -> Unit) {
    val gestures = Gesture.entries
    val pager = rememberPagerState { gestures.size }
    val scope = rememberCoroutineScope()
    Spacer(Modifier.height(40.dp))
    Row(verticalAlignment = Alignment.Bottom) {
        Title(stringResource(R.string.onboarding_tutorial_title))
        Spacer(Modifier.weight(1f))
        MonoLabel("${pager.currentPage + 1}/${gestures.size}", color = Color.White.copy(alpha = 0.5f), size = 12.sp)
    }
    Spacer(Modifier.height(20.dp))
    HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
        val gesture = gestures[page]
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                GestureDemo(gesture)
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(
                    when (gesture) {
                        Gesture.SKIP -> R.string.onboarding_tutorial_skip_cover
                        Gesture.CLOSE -> R.string.onboarding_tutorial_close
                        Gesture.LYRICS -> R.string.onboarding_tutorial_lyrics
                        Gesture.HOLD -> R.string.onboarding_tutorial_hold
                    },
                ),
                color = Color.White,
                fontSize = 20.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
    Spacer(Modifier.height(18.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.align(Alignment.CenterHorizontally)) {
        gestures.indices.forEach { i ->
            val lit = i == pager.currentPage
            Box(
                Modifier
                    .height(6.dp)
                    .width(if (lit) 18.dp else 6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (lit) 0.9f else 0.25f)),
            )
        }
    }
    Spacer(Modifier.height(22.dp))
    val last = pager.currentPage == gestures.lastIndex
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f)) {
            PillButton(label = stringResource(R.string.onboarding_tutorial_skip), onClick = onDone, primary = false)
        }
        Box(Modifier.weight(1f)) {
            PillButton(
                label = stringResource(R.string.onboarding_next),
                onClick = {
                    if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                },
                primary = true,
            )
        }
    }
    Spacer(Modifier.height(16.dp))
}

/** A phone-shaped player, drawn in greys, with a fingertip acting out [gesture] on a loop. */
@Composable
private fun GestureDemo(gesture: Gesture) {
    val loop = rememberInfiniteTransition(label = "tour")
    val t by loop.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "tourT",
    )
    Box(
        Modifier
            .size(width = 210.dp, height = 380.dp)
            .clip(RoundedCornerShape(34.dp))
            .background(Glass)
            .border(1.dp, Edge, RoundedCornerShape(34.dp)),
    ) {
        when (gesture) {
            Gesture.SKIP -> SkipDemo(t)
            Gesture.CLOSE -> CloseDemo(t)
            Gesture.LYRICS -> LyricsDemo(t)
            Gesture.HOLD -> HoldDemo(t)
        }
    }
}

// A phase of the loop eased into 0..1: [from]..[to] of the 0..1 loop, landed softly.
private fun phase(t: Float, from: Float, to: Float): Float = Landing.transform(((t - from) / (to - from)).coerceIn(0f, 1f))

@Composable
private fun MockCover(modifier: Modifier, shade: Float = 0f) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF6A6A6A).copy(alpha = 1f - shade * 0.4f), Color(0xFF0D0D0D)))),
    )
}

@Composable
private fun BoxScope.MockControls(alpha: Float = 1f) {
    Column(
        Modifier.align(Alignment.BottomStart).padding(18.dp).graphicsLayer { this.alpha = alpha },
    ) {
        Box(Modifier.size(width = 110.dp, height = 10.dp).clip(CircleShape).background(Bar.copy(alpha = 0.9f)))
        Spacer(Modifier.height(7.dp))
        Box(Modifier.size(width = 70.dp, height = 8.dp).clip(CircleShape).background(Bar.copy(alpha = 0.4f)))
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Bar.copy(alpha = 0.25f))) {
            Box(Modifier.fillMaxWidth(0.4f).fillMaxHeight().background(Bar))
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(14.dp).clip(CircleShape).background(Bar.copy(alpha = 0.7f)))
            Box(Modifier.size(34.dp).clip(CircleShape).background(Color.White))
            Box(Modifier.size(14.dp).clip(CircleShape).background(Bar.copy(alpha = 0.7f)))
        }
    }
}

/** The fingertip: a soft white disc, a ring growing out of it while it presses. */
@Composable
private fun BoxScope.Fingertip(x: Dp, y: Dp, alpha: Float, press: Float = 0f) {
    Canvas(Modifier.matchParentSize()) {
        val c = Offset(x.toPx(), y.toPx())
        if (press > 0f) {
            drawCircle(Color.White.copy(alpha = alpha * 0.35f * (1f - press)), radius = 14.dp.toPx() + press * 26.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
        }
        drawCircle(Color.White.copy(alpha = alpha * 0.85f), radius = 13.dp.toPx(), center = c)
    }
}

@Composable
private fun BoxScope.SkipDemo(t: Float) {
    // The finger lands on the cover, carries it off to the left and the next one follows it in.
    val down = phase(t, 0.05f, 0.18f)
    val swipe = phase(t, 0.22f, 0.62f)
    val lift = 1f - phase(t, 0.66f, 0.8f)
    val shift = 230f * swipe
    MockCover(Modifier.padding(top = 36.dp).offset(x = (18 - shift).dp).size(174.dp))
    MockCover(Modifier.padding(top = 36.dp).offset(x = (18 + 230 - shift).dp).size(174.dp), shade = 1f)
    MockControls()
    Fingertip(x = (150 - 100 * swipe).dp, y = 120.dp, alpha = down * lift)
}

@Composable
private fun BoxScope.CloseDemo(t: Float) {
    // Pulled down from the top, the player slides away and the mini player is left.
    val down = phase(t, 0.05f, 0.18f)
    val pull = phase(t, 0.22f, 0.66f)
    val lift = 1f - phase(t, 0.7f, 0.82f)
    val travel = 300f * pull
    Box(Modifier.matchParentSize().offset(y = travel.dp).graphicsLayer { alpha = 1f - pull * 0.6f }) {
        Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp).size(width = 30.dp, height = 4.dp).clip(CircleShape).background(Bar.copy(alpha = 0.5f)))
        MockCover(Modifier.padding(top = 36.dp, start = 18.dp).size(174.dp))
        MockControls()
    }
    // The bar it lands in.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(12.dp)
            .fillMaxWidth()
            .height(46.dp)
            .graphicsLayer { alpha = pull }
            .clip(RoundedCornerShape(23.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp),
    ) {
        MockCover(Modifier.size(30.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(width = 70.dp, height = 8.dp).clip(CircleShape).background(Bar.copy(alpha = 0.8f)))
    }
    Fingertip(x = 105.dp, y = (60 + 230 * pull).dp, alpha = down * lift)
}

@Composable
private fun BoxScope.LyricsDemo(t: Float) {
    // A tap on the lyrics button, and the lines rise over the cover.
    val press = phase(t, 0.12f, 0.36f)
    val rise = phase(t, 0.3f, 0.7f)
    val tapShown = (1f - phase(t, 0.36f, 0.5f)) * phase(t, 0.02f, 0.12f)
    MockCover(Modifier.padding(top = 36.dp, start = 18.dp).size(174.dp).graphicsLayer { alpha = 1f - rise * 0.7f })
    MockControls(alpha = 1f - rise)
    // The button, top right.
    Box(
        Modifier
            .align(Alignment.TopEnd)
            .padding(top = 12.dp, end = 14.dp)
            .size(22.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.15f + 0.4f * rise)),
    )
    Column(
        Modifier
            .align(Alignment.BottomStart)
            .padding(start = 18.dp, bottom = 40.dp)
            .graphicsLayer {
                alpha = rise
                translationY = (1f - rise) * 60.dp.toPx()
            },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        listOf(150, 120, 160, 100, 135).forEachIndexed { i, w ->
            Box(Modifier.size(width = w.dp, height = 14.dp).clip(CircleShape).background(Bar.copy(alpha = if (i == 0) 1f else 0.3f)))
        }
    }
    Fingertip(x = 185.dp, y = 23.dp, alpha = tapShown, press = press)
}

@Composable
private fun BoxScope.HoldDemo(t: Float) {
    // Held on a row, a ring fills, and the menu comes up over the list.
    val down = phase(t, 0.05f, 0.15f)
    val hold = phase(t, 0.15f, 0.5f)
    val menu = phase(t, 0.48f, 0.66f)
    val lift = 1f - phase(t, 0.85f, 0.96f)
    Column(Modifier.padding(top = 34.dp, start = 16.dp, end = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(6) { i ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer {
                    val held = i == 2
                    scaleX = if (held) 1f - 0.03f * hold else 1f
                    scaleY = scaleX
                },
            ) {
                MockCover(Modifier.size(34.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Box(Modifier.size(width = (90 + 13 * (i % 3)).dp, height = 8.dp).clip(CircleShape).background(Bar.copy(alpha = 0.85f)))
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.size(width = 56.dp, height = 6.dp).clip(CircleShape).background(Bar.copy(alpha = 0.35f)))
                }
            }
        }
    }
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(12.dp)
            .fillMaxWidth()
            .graphicsLayer {
                alpha = menu * lift
                translationY = (1f - menu) * 40.dp.toPx()
            }
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF262626))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(4) { Box(Modifier.size(width = (110 - it * 12).dp, height = 9.dp).clip(CircleShape).background(Bar.copy(alpha = 0.7f))) }
    }
    Fingertip(x = 80.dp, y = 128.dp, alpha = down * lift * (1f - menu * 0.5f), press = hold)
}

/** The last page: a check drawn in, the pass, and the way into the app. */
@Composable
internal fun ColumnScope.DonePage(name: String, passId: String, memberSince: String, onFinish: () -> Unit) {
    val draw = remember { Animatable(0f) }
    val pop = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) {
        launch { pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 380f)) }
        draw.animateTo(1f, tween(700, delayMillis = 150, easing = Landing))
    }
    Spacer(Modifier.height(64.dp))
    Canvas(
        Modifier
            .size(72.dp)
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
    ) {
        val stroke = 3.dp.toPx()
        drawArc(Color.White, -90f, 360f * draw.value, useCenter = false, style = Stroke(stroke, cap = StrokeCap.Round))
        val check = Path().apply {
            moveTo(size.width * 0.3f, size.height * 0.52f)
            lineTo(size.width * 0.45f, size.height * 0.66f)
            lineTo(size.width * 0.72f, size.height * 0.38f)
        }
        val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(check, false) }
        val part = Path()
        measure.getSegment(0f, measure.length * ((draw.value - 0.4f) / 0.6f).coerceIn(0f, 1f), part, true)
        drawPath(part, Color.White, style = Stroke(stroke, cap = StrokeCap.Round))
    }
    Spacer(Modifier.height(28.dp))
    Box(Modifier.revealOnAppear(order = 1, rise = 18.dp)) { Title(stringResource(R.string.onboarding_done_title)) }
    Spacer(Modifier.height(12.dp))
    Text(
        text = stringResource(R.string.onboarding_done_body),
        style = MaterialTheme.typography.bodyLarge,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        color = Color.White.copy(alpha = 0.66f),
        modifier = Modifier.revealOnAppear(order = 2),
    )
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (name.isNotEmpty()) {
            // Gently afloat: the thing that's yours now.
            val float = rememberInfiniteTransition(label = "passFloat")
            val bob by float.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "bob")
            SonaraPassCard(
                name = name,
                memberSince = memberSince,
                passId = passId,
                modifier = Modifier
                    .revealOnAppear(order = 3, rise = 50.dp)
                    .graphicsLayer {
                        rotationZ = -3f + 1.2f * sin(bob)
                        translationY = 6.dp.toPx() * sin(bob * 2f)
                        scaleX = 0.86f
                        scaleY = 0.86f
                    },
            )
        }
    }
    PillButton(label = stringResource(R.string.onboarding_done_start), onClick = onFinish, primary = true)
    Spacer(Modifier.height(16.dp))
}
