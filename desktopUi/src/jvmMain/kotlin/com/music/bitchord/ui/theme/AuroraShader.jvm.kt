package com.music.bitchord.ui.theme

import androidx.compose.ui.graphics.Brush

/** No runtime shader here: the desktop draws the pre-rendered aurora frames instead. */
actual class AuroraShader actual constructor() {
    actual val supported: Boolean get() = false

    actual fun brush(width: Float, height: Float, timeSec: Float, day: Boolean): Brush? = null
}
