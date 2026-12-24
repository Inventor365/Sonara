package com.music.bitchord.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun assertAA(theme: String, role: String, fg: Color, bg: Color, minimum: Double = 4.5) {
        val ratio = contrast(fg, bg)
        assertTrue("$theme $role contrast ${"%.2f".format(ratio)} < $minimum", ratio >= minimum)
    }

    @Test
    fun everyThemesTextClearsWcagAA() {
        for (id in ThemeId.entries) {
            for (dark in listOf(true, false)) {
                if (id.tokens.darkOnly && !dark) continue // Vice and Doom are dark-only.
                val s = themeColorScheme(id, dark)
                val name = "$id${if (dark) "/dark" else "/light"}"
                assertAA(name, "onBackground", s.onBackground, s.background)
                assertAA(name, "onSurface", s.onSurface, s.surface)
                assertAA(name, "onSurfaceVariant on surface", s.onSurfaceVariant, s.surface)
                assertAA(name, "onSurfaceVariant on background", s.onSurfaceVariant, s.background)
                assertAA(name, "onPrimary", s.onPrimary, s.primary)
                if (id != ThemeId.SONARA) {
                    // Sonara's scheme only sets the roles it always has; the new themes set all.
                    assertAA(name, "onSecondary", s.onSecondary, s.secondary)
                    assertAA(name, "onTertiary", s.onTertiary, s.tertiary)
                    assertAA(name, "onPrimaryContainer", s.onPrimaryContainer, s.primaryContainer)
                    assertAA(name, "onSecondaryContainer", s.onSecondaryContainer, s.secondaryContainer)
                    assertAA(name, "onError", s.onError, s.error)
                    // The accent used as text or an icon on the page.
                    assertAA(name, "primary on background", s.primary, s.background)
                }
            }
        }
    }

    @Test
    fun accentButtonsKeepTheirLabelsReadable() {
        for (t in listOf(ThemeTokens.Vice, ThemeTokens.Doom, ThemeTokens.WinterNight, ThemeTokens.WinterDay, ThemeTokens.Space, ThemeTokens.Christmas)) {
            assertAA("${t.id}/${t.motif}", "onAccent on accent", t.onAccent, t.accent)
        }
    }

    @Test
    fun viceAndDoomArePaintedLiveScenes_withTheirOwnHeadingFaces() {
        for (id in listOf(ThemeId.VICE, ThemeId.DOOM)) {
            val t = themeTokensFor(id)
            assertTrue("$id is dark-only", t.darkOnly)
            assertTrue("$id runs its live scene", t.animated)
            assertTrue("$id has its own heading face", t.headingFamily != null && t.headingFamily != SFProDisplay)
        }
        assertEquals(YellowtailFamily, themeTokensFor(ThemeId.VICE).headingFamily)
        assertEquals(CinzelFamily, themeTokensFor(ThemeId.DOOM).headingFamily)
    }

    @Test
    fun christmasIsANightWithRedOnlyWhereYouTap() {
        val t = ThemeTokens.Christmas
        val s = themeColorScheme(ThemeId.CHRISTMAS, dark = true)
        assertTrue("Christmas Eve is a night", t.darkOnly)
        assertTrue("its scene moves", t.animated)
        assertEquals(ThemeMotif.EVE, t.motif)
        assertEquals(t.accent, s.primary)
        // The page and its surfaces are pine: greener than they are red, never the berry.
        for ((role, c) in listOf("background" to s.background, "surface" to s.surface, "surfaceVariant" to s.surfaceVariant, "surfaceTint" to s.surfaceTint)) {
            assertTrue("$role is not pine: $c", c.green >= c.red)
        }
        // Gold is for light: the lyric glow and the end of the progress bar.
        assertEquals(listOf(t.accent, t.accent2), t.progressColors)
        // Its heading face is set where the app builds its tokens.
        assertTrue(themeTokensFor(ThemeId.CHRISTMAS, dark = true).headingFamily != null)
    }

    @Test
    fun spaceIsTheVoidWithOneRestrainedAccent() {
        val t = ThemeTokens.Space
        val s = themeColorScheme(ThemeId.SPACE, dark = true)
        assertTrue("Space ignores the light setting", t.darkOnly)
        assertEquals(Color(0xFFF4E3C1), t.accent)
        assertEquals(t.accent, s.primary)
        assertEquals(Color(0xFF04060B), s.background)
        // No glow, sheen or player tint to wash the screens amber.
        assertEquals(null, t.heroGlow)
        assertEquals(null, t.glow)
        assertEquals(null, t.playerSheen)
        assertTrue(t.playerTint.isEmpty())
        // Surfaces and containers are neutral smoked greys: no channel more than a few levels
        // warmer than blue (the draft's brown cards are what this guards against).
        for ((role, c) in listOf(
            "surface" to s.surface, "surfaceVariant" to s.surfaceVariant, "primaryContainer" to s.primaryContainer,
            "secondaryContainer" to s.secondaryContainer, "surfaceContainer" to s.surfaceContainer, "background" to s.background,
            "surfaceTint" to s.surfaceTint,
        )) {
            assertTrue("$role is warm: $c", c.red - c.blue <= 0.02f)
        }
        // The Pass is black anodised: every stop near black.
        assertTrue(t.passGradient.all { it.luminance() < 0.02f })
    }

    @Test
    fun sonaraIsExactlyTheLookBeforeThemes() {
        val t = ThemeTokens.Sonara
        assertEquals(Color(0xFFFF2D55), t.accent)
        assertEquals(Color(0xFFFF6B81), t.accent2)
        assertEquals(Color(0xFFFF9AAB), t.accent3)
        assertEquals(Color(0xFF5C0A1C), t.accentDeep)
        assertEquals(Color(0xFF0A0A0C), t.ink)
        assertEquals(listOf(Color(0xFF2A0B14), Color(0xFF111114), Color(0xFF18181C)), t.passGradient)
        assertEquals(RoundedCornerShape(26.dp), t.cardShape)
        assertEquals(CircleShape, t.controlShape)
        // No backdrop, tint, progress colours or glow: every themed hook is a no-op.
        assertTrue(t.backdropGradient.isEmpty() && t.playerTint.isEmpty() && t.progressColors.isEmpty())
        assertEquals(null, t.lyricGlow)
        assertEquals(null, t.glow)
        assertEquals(ThemeMotif.NONE, t.motif)
        val dark = themeColorScheme(ThemeId.SONARA, dark = true)
        assertEquals(Color.White, dark.primary)
        assertEquals(Color.Black, dark.background)
    }

    @Test
    fun storedKeysAreStable_andAnUnknownOneFallsBackToSonara() {
        assertEquals(listOf("sonara", "vice", "doom", "winter", "space", "mono", "christmas"), ThemeId.entries.map { it.key })
        assertEquals(ThemeId.VICE, ThemeId.fromKey("vice"))
        assertEquals(ThemeId.SONARA, ThemeId.fromKey(null))
        assertEquals(ThemeId.SONARA, ThemeId.fromKey("removed-theme"))
    }

    @Test
    fun viceAndDoomAreDarkOnly_andEveryThemeIsRounded() {
        assertTrue(ThemeTokens.Vice.darkOnly && ThemeTokens.Doom.darkOnly)
        assertTrue(!ThemeTokens.Sonara.darkOnly && !ThemeTokens.WinterNight.darkOnly)
        // Doom was chamfered once and read as fussy: every theme is rounded now.
        for (id in ThemeId.entries) assertTrue("$id", !id.tokens.angular)
    }

    @Test
    fun winterHasADayAndANight_andFollowsTheAppsMode() {
        assertTrue(!ThemeId.WINTER.tokens.darkOnly)
        assertEquals(ThemeMotif.AURORA, ThemeId.WINTER.tokens(dark = true).motif)
        assertEquals(ThemeMotif.GLACIER, ThemeId.WINTER.tokens(dark = false).motif)
        assertTrue(themeColorScheme(ThemeId.WINTER, dark = false).background.luminance() > 0.8f)
        assertTrue(themeColorScheme(ThemeId.WINTER, dark = true).background.luminance() < 0.05f)
    }
}
