package com.music.bitchord.ui.sonara

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.whatsnew.WhatsNew
import com.music.bitchord.ui.encore.EncoreStage
import com.music.bitchord.ui.theme.LocalThemeTokens
import com.music.bitchord.ui.theme.YellowtailFamily
import com.music.bitchord.widget.EncoreNotification

/** A screenshot in the strip, with the feature it shows. */
private data class Shot(@DrawableRes val image: Int, val caption: String)

private val SHOTS = listOf(
    Shot(R.drawable.whatsnew_christmas, "Christmas"),
    Shot(R.drawable.whatsnew_vice, "Vice"),
    Shot(R.drawable.whatsnew_doom, "Doom"),
    Shot(R.drawable.whatsnew_space, "Space"),
    Shot(R.drawable.whatsnew_winter, "Winter"),
)

/**
 * Encore: shown once, on the first launch after Sonara was updated, and again whenever Settings ›
 * Miscellaneous › Encore is tapped. The stage, the version and build that are now installed, a
 * note from the release's author, the new things in pictures, then the changelog.
 */
@Composable
fun EncoreScreen(versionName: String, versionCode: Int, onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    val release = remember(versionName) { WhatsNew.forVersion(versionName) }
    val tokens = LocalThemeTokens.current
    val still by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    LaunchedEffect(Unit) { EncoreNotification.cancel(context) }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    Box(Modifier.fillMaxSize().background(Color(0xFF060607))) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(bottom = 132.dp),
        ) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    EncoreStage(
                        tokens = tokens,
                        titleStyle = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = tokens.headingFamily ?: MaterialTheme.typography.displayMedium.fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 52.sp,
                            lineHeight = 60.sp,
                        ),
                        modifier = Modifier.fillMaxWidth().height(400.dp),
                        still = still,
                        onReplay = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                    )
                    Column(
                        Modifier.padding(horizontal = 28.dp).padding(top = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            stringResource(R.string.update_success_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.update_success_build, versionName, versionCode),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.62f),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            release.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.86f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            item { NoteFrom(release.author, release.note) }
            item {
                SectionHeading(stringResource(R.string.update_whats_new))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(SHOTS) { shot ->
                        Column(Modifier.width(150.dp)) {
                            Image(
                                painterResource(shot.image),
                                contentDescription = shot.caption,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(480f / 991f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp)),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(shot.caption, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
                        }
                    }
                }
            }
            release.sections.forEach { section ->
                item { SectionHeading(section.heading) }
                items(section.items) { line -> ChangeLine(line, tokens.accent) }
            }
        }
        // Once the stage has scrolled away, the clock and battery get a shade of their own.
        val scrolled by androidx.compose.runtime.remember { androidx.compose.runtime.derivedStateOf { list.firstVisibleItemIndex > 0 } }
        val shade by androidx.compose.animation.core.animateFloatAsState(if (scrolled) 1f else 0f, label = "encoreStatusShade")
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .graphicsLayer { alpha = shade }
                .background(Brush.verticalGradient(0f to Color(0xFF060607), 0.7f to Color(0xF2060607), 1f to Color.Transparent))
                .statusBarsPadding()
                .height(18.dp),
        )
        // The way out stays put at the foot, over a fade so the list runs under it.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF2060607), Color(0xFF060607))))
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 36.dp, bottom = 18.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(onClick = onDone),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.update_continue),
                    color = Color.Black,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun NoteFrom(author: String, note: String) {
    val tokens = LocalThemeTokens.current
    Column(
        Modifier
            .padding(horizontal = 20.dp)
            .padding(top = 30.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(26.dp))
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(tokens.accent2, tokens.accent))),
                contentAlignment = Alignment.Center,
            ) {
                Text(author.take(1), color = tokens.onAccent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.width(12.dp))
            MonoLabel(stringResource(R.string.update_note_from, author), color = Color.White.copy(alpha = 0.75f), size = 11.sp)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            note,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp),
            color = Color.White.copy(alpha = 0.92f),
        )
        Spacer(Modifier.height(12.dp))
        // Signed by hand, whatever the look's own face is.
        Text(
            author,
            modifier = Modifier.align(Alignment.End).padding(end = 6.dp),
            fontFamily = YellowtailFamily,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            color = tokens.accent,
        )
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 12.dp),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = Color.White,
    )
}

@Composable
private fun ChangeLine(text: String, dot: Color) {
    Row(Modifier.padding(horizontal = 24.dp, vertical = 7.dp)) {
        Box(Modifier.padding(top = 8.dp).size(6.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.86f))
    }
}
