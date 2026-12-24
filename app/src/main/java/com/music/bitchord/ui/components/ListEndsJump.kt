package com.music.bitchord.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Shorter lists than this reach either end in a flick or two. */
const val JUMP_MIN_SONGS = 40

private const val IDLE_MS = 1_800L

/** Further than this and the list cuts to its end: a long glide only delays it. */
private const val GLIDE_ITEMS = 20

/**
 * To the first song or the last, on a list long enough to want it. Comes up while the list is being
 * scrolled and leaves shortly after, so it never sits on a row nobody is scrolling past.
 */
@Composable
fun ListEndsJump(
    listState: LazyListState,
    background: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf(false) }
    val scrolling = listState.isScrollInProgress
    LaunchedEffect(scrolling) {
        if (scrolling) {
            shown = true
        } else {
            delay(IDLE_MS)
            shown = false
        }
    }
    val canGoUp by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val canGoDown by remember(listState) { derivedStateOf { listState.canScrollForward } }

    fun go(index: Int) {
        scope.launch {
            if (kotlin.math.abs(index - listState.firstVisibleItemIndex) > GLIDE_ITEMS) {
                listState.scrollToItem(index)
            } else {
                listState.animateScrollToItem(index)
            }
        }
    }

    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(160)) + scaleIn(tween(160), initialScale = 0.94f),
        exit = fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.94f),
        modifier = modifier,
    ) {
        val shape = RoundedCornerShape(24.dp)
        Column(Modifier.clip(shape).background(background.copy(alpha = 0.94f)).liquidGlassRim(shape)) {
            JumpButton(Icons.Rounded.KeyboardArrowUp, R.string.jump_to_top, canGoUp, content) { go(0) }
            JumpButton(Icons.Rounded.KeyboardArrowDown, R.string.jump_to_bottom, canGoDown, content) {
                go((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
            }
        }
    }
}

@Composable
private fun JumpButton(icon: ImageVector, label: Int, enabled: Boolean, tint: Color, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(label),
            tint = tint.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(24.dp),
        )
    }
}
