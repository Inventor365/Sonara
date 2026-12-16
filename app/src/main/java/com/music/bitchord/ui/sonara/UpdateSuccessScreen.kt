package com.music.bitchord.ui.sonara

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.whatsnew.WhatsNew
import com.music.bitchord.ui.theme.LocalThemeTokens

/** A screenshot in the strip, with the feature it shows. */
private data class Shot(@DrawableRes val image: Int, val caption: String)

private val SHOTS = listOf(
    Shot(R.drawable.whatsnew_resync, "Resync lyrics"),
    Shot(R.drawable.whatsnew_artist_radio, "Artist radio"),
    Shot(R.drawable.whatsnew_mono, "Mono, all grey"),
    Shot(R.drawable.whatsnew_persian, "فارسی · Svenska"),
    Shot(R.drawable.whatsnew_decoders, "Audio decoders"),
)

/**
 * Shown once, on the first launch after Sonara was updated: a tick, the version and build that
 * are now installed, a note from the release's author, the new things in pictures, then the changelog.
 */
@Composable
fun UpdateSuccessScreen(versionName: String, versionCode: Int, onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    val release = remember(versionName) { WhatsNew.forVersion(versionName) }
    val tokens = LocalThemeTokens.current
    val tick = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        tick.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF060607))
            .background(
                Brush.verticalGradient(
                    0f to tokens.accent.copy(alpha = 0.30f),
                    0.42f to Color.Transparent,
                ),
            ),
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 132.dp),
        ) {
            item {
                Column(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 24.dp).padding(top = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(92.dp)
                            .graphicsLayer {
                                scaleX = 0.4f + 0.6f * tick.value
                                scaleY = 0.4f + 0.6f * tick.value
                                alpha = tick.value.coerceIn(0f, 1f)
                            }
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(tokens.accent2, tokens.accent, tokens.accent3))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(52.dp))
                    }
                    Spacer(Modifier.height(22.dp))
                    Text(
                        stringResource(R.string.update_success_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(8.dp))
                    MonoLabel(
                        stringResource(R.string.update_success_build, versionName, versionCode),
                        color = tokens.accent,
                        size = 11.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        release.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.66f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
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
                                    .aspectRatio(480f / 1020f)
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
                Text(author.take(1), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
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
        Text(
            "— $author",
            modifier = Modifier.align(Alignment.End),
            style = MaterialTheme.typography.titleMedium,
            fontStyle = FontStyle.Italic,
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
