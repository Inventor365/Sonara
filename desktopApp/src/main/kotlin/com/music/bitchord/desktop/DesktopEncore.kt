package com.music.bitchord.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import bitchord.desktopapp.generated.resources.Res
import bitchord.desktopapp.generated.resources.yellowtail_regular
import com.music.bitchord.data.whatsnew.WhatsNew
import com.music.bitchord.ui.encore.EncoreStage
import com.music.bitchord.ui.theme.ThemeTokens
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.Font as composeFont

/**
 * Encore on the desktop: once, on the first launch of a newer version, however it
 * was installed — by [DesktopUpdater] or by hand.
 */
internal object DesktopEncore {

    private const val KEY_LAST_RUN = "desktop_last_run_version"

    private val _show = MutableStateFlow(false)
    val show: StateFlow<Boolean> = _show

    /** Reads the version that ran last and records this one. */
    fun start() {
        val persistence = DesktopPersistence()
        val current = DesktopUpdateChecker.currentVersion
        val last = persistence.string(KEY_LAST_RUN)
        _show.value = shouldShow(last, current, existingUser = persistence.preferences.keys().size > 1)
        persistence.saveString(KEY_LAST_RUN, current)
    }

    /** Settings › More › Encore. */
    fun open() {
        _show.value = true
    }

    fun dismiss() {
        _show.value = false
    }

    /**
     * Newer than what ran last. With nothing on record, only an install that already has
     * settings saved was updated (from before this existed); a fresh one has none.
     */
    internal fun shouldShow(last: String, current: String, existingUser: Boolean): Boolean =
        if (last.isBlank()) existingUser else DesktopUpdateChecker.isNewer(current, last)
}

@Composable
internal fun DesktopEncoreDialog() {
    val show by DesktopEncore.show.collectAsState()
    if (!show) return
    val look by DesktopLook.theme.collectAsState()
    val lookMotion by DesktopLook.motion.collectAsState()
    val reduceAnimation by DesktopPlayerSettings.reduceAnimation.collectAsState()
    Dialog(onDismissRequest = DesktopEncore::dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DesktopEncoreCard(
            tokens = desktopLookTokens(look),
            version = DesktopUpdateChecker.currentVersion,
            build = System.getProperty("bitchord.versionCode") ?: System.getProperty("jpackage.app-version"),
            still = reduceAnimation || !lookMotion,
            onDone = DesktopEncore::dismiss,
        )
    }
}

/** Encore's window: the stage across the top, then the note beside the changelog. */
@Composable
internal fun DesktopEncoreCard(tokens: ThemeTokens, version: String, build: String?, still: Boolean, onDone: () -> Unit) {
    val release = remember(version) { WhatsNew.forVersion(version) }
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier
            .width(940.dp)
            .heightIn(max = 760.dp)
            .clip(shape)
            .background(Color(0xFF0B0B0D))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape),
    ) {
        Box {
            EncoreStage(
                tokens = tokens,
                titleStyle = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = tokens.headingFamily ?: MaterialTheme.typography.displayMedium.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 46.sp,
                    lineHeight = 54.sp,
                ),
                modifier = Modifier.fillMaxWidth().height(290.dp),
                still = still,
            )
        }
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 36.dp).padding(top = 20.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(DesktopStrings["d_update_success_title", "Update successful"], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = Color.White)
            Spacer(Modifier.height(4.dp))
            Text(
                if (build != null) {
                    DesktopStrings.format("d_update_success_build", version, build, fallback = "Sonara %1\$s · build %2\$s")
                } else {
                    "Sonara $version"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = DesktopSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Text(release.title, color = Color.White.copy(alpha = 0.86f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            Row(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                EncoreNote(release.author, release.note, tokens, Modifier.weight(1f))
                Column(Modifier.weight(1f)) {
                    Text(
                        DesktopStrings["d_update_whats_new", "What's new"],
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    release.sections.forEach { section ->
                        Text(
                            section.heading,
                            Modifier.padding(top = 16.dp, bottom = 6.dp),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.accent,
                        )
                        section.items.forEach { line ->
                            Text(
                                line,
                                Modifier.padding(vertical = 5.dp),
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                color = Color.White.copy(alpha = 0.86f),
                            )
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 20.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.width(320.dp).height(46.dp).clip(CircleShape).background(Color.White).clickable(onClick = onDone),
                contentAlignment = Alignment.Center,
            ) {
                Text(DesktopStrings["d_update_continue", "Let's go"], color = Color.Black, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun EncoreNote(author: String, note: String, tokens: ThemeTokens, modifier: Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(Brush.linearGradient(listOf(tokens.accent2, tokens.accent))),
                contentAlignment = Alignment.Center,
            ) { Text(author.take(1), color = tokens.onAccent, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(12.dp))
            Text(
                DesktopStrings.format("d_update_note_from", author, fallback = "A note from %1\$s"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(note, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp), color = Color.White.copy(alpha = 0.9f))
        // Signed by hand, whatever the look's own face is.
        Text(
            author,
            Modifier.align(Alignment.End).padding(end = 6.dp, top = 4.dp),
            fontFamily = FontFamily(composeFont(Res.font.yellowtail_regular)),
            fontSize = 32.sp,
            color = tokens.accent,
        )
    }
}
