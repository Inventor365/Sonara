package com.music.bitchord.desktop

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.music.bitchord.data.whatsnew.WhatsNew
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * "Update successful" on the desktop: once, on the first launch of a newer version, however it
 * was installed — by [DesktopUpdater] or by hand.
 */
internal object DesktopUpdateSuccess {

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

    /** Settings › More › Show changelog. */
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
internal fun DesktopUpdateSuccessDialog() {
    val show by DesktopUpdateSuccess.show.collectAsState()
    if (!show) return
    val version = DesktopUpdateChecker.currentVersion
    val build = System.getProperty("bitchord.versionCode") ?: System.getProperty("jpackage.app-version")
    val release = remember(version) { WhatsNew.forVersion(version) }
    val tick = remember { Animatable(0f) }
    LaunchedEffect(Unit) { tick.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)) }
    Dialog(onDismissRequest = DesktopUpdateSuccess::dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .width(560.dp)
                .heightIn(max = 720.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF0C0C0E))
                .background(Brush.verticalGradient(0f to Color(0x55FA2D48), 0.35f to Color.Transparent))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(28.dp)),
        ) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 32.dp).padding(top = 32.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(76.dp)
                        .graphicsLayer {
                            scaleX = 0.4f + 0.6f * tick.value
                            scaleY = 0.4f + 0.6f * tick.value
                            alpha = tick.value.coerceIn(0f, 1f)
                        }
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFFFF7A59), Color(0xFFFA2D48), Color(0xFFB5179E)))),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(42.dp)) }
                Spacer(Modifier.height(18.dp))
                Text(DesktopStrings["d_update_success_title", "Update successful"], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(6.dp))
                Text(
                    (if (build != null) {
                        DesktopStrings.format("d_update_success_build", version, build, fallback = "Sonara %1\$s · build %2\$s")
                    } else {
                        "Sonara $version"
                    }).uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
                    color = Color(0xFFFA2D48),
                )
                Spacer(Modifier.height(8.dp))
                Text(release.title, color = DesktopSecondary, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)

                // The note.
                Column(
                    Modifier
                        .padding(top = 22.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                        .padding(18.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFFF7A59), Color(0xFFFA2D48)))),
                            contentAlignment = Alignment.Center,
                        ) { Text(release.author.take(1), color = Color.White, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            DesktopStrings.format("d_update_note_from", release.author, fallback = "A note from %1\$s").uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
                            color = Color.White.copy(alpha = 0.75f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(release.note, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp), color = Color.White.copy(alpha = 0.9f))
                    Spacer(Modifier.height(8.dp))
                    Text("— ${release.author}", Modifier.align(Alignment.End), fontStyle = FontStyle.Italic, color = Color(0xFFFA2D48), style = MaterialTheme.typography.titleSmall)
                }

                Text(
                    DesktopStrings["d_update_whats_new", "What's new"],
                    Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                release.sections.forEach { section ->
                    Text(
                        section.heading.uppercase(),
                        Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp),
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
                        color = DesktopSecondary,
                    )
                    section.items.forEach { line ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.Start) {
                            Box(Modifier.padding(top = 7.dp).size(5.dp).clip(CircleShape).background(Color(0xFFFA2D48)))
                            Spacer(Modifier.width(12.dp))
                            Text(line, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.86f))
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 20.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(46.dp).clip(CircleShape).background(Color.White).clickable(onClick = DesktopUpdateSuccess::dismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(DesktopStrings["d_update_continue", "Let's go"], color = Color.Black, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
