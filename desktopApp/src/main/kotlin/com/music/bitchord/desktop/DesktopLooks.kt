package com.music.bitchord.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.music.bitchord.sharedui.resources.Res as SharedRes
import com.music.bitchord.sharedui.resources.christmas_eve_land
import com.music.bitchord.sharedui.resources.christmas_eve_sky
import com.music.bitchord.sharedui.resources.doom_storm_land
import com.music.bitchord.sharedui.resources.doom_storm_sky
import com.music.bitchord.sharedui.resources.space_home_still
import com.music.bitchord.sharedui.resources.vice_dusk_land
import com.music.bitchord.sharedui.resources.vice_dusk_sky
import com.music.bitchord.sharedui.resources.winter_night_land
import com.music.bitchord.sharedui.resources.winter_night_sky
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.sp
import bitchord.desktopapp.generated.resources.Res
import bitchord.desktopapp.generated.resources.cinzel_variable
import bitchord.desktopapp.generated.resources.doto_variable
import bitchord.desktopapp.generated.resources.fraunces_variable
import bitchord.desktopapp.generated.resources.quicksand_variable
import bitchord.desktopapp.generated.resources.sora_variable
import bitchord.desktopapp.generated.resources.yellowtail_regular
import com.music.bitchord.ui.theme.AuroraShader
import com.music.bitchord.ui.theme.BlackHoleShader
import com.music.bitchord.ui.theme.LocalSkyDrop
import com.music.bitchord.ui.theme.SpaceScene
import com.music.bitchord.ui.theme.SpaceScreen
import com.music.bitchord.ui.theme.ThemeBackdropPainter
import com.music.bitchord.ui.theme.ThemeEffects
import com.music.bitchord.ui.theme.ThemeId
import com.music.bitchord.ui.theme.ThemeTokens
import com.music.bitchord.ui.theme.WinterScene
import com.music.bitchord.ui.theme.rememberAuroraLayer
import com.music.bitchord.ui.theme.rememberWinterTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.Font as composeFont

/**
 * The phone's looks on the desktop: Sonara (the desktop as it always was), Vice, Doom, Winter,
 * Space, Mono and Christmas. A look sets the colours ([palette], read by the Desktop* colours),
 * the heading face, and the live scene drawn behind every page ([DesktopLookScene]).
 */
internal object DesktopLook {
    private const val KEY_LOOK = "look"
    private const val KEY_MOTION = "look_motion"

    private val store = DesktopPersistence()
    private val _theme = MutableStateFlow(ThemeId.fromKey(store.string(KEY_LOOK)))
    val theme: StateFlow<ThemeId> = _theme

    private val _motion = MutableStateFlow(store.boolean(KEY_MOTION, true))
    /** Whether the scene may move; off, it holds still. Reduce motion stills it too. */
    val motion: StateFlow<Boolean> = _motion

    /** The surfaces the desktop paints in, for the look in force; a snapshot read, so it redraws. */
    var palette: DesktopPalette by mutableStateOf(DesktopPalette.of(_theme.value))
        private set

    fun set(id: ThemeId) {
        store.saveString(KEY_LOOK, id.key)
        _theme.value = id
        palette = DesktopPalette.of(id)
    }

    fun setMotion(on: Boolean) {
        store.saveBoolean(KEY_MOTION, on)
        _motion.value = on
    }

    /** The looks in the order the picker offers them: the phone's order. */
    val offered = listOf(ThemeId.SONARA, ThemeId.VICE, ThemeId.DOOM, ThemeId.WINTER, ThemeId.SPACE, ThemeId.MONO, ThemeId.CHRISTMAS)
}

/**
 * The desktop's own surfaces for a look. Sonara's are the values the desktop has always used;
 * every other look takes them from its scheme, with the glass a touch see-through so the scene
 * behind reads through the bars.
 */
@Immutable
internal data class DesktopPalette(
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val glass: Color,
    val glassStrong: Color,
    val barGlass: Color,
    val secondary: Color,
    val divider: Color,
    /** A chosen chip, a switch that is on. */
    val selected: Color,
    val onSelected: Color,
) {
    companion object {
        val Sonara = DesktopPalette(
            background = Color(0xFF202020),
            surface = Color(0xFF0D0D0F),
            surfaceRaised = Color(0xFF1C1C1E),
            glass = Color(0x661C1C1E),
            glassStrong = Color(0xCC0D0D0F),
            barGlass = Color(0xB324242A),
            secondary = Color(0xFF8E8E93),
            divider = Color(0xFF2C2C2E),
            selected = Color.White,
            onSelected = Color.Black,
        )

        fun of(id: ThemeId): DesktopPalette {
            val scheme = desktopLookScheme(id) ?: return Sonara
            val tokens = id.tokens(dark = true)
            return DesktopPalette(
                background = scheme.background,
                surface = scheme.surface,
                surfaceRaised = scheme.surfaceContainerHigh,
                glass = scheme.surfaceContainerHigh.copy(alpha = 0.40f),
                glassStrong = scheme.surface.copy(alpha = 0.80f),
                barGlass = scheme.surfaceContainerHigh.copy(alpha = 0.70f),
                secondary = scheme.onSurfaceVariant,
                divider = scheme.outlineVariant,
                selected = tokens.accent,
                onSelected = tokens.onAccent,
            )
        }
    }
}

/** The look's Material scheme: Sonara's desktop one, or the look's own. */
internal fun desktopLookColorScheme(id: ThemeId): ColorScheme = desktopLookScheme(id) ?: desktopColorScheme()

/** The look's tokens with its heading face, loaded from the desktop's own font resources. */
@Composable
internal fun desktopLookTokens(id: ThemeId): ThemeTokens {
    val tokens = id.tokens(dark = true)
    val family = desktopHeadingFamily(id) ?: return tokens
    return tokens.copy(headingFamily = family)
}

@Composable
private fun desktopHeadingFamily(id: ThemeId): FontFamily? {
    fun w(n: Int) = FontVariation.Settings(FontVariation.weight(n))
    return when (id) {
        ThemeId.SONARA -> null
        ThemeId.VICE -> FontFamily(composeFont(Res.font.yellowtail_regular, FontWeight.W400))
        ThemeId.DOOM -> FontFamily(
            composeFont(Res.font.cinzel_variable, FontWeight.W600, variationSettings = w(600)),
            composeFont(Res.font.cinzel_variable, FontWeight.W700, variationSettings = w(700)),
        )
        ThemeId.WINTER -> FontFamily(
            composeFont(Res.font.quicksand_variable, FontWeight.W600, variationSettings = w(600)),
            composeFont(Res.font.quicksand_variable, FontWeight.W700, variationSettings = w(700)),
        )
        ThemeId.SPACE -> FontFamily(
            composeFont(Res.font.sora_variable, FontWeight.W300, variationSettings = w(300)),
            composeFont(Res.font.sora_variable, FontWeight.W400, variationSettings = w(400)),
        )
        ThemeId.MONO -> FontFamily(
            composeFont(
                Res.font.doto_variable,
                FontWeight.W800,
                variationSettings = FontVariation.Settings(FontVariation.weight(800), FontVariation.Setting("ROND", 100f)),
            ),
        )
        ThemeId.CHRISTMAS -> FontFamily(
            composeFont(Res.font.fraunces_variable, FontWeight.W600, variationSettings = w(600)),
        )
    }
}

/**
 * Page titles and greetings in the look's face, set as the phone sets them; song titles, body
 * and labels stay in the desktop's face, which is made for reading small.
 */
internal fun Typography.withLookHeadings(tokens: ThemeTokens): Typography {
    val family = tokens.headingFamily ?: return this
    val (weight, spacing) = when (tokens.id) {
        ThemeId.DOOM -> FontWeight.W700 to 0.5.sp
        ThemeId.VICE -> FontWeight.W400 to TextUnit(0f, TextUnitType.Sp)
        ThemeId.WINTER -> FontWeight.W700 to TextUnit(0f, TextUnitType.Sp)
        ThemeId.SPACE -> FontWeight.W300 to 0.25.sp
        ThemeId.MONO -> FontWeight.W800 to 0.6.sp
        ThemeId.CHRISTMAS -> FontWeight.W600 to (-0.2).sp
        else -> FontWeight.W400 to 0.2.sp
    }
    // Yellowtail's small letters read a size down from the others: set it a little larger.
    val grow = if (tokens.id == ThemeId.VICE) 1.14f else 1f
    fun TextStyle.heading() = copy(fontFamily = family, fontWeight = weight, letterSpacing = spacing, fontSize = fontSize * grow)
    return copy(
        displayLarge = displayLarge.heading(),
        displayMedium = displayMedium.heading(),
        displaySmall = displaySmall.heading(),
        headlineLarge = headlineLarge.heading(),
        headlineMedium = headlineMedium.heading(),
        headlineSmall = headlineSmall.heading(),
    )
}

/**
 * What a look shows on the desktop. Every layer is on (a desktop has the headroom the phone's
 * tiers ration); [moving] is the listener's switch and the system's reduce-motion together. The
 * bars are the desktop's own glass, so the phone's Liquid glass layer stays off.
 */
internal fun desktopLookEffects(id: ThemeId, moving: Boolean): ThemeEffects = when (id) {
    ThemeId.SPACE -> ThemeEffects(
        stars = true,
        blackHole = true,
        infall = true,
        shootingStars = true,
        galaxies = true,
        movingStars = 80,
        moving = moving,
    )
    ThemeId.WINTER, ThemeId.CHRISTMAS, ThemeId.VICE, ThemeId.DOOM -> ThemeEffects(
        aurora = true,
        snow = true,
        stars = true,
        frost = id == ThemeId.WINTER,
        moving = moving,
    )
    else -> ThemeEffects.None
}

/**
 * The look's scene, edge to edge behind the window: the hero floor every look has (Mono's and
 * Sonara's flat), then the live sky for the looks that have one — the night over the glaciers,
 * Christmas Eve, Miami at dusk, the Doomsday storm, or Space's black hole, one sky per tab.
 */
@Composable
internal fun DesktopLookScene(
    tokens: ThemeTokens,
    effects: ThemeEffects,
    background: Color,
    spaceScreen: SpaceScreen,
    modifier: Modifier = Modifier,
    /** Shade the scene below the greeting, where shelves and their small captions sit on it. */
    shaded: Boolean = true,
) {
    val floor = remember { ThemeBackdropPainter() }
    Box(modifier.fillMaxSize().drawBehind { floor.draw(this, tokens, background, effects) }) {
        if (!tokens.animated) return@Box
        val time = rememberWinterTime(running = effects.anyAnimated)
        val layer = rememberAuroraLayer()
        if (tokens.id == ThemeId.SPACE) {
            val shader = remember { BlackHoleShader() }
            val scroll = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
            SpaceScene(
                screen = spaceScreen,
                effects = effects,
                time = time,
                layer = layer,
                shader = shader,
                scroll = scroll,
            )
        } else {
            val shader = remember { AuroraShader() }
            // The phone's plates are portrait: across a wide window, at full width, the horizon
            // would fall below the bottom edge. Crop them like a photograph instead, around the
            // horizon, which sits about three quarters of the way down the window; a narrow
            // window shows the plate from its top, as the phone does.
            BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
                val sceneHeight = maxWidth / PLATE_ASPECT
                val lift = (maxHeight * HORIZON_AT - sceneHeight * horizonOf(tokens.id))
                    .coerceIn(-(sceneHeight - maxHeight).coerceAtLeast(0.dp), 0.dp)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(Alignment.Top, unbounded = true)
                        .requiredHeight(sceneHeight)
                        .offset(y = lift),
                ) {
                    // Christmas's moon, sleigh and lights and Doom's eclipse sit at the top of their
                    // plates, which that crop cuts off: let the sky down until they show.
                    val drop = if (tokens.id == ThemeId.CHRISTMAS || tokens.id == ThemeId.DOOM) -lift else 0.dp
                    CompositionLocalProvider(LocalSkyDrop provides drop) {
                        WinterScene(
                            night = true,
                            effects = effects,
                            time = time,
                            auroraLayer = layer,
                            shader = shader,
                            snowScale = 1f,
                            sun = null,
                            background = background,
                        )
                    }
                }
            }
        }
        if (shaded) {
            val shade = background.copy(alpha = shelfShadeOf(tokens.id))
            Box(
                Modifier.fillMaxSize().drawBehind {
                    drawRect(Brush.verticalGradient(0.20f to shade.copy(alpha = 0f), 0.46f to shade, 1f to shade))
                },
            )
        }
    }
}

/**
 * How dark each look's page shade is: a sunset and a black hole's disk are as bright as the
 * captions set over them, a snowfield at night less so.
 */
private fun shelfShadeOf(id: ThemeId): Float = when (id) {
    ThemeId.VICE -> 0.72f
    ThemeId.SPACE -> 0.60f
    ThemeId.CHRISTMAS -> 0.55f
    else -> 0.45f
}

/** Every look's plates are painted at 1080 x 1380 (see scripts/<look>/render_backplates.py). */
private const val PLATE_ASPECT = 1080f / 1380f

/** Where in the window the scene's horizon is set, from the top. */
private const val HORIZON_AT = 0.74f

/** The horizon on each look's plates, as a share of their height. */
private fun horizonOf(id: ThemeId): Float = when (id) {
    ThemeId.VICE -> 0.512f
    ThemeId.DOOM -> 0.585f
    ThemeId.CHRISTMAS -> 0.70f
    else -> 0.56f
}

/**
 * Settings › Appearance › Theme: a card for each look, its own scene cropped around the horizon
 * (Sonara and Mono, which have none, their gradients), the name set in the look's face and its
 * one line under it. The chosen card has a ring in its own accent.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun DesktopLookPicker(title: String, chosen: ThemeId, onChoose: (ThemeId) -> Unit) {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        androidx.compose.material3.Text(title, fontWeight = FontWeight.Medium)
        androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            DesktopLook.offered.forEach { id -> LookCard(id, selected = id == chosen) { onChoose(id) } }
        }
    }
}

@Composable
private fun LookCard(id: ThemeId, selected: Boolean, onClick: () -> Unit) {
    val tokens = desktopLookTokens(id)
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
    val ring by androidx.compose.animation.animateColorAsState(
        if (selected) tokens.accent else Color.White.copy(alpha = 0.10f),
        androidx.compose.animation.core.tween(160),
    )
    val name = DesktopStrings["theme_${id.key}", id.key.replaceFirstChar(Char::uppercase)]
    val line = DesktopStrings["theme_${id.key}_line", ""]
    androidx.compose.foundation.layout.Column(
        Modifier
            .width(150.dp)
            .clip(shape)
            .border(if (selected) 2.dp else 1.dp, ring, shape)
            .clickable(role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(84.dp)
                .background(Brush.linearGradient(tokens.passGradient.ifEmpty { listOf(Color(0xFF1C1C1E), Color(0xFF0D0D0F)) })),
        ) {
            val plates = when (id) {
                ThemeId.WINTER -> listOf(SharedRes.drawable.winter_night_sky, SharedRes.drawable.winter_night_land)
                ThemeId.CHRISTMAS -> listOf(SharedRes.drawable.christmas_eve_sky, SharedRes.drawable.christmas_eve_land)
                ThemeId.VICE -> listOf(SharedRes.drawable.vice_dusk_sky, SharedRes.drawable.vice_dusk_land)
                ThemeId.DOOM -> listOf(SharedRes.drawable.doom_storm_sky, SharedRes.drawable.doom_storm_land)
                ThemeId.SPACE -> listOf(SharedRes.drawable.space_home_still)
                else -> emptyList()
            }
            plates.forEach { plate ->
                androidx.compose.foundation.Image(
                    painter = org.jetbrains.compose.resources.painterResource(plate),
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    // Around the horizon, where each scene is most itself; Space's hole sits right.
                    alignment = if (id == ThemeId.SPACE) androidx.compose.ui.BiasAlignment(0.8f, 0.05f) else androidx.compose.ui.BiasAlignment(0f, 0.12f),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            androidx.compose.material3.Text(
                name,
                style = androidx.compose.material3.MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = tokens.headingFamily,
                    fontSize = when (id) { ThemeId.VICE -> 24.sp; ThemeId.CHRISTMAS -> 17.sp; else -> 20.sp },
                    shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(0f, 1f), 10f),
                ),
                color = if (id == ThemeId.SONARA || id == ThemeId.MONO) Color.White else tokens.heroTitle ?: Color.White,
                maxLines = 1,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 6.dp),
            )
        }
        androidx.compose.material3.Text(
            line,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = DesktopSecondary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}
