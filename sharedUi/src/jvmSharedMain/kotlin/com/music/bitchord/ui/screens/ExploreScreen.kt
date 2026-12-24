package com.music.bitchord.ui.screens

import com.music.bitchord.sharedui.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UiState
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.ShimmerBox
import com.music.bitchord.ui.components.feedSkeleton
import com.music.bitchord.ui.components.pressScale
import com.music.bitchord.ui.theme.themedShape
import com.music.bitchord.ui.theme.themeEdge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    state: UiState<List<MoodGenreSection>>,
    listState: LazyListState,
    onCategoryClick: (MoodGenre) -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    /** The big "Explore" heading; the desktop's pages carry none. */
    showTitle: Boolean = true,
) {
    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val columns = moodColumns(maxWidth)
            LazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (showTitle) {
                    item {
                        Column(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 8.dp, bottom = 14.dp)) {
                            val count = (state as? UiState.Success)?.data?.sumOf { it.items.size }
                            Text(
                                text = if (count != null) "BROWSE · $count MOODS & GENRES" else "BROWSE",
                                style = MONO_LABEL.copy(shadow = com.music.bitchord.ui.theme.heroTextShadow(soft = true)),
                                color = com.music.bitchord.ui.theme.heroSubtitleColor(MaterialTheme.colorScheme.onSurfaceVariant),
                            )
                            Text(
                                text = stringResource(Res.string.explore),
                                style = MaterialTheme.typography.displayLarge.copy(shadow = com.music.bitchord.ui.theme.heroTextShadow()),
                                color = com.music.bitchord.ui.theme.heroTitleColor(MaterialTheme.colorScheme.onBackground),
                            )
                        }
                    }
                }
                when (state) {
                    UiState.Loading -> item { ExploreSkeletonRows(columns) }
                    is UiState.Error -> item {
                        MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
                    }
                    is UiState.Success -> {
                        // The server's own grouping ("Moods & moments", "Genres") titles each
                        // part of the page, a rule under each heading, and the categories follow
                        // as Mochy's tiles: the colour, the name, two covers fanned at the end.
                        val seen = HashSet<Pair<String, String?>>()
                        val sections = state.data.map { section ->
                            section.title to section.items.filter { seen.add(it.browseId to it.params) }
                        }.filter { it.second.isNotEmpty() }
                        sections.forEachIndexed { sectionIndex, (title, entries) ->
                            if (title.isNotBlank()) {
                                item(key = "section:$sectionIndex") {
                                    Column(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = if (sectionIndex == 0) 4.dp else 22.dp, bottom = 10.dp)) {
                                        Text(
                                            text = title,
                                            // The first heading stands on the look's scene, as Home's does.
                                            style = MaterialTheme.typography.titleLarge.let {
                                                if (sectionIndex == 0) it.copy(shadow = com.music.bitchord.ui.theme.heroTextShadow(soft = true)) else it
                                            },
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)))
                                    }
                                }
                            }
                            val rows = entries.chunked(columns)
                            items(rows, key = { row -> row.first().let { "${it.browseId}|${it.params}" } }) { row ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(TILE_SPACING),
                                    modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = TILE_SPACING / 2),
                                ) {
                                    row.forEach { item ->
                                        MoodTile(item = item, onClick = { onCategoryClick(item) }, modifier = Modifier.weight(1f))
                                    }
                                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A category's sleeve: its colour fills the card as a gradient, its cover is drawn as a duotone
 * of that colour and fades into it from the right, the title sits at the foot in heavy white,
 * and an optional [label] (an index, "FEATURED") is set in ticket print at the top.
 *
 * Only the artwork: the caller sizes, clips and makes it clickable, which is how the TV app
 * wraps the same sleeve in its own focus treatment.
 */
@Composable
fun MoodGenreSleeve(
    item: MoodGenre,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.titleMedium,
    label: String? = null,
) {
    val tone = remember(item.stripeColor, item.title) { moodTone(item) }
    Box(modifier = modifier.background(Brush.linearGradient(listOf(tone.stripe, tone.shadow)))) {
        item.thumbnailUrl?.let { artwork ->
            // The cover's own opacity fades in from its left edge, so the card's gradient
            // shows through rather than meeting the picture at a hard line.
            AsyncImage(
                model = artwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = tone.duotone,
                // Held back, so words printed on a cover never compete with the tile's title.
                alpha = ART_ALPHA,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(ART_FRACTION)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.horizontalGradient(0f to Color.Transparent, 0.6f to Color.Black),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            )
        }
        // A shade under the title, so pale colours (Energize's cream) keep white type legible.
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0.3f to Color.Transparent, 1f to Color.Black.copy(alpha = .5f))),
        )
        if (label != null) {
            Text(
                text = label,
                style = MONO_LABEL,
                color = Color.White.copy(alpha = 0.78f),
                modifier = Modifier.align(Alignment.TopStart).padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }
        Text(
            text = item.title,
            style = titleStyle.copy(
                shadow = Shadow(Color.Black.copy(alpha = .35f), offset = Offset(0f, 1f), blurRadius = 6f),
            ),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

/**
 * A category as Mochy draws it (GPL-3.0, credited in the licences): a short tile washed in the
 * category's colour, its name at the start, and two of its playlists' covers fanned at the end,
 * one tipped back behind the other. While the covers load, their places show as soft squares.
 */
@Composable
fun MoodTile(item: MoodGenre, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val base = MaterialTheme.colorScheme.surfaceVariant
    val tint = remember(item.stripeColor, item.title) { tileTint(item) }
    val start = remember(tint, base) { lerp(base, tint, 0.55f) }
    val end = remember(tint, base) { lerp(base, tint, 0.16f) }
    val covers = item.covers.ifEmpty { listOfNotNull(item.thumbnailUrl) }
    val shape = themedShape(14.dp)
    Box(
        modifier = modifier
            .pressScale(0.97f)
            .height(TILE_HEIGHT)
            .clip(shape)
            .background(Brush.linearGradient(listOf(start, end)))
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                // Past the tile's edge, cut off by its corner, so the name keeps its width.
                .offset(x = 16.dp)
                .size(width = 84.dp, height = TILE_HEIGHT),
        ) {
            FannedCover(covers.getOrNull(1), rotation = -24f, x = (-2).dp, y = 2.dp, size = 44.dp, placeholder = end)
            FannedCover(covers.getOrNull(0), rotation = -6f, x = 28.dp, y = 13.dp, size = 48.dp, placeholder = end)
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = androidx.compose.ui.unit.TextUnit(15f, androidx.compose.ui.unit.TextUnitType.Sp)),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 14.dp, end = 72.dp),
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.FannedCover(url: String?, rotation: Float, x: Dp, y: Dp, size: Dp, placeholder: Color) {
    Box(
        Modifier
            .align(Alignment.CenterStart)
            .size(size)
            .graphicsLayer {
                rotationZ = rotation
                translationX = x.toPx()
                translationY = y.toPx()
                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                clip = true
                shadowElevation = 6.dp.toPx()
            }
            .background(lerp(placeholder, Color.White, 0.08f)),
    ) {
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** YouTube's stripe colour lifted toward a soft mid-tone, so no tile glows or sinks into black. */
private fun tileTint(item: MoodGenre): Color {
    val base = item.stripeColor?.let { Color(it.toInt()) } ?: fallbackMoodColor(item.title)
    if (base.red == 0f && base.green == 0f && base.blue == 0f) return Color(0xFF3A3A44)
    return lerp(base, Color(0xFFAAAAAA), 0.45f)
}

private val TILE_HEIGHT = 76.dp
private val TILE_SPACING = 10.dp

/**
 * A tile's small label, in the theme's own face (not the system's monospace, which never matched
 * it), with tabular figures so counts line up.
 */
private val MONO_LABEL: TextStyle
    @androidx.compose.runtime.Composable get() = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = androidx.compose.ui.unit.TextUnit(11.5f, androidx.compose.ui.unit.TextUnitType.Sp),
        letterSpacing = androidx.compose.ui.unit.TextUnit(0.3f, androidx.compose.ui.unit.TextUnitType.Sp),
        fontFeatureSettings = "tnum",
    )

/** How strongly a cover shows through its tile's colour. */
private const val ART_ALPHA = 0.55f

/** How much of the card's width the cover takes, from the right. */
private const val ART_FRACTION = 0.72f

private class MoodTone(val stripe: Color, val shadow: Color, val placeholder: Color, val duotone: ColorFilter)

private fun moodTone(item: MoodGenre): MoodTone {
    val base = item.stripeColor?.let { Color(it.toInt()) } ?: fallbackMoodColor(item.title)
    // YouTube's palette is already pastel; a touch of black keeps it from
    // glowing against the black page.
    val stripe = lerp(base, Color.Black, .08f)
    val shadow = lerp(base, Color.Black, .68f)
    val highlight = lerp(base, Color.White, .32f)
    return MoodTone(
        stripe = stripe,
        shadow = lerp(base, Color.Black, .55f),
        placeholder = lerp(shadow, highlight, .45f),
        duotone = duotone(shadow, highlight),
    )
}

/**
 * Maps each pixel's luminance onto the ramp [shadow] to [highlight]. Offsets
 * are in 0..255, which Compose honours on Skia too (it rescales them).
 */
private fun duotone(shadow: Color, highlight: Color): ColorFilter {
    fun channel(from: Float, to: Float): FloatArray {
        val span = to - from
        return floatArrayOf(span * .299f, span * .587f, span * .114f, 0f, from * 255f)
    }
    return ColorFilter.colorMatrix(
        ColorMatrix(
            channel(shadow.red, highlight.red) +
                channel(shadow.green, highlight.green) +
                channel(shadow.blue, highlight.blue) +
                floatArrayOf(0f, 0f, 0f, 1f, 0f),
        ),
    )
}

/** For a button that came without YouTube's colour: muted, never neon. */
private fun fallbackMoodColor(title: String): Color = when ((title.hashCode() and Int.MAX_VALUE) % 8) {
    0 -> Color(0xFFCC6A55)
    1 -> Color(0xFFC07A92)
    2 -> Color(0xFF9C8AC0)
    3 -> Color(0xFF8090C8)
    4 -> Color(0xFFD0A060)
    5 -> Color(0xFF6A88B0)
    6 -> Color(0xFF7AAED0)
    else -> Color(0xFF86B890)
}

/** Gap between mood cards, in both directions. */
private val MOOD_SPACING = 12.dp

private val MOOD_CARD_SHAPE: androidx.compose.ui.graphics.Shape
    @androidx.compose.runtime.Composable get() = themedShape(22.dp)

/** Width over height; a two-column phone row lands at about 100dp tall. */
const val MOOD_CARD_ASPECT = 1.72f


/**
 * The narrowest a mood card is let get before the row drops a column.
 *
 * Pitched so every phone still gets its two (the widest, 448dp, has room for
 * 1.8 of these), while a tablet or a window lays out as many as fit rather
 * than two cards each half a screen wide.
 */
private val MOOD_MIN_CARD_WIDTH = 170.dp

private const val MOOD_MAX_COLUMNS = 6

private fun moodColumns(available: Dp): Int {
    val row = available - PAGE_GUTTER * 2
    return ((row + MOOD_SPACING) / (MOOD_MIN_CARD_WIDTH + MOOD_SPACING)).toInt().coerceIn(2, MOOD_MAX_COLUMNS)
}

@Composable
private fun ExploreSkeletonRows(columns: Int) {
    Column(Modifier.padding(horizontal = PAGE_GUTTER)) {
        repeat(8) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(TILE_SPACING),
                modifier = Modifier.padding(bottom = TILE_SPACING),
            ) {
                repeat(columns) {
                    ShimmerBox(Modifier.weight(1f).height(TILE_HEIGHT), themedShape(14.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodGenrePlaylistsScreen(
    title: String,
    state: UiState<List<HomeShelf>>,
    listState: LazyListState,
    onItemClick: (ShelfItem) -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        contentPadding = contentPadding,
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Column(Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp)) {
                val count = (state as? UiState.Success)?.data?.sumOf { it.items.size }
                Text(
                    text = if (count != null) "EXPLORE · $count PLAYLISTS" else "EXPLORE",
                    style = MONO_LABEL.copy(shadow = com.music.bitchord.ui.theme.heroTextShadow(soft = true)),
                    color = com.music.bitchord.ui.theme.heroSubtitleColor(MaterialTheme.colorScheme.onSurfaceVariant),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.displayLarge.copy(shadow = com.music.bitchord.ui.theme.heroTextShadow()),
                    color = com.music.bitchord.ui.theme.heroTitleColor(MaterialTheme.colorScheme.onBackground),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        when (state) {
            UiState.Loading -> feedSkeleton()
            is UiState.Error -> item {
                MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
            }
            is UiState.Success -> items(state.data, key = { it.title }) { shelf ->
                Shelf(shelf = shelf, onItemClick = onItemClick)
            }
        }
    }
}
