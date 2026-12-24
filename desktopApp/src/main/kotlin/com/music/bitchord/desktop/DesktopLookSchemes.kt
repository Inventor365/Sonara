package com.music.bitchord.desktop

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import com.music.bitchord.ui.theme.ChristmasColors
import com.music.bitchord.ui.theme.DoomColors
import com.music.bitchord.ui.theme.MonoColors
import com.music.bitchord.ui.theme.SpaceColors
import com.music.bitchord.ui.theme.ThemeId
import com.music.bitchord.ui.theme.ViceColors
import com.music.bitchord.ui.theme.WinterColors

// The looks' colour schemes, value for value the phone's (app/.../ui/theme/Theme.kt), so a look
// reads the same on both. The desktop is dark, so Winter takes its polar night.

/** [id]'s scheme on the desktop; null for Sonara, which keeps [desktopColorScheme]. */
internal fun desktopLookScheme(id: ThemeId): ColorScheme? = when (id) {
    ThemeId.SONARA -> null
    ThemeId.VICE -> ViceScheme
    ThemeId.DOOM -> DoomScheme
    ThemeId.WINTER -> WinterNightScheme
    ThemeId.SPACE -> SpaceScheme
    ThemeId.MONO -> MonoScheme
    ThemeId.CHRISTMAS -> ChristmasScheme
}

/**
 * Vice: Miami at dusk. Violet-black surfaces, hot pink primary, sunset orange and cyan.
 * Every on-colour clears WCAG AA against what it sits on (see ThemeContrastTest).
 */
private val ViceScheme = darkColorScheme(
    primary = ViceColors.HotPink,
    onPrimary = Color(0xFF1A0010),
    primaryContainer = Color(0xFF5A1046),
    onPrimaryContainer = Color(0xFFFFD8EC),
    inversePrimary = Color(0xFFB0006A),
    secondary = ViceColors.Sunset,
    onSecondary = Color(0xFF231000),
    secondaryContainer = Color(0xFF5C2C0E),
    onSecondaryContainer = Color(0xFFFFDCC6),
    tertiary = ViceColors.Cyan,
    onTertiary = Color(0xFF00201F),
    tertiaryContainer = Color(0xFF004F50),
    onTertiaryContainer = Color(0xFFB8FFFE),
    background = ViceColors.Night,
    onBackground = Color(0xFFF6EEFF),
    surface = ViceColors.Surface,
    onSurface = Color(0xFFF6EEFF),
    surfaceVariant = ViceColors.SurfaceHigh,
    onSurfaceVariant = ViceColors.Lilac,
    surfaceTint = ViceColors.HotPink,
    inverseSurface = Color(0xFFEDE3FA),
    inverseOnSurface = Color(0xFF1E1530),
    error = Color(0xFFFF6E6E),
    onError = Color(0xFF2B0000),
    errorContainer = Color(0xFF6B1219),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = ViceColors.Outline,
    outlineVariant = Color(0xFF2B1D44),
    scrim = Color.Black,
    surfaceBright = Color(0xFF2C1D48),
    surfaceDim = ViceColors.Night,
    surfaceContainerLowest = Color(0xFF07040F),
    surfaceContainerLow = Color(0xFF110A20),
    surfaceContainer = ViceColors.Surface,
    surfaceContainerHigh = Color(0xFF1C1231),
    surfaceContainerHighest = ViceColors.SurfaceHigh,
)

/**
 * Doom: Doomsday. Gunmetal and black under a storm, emerald primary, cold brass and steel.
 */
private val DoomScheme = darkColorScheme(
    primary = DoomColors.Emerald,
    onPrimary = Color(0xFF00170A),
    primaryContainer = Color(0xFF0E4A2C),
    onPrimaryContainer = Color(0xFFB6FFD3),
    inversePrimary = Color(0xFF00733D),
    secondary = DoomColors.Brass,
    onSecondary = Color(0xFF1C1300),
    secondaryContainer = Color(0xFF4A3B16),
    onSecondaryContainer = Color(0xFFF3E1B1),
    tertiary = DoomColors.Steel,
    onTertiary = Color(0xFF0E1418),
    tertiaryContainer = Color(0xFF34404A),
    onTertiaryContainer = Color(0xFFDDE6EE),
    background = DoomColors.Void,
    onBackground = Color(0xFFE7ECEF),
    surface = DoomColors.Gunmetal,
    onSurface = Color(0xFFE7ECEF),
    surfaceVariant = DoomColors.Plate,
    onSurfaceVariant = DoomColors.Ash,
    surfaceTint = DoomColors.Emerald,
    inverseSurface = Color(0xFFDDE3E7),
    inverseOnSurface = Color(0xFF161B1F),
    error = Color(0xFFFF6B5E),
    onError = Color(0xFF2B0300),
    errorContainer = Color(0xFF6A1A12),
    onErrorContainer = Color(0xFFFFDAD4),
    outline = DoomColors.Outline,
    outlineVariant = Color(0xFF232B31),
    scrim = Color.Black,
    surfaceBright = Color(0xFF283037),
    surfaceDim = DoomColors.Void,
    surfaceContainerLowest = Color(0xFF040506),
    surfaceContainerLow = Color(0xFF0D1114),
    surfaceContainer = DoomColors.Gunmetal,
    surfaceContainerHigh = Color(0xFF181E22),
    surfaceContainerHighest = DoomColors.Plate,
)

/** Mono: black pages, Mochy's greys for every surface, light grey where another theme puts its colour. */
private val MonoScheme = darkColorScheme(
    primary = MonoColors.Light,
    onPrimary = Color.Black,
    primaryContainer = MonoColors.Raised,
    onPrimaryContainer = Color.White,
    inversePrimary = Color(0xFF3A3A3A),
    secondary = MonoColors.Mid,
    onSecondary = Color.Black,
    secondaryContainer = MonoColors.Edge,
    onSecondaryContainer = MonoColors.Light,
    tertiary = MonoColors.Dim,
    onTertiary = Color.Black,
    tertiaryContainer = MonoColors.Raised,
    onTertiaryContainer = MonoColors.Light,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF0E0E0E),
    onSurface = Color.White,
    surfaceVariant = MonoColors.Card,
    onSurfaceVariant = Color(0xFF9E9E9E),
    surfaceTint = MonoColors.Light,
    inverseSurface = MonoColors.Light,
    inverseOnSurface = Color.Black,
    error = Color(0xFFFF6B6B),
    onError = Color.Black,
    errorContainer = Color(0xFF4A1616),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = MonoColors.Edge,
    outlineVariant = Color(0xFF222222),
    scrim = Color.Black,
    surfaceBright = MonoColors.Raised,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0D0D0D),
    surfaceContainer = MonoColors.Card,
    surfaceContainerHigh = Color(0xFF222222),
    surfaceContainerHighest = MonoColors.Raised,
)

/** Winter, polar night: navy to black surfaces, ice-blue primary, aurora green and violet. */
private val WinterNightScheme = darkColorScheme(
    primary = WinterColors.Ice,
    onPrimary = Color(0xFF04121F),
    primaryContainer = Color(0xFF15406A),
    onPrimaryContainer = Color(0xFFD6EEFF),
    inversePrimary = Color(0xFF1D6FC0),
    secondary = WinterColors.AuroraGreen,
    onSecondary = Color(0xFF00241A),
    secondaryContainer = Color(0xFF0E4A3A),
    onSecondaryContainer = Color(0xFFC6FFE9),
    tertiary = WinterColors.AuroraViolet,
    onTertiary = Color(0xFF1A0E40),
    tertiaryContainer = Color(0xFF3A2C78),
    onTertiaryContainer = Color(0xFFE8DEFF),
    background = WinterColors.Polar,
    onBackground = Color(0xFFEAF4FF),
    surface = WinterColors.NightSurface,
    onSurface = Color(0xFFEAF4FF),
    surfaceVariant = WinterColors.NightSurfaceHigh,
    onSurfaceVariant = Color(0xFFA8BFD8),
    surfaceTint = WinterColors.Ice,
    inverseSurface = Color(0xFFE3EEF9),
    inverseOnSurface = Color(0xFF14243B),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF2D0000),
    errorContainer = Color(0xFF6B1A16),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF34507A),
    outlineVariant = Color(0xFF1E3354),
    scrim = Color.Black,
    surfaceBright = Color(0xFF213659),
    surfaceDim = WinterColors.Polar,
    surfaceContainerLowest = Color(0xFF030713),
    surfaceContainerLow = Color(0xFF0A1428),
    surfaceContainer = WinterColors.NightSurface,
    surfaceContainerHigh = Color(0xFF13213B),
    surfaceContainerHighest = WinterColors.NightSurfaceHigh,
)

/**
 * Space: a true deep void, smoked-glass surfaces, starlight and cool silver type. The one accent is
 * the disk's pale white-gold, and only where the scheme's primary shows (the selected tab, progress,
 * switches, primary buttons); containers and tints stay neutral so nothing turns amber.
 */
private val SpaceScheme = darkColorScheme(
    primary = com.music.bitchord.ui.theme.SpaceColors.DiskGold,
    onPrimary = com.music.bitchord.ui.theme.SpaceColors.AccentInk,
    primaryContainer = Color(0xFF1E2027),
    onPrimaryContainer = Color(0xFFF4E8D2),
    inversePrimary = Color(0xFF6F6248),
    secondary = Color(0xFFC9D1E0),
    onSecondary = Color(0xFF12151C),
    secondaryContainer = Color(0xFF1B1F27),
    onSecondaryContainer = Color(0xFFE3E8F2),
    tertiary = Color(0xFFA9BBD9),
    onTertiary = Color(0xFF0E1420),
    tertiaryContainer = Color(0xFF18202E),
    onTertiaryContainer = Color(0xFFDCE6F6),
    background = com.music.bitchord.ui.theme.SpaceColors.Void,
    onBackground = com.music.bitchord.ui.theme.SpaceColors.Starlight,
    surface = com.music.bitchord.ui.theme.SpaceColors.Surface,
    onSurface = com.music.bitchord.ui.theme.SpaceColors.Starlight,
    surfaceVariant = com.music.bitchord.ui.theme.SpaceColors.SurfaceHigh,
    onSurfaceVariant = com.music.bitchord.ui.theme.SpaceColors.Silver,
    // Tonal elevation in neutral grey, not the accent.
    surfaceTint = Color(0xFF8C96AA),
    inverseSurface = Color(0xFFE6E8EE),
    inverseOnSurface = Color(0xFF12151C),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF2D0000),
    errorContainer = Color(0xFF5A1A18),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF3A3F4A),
    outlineVariant = Color(0xFF1E222A),
    scrim = Color.Black,
    surfaceBright = Color(0xFF1A1E26),
    surfaceDim = com.music.bitchord.ui.theme.SpaceColors.Void,
    surfaceContainerLowest = com.music.bitchord.ui.theme.SpaceColors.VoidDeep,
    surfaceContainerLow = Color(0xFF080A0F),
    surfaceContainer = com.music.bitchord.ui.theme.SpaceColors.Surface,
    surfaceContainerHigh = Color(0xFF11141A),
    surfaceContainerHighest = com.music.bitchord.ui.theme.SpaceColors.SurfaceHigh,
)

/**
 * Christmas Eve: pine surfaces, warm snow-white words, the holly berry where you tap (with wine
 * on it, as Vice does its pink), candle gold second. Tints stay green so nothing turns pink.
 */
private val ChristmasScheme = darkColorScheme(
    primary = com.music.bitchord.ui.theme.ChristmasColors.Berry,
    onPrimary = com.music.bitchord.ui.theme.ChristmasColors.BerryInk,
    primaryContainer = Color(0xFF4A0F18),
    onPrimaryContainer = Color(0xFFFFD9DC),
    inversePrimary = Color(0xFFB3202F),
    secondary = com.music.bitchord.ui.theme.ChristmasColors.Gold,
    onSecondary = Color(0xFF241800),
    secondaryContainer = Color(0xFF2E2410),
    onSecondaryContainer = Color(0xFFFCE7B8),
    tertiary = com.music.bitchord.ui.theme.ChristmasColors.Holly,
    onTertiary = Color(0xFF00210F),
    tertiaryContainer = Color(0xFF0F3322),
    onTertiaryContainer = Color(0xFFBFF2D3),
    background = com.music.bitchord.ui.theme.ChristmasColors.Pine,
    onBackground = com.music.bitchord.ui.theme.ChristmasColors.Snow,
    surface = com.music.bitchord.ui.theme.ChristmasColors.Spruce,
    onSurface = com.music.bitchord.ui.theme.ChristmasColors.Snow,
    surfaceVariant = com.music.bitchord.ui.theme.ChristmasColors.SpruceHigh,
    onSurfaceVariant = com.music.bitchord.ui.theme.ChristmasColors.Frost,
    surfaceTint = Color(0xFF6E8C7E),
    inverseSurface = Color(0xFFEDE7DC),
    inverseOnSurface = Color(0xFF14201B),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF2D0000),
    errorContainer = Color(0xFF5A1A18),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF3A5046),
    outlineVariant = Color(0xFF1B2E26),
    scrim = Color.Black,
    surfaceBright = Color(0xFF1B3229),
    surfaceDim = com.music.bitchord.ui.theme.ChristmasColors.Pine,
    surfaceContainerLowest = com.music.bitchord.ui.theme.ChristmasColors.PineDeep,
    surfaceContainerLow = Color(0xFF091812),
    surfaceContainer = com.music.bitchord.ui.theme.ChristmasColors.Spruce,
    surfaceContainerHigh = Color(0xFF11271F),
    surfaceContainerHighest = com.music.bitchord.ui.theme.ChristmasColors.SpruceHigh,
)
