package com.music.bitchord.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.ui.components.LocalRevealMotion
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.pressScale
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.ceil

/*
 * The Library in Mochy's language (realidkroo/Mochy-Music, GPL-3.0; credited in the licences):
 * small pills in a dark track for its tabs, quiet tiles whose name sits over a big grey count with
 * real covers tucked into a corner, caps labels over each group, and the services' marks drifting
 * past on the import banner. Nothing is tinted a colour of its own: the page is the theme's greys,
 * the way a Nothing phone's widgets are, and only the services' own marks carry colour.
 */

/** The Library's tabs: Mochy's split of the library, plus Sonara's own Together. */
enum class LibraryTab(val label: org.jetbrains.compose.resources.StringResource) {
    ALL(Res.string.library_tab_all),
    ON_DEVICE(Res.string.library_tab_on_device),
    IMPORTED(Res.string.library_tab_imported),
    TOGETHER(Res.string.library_tab_together),
}

/** A music service the Library counts and imports from. */
@Immutable
class LibraryService(
    val key: String,
    val name: String,
    /** The service's mark, drawn white on [tile] (or in [markTint] when set). */
    val mark: DrawableResource,
    val tile: Brush,
    val markTint: Color? = null,
    val songs: Int,
    val playlists: Int,
    val covers: List<String?>,
    /** The playlists brought in from it, newest first; each opens like any other playlist. */
    val playlistItems: List<ShelfItem>,
    /** Starts an import from this service; null where there is nothing to import (the account's own). */
    val onImport: (() -> Unit)?,
)

/** An import in progress, for the banner to show in place of its invitation. */
@Immutable
class LibraryImportStatus(val line: String, val fraction: Float?)

private val ChipShape = RoundedCornerShape(percent = 50)

/** The tabs as small pills in a dark track, the picked one a step lighter, as Mochy's. */
@Composable
fun LibraryTabChips(selected: LibraryTab, onSelect: (LibraryTab) -> Unit, modifier: Modifier = Modifier) {
    val page = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onBackground
    val track = ink.copy(alpha = 0.05f).compositeOver(page)
    Row(
        modifier = modifier
            .clip(ChipShape)
            .background(track)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LibraryTab.entries.forEach { tab ->
            val picked = tab == selected
            val fill by animateColorAsState(
                if (picked) ink.copy(alpha = 0.20f).compositeOver(page) else ink.copy(alpha = 0.09f).compositeOver(page),
                tween(220),
                label = "libraryTab",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(ChipShape)
                    .background(fill)
                    .clickable(role = Role.Tab) { onSelect(tab) }
                    .heightIn(min = 30.dp)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(tab.label),
                    color = if (picked) ink else ink.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

/** "ALL MUSIC", "PLAYLISTS": a small caps label over a group of cards. */
@Composable
fun LibraryCapsLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text.uppercase(),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/** A service's mark on its own squircle, the way its app icon reads. */
@Composable
fun ServiceMark(service: LibraryService, size: Dp, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(service.tile),
    ) {
        Image(
            painter = painterResource(service.mark),
            contentDescription = service.name,
            colorFilter = ColorFilter.tint(service.markTint ?: Color.White),
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size * if (service.markTint != null) 0.62f else 0.84f),
        )
    }
}

/**
 * The banner at the head of the All and Imported tabs. Idle, the services' marks drift past and
 * a tap asks which to import from; while an import runs it is that import's progress instead.
 */
@Composable
fun LibraryImportBanner(
    services: List<LibraryService>,
    status: LibraryImportStatus?,
    onImport: () -> Unit,
    onOpenStatus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    val tile = libraryTile()
    Crossfade(
        targetState = status,
        label = "libraryImportBanner",
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER)
            .clip(shape)
            .background(tile)
            .animateContentSize(),
    ) { running ->
        if (running != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenStatus)
                    .padding(horizontal = 22.dp, vertical = 26.dp),
            ) {
                val ink = MaterialTheme.colorScheme.onBackground
                val fraction by animateFloatAsState(running.fraction ?: 0f, tween(350), label = "importFraction")
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(ink.copy(alpha = 0.14f))
                        .drawBehind {
                            drawRoundRect(
                                color = ink,
                                size = Size(size.width * fraction.coerceAtLeast(0.02f), size.height),
                                cornerRadius = CornerRadius(size.height / 2f),
                            )
                        },
                )
                Spacer(Modifier.height(22.dp))
                Text(
                    text = running.line,
                    color = ink,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onImport)
                    .padding(vertical = 22.dp),
            ) {
                ServiceMarquee(services)
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(Res.string.library_import_banner),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 21.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 22.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.library_import_banner_subtitle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 22.dp),
                )
            }
        }
    }
}

/**
 * The services' marks in a row that runs past both edges, drifting left forever: one set of
 * marks is the period, so the row slides one set's width and starts over without a seam. Moved
 * in a graphics layer, so a frame costs a redraw of this strip and no recomposition; held still
 * where motion is turned down.
 */
@Composable
private fun ServiceMarquee(services: List<LibraryService>) {
    if (services.isEmpty()) return
    val tile = 56.dp
    val gap = 14.dp
    val setWidth = (tile + gap) * services.size
    val setPx = with(LocalDensity.current) { setWidth.toPx() }
    val moving = LocalRevealMotion.current
    val travel = if (moving) {
        rememberInfiniteTransition(label = "serviceMarquee").animateFloat(
            initialValue = 0f,
            targetValue = setPx,
            animationSpec = infiniteRepeatable(tween(MARQUEE_MS_PER_MARK * services.size, easing = LinearEasing)),
            label = "serviceMarqueeTravel",
        )
    } else {
        null
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(tile).clipToBounds()) {
        val sets = ceil(maxWidth / setWidth).toInt() + 1
        Row(
            modifier = Modifier
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .graphicsLayer { translationX = -(travel?.value ?: 0f) },
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            repeat(sets) { services.forEach { ServiceMark(it, tile) } }
        }
    }
}

/** How long the marquee takes to carry one mark past. */
private const val MARQUEE_MS_PER_MARK = 2600

/** The Library's card surface: the theme's ink laid faintly over its page, never a hue. */
@Composable
fun libraryTile(): Color =
    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f).compositeOver(MaterialTheme.colorScheme.background)

/** One card in a [LibraryCardGrid]. */
@Immutable
class LibraryCardEntry(
    val title: String,
    /** The big grey figure; when there is none, [subtitle] is said in its place. */
    val count: String?,
    val covers: List<String?>,
    val onClick: () -> Unit,
    val roundCovers: Boolean = false,
    val icon: ImageVector? = null,
    val service: LibraryService? = null,
    /** A red dot after the name: something is going on there now (a party, a download). */
    val live: Boolean = false,
    val subtitle: String? = null,
    val onLongClick: (() -> Unit)? = null,
)

/** Cards two to a row, the odd one out keeping half a row. */
@Composable
fun LibraryCardGrid(entries: List<LibraryCardEntry>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { entry -> LibraryCountCard(entry, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/**
 * Mochy's half-width card: the name on top, the count big and grey under it so the numbers line
 * up down the grid, and two real covers tucked into the corner, running past the card's edge.
 */
@Composable
fun LibraryCountCard(entry: LibraryCardEntry, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .pressScale(0.97f)
            .height(80.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(libraryTile())
            .combinedClickable(onLongClick = entry.onLongClick, onClick = entry.onClick),
    ) {
        CoverStack(
            covers = entry.covers,
            round = entry.roundCovers,
            modifier = Modifier.align(Alignment.BottomEnd).offset(x = 10.dp, y = 12.dp),
        )
        Column(Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 11.dp, end = 12.dp)) {
            CardLabel(entry)
            CardCount(entry.count, entry.subtitle, roomForCovers = entry.covers.any { !it.isNullOrBlank() })
        }
    }
}

/** The full-width card: Liked songs, Downloads, a party. */
@Composable
fun LibraryWideCard(entry: LibraryCardEntry, modifier: Modifier = Modifier, subtitle: String? = null) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER)
            .pressScale(0.98f)
            .height(104.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(libraryTile())
            .combinedClickable(onLongClick = entry.onLongClick, onClick = entry.onClick),
    ) {
        CoverStack(
            covers = entry.covers,
            tile = 60.dp,
            round = entry.roundCovers,
            modifier = Modifier.align(Alignment.BottomEnd).offset(x = 10.dp, y = 14.dp),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, bottom = 14.dp, end = 110.dp),
        ) {
            CardLabel(entry)
            if (entry.count != null) {
                CardCount(entry.count, null, roomForCovers = true)
            } else if ((subtitle ?: entry.subtitle) != null) {
                Text(
                    text = subtitle ?: entry.subtitle.orEmpty(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CardLabel(entry: LibraryCardEntry) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        when {
            entry.service != null -> {
                ServiceMark(entry.service, 18.dp)
                Spacer(Modifier.width(6.dp))
            }
            entry.icon != null -> {
                Icon(entry.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
        }
        Text(
            text = entry.title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (entry.live) {
            Spacer(Modifier.width(6.dp))
            LiveDot()
        }
    }
}

/** The big grey count, in the theme's heading face (dot-matrix under Mono). */
@Composable
private fun CardCount(count: String?, subtitle: String?, roomForCovers: Boolean) {
    if (count == null) {
        Text(
            text = subtitle ?: "–",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp, end = if (roomForCovers) 52.dp else 0.dp),
        )
        return
    }
    Text(
        text = count,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, lineHeight = 36.sp),
        fontWeight = FontWeight.Bold,
        maxLines = 1,
    )
}

/** Nothing's one spot of colour: a red dot that breathes while something is live. */
@Composable
fun LiveDot(modifier: Modifier = Modifier) {
    val moving = LocalRevealMotion.current
    val pulse = if (moving) {
        rememberInfiniteTransition(label = "liveDot").animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "liveDotAlpha",
        ).value
    } else {
        1f
    }
    Box(
        modifier
            .size(7.dp)
            .graphicsLayer { alpha = pulse }
            .clip(CircleShape)
            .background(LIVE_RED),
    )
}

private val LIVE_RED = Color(0xFFD71921)

/**
 * Two real covers fanned and tucked into a card's corner, so it shows what is really in there;
 * nothing at all when there are none.
 */
@Composable
private fun CoverStack(covers: List<String?>, modifier: Modifier = Modifier, tile: Dp = 46.dp, round: Boolean = false) {
    val shown = remember(covers) { covers.filterNotNull().filter { it.isNotBlank() }.distinct().take(2) }
    if (shown.isEmpty()) return
    val corner = if (round) tile / 2 else tile * 0.22f
    val shape = if (round) CircleShape else RoundedCornerShape(corner)
    Box(modifier.size(width = tile * 1.55f, height = tile)) {
        shown.getOrNull(1)?.let { back ->
            AsyncImage(
                model = back.artworkAt(240),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(tile)
                    .graphicsLayer {
                        alpha = 0.55f
                        rotationZ = if (round) 0f else -9f
                    }
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
        AsyncImage(
            model = shown[0].artworkAt(240),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(tile)
                .graphicsLayer { rotationZ = if (round) 0f else 7f }
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
    }
}

/** The small centred pill at the foot of a tab: New playlist, Import… */
@Composable
fun LibraryPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pressScale(0.95f)
            .clip(ChipShape)
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f).compositeOver(MaterialTheme.colorScheme.background))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 32.dp)
            .padding(horizontal = 18.dp, vertical = 7.dp),
    ) {
        Text(text, color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** One imported playlist: its cover, its title, which service and how many songs. */
@Composable
fun ImportedPlaylistRow(item: ShelfItem, service: LibraryService, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = PAGE_GUTTER, vertical = 7.dp),
    ) {
        Box(Modifier.size(54.dp)) {
            AsyncImage(
                model = item.thumbnailUrl?.artworkAt(240),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(libraryTile()),
            )
            ServiceMark(
                service,
                18.dp,
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 4.dp, y = 4.dp)
                    .border(1.5.dp, MaterialTheme.colorScheme.background, RoundedCornerShape(5.dp)),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            item.subtitle?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Asks which service to import from: each one's mark and name, on the page's own tile. */
@Composable
fun ImportChooserDialog(services: List<LibraryService>, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 20.dp),
        ) {
            Text(
                stringResource(Res.string.library_import_from),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            Spacer(Modifier.height(12.dp))
            services.filter { it.onImport != null }.forEach { service ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            service.onImport?.invoke()
                        }
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                ) {
                    ServiceMark(service, 40.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        service.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
