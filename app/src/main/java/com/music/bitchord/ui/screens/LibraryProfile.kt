package com.music.bitchord.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.stats.ReplaySummary
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.pressScale
import com.music.bitchord.ui.components.revealOnAppear
import com.music.bitchord.ui.sonara.FadingDotGrid
import com.music.bitchord.ui.sonara.ListeningTimeCard
import com.music.bitchord.ui.sonara.MonoLabel
import com.music.bitchord.ui.sonara.SonaraPassCard

/**
 * The head of the Library, which is also the listener's profile: who they are (their Pass),
 * how much they have listened (in hours and minutes, with plays, artists and the artist they
 * played most), and the way into the full stats.
 *
 * A dotted grid fades out behind it, so the page reads as somewhere of its own before the
 * shelves start.
 */
@Composable
fun LibraryProfileHeader(
    name: String,
    avatarUrl: String?,
    memberSince: String,
    passId: String,
    summary: ReplaySummary?,
    loading: Boolean,
    onEditProfile: () -> Unit,
    onViewStats: () -> Unit,
    /** Renames the Pass; see [SonaraPassCard]'s pencil. */
    onRename: (() -> Unit)? = null,
) {
    Box(Modifier.fillMaxWidth()) {
        FadingDotGrid(
            Modifier.matchParentSize(),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f),
            fade = 0.75f,
        )
        Column(Modifier.padding(horizontal = PAGE_GUTTER)) {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    MonoLabel(androidx.compose.ui.res.stringResource(com.music.bitchord.R.string.library_your_library), color = com.music.bitchord.ui.theme.heroSubtitleColor(MaterialTheme.colorScheme.onSurfaceVariant))
                    Text(
                        text = name.ifBlank { "Library" },
                        style = MaterialTheme.typography.displayLarge.copy(shadow = com.music.bitchord.ui.theme.heroTextShadow()),
                        color = com.music.bitchord.ui.theme.heroTitleColor(MaterialTheme.colorScheme.onBackground),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = androidx.compose.ui.res.stringResource(com.music.bitchord.R.string.library_account_button),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .padding(bottom = 6.dp, start = 12.dp)
                        .pressScale(0.94f)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = onEditProfile)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            SonaraPassCard(
                name = name,
                memberSince = memberSince,
                passId = passId,
                avatarUrl = avatarUrl,
                onClick = onEditProfile,
                onRename = onRename,
                modifier = Modifier
                    .revealOnAppear(order = 0, rise = 18.dp)
                    .graphicsLayer { rotationZ = -1.2f },
            )
            Spacer(Modifier.height(14.dp))
            val top = summary?.artists?.firstOrNull()?.title
            ListeningTimeCard(
                totalMs = summary?.totalMs ?: 0L,
                periodLabel = summary?.let { localizedPeriodLabel(it) }
                    ?: androidx.compose.ui.res.stringResource(com.music.bitchord.R.string.this_year),
                plays = summary?.totalPlays ?: 0,
                artists = summary?.distinctArtists ?: 0,
                topArtist = top,
                loading = loading && summary == null,
                onViewStats = onViewStats,
                modifier = Modifier.revealOnAppear(order = 1, rise = 18.dp),
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

/**
 * The Sonara Pass's pencil: renames the holder, which is also the name friends see in Listen
 * Together. Its own function so MainActivity's composable stays under the JVM's method size limit.
 */
@Composable
fun PassRenameAlert(
    hazeState: dev.chrisbanes.haze.HazeState,
    draft: String,
    onDraftChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    com.music.bitchord.ui.components.FocusedTextValueAlert(
        hazeState = hazeState,
        title = androidx.compose.ui.res.stringResource(com.music.bitchord.R.string.pass_rename_title),
        message = androidx.compose.ui.res.stringResource(com.music.bitchord.R.string.pass_rename_message),
        placeholder = androidx.compose.ui.res.stringResource(com.music.bitchord.R.string.pass_rename_hint),
        value = draft,
        onValueChange = { onDraftChange(it.take(40)) },
        saveEnabled = draft.isNotBlank(),
        onSave = {
            if (draft.isNotBlank()) {
                com.music.bitchord.data.listentogether.ListenTogether.setNickname(draft)
                onClose()
            }
        },
        onDismiss = onClose,
    )
}

/**
 * The stats card's period in the listener's language: the summary's own label is
 * English ("All time", "This week", "december"), kept that way for the stats files.
 */
@androidx.compose.runtime.Composable
private fun localizedPeriodLabel(summary: com.music.bitchord.data.stats.ReplaySummary): String =
    when (summary.period) {
        com.music.bitchord.data.stats.ReplayPeriod.THIS_WEEK ->
            androidx.compose.ui.res.stringResource(com.music.bitchord.R.string.replay_this_week)
        com.music.bitchord.data.stats.ReplayPeriod.THIS_MONTH ->
            java.time.YearMonth.from(summary.asOf).month
                .getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.getDefault())
        com.music.bitchord.data.stats.ReplayPeriod.THIS_YEAR -> summary.asOf.year.toString()
        com.music.bitchord.data.stats.ReplayPeriod.ALL_TIME ->
            androidx.compose.ui.res.stringResource(com.music.bitchord.R.string.all_time)
    }
