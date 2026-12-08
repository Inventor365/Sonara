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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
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
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.pressScale
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.ceil

/*
 * The Library's pieces. The page is Sonara's, in Apple Music's manner: the categories as a list
 * of rows with the theme's accent on their glyphs and a chevron at the end, big artwork in a
 * grid, bold title-case headings. Mochy (realidkroo/Mochy-Music, GPL-3.0; credited in the
 * licences) lends it three things: the count at the end of each row, the per-service tally of
 * what was imported, and the service marks drifting past on the import banner.
 */

/** The Library's tabs: everything, what's on this phone, what came from other services, and what's shared. */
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

/** One row of the Library's list. */
@Immutable
class LibraryCardEntry(
    val title: String,
    /** Said at the end of the row, in grey: how many are in there. */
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

/** Sonara's pink-red, the desktop's accent for the Library (its Material primary is white). */
private fun accent(): Color = com.music.bitchord.ui.components.SonaraAccent

/** The accent and the ink drawn on it, as the phone's theme tokens give them. */
private object DesktopLibraryTokens {
    val accent: Color get() = com.music.bitchord.ui.components.SonaraAccent
    val onAccent: Color = Color.White
}

/** The tabs as Apple Music's filter pills: the picked one filled with the accent. */
@Composable
fun LibraryTabChips(selected: LibraryTab, onSelect: (LibraryTab) -> Unit, modifier: Modifier = Modifier) {
    val tokens = DesktopLibraryTokens
    val ink = MaterialTheme.colorScheme.onBackground
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = PAGE_GUTTER),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LibraryTab.entries.forEach { tab ->
            val picked = tab == selected
            val fill by animateColorAsState(
                if (picked) tokens.accent else ink.copy(alpha = 0.08f).compositeOver(MaterialTheme.colorScheme.background),
                tween(220),
                label = "libraryTab",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .pressScale(0.95f)
                    .clip(CircleShape)
                    .background(fill)
                    .clickable(role = Role.Tab) { onSelect(tab) }
                    .heightIn(min = 34.dp)
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            ) {
                Text(
                    text = stringResource(tab.label),
                    color = if (picked) tokens.onAccent else ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

/** A bold, title-case heading over a group, with the way into all of it when there is one. */
@Composable
fun LibrarySectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (action != null && onAction != null) {
            Text(
                text = action,
                color = accent(),
                fontSize = 16.sp,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}

/**
 * Apple Music's list of the library's parts: the accent-coloured glyph, the name, and a chevron,
 * a hairline under each row from the name on. Mochy's count sits before the chevron.
 */
@Composable
fun LibraryCategoryList(rows: List<LibraryCardEntry>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        rows.forEachIndexed { i, row ->
            LibraryCategoryRow(row, divider = i < rows.lastIndex)
        }
    }
}

@Composable
private fun LibraryCategoryRow(entry: LibraryCardEntry, divider: Boolean) {
    val hairline = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onLongClick = entry.onLongClick, onClick = entry.onClick)
            .padding(start = PAGE_GUTTER)
            .heightIn(min = 52.dp)
            .drawBehind {
                if (divider) {
                    val x = 44.dp.toPx()
                    drawLine(hairline, Offset(x, size.height), Offset(size.width, size.height), strokeWidth = 0.5.dp.toPx())
                }
            }
            .padding(end = PAGE_GUTTER),
    ) {
        Box(Modifier.width(44.dp), contentAlignment = Alignment.CenterStart) {
            when {
                entry.service != null -> ServiceMark(entry.service, 28.dp)
                entry.icon != null -> Icon(entry.icon, contentDescription = null, tint = accent(), modifier = Modifier.size(24.dp))
            }
        }
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 19.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (entry.live) {
                    Spacer(Modifier.width(8.dp))
                    LiveDot()
                }
            }
            if (entry.count == null && entry.subtitle != null) {
                Text(
                    text = entry.subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (entry.count != null) {
            Text(
                text = entry.count,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 17.sp,
                maxLines = 1,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(start = 4.dp).size(22.dp),
        )
    }
}

/** Big artwork two to a row, as Apple Music lays out what was added lately; held cards get their menu. */
@Composable
fun LibraryArtworkGrid(
    items: List<ShelfItem>,
    onClick: (ShelfItem) -> Unit,
    onLongClick: (ShelfItem) -> Unit,
    pinned: List<String> = emptyList(),
    modifier: Modifier = Modifier,
) {
    // A window is wider than a phone: as many columns as fit covers of about 170dp, never fewer than two.
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER)) {
    val columns = ((maxWidth + 14.dp) / (170.dp + 14.dp)).toInt().coerceAtLeast(2)
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        items.chunked(columns).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                pair.forEach { item ->
                    ShelfCard(
                        item = item,
                        onClick = { onClick(item) },
                        onLongPress = { onLongClick(item) },
                        modifier = Modifier.weight(1f),
                        isPinned = item.browseId != null && item.browseId in pinned,
                    )
                }
                repeat(columns - pair.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    }
}

/** A feature card in the accent's glow: Listen Together, the way Apple Music shows SharePlay. */
@Composable
fun LibraryFeatureCard(entry: LibraryCardEntry, modifier: Modifier = Modifier) {
    val tokens = DesktopLibraryTokens
    val surface = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f).compositeOver(MaterialTheme.colorScheme.background)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER)
            .pressScale(0.98f)
            .clip(RoundedCornerShape(22.dp))
            .background(surface)
            .background(Brush.linearGradient(listOf(tokens.accent.copy(alpha = 0.30f), Color.Transparent)))
            .clickable(onClick = entry.onClick)
            .padding(18.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(52.dp).clip(CircleShape).background(tokens.accent),
        ) {
            entry.icon?.let { Icon(it, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(26.dp)) }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                if (entry.live) {
                    Spacer(Modifier.width(8.dp))
                    LiveDot()
                }
            }
            entry.subtitle?.let {
                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A service's mark on its own squircle, the way its app icon reads. */
@Composable
fun ServiceMark(service: LibraryService, size: Dp, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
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
 * The banner that brings music over. Idle, the services' marks drift past over the accent's
 * glow, with the accent's Import capsule; while an import runs it is that import's progress.
 */
@Composable
fun LibraryImportBanner(
    services: List<LibraryService>,
    status: LibraryImportStatus?,
    onImport: () -> Unit,
    onOpenStatus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = DesktopLibraryTokens
    val shape = RoundedCornerShape(24.dp)
    val surface = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f).compositeOver(MaterialTheme.colorScheme.background)
    Crossfade(
        targetState = status,
        label = "libraryImportBanner",
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER)
            .clip(shape)
            .background(surface)
            .background(Brush.verticalGradient(listOf(tokens.accent.copy(alpha = 0.22f), Color.Transparent)))
            .animateContentSize(),
    ) { running ->
        val ink = MaterialTheme.colorScheme.onBackground
        if (running != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenStatus)
                    .padding(horizontal = 22.dp, vertical = 26.dp),
            ) {
                val fraction by animateFloatAsState(running.fraction ?: 0f, tween(350), label = "importFraction")
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.14f))
                        .drawBehind {
                            drawRoundRect(
                                color = tokens.accent,
                                size = Size(size.width * fraction.coerceAtLeast(0.02f), size.height),
                                cornerRadius = CornerRadius(size.height / 2f),
                            )
                        },
                )
                Spacer(Modifier.height(20.dp))
                Text(running.line, color = ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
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
                Row(Modifier.padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.library_import_banner),
                            color = ink,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(Res.string.library_import_banner_subtitle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(Res.string.library_import_action),
                        color = tokens.onAccent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tokens.accent)
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                    )
                }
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
    val moving = true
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

/**
 * A service's tally, Mochy's classification in Sonara's type: its mark, its name, and how many
 * songs and playlists came from it, side by side in bold.
 */
@Composable
fun LibraryServiceCard(service: LibraryService, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .pressScale(0.97f)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f).compositeOver(MaterialTheme.colorScheme.background))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ServiceMark(service, 36.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                service.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row {
            ServiceFigure(service.songs, stringResource(Res.string.library_count_songs), Modifier.weight(1f))
            ServiceFigure(service.playlists, stringResource(Res.string.library_count_playlists), Modifier.weight(1f))
        }
    }
}

@Composable
private fun ServiceFigure(value: Int, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(
            value.toString(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = if (value > 0) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
    }
}

/** Service cards two to a row, or all four in one across a wide window. */
@Composable
fun LibraryServiceGrid(services: List<LibraryService>, onClick: (LibraryService) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER)) {
        val columns = if (maxWidth >= 900.dp) services.size.coerceIn(2, 4) else 2
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            services.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { LibraryServiceCard(it, onClick = { onClick(it) }, modifier = Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** A red dot that breathes while something is live. */
@Composable
fun LiveDot(modifier: Modifier = Modifier) {
    val moving = true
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

private val LIVE_RED = Color(0xFFFF3B30)

/** The small capsule at the foot of a tab, in the accent. */
@Composable
fun LibraryPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = DesktopLibraryTokens
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pressScale(0.95f)
            .clip(CircleShape)
            .background(tokens.accent)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 34.dp)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Text(text, color = tokens.onAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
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
        Box(Modifier.size(56.dp)) {
            AsyncImage(
                model = item.thumbnailUrl?.artworkAt(240),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            ServiceMark(
                service,
                20.dp,
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 5.dp, y = 5.dp)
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
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Asks which service to import from: each one's mark and name. */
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
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
