package com.wasimaster.wmchroma.ui.kit

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.app.Activity
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.wasimaster.wmchroma.engine.m3.M3
import com.wasimaster.wmchroma.engine.m3.Role
import com.wasimaster.wmchroma.engine.m3.Scheme
import com.wasimaster.wmchroma.engine.m3.Variant
import com.wasimaster.wmsuite.theme.SuiteTheme
import com.wasimaster.wmsuite.theme.ThemeMode

/**
 * Where the app's own colour comes from.
 *
 * [ACTIVE] is the default: the chrome takes a Material scheme made from the colour being
 * edited, so the app answers the colour the person is working on. [GRAPHITE] keeps the chrome
 * grey so swatches are the only colour on screen. [WALLPAPER] is Material You, as the other WM
 * apps default to. [ACCENT] is one fixed accent.
 */
enum class Look { ACTIVE, GRAPHITE, WALLPAPER, ACCENT }

/** How much of the chrome an [Look.ACTIVE] or [Look.ACCENT] look colours. */
enum class Strength {
    /** Buttons, selection and the bar's indicator; surfaces stay neutral grey. */
    ACCENT,

    /** Surfaces too, tinted as Material tints them. */
    FULL,
}

/** A fixed accent, for the [Look.ACCENT] look and before a colour has been picked. */
enum class Accent(val id: String, val argb: Long) {
    COBALT("cobalt", 0xFF1E5BC6),
    TEAL("teal", 0xFF0B6E79),
    GREEN("green", 0xFF2E6B2F),
    AMBER("amber", 0xFF8A5100),
    TERRACOTTA("terracotta", 0xFFA4452C),
    ROSE("rose", 0xFF9C3F5E),
    SLATE("slate", 0xFF46566B),
    ;

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: TERRACOTTA
    }
}

/** What the look settings say, read by [ChromaTheme]. */
@Immutable
data class LookSpec(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val look: Look = Look.ACTIVE,
    val strength: Strength = Strength.ACCENT,
    val accent: Accent = Accent.TERRACOTTA,
    val variant: Variant = Variant.TONAL_SPOT,
    /** The colour an [Look.ACTIVE] look follows, as 8-bit sRGB. */
    val seed: Int = Accent.TERRACOTTA.argb.toInt(),
    /** Percent over the phone's own text size. */
    val fontScale: Int = 100,
    /** Corner size of cards and sheets, in dp. */
    val corner: Int = 16,
    /** Animate the chrome when the active colour is committed. */
    val follow: Boolean = true,
)

/** Colours the app needs beyond Material's roles. These never follow the active colour. */
@Immutable
data class ChromaColors(
    /** The neutral grey a colour is judged against: the plane's ground, a swatch's surround. */
    val surround: Color,
    val surroundHigh: Color,
    /** The two squares of the alpha checkerboard. */
    val checkerA: Color,
    val checkerB: Color,
    /** The line drawn where a gamut ends. */
    val fence: Color,
    val pass: Color,
    val warn: Color,
    val fail: Color,
    val ink: Color,
    val inkSoft: Color,
)

val LocalChromaColors = staticCompositionLocalOf {
    ChromaColors(Color(0xFFE6E6E6), Color(0xFFDADADA), Color(0xFFFFFFFF), Color(0xFFD6D6D6), Color(0xFF202020), Color(0xFF1B7F3B), Color(0xFF9A6700), Color(0xFFC62828), Color(0xFF141414), Color(0xFF5C5C5C))
}

/** True while the app's chrome is dark. */
val LocalIsDark = staticCompositionLocalOf { false }

fun Scheme.toColorScheme(): ColorScheme {
    fun c(r: Role) = Color(this[r])
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c(Role.PRIMARY), onPrimary = c(Role.ON_PRIMARY), primaryContainer = c(Role.PRIMARY_CONTAINER), onPrimaryContainer = c(Role.ON_PRIMARY_CONTAINER),
        inversePrimary = c(Role.INVERSE_PRIMARY),
        secondary = c(Role.SECONDARY), onSecondary = c(Role.ON_SECONDARY), secondaryContainer = c(Role.SECONDARY_CONTAINER), onSecondaryContainer = c(Role.ON_SECONDARY_CONTAINER),
        tertiary = c(Role.TERTIARY), onTertiary = c(Role.ON_TERTIARY), tertiaryContainer = c(Role.TERTIARY_CONTAINER), onTertiaryContainer = c(Role.ON_TERTIARY_CONTAINER),
        background = c(Role.BACKGROUND), onBackground = c(Role.ON_BACKGROUND), surface = c(Role.SURFACE), onSurface = c(Role.ON_SURFACE),
        surfaceVariant = c(Role.SURFACE_VARIANT), onSurfaceVariant = c(Role.ON_SURFACE_VARIANT), surfaceTint = c(Role.SURFACE_TINT),
        inverseSurface = c(Role.INVERSE_SURFACE), inverseOnSurface = c(Role.INVERSE_ON_SURFACE),
        error = c(Role.ERROR), onError = c(Role.ON_ERROR), errorContainer = c(Role.ERROR_CONTAINER), onErrorContainer = c(Role.ON_ERROR_CONTAINER),
        outline = c(Role.OUTLINE), outlineVariant = c(Role.OUTLINE_VARIANT), scrim = c(Role.SCRIM),
        surfaceBright = c(Role.SURFACE_BRIGHT), surfaceContainer = c(Role.SURFACE_CONTAINER), surfaceContainerHigh = c(Role.SURFACE_CONTAINER_HIGH),
        surfaceContainerHighest = c(Role.SURFACE_CONTAINER_HIGHEST), surfaceContainerLow = c(Role.SURFACE_CONTAINER_LOW),
        surfaceContainerLowest = c(Role.SURFACE_CONTAINER_LOWEST), surfaceDim = c(Role.SURFACE_DIM),
    )
}

/** The grey a neutral look and every colour judgement stand on. */
private val GREY_SEED = 0xFF6B6F76.toInt()

/** Accent roles from [accent], everything that is a surface or a line from [neutral]. */
private fun accentOnly(accent: ColorScheme, neutral: ColorScheme): ColorScheme = neutral.copy(
    primary = accent.primary, onPrimary = accent.onPrimary, primaryContainer = accent.primaryContainer, onPrimaryContainer = accent.onPrimaryContainer,
    inversePrimary = accent.inversePrimary,
    secondary = accent.secondary, onSecondary = accent.onSecondary, secondaryContainer = accent.secondaryContainer, onSecondaryContainer = accent.onSecondaryContainer,
    tertiary = accent.tertiary, onTertiary = accent.onTertiary, tertiaryContainer = accent.tertiaryContainer, onTertiaryContainer = accent.onTertiaryContainer,
    surfaceTint = accent.surfaceTint,
)

/** The light and dark schemes a look asks for. Pure, so a screenshot test gets the same colours. */
fun schemesFor(look: LookSpec): Pair<ColorScheme, ColorScheme> {
    val greyLight = M3.scheme(GREY_SEED, Variant.NEUTRAL, dark = false).toColorScheme()
    val greyDark = M3.scheme(GREY_SEED, Variant.NEUTRAL, dark = true).toColorScheme()
    fun from(seed: Int): Pair<ColorScheme, ColorScheme> {
        val l = M3.scheme(seed, look.variant, dark = false).toColorScheme()
        val d = M3.scheme(seed, look.variant, dark = true).toColorScheme()
        return if (look.strength == Strength.FULL) l to d else accentOnly(l, greyLight) to accentOnly(d, greyDark)
    }
    return when (look.look) {
        Look.ACTIVE, Look.WALLPAPER -> from(look.seed)
        Look.ACCENT -> from(look.accent.argb.toInt())
        Look.GRAPHITE -> M3.scheme(GREY_SEED, Variant.MONOCHROME, dark = false).toColorScheme() to M3.scheme(GREY_SEED, Variant.MONOCHROME, dark = true).toColorScheme()
    }
}

private fun chromaColors(dark: Boolean): ChromaColors = if (dark) {
    ChromaColors(
        surround = Color(0xFF2B2B2B), surroundHigh = Color(0xFF363636), checkerA = Color(0xFF3A3A3A), checkerB = Color(0xFF262626),
        fence = Color(0xFFF2F2F2), pass = Color(0xFF7BD88F), warn = Color(0xFFF2C14E), fail = Color(0xFFFF8A80), ink = Color(0xFFF4F4F4), inkSoft = Color(0xFFB4B4B4),
    )
} else {
    ChromaColors(
        surround = Color(0xFFE4E4E4), surroundHigh = Color(0xFFD8D8D8), checkerA = Color(0xFFFFFFFF), checkerB = Color(0xFFD9D9D9),
        fence = Color(0xFF1C1C1C), pass = Color(0xFF1B7F3B), warn = Color(0xFF8A5A00), fail = Color(0xFFC62828), ink = Color(0xFF141414), inkSoft = Color(0xFF5C5C5C),
    )
}

/** Text drawn on [background] in whichever of near-black and near-white reads. */
fun contentOn(background: Color): Color = if (background.luminance() > 0.36f) Color(0xFF111316) else Color(0xFFFAFBFC)

private fun lerpScheme(a: ColorScheme, b: ColorScheme, t: Float): ColorScheme = b.copy(
    primary = lerp(a.primary, b.primary, t), onPrimary = lerp(a.onPrimary, b.onPrimary, t),
    primaryContainer = lerp(a.primaryContainer, b.primaryContainer, t), onPrimaryContainer = lerp(a.onPrimaryContainer, b.onPrimaryContainer, t),
    secondary = lerp(a.secondary, b.secondary, t), onSecondary = lerp(a.onSecondary, b.onSecondary, t),
    secondaryContainer = lerp(a.secondaryContainer, b.secondaryContainer, t), onSecondaryContainer = lerp(a.onSecondaryContainer, b.onSecondaryContainer, t),
    tertiary = lerp(a.tertiary, b.tertiary, t), tertiaryContainer = lerp(a.tertiaryContainer, b.tertiaryContainer, t),
    onTertiaryContainer = lerp(a.onTertiaryContainer, b.onTertiaryContainer, t),
    background = lerp(a.background, b.background, t), surface = lerp(a.surface, b.surface, t),
    surfaceContainer = lerp(a.surfaceContainer, b.surfaceContainer, t), surfaceContainerLow = lerp(a.surfaceContainerLow, b.surfaceContainerLow, t),
    surfaceContainerHigh = lerp(a.surfaceContainerHigh, b.surfaceContainerHigh, t), surfaceContainerHighest = lerp(a.surfaceContainerHighest, b.surfaceContainerHighest, t),
    surfaceContainerLowest = lerp(a.surfaceContainerLowest, b.surfaceContainerLowest, t),
    surfaceTint = lerp(a.surfaceTint, b.surfaceTint, t),
)

/**
 * The app's theme over the suite's. The scheme is rebuilt only when the seed changes, which
 * the editor does when a drag ends, not on every frame of it; the change then glides.
 */
@Composable
fun ChromaTheme(look: LookSpec, applyToWindow: Boolean = true, content: @Composable () -> Unit) {
    val view = LocalView.current
    val isDark = when (look.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    // Built once on the spot, then off the main thread: a new seed's two schemes take a few
    // milliseconds of colour solving, which a frame cannot spare.
    val key = listOf(look.look, look.seed, look.accent, look.strength, look.variant)
    var schemes by remember { androidx.compose.runtime.mutableStateOf(schemesFor(look)) }
    val builtFor = remember { arrayOf<Any>(key) }
    val latestLook by androidx.compose.runtime.rememberUpdatedState(look)
    LaunchedEffect(key) {
        if (builtFor[0] == key) return@LaunchedEffect
        val next = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { schemesFor(latestLook) }
        builtFor[0] = key
        schemes = next
    }
    if (applyToWindow && !view.isInEditMode) {
        SideEffect {
            val window = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()?.window
                ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }
    val density = LocalDensity.current
    val fontScale = (density.fontScale * look.fontScale / 100f).coerceIn(0.5f, 3f)
    val dynamic = look.look == Look.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    SuiteTheme(themeMode = look.mode, dynamicColor = dynamic, lightColors = schemes.first, darkColors = schemes.second) {
        val target = MaterialTheme.colorScheme
        val shown = glidingScheme(target, look.follow && look.look == Look.ACTIVE)
        val shapes = remember(look.corner) { shapesFor(look.corner) }
        // Read by every SquircleShape made below; set before any of them is composed.
        val cornerScale = look.corner / Corners.DEFAULT.toFloat()
        if (Corners.scale != cornerScale) Corners.scale = cornerScale
        val extra = remember(isDark) { chromaColors(isDark) }
        MaterialTheme(colorScheme = shown, typography = MaterialTheme.typography, shapes = shapes) {
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale),
                LocalChromaColors provides extra,
                LocalIsDark provides isDark,
                content = content,
            )
        }
    }
}

/** [target], reached by a glide from whatever was showing when it changed. */
@Composable
private fun glidingScheme(target: ColorScheme, animate: Boolean): ColorScheme {
    val motion = LocalMotion.current
    // Plain holders, not state: only the progress drives redraws.
    val ends = remember { arrayOf(target, target) }
    val progress = remember { Animatable(1f) }
    if (ends[1] !== target) {
        // Start the next glide from where the last one had got to.
        ends[0] = if (progress.value >= 1f) ends[1] else lerpScheme(ends[0], ends[1], progress.value)
        ends[1] = target
    }
    LaunchedEffect(target) {
        if (!animate || motion.still) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(1f, motion.slow())
        }
    }
    // In steps, not every frame: each new scheme recomposes every screen that reads a colour, so
    // a dozen steps over the glide look the same as sixty and cost a fifth.
    val step by remember { androidx.compose.runtime.derivedStateOf { (progress.value * GLIDE_STEPS).toInt() } }
    val s = step
    val from = ends[0]; val to = ends[1]
    return remember(s, from, to, animate) { if (s >= GLIDE_STEPS || !animate) target else lerpScheme(from, to, s / GLIDE_STEPS.toFloat()) }
}

private const val GLIDE_STEPS = 12

private fun shapesFor(corner: Int) = Shapes(
    extraSmall = RoundedCornerShape((corner / 4).dp),
    small = RoundedCornerShape((corner / 2).dp),
    medium = RoundedCornerShape(corner.dp),
    large = RoundedCornerShape((corner * 5 / 4).dp),
    extraLarge = RoundedCornerShape((corner * 7 / 4).dp),
)
